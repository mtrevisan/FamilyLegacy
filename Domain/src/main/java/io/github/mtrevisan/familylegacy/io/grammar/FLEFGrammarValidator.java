/**
 * Copyright (c) 2026 Mauro Trevisan
 * <p>
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 * <p>
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 * <p>
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.mtrevisan.familylegacy.io.grammar;

import io.github.mtrevisan.familylegacy.io.grammar.constraints.AtLeastOneConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.ComparisonConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.ConditionalRequireConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.ConditionalValueInConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.Constraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.CountConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.EqualTypeConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.EveryConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.InConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.MemberOfConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.NotBlankConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.OneOfConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.constraints.OnlyIfInConstraint;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.AlternationType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.Cardinality;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.EnumType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FieldDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FileDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ReferenceType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.StructType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.TypeDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.UnionType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Performs semantic validation over an already-parsed {@link FLEFGrammar}: unresolved type references, duplicate
 * definitions, {@code require} constraints pointing at unknown fields, enum consistency, and basic sanity checks
 * on the {@code file} definition.
 * <p>
 * Parsing (syntax) and validation (semantics) are intentionally separate steps, mirroring a typical compiler
 * pipeline: {@link FLEFGrammarParser} never fails on a semantically invalid but syntactically correct grammar.
 */
public final class FLEFGrammarValidator{

	public record ValidationResult(List<String> errors, List<String> warnings){
		public boolean isValid(){
			return errors.isEmpty();
		}
	}


	private final FLEFGrammar grammar;
	private final List<String> errors = new ArrayList<>();
	private final List<String> warnings = new ArrayList<>();


	private FLEFGrammarValidator(final FLEFGrammar grammar){
		this.grammar = grammar;
	}

	public static ValidationResult validate(final FLEFGrammar grammar){
		final FLEFGrammarValidator validator = new FLEFGrammarValidator(grammar);
		validator.run();
		return new ValidationResult(validator.errors, validator.warnings);
	}


	private void run(){
		warnings.addAll(grammar.getParseWarnings());

		validateFileDefinition();

		final Set<Map.Entry<String, TypeDefinition>> entries = grammar.getTypes().entrySet();
		for(final Map.Entry<String, TypeDefinition> entry : entries)
			validateNamedType(entry.getKey(), entry.getValue());
	}

	private void validateFileDefinition(){
		final FileDefinition fileDef = grammar.getFileDefinition();
		if(fileDef == null){
			errors.add("No 'file' definition present");

			return;
		}

		final String context = "file " + fileDef.name();
		if(fileDef.recordsField() == null){
			errors.add(context + ": missing 'records' field");

			return;
		}
		validateTypeUsage(fileDef.recordsField().type(), context + ".records");

		if(fileDef.headerField() == null){
			if(grammar.getHeaderType() == null)
				errors.add(context + ": the record union has no 'header' arm");

			return;
		}

		validateTypeUsage(fileDef.headerField().type(), context + ".header");
		if(fileDef.recordsField().cardinality() != Cardinality.ZERO_OR_MORE)
			warnings.add(context + ": 'records' field usually has cardinality '*' (zero or more)");
		if(fileDef.headerField().cardinality() != Cardinality.REQUIRED)
			warnings.add(context + ": 'header' field is usually required (no cardinality suffix)");
	}

	private void validateNamedType(final String name, final TypeDefinition type){
		final String context = "type '" + name + "'";
		if(type instanceof ScalarType scalar)
			checkTypeReference(scalar.getName(), context);
		else if(type instanceof StructType struct)
			validateStructLike(struct, context);
		else if(type instanceof UnionType union)
			validateUnion(union, context);
		else if(type instanceof EnumType enumType)
			validateEnum(enumType, context);
		else if(type instanceof ReferenceType ref)
			checkTypeReference(ref.getTargetTypeName(), context + " (Xref target)");
		else if(type instanceof AlternationType alt)
			validateAlternation(alt, context);
	}

	/**
	 * Validates a type as it's *used* somewhere (a field type, a union choice, an alternative), recursing into anonymous types.
	 */
	private void validateTypeUsage(final TypeDefinition type, final String context){
		switch(type){
			case null -> errors.add(context + ": missing type");
			case ScalarType scalar -> checkTypeReference(scalar.getName(), context);
			case ReferenceType ref -> checkTypeReference(ref.getTargetTypeName(), context + " (Xref target)");
			case StructType struct -> validateStructLike(struct, context);
			case UnionType union -> validateUnion(union, context);
			case EnumType enumType -> validateEnum(enumType, context);
			case AlternationType alt -> validateAlternation(alt, context);
			default -> {}
		}
	}

	private void validateStructLike(final StructType struct, final String context){
		final Set<String> fieldNames = new HashSet<>();
		final List<FieldDefinition> fields = struct.getFields();
		for(final FieldDefinition field : fields){
			if(!fieldNames.add(field.name()))
				errors.add(context + ": duplicate field '" + field.name() + "'");
			validateTypeUsage(field.type(), FLEFRecordHelper.composePath(context, field.name()));
		}

		final List<Constraint> constraints = struct.getConstraints();
		for(final Constraint constraint : constraints)
			validateConstraint(constraint, fieldNames, context);
	}

	private void validateConstraint(final Constraint constraint, final Set<String> fieldNames, final String context){
		if(constraint instanceof OneOfConstraint oneOf){
			if(oneOf.getFields().size() < 2)
				warnings.add(context + ": " + oneOf + " lists fewer than two fields");
			requireFields(constraint, oneOf.getFields(), "references", fieldNames, context);
		}
		else if(constraint instanceof AtLeastOneConstraint atLeastOne)
			requireFields(constraint, atLeastOne.getFields(), "references", fieldNames, context);
		else if(constraint instanceof NotBlankConstraint notBlank)
			requireFields(constraint, List.of(notBlank.getField()), "references", fieldNames, context);
		else if(constraint instanceof CountConstraint count)
			requireFields(constraint, List.of(count.getField()), "counts", fieldNames, context);
		else if(constraint instanceof EqualTypeConstraint equalType)
			requireFields(constraint, equalType.getFields(), "references", fieldNames, context);
		else if(constraint instanceof InConstraint in)
			requireFields(constraint, List.of(in.getField()), "references", fieldNames, context);
		else if(constraint instanceof MemberOfConstraint memberOf)
			requireFields(constraint, List.of(memberOf.getField()), "references", fieldNames, context);
		else if(constraint instanceof ComparisonConstraint comparison){
			if(comparison.isLeftField())
				requireFields(constraint, List.of(comparison.getLeft()), "references", fieldNames, context);
			if(comparison.isRightField())
				requireFields(constraint, List.of(comparison.getRight()), "references", fieldNames, context);
		}
		else if(constraint instanceof ConditionalRequireConstraint cond){
			requireFields(constraint, List.of(cond.getConditionField()), "has unknown condition", fieldNames, context);
			requireFields(constraint, cond.getRequiredFields(), "requires", fieldNames, context);
		}
		else if(constraint instanceof ConditionalValueInConstraint condIn){
			requireFields(constraint, List.of(condIn.getConditionField()), "has unknown condition", fieldNames, context);
			requireFields(constraint, List.of(condIn.getField()), "references", fieldNames, context);
			if(condIn.getAllowedValues().isEmpty())
				errors.add(context + ": " + condIn + " lists no values");
		}
		else if(constraint instanceof EveryConstraint every){
			requireFields(constraint, List.of(every.getField()), "iterates over", fieldNames, context);
			for(final String operand : List.of(every.getLeft(), every.getRight()))
				if(!every.isOnVariable(operand) && isFieldName(operand))
					requireFields(constraint, List.of(operand), "references", fieldNames, context);
		}
		else if(constraint instanceof OnlyIfInConstraint onlyIf){
			requireFields(constraint, List.of(onlyIf.getField()), "references", fieldNames, context);
			requireFields(constraint, List.of(onlyIf.getConditionField()), "has unknown condition", fieldNames, context);
		}
	}

	/** Tells each reference of a constraint (a field, or a path or an indexed field like {@code identity[0]}: its first segment counts) that is not a field. */
	private void requireFields(final Constraint constraint, final List<String> references, final String verb, final Set<String> fieldNames,
			final String context){
		for(final String reference : references)
			if(!fieldNames.contains(topField(reference)))
				errors.add(context + ": " + constraint + " " + verb + " unknown field '" + reference + "'");
	}

	/** The first segment of a path (e.g. {@code source} for {@code source.media}), without an index. */
	private static String topField(final String path){
		int end = path.length();
		final int dot = path.indexOf('.');
		if(dot >= 0)
			end = dot;
		final int bracket = path.indexOf('[');
		if(bracket >= 0 && bracket < end)
			end = bracket;
		return path.substring(0, end);
	}

	/** Whether an operand is a field (an identifier) rather than a literal (a number). */
	private static boolean isFieldName(final String operand){
		return (!operand.isEmpty() && !Character.isDigit(operand.charAt(0)) && operand.charAt(0) != '-');
	}

	private void validateUnion(final UnionType union, final String context){
		if(union.getChoices().isEmpty())
			warnings.add(context + ": oneof has no choices");
		final Set<Map.Entry<String, TypeDefinition>> choices = union.getChoices().entrySet();
		for(final Map.Entry<String, TypeDefinition> choice : choices)
			validateTypeUsage(choice.getValue(), FLEFRecordHelper.composePath(context, choice.getKey()));
	}

	private void validateEnum(final EnumType enumType, final String context){
		final List<String> values = enumType.getValues();
		if(values.isEmpty()){
			errors.add(context + ": enum has no values");

			return;
		}

		final Set<String> seen = new HashSet<>();
		for(final String value : values)
			if(!seen.add(value))
				errors.add(context + ": duplicate enum value '" + value + "'");
	}

	private void validateAlternation(final AlternationType alt, final String context){
		final List<TypeDefinition> alternatives = alt.getAlternatives();
		if(alternatives.size() < 2)
			warnings.add(context + ": alternation with fewer than two alternatives");

		int i = 0;
		for(final TypeDefinition alternative : alternatives)
			validateTypeUsage(alternative, context + " (alt " + (i ++) + ")");
	}

	private void checkTypeReference(final String name, final String context){
		if(name == null){
			errors.add(context + ": missing type reference");

			return;
		}
		if(FLEFGrammar.PRIMITIVE_TYPES.contains(name))
			return;
		if(grammar.hasType(name))
			return;

		errors.add(context + ": unresolved type reference '" + name + "'");
	}

}

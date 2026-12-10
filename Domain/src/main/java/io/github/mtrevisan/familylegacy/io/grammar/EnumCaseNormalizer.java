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

import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.EnumType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FieldDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.StructType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.TypeDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.UnionType;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.Locale;


/**
 * Writes in lowercase the enum tokens that were read in another case.
 * <p>
 * The tokens are read without regard to the case, like the record kinds and the field names, but the protocol wants them written in
 * lowercase. The parser does not know the grammar, so it cannot tell an enum token from a free text: this class walks the records
 * with the grammar and lowercases the value of every field whose type is an enum, when the lowercase value is a member of the enum
 * (or, if the enum accepts custom values, is a valid custom value). Any other value is left as it is.
 */
public final class EnumCaseNormalizer{

	private EnumCaseNormalizer(){}


	/**
	 * @param model	The model to normalize (it is changed in place).
	 * @param grammar	The grammar of the protocol (nothing is done if it is {@code null}).
	 * @return	The number of the values that were changed.
	 */
	public static int normalize(final FLEFModel model, final FLEFGrammar grammar){
		if(model == null || grammar == null)
			return 0;

		//the records are the arms of the union of the records, as the validator reads them
		final FieldDefinition recordsField = (grammar.getFileDefinition() != null? grammar.getFileDefinition().recordsField(): null);
		final TypeDefinition recordsType = (recordsField != null? grammar.getType(recordsField.type().getName()): null);
		if(recordsType == null)
			return 0;

		int changed = 0;
		for(final FLEFRecord record : model.getRecords())
			changed += walk(recordsType, record, grammar);
		return changed;
	}

	private static int walk(final TypeDefinition declared, final FLEFRecord record, final FLEFGrammar grammar){
		final TypeDefinition type = resolve(declared, grammar);
		if(type instanceof EnumType enumType)
			return lowercase(enumType, record);
		if(type instanceof StructType struct){
			int changed = 0;
			for(final FLEFRecord child : record.getChildren()){
				final FieldDefinition field = struct.getField(child.getTag());
				if(field != null)
					changed += walk(field.type(), child, grammar);
			}
			return changed;
		}
		if(type instanceof UnionType union){
			//the record is the arm itself, or the field that holds it as its only child
			FLEFRecord arm = record;
			if(!union.getChoices().containsKey(arm.getTag()) && !arm.getChildren().isEmpty()){
				final FLEFRecord only = arm.getTheOnlyChild();
				if(only != null && union.getChoices().containsKey(only.getTag()))
					arm = only;
			}
			final TypeDefinition choice = union.getChoices().get(arm.getTag());
			return (choice != null? walk(choice, arm, grammar): 0);
		}
		return 0;
	}

	/** A symbolic type (an alias, or the name of another type) is looked for in the grammar. */
	private static TypeDefinition resolve(final TypeDefinition declared, final FLEFGrammar grammar){
		if(declared instanceof ScalarType scalar){
			final TypeDefinition resolved = grammar.getType(scalar.getName());
			if(resolved != null && !(resolved instanceof ScalarType))
				return resolved;
		}
		return declared;
	}

	private static int lowercase(final EnumType type, final FLEFRecord record){
		final String value = record.getValue();
		if(value == null)
			return 0;

		final String lowerCase = value.toLowerCase(Locale.ROOT);
		if(lowerCase.equals(value) || !(type.getValues().contains(lowerCase) || (type.isAllowCustomText() && EnumType.isCustomValue(lowerCase))))
			return 0;

		record.setValue(lowerCase);
		return 1;
	}

}

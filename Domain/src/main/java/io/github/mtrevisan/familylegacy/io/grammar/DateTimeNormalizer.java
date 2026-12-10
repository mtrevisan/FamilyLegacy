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

import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FieldDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarChecks;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.StructType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.TypeDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.UnionType;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * Completes the values of type {@code DateTime} that lack the time or the offset from UTC.
 * <p>
 * The protocol wants an ISO 8601 date and time with a mandatory offset (for example {@code 2026-01-01T00:00:00Z}). Older files, and
 * files written by hand, have a plain date ({@code 2026-01-01}) or a date and time without the offset ({@code 2026-01-01T10:30:00}).
 * This class walks the records with the grammar, like {@link EnumCaseNormalizer}, and rewrites such a value: a plain date gets the
 * time {@code T00:00:00Z}, a date and time without the offset gets {@code Z}. <b>The missing offset is assumed to be UTC</b>, since the
 * file does not say anything else. Any other value (already valid or not) is left as it is, for the validator to report.
 */
public final class DateTimeNormalizer{

	private static final Pattern PLAIN_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
	private static final Pattern WITHOUT_OFFSET = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(?::\\d{2}(?:[.,]\\d+)?)?");
	private static final String MIDNIGHT_UTC = "T00:00:00Z";
	private static final String UTC = "Z";


	private DateTimeNormalizer(){}


	/**
	 * @param model	The model to normalize, header included (it is changed in place).
	 * @param grammar	The grammar of the protocol (nothing is done if it is {@code null}).
	 * @return	The number of the values that were changed.
	 */
	public static int normalize(final FLEFModel model, final FLEFGrammar grammar){
		if(model == null || grammar == null)
			return 0;

		final FieldDefinition recordsField = (grammar.getFileDefinition() != null? grammar.getFileDefinition().recordsField(): null);
		final TypeDefinition recordsType = (recordsField != null? grammar.getType(recordsField.type().getName()): null);
		if(recordsType == null)
			return 0;

		int changed = 0;
		//the header is not a record: its type is the one of the header field
		final TypeDefinition headerType = grammar.getHeaderType();
		if(headerType != null && model.getHeader().hasData())
			changed += walk(headerType, model.getHeader(), grammar);
		for(final FLEFRecord record : model.getRecords())
			changed += walk(recordsType, record, grammar);
		return changed;
	}

	/** @return	The value completed, or the same text if it is not a plain date or a date and time without the offset. */
	public static String complete(final String value){
		if(value == null)
			return null;

		final String trimmed = value.trim();
		final Matcher date = PLAIN_DATE.matcher(trimmed);
		if(date.matches())
			return fix(trimmed + MIDNIGHT_UTC, value);
		if(WITHOUT_OFFSET.matcher(trimmed).matches())
			//the offset is assumed to be UTC
			return fix(trimmed + (trimmed.indexOf(':') == trimmed.lastIndexOf(':')? ":00": "") + UTC, value);
		return value;
	}

	/** The candidate is accepted only if it is a real date (otherwise the validator has to report the original text). */
	private static String fix(final String candidate, final String original){
		return (ScalarChecks.isDateTime(candidate)? candidate: original);
	}

	private static int walk(final TypeDefinition declared, final FLEFRecord record, final FLEFGrammar grammar){
		final TypeDefinition type = resolve(declared, grammar);
		if(type instanceof ScalarType scalar){
			if(!ScalarChecks.TYPE_DATE_TIME.equals(scalar.getName()) || record.getValue() == null)
				return 0;

			final String completed = complete(record.getValue());
			if(completed.equals(record.getValue()))
				return 0;

			record.setValue(completed);
			return 1;
		}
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

	/** A symbolic type (an alias, or the name of another type) that is not a scalar alias of DateTime is looked for in the grammar. */
	private static TypeDefinition resolve(final TypeDefinition declared, final FLEFGrammar grammar){
		if(declared instanceof ScalarType scalar && !ScalarChecks.TYPE_DATE_TIME.equals(scalar.getName())){
			final TypeDefinition resolved = grammar.getType(scalar.getName());
			if(resolved != null && !(resolved instanceof ScalarType))
				return resolved;
		}
		return declared;
	}

}

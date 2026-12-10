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
package io.github.mtrevisan.familylegacy.io.grammar.typedefinitions;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.RecordLookup;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;


public final class EnumType extends TypeDefinition{

	/** What a custom value (one that is not a member of the enum) MUST match, so that it can be promoted to a member without rewriting data. */
	private static final Pattern CUSTOM_VALUE = Pattern.compile("(?:[a-z][a-z0-9_]*:)?[a-z][a-z0-9_]*");

	/** The members shorter than this are not used to tell a probable mistake. */
	private static final int MIN_NEAR_MISS_LENGTH = 4;

	private final List<String> values;
	/**
	 * Whether the enum is followed by {@code | Text}, i.e. custom/free-text values are also allowed.
	 */
	private final boolean allowCustomText;


	public EnumType(final String name, final List<String> values, final boolean allowCustomText){
		super(name);

		this.values = List.copyOf(values);
		this.allowCustomText = allowCustomText;
	}


	public List<String> getValues(){
		return values;
	}

	public boolean isAllowCustomText(){
		return allowCustomText;
	}

	@Override
	public void validate(final String contextPath, final FLEFRecord record, final RecordLookup model,
			final FLEFGrammar grammar, final List<String> errors){
		validate(ValidationPath.of(contextPath), record, model, grammar, errors);
	}

	@Override
	public void validate(final ValidationPath path, final FLEFRecord record, final RecordLookup model, final FLEFGrammar grammar,
			final List<String> errors){
		final String val = record.getValue();
		if(val == null)
			return;

		final String lowerCase = val.toLowerCase(Locale.ROOT);
		if(!allowCustomText){
			if(!values.contains(lowerCase))
				errors.add(I18N.tf("text.validate.message.enum_invalid", val, path, values, record));
		}
		else if(!values.contains(lowerCase) && !isCustomValue(lowerCase))
			errors.add(I18N.tf("text.validate.message.enum_custom_invalid", val, path, values));
	}

	/** @return	Whether the text (in lowercase: the tokens are read without regard to the case) is a valid custom value. */
	public static boolean isCustomValue(final String lowerCaseValue){
		return CUSTOM_VALUE.matcher(lowerCaseValue).matches();
	}

	/**
	 * @param value	A value of the field.
	 * @return	The member of the enum that the value is probably a mistake for (it differs from it for the case, the underscores, or by one
	 * 	character), or {@code null} if it is a member, a custom value with a prefix (written on purpose), or it resembles none.
	 */
	public String nearMiss(final String value){
		if(!allowCustomText || value == null)
			return null;

		final String lowerCase = value.toLowerCase(Locale.ROOT);
		if(values.contains(lowerCase) || lowerCase.indexOf(':') >= 0)
			return null;

		final String squeezed = StringUtils.remove(lowerCase, '_');
		for(final String member : values){
			if(squeezed.equals(StringUtils.remove(member, '_')))
				return member;
			//a short word differs by one character from many others: not a sign of a mistake
			if(member.length() >= MIN_NEAR_MISS_LENGTH && isWithinOneEdit(lowerCase, member))
				return member;
		}
		return null;
	}

	/** @return	Whether the two texts differ by one insertion, deletion or substitution at most. */
	static boolean isWithinOneEdit(final String a, final String b){
		final int difference = a.length() - b.length();
		if(difference > 1 || difference < -1)
			return false;

		final String shorter = (a.length() <= b.length()? a: b);
		final String longer = (shorter.equals(a) ? b: a);
		int i = 0;
		while(i < shorter.length() && shorter.charAt(i) == longer.charAt(i))
			i ++;
		if(i == shorter.length())
			return true;
		//after the first difference: a substitution (same length) or an insertion in the longer one
		return (shorter.length() == longer.length()
			? shorter.substring(i + 1).equals(longer.substring(i + 1))
			: shorter.substring(i).equals(longer.substring(i + 1)));
	}

	@Override
	public String toString(){
		return "enum{" + values + (allowCustomText? " | Text": StringUtils.EMPTY) + "}";
	}

}

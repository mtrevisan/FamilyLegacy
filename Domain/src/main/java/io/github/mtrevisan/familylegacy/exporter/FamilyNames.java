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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.i18n.I18N;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;


/**
 * The names that the importers give to a family when the file has none: {@code A and B family} (GEDCOM, always in English; Gramps, in the
 * language of the interface) and {@code Family F0001} (Gramps). The exporters do not write them back as notes.
 */
public final class FamilyNames{

	private static final String KEY_OF = "import.gramps.name.family_of";
	private static final String KEY_ALONE = "import.gramps.name.family";

	/** The forms of the name of a family with two partners, in English and in the language of the interface. */
	private static final List<Pattern> OF = List.of(
		pattern(I18N.t(Locale.ENGLISH, KEY_OF, "{0} and {1} family"), ".*"),
		pattern(I18N.t(KEY_OF, "{0} and {1} family"), ".*"));
	/** The forms of the name of a family known by its identifier, in English and in the language of the interface. */
	private static final List<Pattern> ALONE = List.of(
		pattern(I18N.t(Locale.ENGLISH, KEY_ALONE, "Family {0}"), "\\S+"),
		pattern(I18N.t(KEY_ALONE, "Family {0}"), "\\S+"));


	private FamilyNames(){}


	/**
	 * @param name	The name of a family.
	 * @return	Whether the name is one that an importer makes (so it says nothing that the partners do not say).
	 */
	public static boolean isGenerated(final String name){
		if(name == null)
			return false;

		for(final Pattern pattern : OF)
			if(pattern.matcher(name).matches())
				return true;
		for(final Pattern pattern : ALONE)
			if(pattern.matcher(name).matches())
				return true;
		return false;
	}

	/** @return	The pattern of a template with {@code {0}} and {@code {1}} placeholders, each one standing for {@code placeholder}. */
	private static Pattern pattern(final String template, final String placeholder){
		final StringBuilder sb = new StringBuilder();
		int start = 0;
		while(start < template.length()){
			final int next = template.indexOf('{', start);
			final int end = (next >= 0? template.indexOf('}', next): -1);
			if(end < 0){
				sb.append(Pattern.quote(template.substring(start)));
				break;
			}

			if(next > start)
				sb.append(Pattern.quote(template.substring(start, next)));
			sb.append(placeholder);
			start = end + 1;
		}
		return Pattern.compile(sb.toString(), Pattern.DOTALL);
	}

}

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
package io.github.mtrevisan.familylegacy.util;

import org.apache.commons.lang3.StringUtils;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;


/**
 * The text folding used to compare names and words: NFD decomposition and removal of the combining marks, in the variants that the
 * callers need. The variants are not interchangeable (they differ in what is done besides the removal of the marks).
 */
public final class TextNormalizer{

	private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
	private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^\\p{L}\\p{N}]+");


	private TextNormalizer(){}


	/**
	 * Decomposes the text (NFD) and removes the combining marks. The case is kept.
	 *
	 * @param text	The text (not {@code null}).
	 * @return	The text without diacritics.
	 */
	public static String stripDiacritics(final String text){
		return COMBINING_MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll(StringUtils.EMPTY);
	}

	/**
	 * Removes the diacritics, then lowers the case ({@link Locale#ROOT}). The punctuation is kept.
	 *
	 * @param text	The text (not {@code null}).
	 * @return	The folded text.
	 */
	public static String foldDiacriticsLower(final String text){
		return stripDiacritics(text).toLowerCase(Locale.ROOT);
	}

	/**
	 * Removes the diacritics, lowers the case, turns every run of characters that are neither letters nor digits into a single
	 * space and strips the ends.
	 *
	 * @param text	The text (not {@code null}).
	 * @return	The words, separated by single spaces.
	 */
	public static String foldWords(final String text){
		return NON_ALPHANUMERIC.matcher(foldDiacriticsLower(text))
			.replaceAll(StringUtils.SPACE)
			.strip();
	}

}

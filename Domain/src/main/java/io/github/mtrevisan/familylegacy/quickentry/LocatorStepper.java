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
package io.github.mtrevisan.familylegacy.quickentry;

import org.apache.commons.lang3.StringUtils;


/**
 * Moves a locator one step on, the way a register is copied entry after entry: {@code Page: 45, Entry: 12} becomes
 * {@code Page: 45, Entry: 13}. The last number of the text is the one that changes (the entry, the item that goes on most often); the
 * user changes the others, a page for example, by hand.
 */
public final class LocatorStepper{

	private LocatorStepper(){}


	/**
	 * @param locator	The locator of the record just entered.
	 * @return	The locator with its last number one more (written with the same digits, with the zeros in front kept: {@code 007} becomes
	 * 	{@code 008}); the text itself if it has no number or the number is too long to be a count.
	 */
	public static String next(final String locator){
		if(StringUtils.isEmpty(locator))
			return StringUtils.EMPTY;

		int end = locator.length();
		while(end > 0 && !isDigit(locator.charAt(end - 1)))
			end --;
		if(end == 0)
			return locator;

		int start = end;
		while(start > 0 && isDigit(locator.charAt(start - 1)))
			start --;
		final String digits = locator.substring(start, end);
		if(digits.length() > 9)
			return locator;

		final String stepped = String.valueOf(Long.parseLong(digits) + 1);
		return locator.substring(0, start) + StringUtils.leftPad(stepped, digits.length(), '0') + locator.substring(end);
	}

	private static boolean isDigit(final char c){
		return (c >= '0' && c <= '9');
	}

}

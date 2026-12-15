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
package io.github.mtrevisan.familylegacy.ui.helpers;

import java.awt.FontMetrics;


/** Shortens a text to a width, with a suffix that says it was shortened. */
public final class TextTruncation{

	private TextTruncation(){}


	/**
	 * @param metrics	The metrics of the font that the text is drawn with.
	 * @param text	The text.
	 * @param maxWidth	The width that the text, and the suffix if it is shortened, must fit in.
	 * @param suffix	What is put at the end of a shortened text.
	 * @return	The text if it fits, otherwise its longest beginning that fits with the suffix (a binary search: the width is measured
	 * 	a few times, not once for each character) followed by the suffix; only the suffix if not even a character fits. A pair of chars
	 * 	of one character is not cut in two.
	 */
	public static String fit(final FontMetrics metrics, final String text, final int maxWidth, final String suffix){
		if(metrics.stringWidth(text) <= maxWidth)
			return text;

		int low = 0;
		int high = text.length();
		while(low < high){
			final int middle = (low + high + 1) >>> 1;
			if(metrics.stringWidth(text.substring(0, middle) + suffix) <= maxWidth)
				low = middle;
			else
				high = middle - 1;
		}
		if(low > 0 && Character.isHighSurrogate(text.charAt(low - 1)))
			low --;
		return (low > 0? text.substring(0, low) + suffix: suffix);
	}

}

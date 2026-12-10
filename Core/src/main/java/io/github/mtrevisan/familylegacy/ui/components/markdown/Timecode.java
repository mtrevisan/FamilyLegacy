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
package io.github.mtrevisan.familylegacy.ui.components.markdown;


/**
 * A time of a recording written in the text of a transcript between square brackets: {@code [00:12:30]}, {@code [12:30]} or
 * {@code [12:30.5]} (hours, minutes and seconds, or minutes and seconds, with an optional fraction of a second). The text that follows it,
 * up to the next time, is what is said from that time on.
 */
public final class Timecode{

	private Timecode(){}


	/**
	 * @param text	A text.
	 * @param offset	A position in the text (the place the user clicked).
	 * @return	The time, in seconds, of the last timecode written on the line of the position, at or before it (the sentence the user
	 * 	clicked is the one that follows the timecode); {@link Double#NaN} if there is none.
	 */
	public static double at(final String text, final int offset){
		if(text == null || offset < 0 || offset > text.length())
			return Double.NaN;

		final int lineStart = text.lastIndexOf('\n', offset - 1) + 1;
		double found = Double.NaN;
		int i = text.indexOf('[', lineStart);
		while(i >= 0 && i <= offset){
			final int end = timecodeEnd(text, i);
			if(end > i)
				found = parse(text.substring(i + 1, end - 1));
			i = text.indexOf('[', i + 1);
		}
		return found;
	}

	/**
	 * @param text	A text.
	 * @param start	The position of an opening bracket.
	 * @return	The position after the closing bracket of the timecode that starts at {@code start}, or -1 if there is none there (a bracket
	 * 	that is the text of a link - {@code [00:12](x)} - is not a timecode).
	 */
	public static int timecodeEnd(final String text, final int start){
		if(start < 0 || start >= text.length() || text.charAt(start) != '[')
			return -1;

		final int close = text.indexOf(']', start + 1);
		if(close < 0 || close - start > 14)
			return -1;
		if(close + 1 < text.length() && (text.charAt(close + 1) == '(' || text.charAt(close + 1) == '[' || text.charAt(close + 1) == ':'))
			return -1;
		if(Double.isNaN(parse(text.substring(start + 1, close))))
			return -1;

		return close + 1;
	}

	/**
	 * @param time	A time as {@code h:mm:ss[.fff]} or {@code mm:ss[.fff]} (at least a colon, as a plain number is not a time of a transcript).
	 * @return	The time in seconds, or {@link Double#NaN} if it is not a valid time.
	 */
	public static double parse(final String time){
		if(time == null)
			return Double.NaN;

		final String value = time.trim();
		final int length = value.length();
		long[] parts = new long[3];
		int count = 0;
		long current = 0;
		int digits = 0;
		int i = 0;
		double fraction = 0.;
		while(i < length){
			final char c = value.charAt(i);
			if(c >= '0' && c <= '9'){
				if(++ digits > 9)
					return Double.NaN;
				current = current * 10 + (c - '0');
			}
			else if(c == ':'){
				if(digits == 0 || count == 2)
					return Double.NaN;
				parts[count ++] = current;
				current = 0;
				digits = 0;
			}
			else if(c == '.'){
				final String decimals = value.substring(i + 1);
				if(digits == 0 || decimals.isEmpty() || decimals.length() > 6 || !isDigits(decimals))
					return Double.NaN;
				fraction = Double.parseDouble("0." + decimals);
				break;
			}
			else
				return Double.NaN;
			i ++;
		}
		if(digits == 0 || count == 0)
			return Double.NaN;
		parts[count ++] = current;

		final long hours = (count == 3? parts[0]: 0);
		final long minutes = parts[count - 2];
		final long seconds = parts[count - 1];
		if(seconds > 59 || (count == 3 && minutes > 59))
			return Double.NaN;

		return hours * 3600. + minutes * 60. + seconds + fraction;
	}

	private static boolean isDigits(final String text){
		for(int i = 0; i < text.length(); i ++)
			if(text.charAt(i) < '0' || text.charAt(i) > '9')
				return false;
		return true;
	}

	/** @return	the time as {@code h:mm:ss} (the seconds rounded down). */
	public static String format(final double seconds){
		final long total = (long)Math.floor(seconds);
		return String.format(java.util.Locale.ROOT, "%d:%02d:%02d", total / 3600, (total / 60) % 60, total % 60);
	}

}

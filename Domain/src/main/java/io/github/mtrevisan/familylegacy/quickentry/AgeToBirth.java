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
 * The birth that an age implies: a document that says a person was 34 years old on the day of a record gives a birth about 34 years before
 * it. The result is an approximate year ({@code abt 1807 +/-1}), written as a date of the quick entry, never a precise one: ages in the old
 * registers are rounded, and the person may not have had the birthday yet.
 * <p>
 * First-year rule: the year of the record is the first number of exactly four digits of the date as typed (a longer number is not a
 * year), not the year of the event the date really denotes. A date such as {@code 1 Jan 1850 (1851 NS)} gives 1850, and one that begins
 * with another four-digit number (a day-month-year with the year of a reign, say) gives a wrong {@code abt N +/-1}: the year of the
 * record has to come first.
 */
public final class AgeToBirth{

	private static final int MAX_AGE = 120;


	private AgeToBirth(){}


	/**
	 * @param eventDate	The date of the record, as typed (the first year in it is the year of the record).
	 * @param age	The age, in whole years, as typed.
	 * @return	The date of the birth in the shorthand of the date editor ({@code abt 1807 +/-1}), {@code null} if the age is not a number of
	 * 	years or the date has no year.
	 */
	public static String birthShorthand(final String eventDate, final String age){
		final String years = StringUtils.trim(age);
		if(StringUtils.isEmpty(years) || !StringUtils.isNumeric(years) || years.length() > 3 || Integer.parseInt(years) > MAX_AGE)
			return null;

		final int year = firstYear(eventDate);
		//a birth before the year 1 is not a date that can be guessed from an age
		final int birthYear = year - Integer.parseInt(years);
		return (year > 0 && birthYear >= 1? "abt " + birthYear + " +/-1": null);
	}

	/** @return	The first number of four digits of the text that is not part of a longer number (0 if there is none). */
	static int firstYear(final String text){
		if(StringUtils.isEmpty(text))
			return 0;

		int i = 0;
		while(i < text.length()){
			if(!Character.isDigit(text.charAt(i))){
				i ++;
				continue;
			}

			int end = i;
			while(end < text.length() && Character.isDigit(text.charAt(end)))
				end ++;
			if(end - i == 4)
				return Integer.parseInt(text.substring(i, end));
			i = end;
		}
		return 0;
	}

}

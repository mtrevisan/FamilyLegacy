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
package io.github.mtrevisan.calendars.byzantine;

import io.github.mtrevisan.calendars.gregorian.AutumnJulianYears;
import io.github.mtrevisan.calendars.dateparsing.YearMonthDay;
import io.github.mtrevisan.calendars.spi.CalendarConverterPlugin;
import io.github.mtrevisan.calendars.spi.CalendarMetadata;


/**
 * The Byzantine calendar, the Julian one with the years counted from the creation of the world (1 September 5509 BCE) and
 * the year starting on 1 September: the months are numbered from September (1) to August (12).
 */
public class ByzantineCalendarStrategy implements CalendarConverterPlugin{

	private static final AutumnJulianYears YEARS = new AutumnJulianYears("Byzantine", 5509, 4, 9);


	@Override
	public long parseToJdn(final String rawDate){
		final YearMonthDay input = ByzantineCalendarParser.parse(rawDate);
		final int year = input.year();

		if(input.isSeason())
			// the autumn and the winter fall in the Julian year of the start of the year, the spring and the summer in the next one
			return YEARS.seasonJdn(year, input.month());

		return YEARS.toJdn(year, input.monthOrDefault(), input.dayOrDefault());
	}

	/**
	 * @param year  the Byzantine year
	 * @param month the Byzantine month (September = 1, ..., August = 12)
	 * @return the days of the month, or {@code 0} if the month does not exist
	 */
	public static int monthLength(final int year, final int month){
		return YEARS.monthLength(year, month);
	}

	@Override
	public CalendarMetadata getMetadata(final String rawDate){
		final YearMonthDay input = ByzantineCalendarParser.parse(rawDate);
		return CalendarMetadata.createFromYearMonthDay(input.year(), input.month(), input.day());
	}

}

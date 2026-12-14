/**
 * Copyright (c) 2026 Mauro Trevisan
 *
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or
 * sell copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.mtrevisan.calendars.gregorian;

import io.github.mtrevisan.calendars.dateparsing.MonthLengths;



/**
 * The Julian calendar with the year counted from an era and starting in autumn (Byzantine: 1 September of 5509 BCE; Seleucid:
 * 1 October of 312 BCE), the months numbered from the first one of the year.
 *
 * @param name                 the name of the calendar
 * @param autumnYearOffset     the months from the start of the year to December belong to the Julian year that is this number less
 *                             than the year
 * @param lastAutumnMonth      the last month of the year (counted from the start) that falls in December
 * @param firstJulianMonth     the Julian month in which the year starts (9 for September)
 */
public record AutumnJulianYears(String name, int autumnYearOffset, int lastAutumnMonth, int firstJulianMonth){

	private static final int MONTHS_IN_YEAR = 12;


	/**
	 * @param year     the year
	 * @param month    the month, counted from the start of the year
	 * @param day      the day of the month
	 * @return the Julian Day Number
	 */
	public long toJdn(final int year, final int month, final int day){
		return JulianCalendarStrategy.toJdn(julianYear(year, month), julianMonth(month), day);
	}

	/**
	 * @param year   the year
	 * @param season the season (see {@code CalendarSeason})
	 * @return the Julian Day Number of the season: the autumn and the winter fall in the Julian year of the start of the year, the
	 *         spring and the summer in the next one
	 */
	public long seasonJdn(final int year, final int season){
		return SeasonalDates.ofAutumnYear(name, year - autumnYearOffset, season);
	}

	/**
	 * @param year  the year
	 * @param month the month, counted from the start of the year
	 * @return the days of the month, or {@code 0} if the month does not exist
	 */
	public int monthLength(final int year, final int month){
		if(month < 1 || month > MONTHS_IN_YEAR)
			return 0;

		return MonthLengths.julian(julianYear(year, month), julianMonth(month));
	}

	private int julianYear(final int year, final int month){
		return (month <= lastAutumnMonth? year - autumnYearOffset: year - autumnYearOffset + 1);
	}

	/** @return the Julian month: the months of the autumn (from the first Julian month of the year to December), then January onward */
	private int julianMonth(final int month){
		return (month <= lastAutumnMonth? month + firstJulianMonth - 1: month - lastAutumnMonth);
	}

}

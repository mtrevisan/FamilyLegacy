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
package io.github.mtrevisan.calendars.dateparsing;


/**
 * The calendars of twelve months of thirty days and an epagomenal month (Coptic, Ethiopian, French Republican): a year of 365
 * days with a sixth epagomenal day every four years, in the years that leave 3 in the division by 4.
 */
public final class ArithmeticYears{

	private static final long DAYS_IN_YEAR = 365L;
	private static final long DAYS_IN_MONTH = 30L;
	private static final int LEAP_CYCLE = 4;
	/** The year number that, in the division by 4, leaves the remainder of the leap years. */
	private static final int LEAP_REMAINDER = 3;


	private ArithmeticYears(){}


	/**
	 * @param epochJdn the Julian Day Number of the first day of the year 1
	 * @param year     the year
	 * @param month    the month (1 to 13)
	 * @param day      the day of the month
	 * @return the Julian Day Number
	 */
	public static long toJdn(final long epochJdn, final int year, final int month, final int day){
		// 365 days per year flat, plus a leap day every 4 years
		return epochJdn + (year - 1L) * DAYS_IN_YEAR
			+ Math.floorDiv(year, LEAP_CYCLE)
			+ (month - 1L) * DAYS_IN_MONTH
			+ day - 1L;
	}

	/**
	 * @param year the year
	 * @return whether the year has six epagomenal days (it is the one before a Julian leap year)
	 */
	public static boolean isLeapYear(final int year){
		return (Math.floorMod(year, LEAP_CYCLE) == LEAP_REMAINDER);
	}

}

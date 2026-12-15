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
package io.github.mtrevisan.calendars.chinese;

import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;
import io.github.mtrevisan.calendars.gregorian.JulianCalendarStrategy;


/**
 * Converter between the Chinese lunisolar calendar and the Gregorian
 * calendar.
 *
 * <p>The Chinese calendar used here is the <b>Shixian</b> (時憲曆) calendar
 * adopted in 1645 and still in use today (see {@link LunisolarAstronomicalEngine}
 * for its astronomical rules), computed for the time of China.</p>
 *
 * <p><b>Range of validity.</b> The astronomical ephemerides used here
 * cover the interval from roughly 2000 BC to 3000 AD. For dates before
 * 1645 the historical Shixian rules did not apply: in the Ming dynasty (the Datong calendar, lunar years 1369–1644) the leap
 * month is placed with the mean solar terms of that calendar, and the new moons are those of its own computation (the Shoushi
 * system, see {@link DatongNewMoon}), as in the tables of the Academia Sinica and of Y. T. Liu; before 1369 the modern rule set was not in use at all. The
 * converter nonetheless produces a plausible extrapolation for earlier dates; treat the result as an approximation outside the
 * Shixian period.</p>
 *
 * <p><b>References.</b> See Helmer Aslaksen, <i>The Mathematics of the
 * Chinese Calendar</i>, and the Chinese Academy of Sciences' Purple
 * Mountain Observatory publications on the Shixian calendar.</p>
 */
public final class ChineseCalendarAstronomicalEngine{

	/** The lunar years of the Datong calendar (the Ming dynasty: from the first one that has the winter solstice of 1368). */
	private static final int DATONG_FIRST_YEAR = 1369;
	private static final int DATONG_LAST_YEAR = 1644;
	/** The Ming moved the capital, and the Imperial Observatory, from Nanjing to Beijing: 2 February 1421 (Julian). */
	private static final double JD1421_BEIJING_CAPITAL = JulianCalendarStrategy.toJdn(1421, 2, 2) - 0.5;
	// JD of the midnight starting January 29, 1645 (Astronomical Shixian Calendar Reform boundary)
	private static final double JD1645_SHIXIAN = GregorianCalendarStrategy.toJdn(1645, 1, 29) - 0.5;
	// JD of the midnight starting January 1, 1929 (Official adoption of modern Standard Time UTC+8)
	private static final double JD1929_STANDARD_TIME = GregorianCalendarStrategy.toJdn(1929, 1, 1) - 0.5;

	/**
	 * The mean principal terms of the Datong calendar of the Ming dynasty (Shoushi system): the tropical year of 365.2425 days and the
	 * winter solstice preceding the lunar year {@code y} at {@code 1721049.9175 + y * 365.2425} (Julian Date, local time), after Y. T. Liu,
	 * <i>Chinese calendar</i>, https://ytliu0.github.io/ChineseCalendar/ (read on 2026-12-14); they reproduce the leap months of the
	 * table of the Academia Sinica for 1488-1566 (see {@code ChineseSinicaMingTableTest}). The years go from the first of the Ming
	 * calendars to the last, before the Shixian reform. The new moons are the true ones of the Shoushi system ({@link DatongNewMoon}).
	 */
	private static final LunisolarAstronomicalEngine.MeanTerms DATONG_TERMS = new LunisolarAstronomicalEngine.MeanTerms(1_721_049.9175,
		365.2425, DATONG_FIRST_YEAR, DATONG_LAST_YEAR, DatongNewMoon::nextAfter);
	private static final LunisolarAstronomicalEngine CHINA = new LunisolarAstronomicalEngine(
		ChineseCalendarAstronomicalEngine::getChinaUtcOffset, DATONG_TERMS);


	private ChineseCalendarAstronomicalEngine(){}


	/**
	 * @param jdn the Julian Day Number of a day
	 * @return whether the day is before the Shixian reform of 1645: the months of that time were computed with other rules, so the
	 * 	ones computed here are an extrapolation
	 */
	public static boolean isApproximate(final long jdn){
		return (jdn < JD1645_SHIXIAN + 0.5);
	}

	/**
	 * Converts a Chinese Calendar date into the Julian Date (Universal Time) of the local midnight of that day.
	 */
	public static double toJulianDateUT(final int chineseYear, final int chineseMonth, final boolean isLeapMonth,
			final int chineseDay){
		return CHINA.toJulianDateUT(chineseYear, chineseMonth, isLeapMonth, chineseDay);
	}

	/**
	 * Converts a Chinese Calendar date into the Julian Day Number of the civil day (independent of the UTC offset).
	 */
	public static long toJdn(final int chineseYear, final int chineseMonth, final boolean isLeapMonth,
			final int chineseDay){
		return CHINA.toJdn(chineseYear, chineseMonth, isLeapMonth, chineseDay);
	}

	/**
	 * Converts an instant into the Julian Day Number of the Chinese civil day containing it (Beijing time).
	 *
	 * @param jdUT	the Julian Date (UT) of the instant
	 */
	public static long civilDayOf(final double jdUT){
		return CHINA.civilDayOf(jdUT);
	}

	/**
	 * Determines the historical China UTC time offset for a given Julian Date.
	 * <ul>
	 *   <li><b>1929 to present:</b> Standard UTC+8 (120° E) time zone.</li>
	 *   <li><b>1421 to 1928:</b> Beijing Local Mean Time (116° 25' E = +7.761111h): the Ming observatory after the move of the
	 *       capital, then the Qing Dynasty Shixian calendar.</li>
	 *   <li><b>Before 1421:</b> Nanjing / Historical Imperial Observatories standard
	 *       approximated at UTC+7.9, but from 1421 (the capital moved to Beijing) the Beijing Local Mean Time.</li>
	 * </ul>
	 *
	 * @param jd the Julian Date (Universal Time) to evaluate
	 * @return the local time offset from UTC in decimal hours
	 */
	private static double getChinaUtcOffset(final double jd){
		if(jd >= JD1929_STANDARD_TIME)
			// Standard UTC+8 (120° E) adopted in 1929
			return 8.;

		if(jd >= JD1421_BEIJING_CAPITAL)
			// Beijing Local Mean Time (116° 25' E = 7h 45m 40s): the observatory of the Qing Dynasty Shixian calendar, and of the Ming
			// from the move of the capital in 1421
			return 7.761111;

		// Before 1421: Nanjing (118° 47' E = 7h 55m) of the early Ming, and the other historical observatories (~UTC+7.9)
		return 7.9;
	}

}

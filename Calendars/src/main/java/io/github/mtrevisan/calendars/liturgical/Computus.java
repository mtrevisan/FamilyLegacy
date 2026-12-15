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
package io.github.mtrevisan.calendars.liturgical;

import io.github.mtrevisan.calendars.gregorian.CalendarReform;
import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;
import io.github.mtrevisan.calendars.gregorian.JulianCalendarStrategy;

import java.time.MonthDay;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;


/**
 * The computus, the computation of the date of Easter Sunday (Meeus, Astronomical Algorithms, ch. 8).
 */
public final class Computus{

	/**
	 * The years in which the astronomical Easter of the Protestant lands differs from the Gregorian one (Gregorian dates).
	 * Protestant Germany and Denmark (from 1700 to 1776).
	 */
	private static final Map<Integer, MonthDay> ASTRONOMICAL_EASTERS_GERMANY = Map.of(
		1724, MonthDay.of(4, 9),
		1744, MonthDay.of(3, 29));
	/**
	 * As above, for Sweden (from 1700 to 1844), with the Gregorian dates of the Swedish Easters (R. van Gent, "Anomalous Easter
	 * Sunday Dates in Sweden and Finland"). From 1700 to 1711 the Swedish calendar ran one day ahead of the Julian one (the leap
	 * day of 1700 was omitted, those of 1704 and 1708 were not) and Easter was one week earlier in 1705, 1709, and 1711; from 1712
	 * to 1739 the Julian calendar and the Julian Easter were back (so those years are not listed). From 1740 to 1752 Sweden kept the Julian calendar with the improved Easter, so the
	 * years are all listed (the Julian computus would be wrong for them): 1742 is 14 March, 1744 18 March, and 1750 18 March in
	 * the Julian calendar. After 1753 only the years that differ from the Gregorian Easter are listed; 1825 and 1829 should have
	 * been shifted but were not.
	 */
	private static final Map<Integer, MonthDay> ASTRONOMICAL_EASTERS_SWEDEN = new HashMap<>();
	/** As above, for Finland, that kept the astronomical Easter after 1809 (until 1866) and so also differs in 1825, 1829, 1845. */
	private static final Map<Integer, MonthDay> ASTRONOMICAL_EASTERS_FINLAND = new HashMap<>();
	static{
		final int[][] sweden = {{1740, 4, 17}, {1741, 4, 2}, {1742, 3, 25}, {1743, 4, 14}, {1744, 3, 29}, {1745, 4, 18},
			{1746, 4, 10}, {1747, 4, 2}, {1748, 4, 14}, {1749, 4, 6}, {1750, 3, 29}, {1751, 4, 11}, {1752, 4, 2},
			{1802, 4, 25}, {1805, 4, 21}, {1818, 3, 29},
				{1700, 4, 11}, {1701, 5, 1}, {1702, 4, 16}, {1703, 4, 8}, {1704, 4, 27}, {1705, 4, 12}, {1706, 4, 4}, {1707, 4, 24},
				{1708, 4, 15}, {1709, 4, 28}, {1710, 4, 20}, {1711, 4, 5}};
		for(final int[] easter : sweden)
			ASTRONOMICAL_EASTERS_SWEDEN.put(easter[0], MonthDay.of(easter[1], easter[2]));
		ASTRONOMICAL_EASTERS_FINLAND.putAll(ASTRONOMICAL_EASTERS_SWEDEN);
		ASTRONOMICAL_EASTERS_FINLAND.put(1825, MonthDay.of(4, 10));
		ASTRONOMICAL_EASTERS_FINLAND.put(1829, MonthDay.of(4, 26));
		ASTRONOMICAL_EASTERS_FINLAND.put(1845, MonthDay.of(3, 30));
	}
	/** The jurisdictions (lower case) that used the astronomical Easter, with its years. */
	private static final Map<String, Map<Integer, MonthDay>> ASTRONOMICAL_EASTERS = Map.of(
		"germany/protestant", ASTRONOMICAL_EASTERS_GERMANY,
		"denmark", ASTRONOMICAL_EASTERS_GERMANY,
		"sweden", ASTRONOMICAL_EASTERS_SWEDEN,
		"finland", ASTRONOMICAL_EASTERS_FINLAND);
	/**
	 * The Protestant parts of Switzerland (the cantons that adopted the Gregorian calendar on 12 January 1701) celebrated the improved
	 * Easter in 1724 only (R. van Gent, "Easter in the Protestant lands": 1724 in Switzerland, Germany and Denmark; 1744 in Germany,
	 * Denmark, Sweden and Finland). The Netherlands are not listed: the almanacs there always gave the Gregorian Easter.
	 */
	private static final CalendarReform PROTESTANT_SWITZERLAND = new CalendarReform(1700, 12, 31, 1701, 1, 12);
	private static final int PROTESTANT_SWITZERLAND_YEAR = 1724;

	/**
	 * The first year the Gregorian computus is computed for: it is also used before 1583 (a reform before Easter, as in 1582), and
	 * its integer arithmetic is right for the positive years only (the division would truncate the negative ones).
	 */
	private static final int FIRST_GREGORIAN_YEAR = 1;

	private Computus(){}


	/**
	 * Computes Easter Sunday with the Julian computus (in use before the Gregorian reform, and still in use by the
	 * Orthodox churches).
	 *
	 * @param year the astronomical year
	 * @return the day of Easter, in the Julian calendar
	 */
	public static MonthDay julianEaster(final int year){
		final int a = Math.floorMod(year, 4);
		final int b = Math.floorMod(year, 7);
		final int c = Math.floorMod(year, 19);
		final int d = (19 * c + 15) % 30;
		final int e = (2 * a + 4 * b - d + 34) % 7;
		final int month = (d + e + 114) / 31;
		final int day = (d + e + 114) % 31 + 1;
		return MonthDay.of(month, day);
	}

	/**
	 * Computes Easter Sunday with the Gregorian computus (the "anonymous Gregorian algorithm").
	 *
	 * @param year the year (from 1; the Gregorian Easter was first celebrated in 1583, but earlier years are used by reforms before
	 *             Easter)
	 * @return the day of Easter, in the Gregorian calendar
	 */
	public static MonthDay gregorianEaster(final int year){
		if(year < FIRST_GREGORIAN_YEAR)
			throw new IllegalArgumentException("The Gregorian computus is defined from " + FIRST_GREGORIAN_YEAR + ": " + year);

		final int a = year % 19;
		final int b = year / 100;
		final int c = year % 100;
		final int d = b / 4;
		final int e = b % 4;
		final int f = (b + 8) / 25;
		final int g = (b - f + 1) / 3;
		final int h = (19 * a + b - d - g + 15) % 30;
		final int i = c / 4;
		final int k = c % 4;
		final int l = (32 + 2 * e + 2 * i - h - k) % 7;
		final int m = (a + 11 * h + 22 * l) / 451;
		final int totalDays = h + l - 7 * m + 114;
		final int month = totalDays / 31;
		final int day = totalDays % 31 + 1;
		return MonthDay.of(month, day);
	}

	/**
	 * Computes the Julian Day Number of Easter Sunday with the Julian computus.
	 *
	 * @param year the astronomical year
	 * @return the Julian Day Number of Easter Sunday
	 */
	public static long julianEasterJdn(final int year){
		final MonthDay easter = julianEaster(year);
		return JulianCalendarStrategy.toJdn(year, easter.getMonthValue(), easter.getDayOfMonth());
	}

	/**
	 * Computes the Julian Day Number of Easter Sunday as celebrated where a Gregorian reform was adopted: with the Julian
	 * computus before the reform, with the Gregorian one from the reform on. In the year of the reform the Gregorian Easter
	 * is used if it falls on or after the first Gregorian day (reforms before Easter, such as Bohemia in January 1584 or
	 * Sweden in March 1753), the Julian one otherwise (reforms after Easter, such as Rome in October 1582). Where the
	 * reform was only civil (see {@link CalendarReform#isCivilOnly()}: Russia, Bulgaria, Romania, Greece) the Orthodox
	 * church kept the Julian computus, which is used for every year.
	 *
	 * @param year   the astronomical year
	 * @param reform the Gregorian reform in force
	 * @return the Julian Day Number of Easter Sunday
	 */
	public static long easterJdn(final int year, final CalendarReform reform){
		if(year < reform.lastJulianYear() || reform.isCivilOnly())
			return julianEasterJdn(year);

		final MonthDay easter = gregorianEaster(year);
		final long gregorianJdn = GregorianCalendarStrategy.toJdn(year, easter.getMonthValue(), easter.getDayOfMonth());
		if(year > reform.lastJulianYear() || gregorianJdn >= reform.firstGregorianJdn())
			return gregorianJdn;
		return julianEasterJdn(year);
	}

	/**
	 * Computes the Julian Day Number of Easter Sunday as celebrated in a jurisdiction, that can be one of the Protestant
	 * lands that from 1700 to 1776 fixed Easter by the astronomical full Moon (the Rudolphine tables of Kepler) instead
	 * of the Gregorian rule: Protestant Germany, Denmark, and the Netherlands (the two rules gave a different Sunday only in
	 * 1724, 9 April instead of 16 April, and 1744, 29 March instead of 5 April), and Sweden and Finland (see the tables). In all the other years, and for all the
	 * other jurisdictions, the result is that of {@link #easterJdn(int, CalendarReform)}.
	 *
	 * @param year         the astronomical year
	 * @param reform       the Gregorian reform in force
	 * @param jurisdiction a path such as {@code "Germany/Protestant"} or {@code "Switzerland/Zürich"} (see
	 *                     {@code CalendarReforms}), or {@code null} if unknown
	 * @return the Julian Day Number of Easter Sunday
	 */
	public static long easterJdn(final int year, final CalendarReform reform, final String jurisdiction){
		final MonthDay astronomical = astronomicalEaster(year, reform, jurisdiction);
		if(astronomical != null)
			return GregorianCalendarStrategy.toJdn(year, astronomical.getMonthValue(), astronomical.getDayOfMonth());

		return easterJdn(year, reform);
	}

	/** @return the Gregorian date of the astronomical Easter of a year in a jurisdiction, or {@code null} if it is the usual one */
	private static MonthDay astronomicalEaster(final int year, final CalendarReform reform, final String jurisdiction){
		if(jurisdiction == null)
			return null;

		final String path = jurisdiction.trim().toLowerCase(Locale.ROOT).replace('_', ' ');
		if(year == PROTESTANT_SWITZERLAND_YEAR && PROTESTANT_SWITZERLAND.equals(reform) && (path.equals("switzerland") || path.startsWith("switzerland/")))
			return MonthDay.of(4, 9);

		for(final Map.Entry<String, Map<Integer, MonthDay>> entry : ASTRONOMICAL_EASTERS.entrySet()){
			final String prefix = entry.getKey();
			if(path.equals(prefix) || path.startsWith(prefix + "/")){
				//a year that this table does not have is looked for in the others (a longer prefix may have it)
				final MonthDay easter = entry.getValue().get(year);
				if(easter != null)
					return easter;
			}
		}
		return null;
	}

}

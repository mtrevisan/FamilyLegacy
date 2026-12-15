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
package io.github.mtrevisan.calendars.islamic;

import io.github.mtrevisan.calendars.astronomy.EphemerisEngine;
import io.github.mtrevisan.calendars.astronomy.EphemerisEngineFactory;
import io.github.mtrevisan.calendars.astronomy.JulianDates;
import io.github.mtrevisan.calendars.astronomy.SunlightPhase;
import io.github.mtrevisan.calendars.astronomy.Zenith;
import io.github.mtrevisan.calendars.cache.BoundedCache;
import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;

import java.util.Arrays;



/**
 * Converter between the Islamic calendar and the Gregorian calendar using the Umm al-Qura criteria.
 * <p>
 * <b>Official table:</b> for 1300-1600 AH (1882-2174 CE) the month starts are those of the official Umm al-Qura table
 * (KACST, as published by umalqura.org.sa and distributed in the JDK Hijrah-umalqura data), embedded in the resource
 * {@code umm-al-qura.csv} and loaded by {@link UmmAlQuraTable}; they agree with it in all the 3612 months. Outside that
 * range (and therefore for the months before 1300 AH and after 1600 AH) the months are computed with the astronomical
 * criteria described below, which are an approximation of the official rules: before 1420 AH the official tables
 * were built with criteria that are not fully documented (the computed months agree with the table in about 84% of the
 * months), and from 1420 AH on the criteria reproduce the table up to about 1450 AH (2 months in 372 differ by a day, 99.5%);
 * after about 1450 AH the table moves away from the criteria (about a quarter of the months, always the table one day later,
 * when the Moon sets less than about 16 minutes after the Sun): which side is right is not known, so the dates outside the
 * table can be one day off.
 * </p>
 * <p>
 * The Umm al-Qura calendar (used in Saudi Arabia) determines the start of a lunar month based on 
 * astronomical calculations in Mecca (21.4225° N, 39.8262° E). A new month begins in the
 * evening when:
 * 1. The geocentric conjunction (new moon) occurs before sunset in Mecca.
 * 2. The moon sets after the sun in Mecca.
 * </p>
 * <p>
 * <b>Historical Timezone:</b> Mecca used Local Mean Time (LMT) based on its longitude until 1940, 
 * when UTC+3 was officially adopted. The engine accounts for this shift to ensure accuracy for 
 * historical dates.
 * </p>
 */
public final class IslamicCalendarAstronomicalEngine{

	// JDN of 1 Muharram 1 AH (16 July 622 CE Julian)
	private static final long ISLAMIC_EPOCH_JDN = 1948440L;

	private static final double MECCA_LATITUDE = 21.4225;
	private static final double MECCA_LONGITUDE = 39.8262;
	private static final double RIYADH_LATITUDE = 24.7136;
	private static final double RIYADH_LONGITUDE = 46.6753;

	// 1 January 1940 (Adoption of UTC+3), midnight
	private static final double SAUDI_ARABIA_STANDARD_TIME_START_JD = GregorianCalendarStrategy.toJdn(1940, 1, 1) - 0.5;
	// 1 Muharram 1420 AH (17 April 1999): from this month the moon must set after the sun at Mecca on the 29th
	private static final long UMM_AL_QURA_PHASE2_START_JDN = GregorianCalendarStrategy.toJdn(1999, 4, 17);
	// 1 Muharram 1423 AH (15 March 2002): from this month the conjunction must also precede the sunset at Mecca
	private static final long UMM_AL_QURA_PHASE3_START_JDN = GregorianCalendarStrategy.toJdn(2002, 3, 15);

	/** Mean synodic month length [days]. */
	private static final double MEAN_SYNODIC_MONTH = JulianDates.MEAN_SYNODIC_MONTH;
	/**
	 * Days before the mean start of a month from which the conjunction is searched: the mean lunation drifts from the
	 * actual one by a couple of days, and the next conjunction after this instant is the one of the month.
	 */
	private static final double SEARCH_BACK_DAYS = 16.;
	/** The age of the Moon at sunset in Riyadh needed by the criterion before 1420 AH [hours]. */
	private static final double MINIMUM_MOON_AGE_HOURS = 12.;


	/** Maximum number of months kept in the cache (about 340 years). */
	private static final int MAX_CACHED_MONTHS = 4_096;
	/** The first day of each month computed so far (the most recently used ones), by month index since the epoch. */
	private static final BoundedCache<Long, Long> MONTH_STARTS = new BoundedCache<>(MAX_CACHED_MONTHS);

	/** The index of the first month after the official table (1 Muharram 1601 AH). */
	private static final long UPPER_SEAM_INDEX = UmmAlQuraTable.LAST_YEAR * 12L;
	/** The index of the first month of the official table (1 Muharram 1300 AH). */
	private static final long LOWER_SEAM_INDEX = (UmmAlQuraTable.FIRST_YEAR - 1L) * 12L;
	/** The most months over which the computed months are chained to the table. */
	private static final int MAX_SEAM_MONTHS = 24;


	private IslamicCalendarAstronomicalEngine(){}


	/**
	 * Converts an Islamic date to its Julian Day Number using the Umm al-Qura criteria.
	 *
	 * @param year  the Islamic year
	 * @param month the Islamic month (1 to 12)
	 * @param day   the day of the month (1 to 30)
	 * @return the Julian Day Number
	 * @throws IllegalArgumentException if the day does not exist in the month (the day 30 of a month of 29 days)
	 */
	public static long toJdn(final int year, final int month, final int day){
		if(month < 1 || month > 12)
			throw new IllegalArgumentException("The Islamic month must be between 1 and 12: " + month);
		if(day < 1)
			throw new IllegalArgumentException("The day of the Islamic month must be at least 1: " + day);

		final long startJdn = monthStartJdn(year, month);
		// the lunar months are 29 or 30 days long, known only from the start of the next one
		if(day > 29){
			final int length = monthLength(year, month);
			if(day > length)
				throw new IllegalArgumentException("The month " + month + " of the Islamic year " + year + " has " + length + " days");
		}

		return startJdn + (day - 1);
	}

	/**
	 * @param year  the Islamic year
	 * @param month the Islamic month (1 to 12)
	 * @return the number of days of the month (29 or 30), from the start of the next month
	 */
	public static int monthLength(final int year, final int month){
		if(UmmAlQuraTable.covers(year))
			return UmmAlQuraTable.monthLength(year, month);

		final long nextStart = (month == 12? monthStartJdn(year + 1, 1): monthStartJdn(year, month + 1));
		return (int)(nextStart - monthStartJdn(year, month));
	}

	/**
	 * @param year  the Islamic year
	 * @param month the Islamic month (1 to 12)
	 * @return the Julian Day Number of the first day of the month
	 */
	public static long monthStartJdn(final int year, final int month){
		if(UmmAlQuraTable.covers(year))
			return UmmAlQuraTable.monthStartJdn(year, month);

		final long monthIndex = (year - 1L) * 12L + (month - 1L);
		//the months next to the table are chained to it: without this the month at the edge would be measured between the
		//table and the computed month (28 or 31 days)
		if(monthIndex >= UPPER_SEAM_INDEX){
			final long[] starts = upperSeam();
			final long k = monthIndex - UPPER_SEAM_INDEX;
			if(k < starts.length)
				return starts[(int)k];
		}
		else if(monthIndex < LOWER_SEAM_INDEX){
			final long[] starts = lowerSeam();
			final long k = LOWER_SEAM_INDEX - monthIndex;
			if(k < starts.length)
				return starts[(int)k];
		}
		return rawMonthStartJdn(monthIndex);
	}

	private static long rawMonthStartJdn(final long monthIndex){
		return MONTH_STARTS.get(monthIndex, IslamicCalendarAstronomicalEngine::computeMonthStartJdn);
	}

	/**
	 * Starts of the months after the table: the first one is the end of the table, then each month has the computed length
	 * (29 or 30 days), changed by a day when this brings the start back onto the computed one; the chain ends there.
	 */
	private static long[] chainAfterTable(){
		long current = UmmAlQuraTable.monthStartJdn(UmmAlQuraTable.LAST_YEAR, 12) + UmmAlQuraTable.monthLength(UmmAlQuraTable.LAST_YEAR, 12);
		final long[] starts = new long[MAX_SEAM_MONTHS + 1];
		int count = 0;
		starts[count ++] = current;
		boolean closed = false;
		for(long index = UPPER_SEAM_INDEX; count <= MAX_SEAM_MONTHS; index ++){
			final long offset = current - rawMonthStartJdn(index);
			if(offset == 0l){
				closed = true;
				break;
			}

			final long length = rawMonthStartJdn(index + 1) - rawMonthStartJdn(index);
			current += absorbed(length, -Long.signum(offset));
			starts[count ++] = current;
		}
		if(!closed)
			throw new IllegalStateException("The Islamic month chain next to the official table does not close within "
				+ MAX_SEAM_MONTHS + " months");
		return Arrays.copyOf(starts, count);
	}

	/**
	 * Starts of the months before the table, going backwards (index {@code k} is the month {@code k} places before the table):
	 * the first one is the start of the table, then each month has the computed length changed by a day when this brings the
	 * start back onto the computed one.
	 */
	private static long[] chainBeforeTable(){
		long current = UmmAlQuraTable.monthStartJdn(UmmAlQuraTable.FIRST_YEAR, 1);
		final long[] starts = new long[MAX_SEAM_MONTHS + 1];
		int count = 0;
		starts[count ++] = current;
		boolean closed = false;
		for(long index = LOWER_SEAM_INDEX; count <= MAX_SEAM_MONTHS; index --){
			final long offset = current - rawMonthStartJdn(index);
			if(offset == 0l){
				closed = true;
				break;
			}

			final long length = rawMonthStartJdn(index) - rawMonthStartJdn(index - 1);
			current -= absorbed(length, Long.signum(offset));
			starts[count ++] = current;
		}
		if(!closed)
			throw new IllegalStateException("The Islamic month chain next to the official table does not close within "
				+ MAX_SEAM_MONTHS + " months");
		return Arrays.copyOf(starts, count);
	}

	/** The length of a month changed by a day in the given direction, if it stays 29 or 30 days. */
	private static long absorbed(final long length, final long direction){
		final long changed = length + direction;
		return (changed == 29l || changed == 30l? changed: length);
	}

	//the seams are built on first use and not in a static initializer: a failure of the engine would leave a broken class
	//(NoClassDefFoundError at every later call) instead of the original error
	private static volatile long[] upperSeamStarts;
	private static volatile long[] lowerSeamStarts;

	private static long[] upperSeam(){
		long[] starts = upperSeamStarts;
		if(starts == null)
			synchronized(IslamicCalendarAstronomicalEngine.class){
				starts = upperSeamStarts;
				if(starts == null){
					starts = chainAfterTable();
					upperSeamStarts = starts;
				}
			}
		return starts;
	}

	private static long[] lowerSeam(){
		long[] starts = lowerSeamStarts;
		if(starts == null)
			synchronized(IslamicCalendarAstronomicalEngine.class){
				starts = lowerSeamStarts;
				if(starts == null){
					starts = chainBeforeTable();
					lowerSeamStarts = starts;
				}
			}
		return starts;
	}

	/**
	 * @param year  the Islamic year
	 * @param month the Islamic month (1 to 12)
	 * @return the Julian Day Number of the first day of the month as computed by the astronomical criteria, even inside the
	 * 	range of the official table (to compare the two); without the Ephemeris plugin it is the tabular civil calendar
	 */
	public static long computedMonthStartJdn(final int year, final int month){
		return computeMonthStartJdn((year - 1L) * 12L + (month - 1L));
	}

	/**
	 * @param year	the Islamic year
	 * @return	whether the dates of the year are an approximation: true outside the official Umm al-Qura table (1300-1600 AH),
	 *		where the months are computed (and, without the Ephemeris plugin, taken from the tabular civil calendar, that can
	 *		differ by a day or two from the observed ones)
	 */
	public static boolean isApproximate(final int year){
		return !UmmAlQuraTable.covers(year);
	}

	/**
	 * The tabular (arithmetical) civil Islamic calendar, used outside the official table when the Ephemeris plugin is not
	 * available: a 30-year cycle of 11 leap years, with month starts that can be a day or two away from the observed ones.
	 */
	private static long tabularMonthStartJdn(final long monthIndex){
		final long year = Math.floorDiv(monthIndex, 12L) + 1L;
		final long month = Math.floorMod(monthIndex, 12L) + 1L;
		return (long)Math.ceil(29.5 * (month - 1L)) + (year - 1L) * 354L + Math.floorDiv(3L + 11L * year, 30L) + ISLAMIC_EPOCH_JDN;
	}

	private static long computeMonthStartJdn(final long monthIndex){
		final EphemerisEngine engine = EphemerisEngineFactory.getEngine();
		if(!engine.isAvailable())
			return tabularMonthStartJdn(monthIndex);

		// the conjunction (new moon) of the month: the first one after a few days before the mean start of the month
		final double approximateStartJd = ISLAMIC_EPOCH_JDN + monthIndex * MEAN_SYNODIC_MONTH;
		final double newMoonUtJd = engine.findNextNewMoon(approximateStartJd - SEARCH_BACK_DAYS);

		// Determine the historical timezone offset for Mecca at this specific date, and the local civil day of the conjunction
		final double meccaUtcOffset = getMeccaUtcOffset(newMoonUtJd) / 24.;
		final double newMoonLocalMeccaJd = newMoonUtJd + meccaUtcOffset;
		final long localConjunctionCivilJdn = (long)Math.floor(newMoonLocalMeccaJd + 0.5);
		final double testMidnightUtJd = localConjunctionCivilJdn - 0.5 - meccaUtcOffset;

		//the criteria are chosen by the start of the month (not by the conjunction), from the most recent: a month
		//that starts before the change of a criterion follows the previous one
		final long startPhase3 = startUmmAlQura2002(engine, newMoonUtJd, localConjunctionCivilJdn, testMidnightUtJd);
		if(startPhase3 >= UMM_AL_QURA_PHASE3_START_JDN)
			return startPhase3;

		final long startPhase2 = startUmmAlQura1999(engine, localConjunctionCivilJdn, testMidnightUtJd);
		if(startPhase2 >= UMM_AL_QURA_PHASE2_START_JDN)
			return startPhase2;

		return startBefore1999(engine, newMoonUtJd, localConjunctionCivilJdn, testMidnightUtJd);
	}

	/**
	 * From 1423 AH: the month starts the day after the evening of the 29th on which the conjunction precedes the sunset
	 * and the moon sets after the sun at Mecca; otherwise two days after the conjunction day.
	 */
	private static long startUmmAlQura2002(final EphemerisEngine engine, final double newMoonUtJd,
			final long localConjunctionCivilJdn, final double testMidnightUtJd){
		final double sunsetUtJd = calculateSetting(engine, EphemerisEngine.CelestialBody.SUN, testMidnightUtJd,
			MECCA_LATITUDE, MECCA_LONGITUDE);
		final double moonsetUtJd = calculateSetting(engine, EphemerisEngine.CelestialBody.MOON, testMidnightUtJd,
			MECCA_LATITUDE, MECCA_LONGITUDE);

		final boolean conjunctionBeforeSunset = (newMoonUtJd < sunsetUtJd);
		final boolean moonsetAfterSunset = (moonsetUtJd > sunsetUtJd);
		return (conjunctionBeforeSunset && moonsetAfterSunset? localConjunctionCivilJdn + 1: localConjunctionCivilJdn + 2);
	}

	/**
	 * From 1420 to 1422 AH: the month starts the day after the evening on which the moon sets after the sun at Mecca;
	 * otherwise two days after the conjunction day.
	 */
	private static long startUmmAlQura1999(final EphemerisEngine engine, final long localConjunctionCivilJdn,
			final double testMidnightUtJd){
		final double sunsetUtJd = calculateSetting(engine, EphemerisEngine.CelestialBody.SUN, testMidnightUtJd,
			MECCA_LATITUDE, MECCA_LONGITUDE);
		final double moonsetUtJd = calculateSetting(engine, EphemerisEngine.CelestialBody.MOON, testMidnightUtJd,
			MECCA_LATITUDE, MECCA_LONGITUDE);

		return (moonsetUtJd > sunsetUtJd? localConjunctionCivilJdn + 1: localConjunctionCivilJdn + 2);
	}

	/**
	 * Before 1420 AH: the month starts the day after the evening on which the Moon is at least 12 hours old at the
	 * sunset in Riyadh; otherwise two days after the conjunction day (the same convention of the other criteria: the
	 * first day is the one after the evening on which the crescent is seen).
	 */
	private static long startBefore1999(final EphemerisEngine engine, final double newMoonUtJd,
			final long localConjunctionCivilJdn, final double testMidnightUtJd){
		final double sunsetRiyadhUtJd = calculateSetting(engine, EphemerisEngine.CelestialBody.SUN, testMidnightUtJd,
			RIYADH_LATITUDE, RIYADH_LONGITUDE);

		final double moonAgeHours = (sunsetRiyadhUtJd - newMoonUtJd) * 24.;
		return (moonAgeHours >= MINIMUM_MOON_AGE_HOURS? localConjunctionCivilJdn + 1: localConjunctionCivilJdn + 2);
	}

	/**
	 * Determines the historical Mecca UTC time offset for a given Julian Date.
	 * <ul>
	 *   <li><b>Before 1940:</b> Local Mean Time (LMT) based on Mecca's longitude (approx UTC+2:39).</li>
	 *   <li><b>1940 to present:</b> Arabia Standard Time (UTC+3).</li>
	 * </ul>
	 *
	 * @param jd the Julian Date (Universal Time) to evaluate
	 * @return the local time offset from UTC in decimal hours
	 */
	private static double getMeccaUtcOffset(final double jd){
		if(jd >= SAUDI_ARABIA_STANDARD_TIME_START_JD)
			// Standard Arabia Standard Time (UTC+3)
			return 3.;

		// Historical Local Mean Time (LMT) based on the precise longitude of Mecca
		return MECCA_LONGITUDE / 15.;
	}

	/**
	 * Computes the setting (upper limb on the apparent horizon) of a celestial body.
	 *
	 * @param engine       the ephemeris engine
	 * @param body         the celestial body
	 * @param midnightUtJd the Julian Date of the local civil midnight, in UT
	 * @param latitude     the observer's geodetic latitude in degrees (North positive)
	 * @param longitude    the observer's geodetic longitude in degrees (East positive)
	 * @return the Julian Date (UT) of the setting
	 * @throws IllegalStateException if the body does not set during that day
	 */
	private static double calculateSetting(final EphemerisEngine engine, final EphemerisEngine.CelestialBody body,
			final double midnightUtJd, final double latitude, final double longitude){
		final SunlightPhase phase = engine.calculateHorizonEvent(body, midnightUtJd, latitude, longitude, Zenith.OFFICIAL);
		if(phase instanceof final SunlightPhase.RegularDay regularDay && regularDay.sunset() != null)
			return JulianDates.of(regularDay.sunset());

		throw new IllegalStateException("The " + body + " does not set at " + latitude + ", " + longitude + " on the day starting at JD "
			+ midnightUtJd);
	}

}

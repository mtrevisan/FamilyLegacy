/**
 * Copyright (c) 2023 Mauro Trevisan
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
package io.github.mtrevisan.ephemeris.helpers;

import io.github.mtrevisan.calendars.astronomy.JulianDates;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;


/**
 * The Julian Date is the number for the preceding noon plus the fraction of the day (counting 86400 seconds) since that instant.
 *
 * <p>
 * A Julian Date number is defined as continuous number associated with the solar day and is zero at Greenwich mean noon on 1st of January
 * 4713 BC.
 * </p>
 *
 * @see <a href="https://en.wikipedia.org/wiki/Julian_day">Julian day</a>
 * @see <a href="https://calendars.fandom.com/wiki/Julian_day_number">Julian day number</a>
 * @see <a href="https://www.aa.quae.nl/en/reken/juliaansedag.html">Astronomy answers - Julian Day Number</a>
 */
public final class JulianDate{

	private static final int[] F = {428, 459, 122, 153, 183, 214, 244, 275, 306, 336, 367, 397};

	/** Last day of the Julian calendar, that is October 4, 1582, after which 10 day were added [day]. */
	private static final double JULIAN_CALENDAR_END = 2_299_160.;
	/** The Julian Day Number of the day that starts at noon of 1970-01-01 (the Unix epoch day 0 starts at the previous midnight). */
	private static final long UNIX_EPOCH_JDN = JulianDates.UNIX_EPOCH_JDN;

	/** The first year of the Julian Day count (4713 BC). */
	private static final int FIRST_YEAR = -4712;

	/** 1.5 Jan 2000 UT - Julian epoch. */
	public static final double J2000 = JulianDates.J2000;

	//[day]
	public static final double CIVIL_SAECULUM = 36_525.;
	public static final double CIVIL_MILLENNIUM = CIVIL_SAECULUM * 10.;
	//[°/h]
	public static final double DEGREES_PER_HOUR = 15.;
	public static final double HOURS_PER_DAY = 24.;
	public static final double MINUTES_PER_HOUR = 60.;
	public static final double SECONDS_PER_HOUR = 3600.;
	public static final double MINUTES_PER_DAY = MINUTES_PER_HOUR * HOURS_PER_DAY;
	public static final double SECONDS_PER_DAY = SECONDS_PER_HOUR * HOURS_PER_DAY;
	public static final double MILLISECONDS_PER_DAY = SECONDS_PER_DAY * 1000.;


	/**
	 * Calculate Julian Date at 0 UTC.
	 *
	 * @param date	The date.
	 * @return	The Julian Date [day].
	 */
	public static double of(final LocalDateTime date){
		final double jdMidnight = of(date.toLocalDate());
		final double time = timeOf(date);
		return jdMidnight + time;
	}

	public static double timeOf(final LocalDateTime date){
		return timeOf(date.toLocalTime());
	}

	/** @return the fraction of the day (the nanoseconds are included) */
	public static double timeOf(final LocalTime time){
		return time.toNanoOfDay() / (SECONDS_PER_DAY * 1.e9);
	}

	/**
	 * Calculate Julian Date of an instant, expressed in UTC (the time of the day is included).
	 *
	 * @param date	The date and time.
	 * @return	The Julian Date [day].
	 */
	public static double of(final ZonedDateTime date){
		return of(LocalDateTime.ofInstant(date.toInstant(), ZoneOffset.UTC));
	}

	/**
	 * Calculate Julian Date at 0 UTC of a date in the proleptic Gregorian calendar (ISO), the inverse of {@link #dateTimeOf(double)}
	 * (also before the Gregorian reform: use {@link #ofHistorical(int, int, int)} for the Julian dates).
	 *
	 * @param date	The date.
	 * @return	The Julian Date [day].
	 */
	public static double of(final LocalDate date){
		return date.toEpochDay() + UNIX_EPOCH_JDN - 0.5;
	}

	/**
	 * Calculate Julian Date at 0 UTC of a date of the <em>historical</em> calendar: Julian up to 4 October 1582, Gregorian from
	 * 15 October 1582 (unlike {@link #of(LocalDate)}, that is proleptic Gregorian also before the reform).
	 *
	 * @param year	The astronomical year (from -4712).
	 * @param month	The month (1 is January).
	 * @param day	The day (1 to 31, the length of the month is not checked).
	 * @return	The Julian Date [day].
	 * @throws IllegalArgumentException	If the month is not between 1 and 12, the day not between 1 and 31, the year before -4712, or
	 * 	the date is one of the ten days dropped by the Gregorian reform (5 to 14 October 1582).
	 */
	public static double ofHistorical(final int year, final int month, final int day){
		if(year < FIRST_YEAR)
			throw new IllegalArgumentException("The year must not be before " + FIRST_YEAR + ": " + year);
		if(month < 1 || month > 12)
			throw new IllegalArgumentException("The month must be between 1 and 12: " + month);
		if(day < 1 || day > 31)
			throw new IllegalArgumentException("The day must be between 1 and 31: " + day);
		if(year == 1582 && month == 10 && day > 4 && day < 15)
			throw new IllegalArgumentException("The days from 5 to 14 October 1582 do not exist");

		final int z = year + (month - 14) / 12;
		int jd = (int)(365.25 * (z + 4716)) + F[month - 1] + day;
		//the comparison is made before the offset of 1524 days is removed
		if(jd > JULIAN_CALENDAR_END + 1524){
			//number of full centuries
			final int aa = z / 100;
			//days within the whole centuries (in the Julian Calendar) adding back days removed in the Gregorian Calendar
			jd += 2 - aa + (aa / 4);
		}
		return jd - 1524.5;
	}

	/**
	 * Calculated the Julian Century since JDE2451545 TT, that is J2000.0.
	 *
	 * @param jd	The Julian Date [day].
	 * @return	The Julian Century.
	 */
	public static double centuryJ2000Of(final double jd){
		return (jd - J2000) / CIVIL_SAECULUM;
	}

	/**
	 * Calculated the Julian Millennium since JDE2451545 TT, that is J2000.0.
	 *
	 * @param jd	The Julian Date [day].
	 * @return	The Julian Century.
	 */
	public static double millenniumJ2000Of(final double jd){
		return (jd - J2000) / CIVIL_MILLENNIUM;
	}


	/**
	 * @param jd	The Julian Date [day].
	 * @return	The date and time in the proleptic Gregorian calendar (ISO), also before the Gregorian reform (a Julian date, such as
	 * 	29 February 1500, is not representable in it: use the calendar converters for that).
	 * @throws IllegalArgumentException	If the Julian Date is not a finite number.
	 * @throws java.time.DateTimeException	If the Julian Date is finite but so large that the date is out of the range of {@link LocalDate}.
	 */
	public static LocalDateTime dateTimeOf(final double jd){
		if(!Double.isFinite(jd))
			throw new IllegalArgumentException("The Julian Date is not a finite number: " + jd);

		final long b = (long)StrictMath.floor(jd + 0.5);
		final double timeOfDay = jd - b + 0.5;

		final LocalDate date = LocalDate.ofEpochDay(b - UNIX_EPOCH_JDN);
		//the rounding can reach 86400 s: let the date roll over to the next day
		return date.atStartOfDay()
			.plusSeconds(Math.round(timeOfDay * SECONDS_PER_DAY));
	}


	public static double[] extractDateAndTime(final double jd){
		//calculate time of day [day]
		final double midnightBased = jd - 0.5;
		final double days = StrictMath.floor(midnightBased);
		final double time = midnightBased - days;
		//calculate UT at 0h [day]
		final double date = days + 0.5;
		return new double[]{date, time};
	}

}

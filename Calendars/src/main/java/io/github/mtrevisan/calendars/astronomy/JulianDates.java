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
package io.github.mtrevisan.calendars.astronomy;

import java.time.Instant;
import java.time.ZonedDateTime;


/** The conversion of the instants returned by the engine of the ephemeris to Julian Dates, and the shared time offsets. */
public final class JulianDates{

	/** The Julian Date of 1970-01-01T00:00Z. */
	public static final double UNIX_EPOCH_JD = 2_440_587.5;
	/** The Julian Day Number of the day that starts at noon of 1970-01-01 (the Unix epoch day 0 starts at the previous midnight). */
	public static final long UNIX_EPOCH_JDN = 2_440_588L;
	/** The Julian Date of 1.5 Jan 2000 UT (J2000.0). */
	public static final double J2000 = 2_451_545.;
	/** The days of a Julian century. */
	public static final double DAYS_PER_CENTURY = 36_525.;
	/** Mean synodic month length [days]. */
	public static final double MEAN_SYNODIC_MONTH = 29.530588853;
	private static final double MILLISECONDS_PER_DAY = 86_400_000.;
	/** The offset of the Iranian standard time from UTC [hours]. */
	public static final double TEHRAN_UTC_OFFSET_HOURS = 3.5;


	private JulianDates(){}


	/** @return the Julian Date (UT) of an instant */
	public static double of(final Instant instant){
		return of(instant.toEpochMilli());
	}

	/** @return the Julian Date (UT) of a date and time */
	public static double of(final ZonedDateTime dateTime){
		return of(dateTime.toInstant().toEpochMilli());
	}

	/** @return the Julian Date (UT) of an instant given in milliseconds from 1970-01-01T00:00Z */
	public static double of(final long epochMillis){
		return epochMillis / MILLISECONDS_PER_DAY + UNIX_EPOCH_JD;
	}

}

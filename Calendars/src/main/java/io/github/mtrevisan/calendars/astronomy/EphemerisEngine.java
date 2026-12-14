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
package io.github.mtrevisan.calendars.astronomy;


/**
 * Core interface for raw lunisolar astronomical event tracking.
 * Operates purely on Julian Dates (Universal Time) and spatial positions.
 */
public interface EphemerisEngine{

	/**
	 * Descriptor flags to identify the targeted spatial celestial body for horizon events.
	 */
	enum CelestialBody{
		SUN,
		MOON
	}


	/**
	 * Returns whether the astronomical calculation provider is fully functional.
	 */
	boolean isAvailable();


	/**
	 * Computes the exact Julian Date (UT) of the first New Moon conjunction that follows a date ("next after"): the
	 * result is never before the date, and it is at most one synodic month (about 29.5 days) after it. The callers search
	 * from a date that precedes the expected conjunction (e.g. a few days before the expected start of the month).
	 *
	 * @param approximateJdUT the date from which the following conjunction is searched, in Julian Date UT
	 * @return the exact Julian Date UT of the conjunction
	 */
	double findNextNewMoon(double approximateJdUT);

	/**
	 * Computes the apparent (geocentric) ecliptic longitude of the Moon for a given Universal Time instant.
	 *
	 * @param jdUT the Julian Date in Universal Time (UT/UTC) scale
	 * @return the apparent lunar longitude in radians, reduced to the interval [0, 2π)
	 * @throws UnsupportedOperationException if the engine does not provide the Moon position
	 */
	double calculateApparentMoonLongitude(final double jdUT);


	/**
	 * Computes the exact Julian Date (UT) when the Sun reaches a specific apparent longitude.
	 *
	 * @param approximateJdUT the starting guess in Julian Date UT
	 * @param targetLongitude  the target apparent solar longitude [rad] in the interval [0, 2π)
	 * @return the exact Julian Date UT of the event
	 */
	double findSolarLongitudeEvent(double approximateJdUT, double targetLongitude);

	/**
	 * Computes the apparent ecliptic longitude of the Sun for a given Universal Time instant.
	 *
	 * @param jdUT the Julian Date in Universal Time (UT/UTC) scale
	 * @return the apparent solar longitude in radians, reduced to the interval [0, 2π)
	 */
	double calculateApparentSunLongitude(double jdUT);

	/**
	 * Computes the nutation in longitude (IAU 2000A), the difference between the true and the mean equinox of date.
	 *
	 * @param jdUT the Julian Date in Universal Time (UT/UTC) scale
	 * @return the nutation in longitude [rad]
	 * @throws UnsupportedOperationException if the engine does not provide it
	 */
	default double calculateNutationInLongitude(final double jdUT){
		throw new UnsupportedOperationException("The engine does not provide the nutation.");
	}

	/**
	 * Computes ΔT = TT − UT, the difference between the uniform time of the ephemerides and the time of the rotation of the Earth.
	 *
	 * @param jdUT the Julian Date in Universal Time (UT/UTC) scale
	 * @return ΔT [seconds]
	 * @throws UnsupportedOperationException if the engine does not provide it
	 */
	default double deltaTSeconds(final double jdUT){
		throw new UnsupportedOperationException("The engine does not provide ΔT.");
	}

	/**
	 * An order of magnitude of the uncertainty of {@link #deltaTSeconds(double)}: how far an event computed in UT can be from the
	 * true one (the longer ago, or the farther in the future, the larger).
	 *
	 * @param jdUT the Julian Date in Universal Time (UT/UTC) scale
	 * @return the uncertainty (one standard deviation) [seconds]
	 * @throws UnsupportedOperationException if the engine does not provide it
	 */
	default double deltaTUncertaintySeconds(final double jdUT){
		throw new UnsupportedOperationException("The engine does not provide the uncertainty of ΔT.");
	}


	/**
	 * Computes the exact Julian Date (UT) of a horizon crossing event for a specific body, day and location.
	 *
	 * @param body         the targeted celestial body (SUN or MOON)
	 * @param midnightUtJd the Julian Date representing local civil midnight converted to UT
	 * @param latitude     the observer's geodetic latitude in degrees (North positive)
	 * @param longitude    the observer's geodetic longitude in degrees (East positive)
	 * @param zenith       horizon definition (OFFICIAL, CIVIL, NAUTICAL, ASTRONOMICAL): for the Sun, the solar elevation
	 *                     {@link ZenithInterface#getElevation()} is the altitude of the center of the disk at which the event occurs
	 * @return a configured immutable instance of {@link SunlightPhase}
	 */
	SunlightPhase calculateHorizonEvent(CelestialBody body, double midnightUtJd, double latitude, double longitude,
		ZenithInterface zenith);

}

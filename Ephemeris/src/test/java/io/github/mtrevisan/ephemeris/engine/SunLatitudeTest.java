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
package io.github.mtrevisan.ephemeris.engine;

import io.github.mtrevisan.ephemeris.helpers.DeltaT;
import io.github.mtrevisan.ephemeris.helpers.JulianDate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The latitude of the Sun is about one arcsecond at most, but not zero. */
class SunLatitudeTest{

	private static final double ARCSECOND = Math.toRadians(1. / 3600.);


	@Test
	void latitudeIsSmallButNotZero(){
		double largest = 0.;
		for(int month = 1; month <= 12; month ++)
			for(int year = 1990; year <= 2030; year += 10){
				final double jd = JulianDate.ofHistorical(year, month, 15);
				final double jce = JulianDate.centuryJ2000Of(jd + DeltaT.deltaTSecondsFromJd(jd) / JulianDate.SECONDS_PER_DAY);
				final double beta = SunPosition.sunLatitude(jce, MoonPosition.getInstanceLLR().rectangular(jce));

				Assertions.assertTrue(Math.abs(beta) < 1.5 * ARCSECOND, "latitude " + beta / ARCSECOND + " arcsec at " + year + "-" + month);
				largest = Math.max(largest, Math.abs(beta));
			}
		//the Earth leaves the barycenter by about 4700 km, 0.2" seen from the Sun: it must show
		Assertions.assertTrue(largest > 0.05 * ARCSECOND, "the largest latitude is " + largest / ARCSECOND + " arcsec");
	}

}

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
package io.github.mtrevisan.ephemeris.helpers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** ΔT must not jump at the boundaries of its pieces (polynomials, spline, IERS table, extrapolation). */
class DeltaTContinuityTest{

	private static final double[] BOUNDARIES = {-500., 500., 1600., 1700., 1800., 1860., 1900., 1920., 1941., 1961., 1986., 2005., 2050.,
		2150.};
	private static final double EPSILON = 1.e-6;


	@Test
	void noJumpAtThePiecesBoundaries(){
		for(final double boundary : BOUNDARIES)
			Assertions.assertEquals(DeltaT.deltaTSeconds(boundary - EPSILON), DeltaT.deltaTSeconds(boundary + EPSILON),
				Math.max(0.01, Math.abs(DeltaT.deltaTSeconds(boundary)) * 1.e-3), "year " + boundary);
	}

	@Test
	void noJumpAroundTheSplineAndTheIersTable(){
		//the blend between the polynomial and the spline, and the start and the end of the table of the observations
		for(double year = 1550.; year < 1700.; year += 0.5)
			Assertions.assertEquals(DeltaT.deltaTSeconds(year), DeltaT.deltaTSeconds(year + 0.01), 0.5, "year " + year);
		for(double year = 2024.; year < 2040.; year += 0.25)
			Assertions.assertEquals(DeltaT.deltaTSeconds(year), DeltaT.deltaTSeconds(year + 0.01), 0.01, "year " + year);
	}

	@Test
	void farPastAndFutureArePlausible(){
		final double minus1000 = DeltaT.deltaTSeconds(-1000.);
		final double plus3000 = DeltaT.deltaTSeconds(3000.);

		//the parabola of the long term: about 7 hours in 1000 BC, over an hour in 3000
		Assertions.assertTrue(minus1000 > 20_000. && minus1000 < 30_000., "-1000: " + minus1000);
		Assertions.assertTrue(plus3000 > 3_000. && plus3000 < 6_000., "3000: " + plus3000);
	}

	@Test
	void julianDateBeforeTheGregorianReform(){
		//1500-01-01 (Julian): ΔT is about 3 minutes, and it is the same as the year of the decimal date
		final double fromJd = DeltaT.deltaTSecondsFromJd(JulianDate.ofHistorical(1500, 1, 1));

		Assertions.assertTrue(fromJd > 100. && fromJd < 300., "1500: " + fromJd);
		Assertions.assertEquals(DeltaT.deltaTSeconds(1500.), fromJd, 5.);
	}

	@Test
	void uncertaintyGrowsAwayFromTheObservations(){
		Assertions.assertTrue(DeltaT.deltaTUncertaintySeconds(-1000.) > DeltaT.deltaTUncertaintySeconds(1700.));
		Assertions.assertTrue(DeltaT.deltaTUncertaintySeconds(3000.) > DeltaT.deltaTUncertaintySeconds(2030.));
	}

}

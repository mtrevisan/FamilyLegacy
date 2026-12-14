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
package io.github.mtrevisan.ephemeris;

import io.github.mtrevisan.ephemeris.engine.MoonPosition;
import io.github.mtrevisan.ephemeris.engine.coordinates.EclipticCoordinates;
import io.github.mtrevisan.ephemeris.helpers.DeltaT;
import io.github.mtrevisan.ephemeris.helpers.IllinoisSolver;
import io.github.mtrevisan.ephemeris.helpers.JulianDate;
import io.github.mtrevisan.ephemeris.readers.ElpParameters;
import io.github.mtrevisan.ephemeris.readers.ElpSeriesReader;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;


class EphemerisReviewFixesTest{

	@Test
	void theObservationsAreNotBlendedWithTheSplineBeforeTheirStart(){
		//1968.0: ΔT was about 38.2 s (the old blend with the first observation, 43.5 s, gave about 40.5 s)
		Assertions.assertEquals(38.2, DeltaT.deltaTSeconds(1968.), 0.6);
	}

	@Test
	void theExtrapolationStartsFromTheLastObservation(){
		//the Espenak-Meeus polynomial alone would give about 82 s in 2036, the real trend is flat around 69-70 s
		Assertions.assertTrue(DeltaT.deltaTSeconds(2036.5) < 77., "" + DeltaT.deltaTSeconds(2036.5));
		Assertions.assertEquals(DeltaT.deltaTSeconds(2026.2), DeltaT.deltaTSeconds(2026.2 + 1.e-4), 0.01);
	}

	@Test
	void theLunarLightTimeIsAppliedToTheApparentLongitude(){
		final double jce = 0.24;
		final EclipticCoordinates moon = MoonPosition.getInstanceLLR().eclipticOfDate(jce);
		final double apparent = MoonPosition.computeApparentMoonLongitude(moon, 0.);

		//-0.70" (about 1.28 s of the motion of the Moon)
		final double difference = (apparent - moon.longitude()) * 180. * 3600. / Math.PI;
		Assertions.assertEquals(-0.70, difference, 0.1);
	}

	@Test
	void theRootSolverSaysWhenItDoesNotConverge(){
		Assertions.assertEquals(1., IllinoisSolver.solve(0., 3., 1.e-9, 100, x -> x - 1.), 1.e-8);
		Assertions.assertThrows(IllegalStateException.class, () -> IllinoisSolver.solve(0., 3., 1.e-15, 1, x -> x * x * x - 1.));
	}

	@Test
	void anEmptyOrMalformedElpSeriesIsRejected(){
		Assertions.assertThrows(IOException.class, () -> ElpSeriesReader.readPert(stream("")));
		Assertions.assertThrows(IOException.class, () -> ElpSeriesReader.readPert(stream("0\n")));
		Assertions.assertThrows(IOException.class, () -> ElpSeriesReader.readPert(stream("abc\n")));
		Assertions.assertThrows(IOException.class, () -> ElpSeriesReader.readMain(stream("1\n0 0 0 x 1 1 1 1 1 1 1\n"), ElpParameters.LLR));
	}

	@Test
	void theNextNewMoonIsNeverBeforeTheStart(){
		final AstronomicalEngineAdapter engine = new AstronomicalEngineAdapter();
		final double newMoon = engine.findNextNewMoon(2_460_315.5);

		for(final double offset : new double[]{0., 1.e-7, 5.e-7})
			Assertions.assertTrue(engine.findNextNewMoon(newMoon - offset) >= newMoon - offset);
		Assertions.assertTrue(JulianDate.J2000 > 0.);
	}

	@Test
	void theHistoricalJulianDateRejectsImpossibleDates(){
		//the ten days dropped by the reform, a day outside 1..31, a year before the start of the count
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.ofHistorical(1582, 10, 5));
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.ofHistorical(1582, 10, 14));
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.ofHistorical(2000, 1, 0));
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.ofHistorical(2000, 1, 32));
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.ofHistorical(-4713, 1, 1));
		//the days around the gap and the first day of the count are still accepted
		Assertions.assertEquals(2_299_160.5, JulianDate.ofHistorical(1582, 10, 15), 1.e-9);
		Assertions.assertEquals(-0.5, JulianDate.ofHistorical(-4712, 1, 1), 1.e-9);
	}

	@Test
	void theTimeOfTheDayKeepsTheNanoseconds(){
		Assertions.assertEquals(0.5, JulianDate.timeOf(java.time.LocalTime.NOON), 1.e-15);
		Assertions.assertEquals(0.5 + 0.5 / 86_400., JulianDate.timeOf(java.time.LocalTime.NOON.withNano(500_000_000)), 1.e-15);
	}

	@Test
	void theSolverHandlesTinyValuesAndAFlatEnd(){
		//the product of the two values underflows to zero: the signs must be compared
		final double root = IllinoisSolver.solve(0., 2., 1.e-9, 100, x -> 1.e-200 * (x - 1.));
		Assertions.assertEquals(1., root, 1.e-8);
		//a very asymmetric function keeps one end of the bracket for long
		final double asymmetric = IllinoisSolver.solve(0., 10., 1.e-9, 100, x -> StrictMath.pow(x, 9.) - 1.);
		Assertions.assertEquals(1., asymmetric, 1.e-8);
	}

	@Test
	void theUncertaintyOfDeltaTGrowsGoingBackInTime(){
		double previous = DeltaT.deltaTUncertaintySeconds(2020.);
		Assertions.assertTrue(previous < 0.1);
		for(final double year : new double[]{1950., 1850., 1700., 1300., 500., -300., -1500.}){
			final double uncertainty = DeltaT.deltaTUncertaintySeconds(year);
			Assertions.assertTrue(uncertainty > previous, "year " + year);
			previous = uncertainty;
		}
		Assertions.assertTrue(DeltaT.deltaTUncertaintySeconds(2300.) > DeltaT.deltaTUncertaintySeconds(2030.));
	}

	private static ByteArrayInputStream stream(final String text){
		return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
	}

}

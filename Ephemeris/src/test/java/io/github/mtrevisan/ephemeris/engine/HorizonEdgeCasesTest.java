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

import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.IntStream;


/** Poles, southern polar day and night, the date line, the continuity from a day to the next, parallel use. */
class HorizonEdgeCasesTest{

	private static final DoubleUnaryOperator TT_CENTURIES = jdUT -> JulianDate.centuryJ2000Of(
		jdUT + DeltaT.deltaTSecondsFromJd(jdUT) / JulianDate.SECONDS_PER_DAY);


	@Test
	void southernMidnightSunAndPolarNight(){
		final SolarHorizonEvents.SolarDay summer = SolarHorizonEvents.calculateEvents(JulianDate.ofHistorical(2024, 12, 21), -75., 0.,
			SolarHorizonEvents.STANDARD_SUNSET_ALTITUDE, TT_CENTURIES);
		Assertions.assertTrue(Double.isNaN(summer.rise()) && Double.isNaN(summer.set()));
		Assertions.assertTrue(summer.transitAltitude() > SolarHorizonEvents.STANDARD_SUNSET_ALTITUDE);

		final SolarHorizonEvents.SolarDay winter = SolarHorizonEvents.calculateEvents(JulianDate.ofHistorical(2024, 6, 21), -75., 0.,
			SolarHorizonEvents.STANDARD_SUNSET_ALTITUDE, TT_CENTURIES);
		Assertions.assertTrue(Double.isNaN(winter.rise()) && Double.isNaN(winter.set()));
		Assertions.assertTrue(winter.transitAltitude() < SolarHorizonEvents.STANDARD_SUNSET_ALTITUDE);
	}

	@Test
	void polesDoNotFail(){
		for(final double latitude : new double[]{90., -90.})
			for(final int month : new int[]{3, 6, 12}){
				final double midnight = JulianDate.ofHistorical(2024, month, 21);
				Assertions.assertDoesNotThrow(() -> SolarHorizonEvents.calculateEvents(midnight, latitude, 0.,
					SolarHorizonEvents.STANDARD_SUNSET_ALTITUDE, TT_CENTURIES));
				Assertions.assertDoesNotThrow(() -> MoonHorizonEvents.calculateEvents(midnight, latitude, 0., TT_CENTURIES));
			}
	}

	@Test
	void nearTheArcticCircleThePairOfCrossingsIsFound(){
		//66.5 N in the days around the June solstice: the Sun barely touches the horizon at midnight
		for(int day = 18; day <= 25; day ++){
			final SolarHorizonEvents.SolarDay events = SolarHorizonEvents.calculateEvents(JulianDate.ofHistorical(2024, 6, day), 66.5, 0.,
				SolarHorizonEvents.STANDARD_SUNSET_ALTITUDE, TT_CENTURIES);
			Assertions.assertFalse(Double.isNaN(events.transit()), "day " + day);
		}
	}

	@Test
	void coordinatesOutOfRangeAreRejected(){
		final double midnight = JulianDate.ofHistorical(2024, 6, 21);
		Assertions.assertThrows(IllegalArgumentException.class, () -> SolarHorizonEvents.calculateEvents(midnight, 100., 0.,
			SolarHorizonEvents.STANDARD_SUNSET_ALTITUDE, TT_CENTURIES));
		Assertions.assertThrows(IllegalArgumentException.class, () -> SolarHorizonEvents.calculateSunset(midnight, 40., 500., TT_CENTURIES));
		Assertions.assertThrows(IllegalArgumentException.class, () -> MoonHorizonEvents.calculateEvents(midnight, Double.NaN, 0., TT_CENTURIES));
		Assertions.assertThrows(IllegalArgumentException.class, () -> MoonHorizonEvents.calculateEvents(midnight, 40., 361., TT_CENTURIES));
	}

	@Test
	void bothSidesOfTheDateLineHaveTheirSunset(){
		final double midnight = JulianDate.ofHistorical(2024, 3, 20);
		final double east = SolarHorizonEvents.calculateSunset(midnight, 0., 179.9, TT_CENTURIES);
		final double west = SolarHorizonEvents.calculateSunset(midnight, 0., -179.9, TT_CENTURIES);

		Assertions.assertFalse(Double.isNaN(east));
		Assertions.assertFalse(Double.isNaN(west));
		Assertions.assertEquals(0., (west - east) * JulianDate.MINUTES_PER_DAY, 5.);
	}

	@Test
	void everyDayHasItsEventsAndTheyAdvanceByAboutADay(){
		//a loss at the edge of a day would leave a NaN or a jump of two days
		double previousSunset = Double.NaN;
		double previousMoonset = Double.NaN;
		for(int day = 0; day < 40; day ++){
			final double midnight = JulianDate.ofHistorical(2024, 3, 1) + day;
			final double sunset = SolarHorizonEvents.calculateSunset(midnight, 41.9, 12.5, TT_CENTURIES);
			Assertions.assertFalse(Double.isNaN(sunset), "sunset day " + day);
			if(!Double.isNaN(previousSunset))
				Assertions.assertEquals(1., sunset - previousSunset, 5. / JulianDate.MINUTES_PER_DAY, "day " + day);
			previousSunset = sunset;

			final double moonset = MoonHorizonEvents.calculateEvents(midnight, 41.9, 12.5, TT_CENTURIES).set();
			if(!Double.isNaN(moonset) && !Double.isNaN(previousMoonset))
				Assertions.assertEquals(1.035, moonset - previousMoonset, 0.06, "day " + day);
			previousMoonset = moonset;
		}
	}

	@Test
	void parallelCallsGiveTheSameResultAsASequentialOne(){
		final double midnight = JulianDate.ofHistorical(2024, 9, 22);
		final double sunset = SolarHorizonEvents.calculateSunset(midnight, 45., 9., TT_CENTURIES);
		final double moonset = MoonHorizonEvents.calculateEvents(midnight, 45., 9., TT_CENTURIES).set();
		final double longitude = MoonPosition.getInstanceLLR().eclipticOfDate(0.24).longitude();

		final List<double[]> results = IntStream.range(0, 64).parallel()
			.mapToObj(i -> new double[]{SolarHorizonEvents.calculateSunset(midnight, 45., 9., TT_CENTURIES),
				MoonHorizonEvents.calculateEvents(midnight, 45., 9., TT_CENTURIES).set(),
				MoonPosition.getInstanceLLR().eclipticOfDate(0.24).longitude()})
			.toList();

		for(final double[] result : results){
			Assertions.assertEquals(sunset, result[0], 1.e-9);
			Assertions.assertEquals(moonset, result[1], 1.e-9);
			Assertions.assertEquals(longitude, result[2], 1.e-12);
		}
	}

}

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
package io.github.mtrevisan.ephemeris.engine.coordinates;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class ConverterTest{

	@Test
	void theFrameOfJ2000IsTheFrameOfDateAtJ2000(){
		final double[] date = Converter.toRectangularFromJ2000ToDate(0., 0.3, -0.4, 0.5);

		Assertions.assertArrayEquals(new double[]{0.3, -0.4, 0.5}, date, 1.e-9);
	}

	@Test
	void theTransformationsAreInverseUpToThePrecessionInLongitude(){
		//J2000 -> date also rotates about the pole by the general precession in longitude, from the departure point to the
		//equinox of date: undoing that rotation, the date -> J2000 transformation gives the original vector
		for(final double jce : new double[]{-20., -1., 0.25, 5.}){
			final double[] date = Converter.toRectangularFromJ2000ToDate(jce, 0.3, -0.4, 0.5);
			final double precession = Converter.generalPrecessionInLongitude(jce);
			final double x = date[0] * StrictMath.cos(precession) + date[1] * StrictMath.sin(precession);
			final double y = -date[0] * StrictMath.sin(precession) + date[1] * StrictMath.cos(precession);
			final double[] back = Converter.toRectangularFromDateToJ2000(jce, x, y, date[2]);

			Assertions.assertArrayEquals(new double[]{0.3, -0.4, 0.5}, back, 1.e-9, "jce " + jce);
		}
	}

	@Test
	void theTransformationPreservesTheDistance(){
		final double[] j2000 = Converter.toRectangularFromDateToJ2000(3., 0.3, -0.4, 0.5);

		Assertions.assertEquals(StrictMath.sqrt(0.09 + 0.16 + 0.25),
			StrictMath.sqrt(j2000[0] * j2000[0] + j2000[1] * j2000[1] + j2000[2] * j2000[2]), 1.e-12);
	}

	@Test
	void theGeneralPrecessionGrowsWithTime(){
		Assertions.assertEquals(0., Converter.generalPrecessionInLongitude(0.), 1.e-12);
		Assertions.assertTrue(Converter.generalPrecessionInLongitude(1.) > Converter.generalPrecessionInLongitude(0.5));
	}

}

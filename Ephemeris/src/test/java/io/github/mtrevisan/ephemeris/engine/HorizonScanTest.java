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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.function.DoubleUnaryOperator;


class HorizonScanTest{

	private static final int SAMPLES = 25;


	@Test
	void aRiseAndASetBetweenTwoSamplesAreFound(){
		//the body peaks 0.001 rad above the horizon at 0.52 of the day, while both the surrounding samples are below it
		final DoubleUnaryOperator height = t -> 0.001 - 400. * (t - 0.52) * (t - 0.52);

		final double[] crossings = scan(height);

		final double half = StrictMath.sqrt(0.001 / 400.);
		Assertions.assertEquals(0.52 - half, crossings[0], 1.e-7);
		Assertions.assertEquals(0.52 + half, crossings[1], 1.e-7);
	}

	@Test
	void aSetAndARiseBetweenTwoSamplesAreFound(){
		//the body dips 0.001 rad below the horizon at 0.52 of the day, while both the surrounding samples are above it
		final DoubleUnaryOperator height = t -> -0.001 + 400. * (t - 0.52) * (t - 0.52);

		final double[] crossings = scan(height);

		final double half = StrictMath.sqrt(0.001 / 400.);
		Assertions.assertEquals(0.52 + half, crossings[0], 1.e-7);
		Assertions.assertEquals(0.52 - half, crossings[1], 1.e-7);
	}

	@Test
	void anExtremumOnTheSameSideOfTheHorizonIsNotACrossing(){
		final double[] below = scan(t -> -0.001 - 400. * (t - 0.52) * (t - 0.52));
		final double[] above = scan(t -> 0.001 + 400. * (t - 0.52) * (t - 0.52));

		Assertions.assertTrue(Double.isNaN(below[0]) && Double.isNaN(below[1]));
		Assertions.assertTrue(Double.isNaN(above[0]) && Double.isNaN(above[1]));
	}

	@Test
	void aRiseAndASetInTheFirstIntervalOfTheDayAreFoundWithTheSamplesBeyondTheEdge(){
		//the body peaks 0.001 rad above the horizon at 0.02 of the day (inside the first hour), the samples at 0 and 1 h are below it
		final DoubleUnaryOperator height = t -> 0.001 - 400. * (t - 0.02) * (t - 0.02);
		final int count = SAMPLES + 2;
		final double[] times = new double[count];
		final double[] heights = new double[count];
		for(int i = 0; i < count; i ++){
			times[i] = (i - 1) / 24.;
			heights[i] = height.applyAsDouble(times[i]);
		}

		final double[] crossings = HorizonScan.hiddenCrossings(times, heights, height, 1.e-10, 100, 0., 1.);
		final double half = StrictMath.sqrt(0.001 / 400.);
		Assertions.assertEquals(0.02 - half, crossings[0], 1.e-7);
		Assertions.assertEquals(0.02 + half, crossings[1], 1.e-7);

		//a crossing before the start of the day is not reported
		final double[] clipped = HorizonScan.hiddenCrossings(times, heights, height, 1.e-10, 100, 0.02, 1.);
		Assertions.assertTrue(Double.isNaN(clipped[0]));
		Assertions.assertEquals(0.02 + half, clipped[1], 1.e-7);
	}

	private static double[] scan(final DoubleUnaryOperator height){
		final double[] times = new double[SAMPLES];
		final double[] heights = new double[SAMPLES];
		for(int i = 0; i < SAMPLES; i ++){
			times[i] = i / 24.;
			heights[i] = height.applyAsDouble(times[i]);
		}
		return HorizonScan.hiddenCrossings(times, heights, height, 1.e-10, 100, Double.NEGATIVE_INFINITY,
			Double.POSITIVE_INFINITY);
	}

}

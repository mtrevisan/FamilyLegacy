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

import io.github.mtrevisan.ephemeris.helpers.IllinoisSolver;

import java.util.function.DoubleUnaryOperator;


/**
 * Finds the rise and the set that an hourly scan of the height of a body cannot see: at high latitudes the body can come
 * above the horizon and go below it again between two consecutive samples, so that the height has the same sign at both
 * and the bracketing of the crossings fails (the day would be reported as always day or always night).
 * <p>
 * The extremum is looked for around the samples that have a neighbour on both sides: to see a pair of crossings in the first or
 * last interval of a day the callers scan one sample beyond each edge of the day.
 */
final class HorizonScan{

	// Precision of the extremum of the height [day] (~0.001 s)
	private static final double EXTREMUM_ACCURACY = 1.e-8;
	private static final double INVERSE_GOLDEN_RATIO = (StrictMath.sqrt(5.) - 1.) / 2.;
	private static final int MAX_ITERATIONS = 100;


	private HorizonScan(){}


	/**
	 * Looks for the rise and the set that fall between two samples of the scan of a civil day: the samples are extended by one
	 * step before the start and one after the end of the day, then {@link #hiddenCrossings} is applied.
	 *
	 * @param times         the instants of the samples of the day, equally spaced from its start to its end [Julian Date]
	 * @param heights       the heights of the body at the samples, relative to the horizon [rad]
	 * @param height        the height of the body at a given instant, relative to the horizon [rad]
	 * @param step          the distance between the samples [day]
	 * @param accuracy      the precision of the crossings [day]
	 * @param maxIterations the maximum number of iterations of the solver
	 * @return the rise and the set, in this order: each one is Double.NaN if there is no such pair
	 */
	static double[] hiddenCrossingsOfDay(final double[] times, final double[] heights, final DoubleUnaryOperator height,
			final double step, final double accuracy, final int maxIterations){
		final int samples = times.length;
		final double from = times[0];
		final double to = times[samples - 1];
		final double[] extendedTimes = new double[samples + 2];
		final double[] extendedHeights = new double[samples + 2];
		System.arraycopy(times, 0, extendedTimes, 1, samples);
		System.arraycopy(heights, 0, extendedHeights, 1, samples);
		extendedTimes[0] = from - step;
		extendedHeights[0] = height.applyAsDouble(extendedTimes[0]);
		extendedTimes[samples + 1] = to + step;
		extendedHeights[samples + 1] = height.applyAsDouble(extendedTimes[samples + 1]);
		return hiddenCrossings(extendedTimes, extendedHeights, height, accuracy, maxIterations, from, to);
	}

	/**
	 * Looks for a rise and a set between the samples around a local extremum of the height whose neighbours are on the same
	 * side of the horizon, but the extremum is on the other one. The samples extend beyond the day (one before its start and one
	 * after its end, so that a pair of crossings in the first or last interval of the day has the neighbours it needs): a crossing
	 * outside {@code [from, to]} is discarded.
	 *
	 * @param times         the instants of the samples, equally spaced [Julian Date]
	 * @param heights       the heights of the body at the samples, relative to the horizon (the horizon is 0) [rad]
	 * @param height        the height of the body at a given instant, relative to the horizon [rad]
	 * @param accuracy      the precision of the crossings [day]
	 * @param maxIterations the maximum number of iterations of the solver
	 * @param from          the start of the day [Julian Date]
	 * @param to            the end of the day [Julian Date]
	 * @return the rise and the set, in this order: each one is Double.NaN if there is no such pair
	 */
	static double[] hiddenCrossings(final double[] times, final double[] heights, final DoubleUnaryOperator height,
			final double accuracy, final int maxIterations, final double from, final double to){
		final double[] crossings = hiddenCrossingsAnywhere(times, heights, height, accuracy, maxIterations);
		for(int i = 0; i < crossings.length; i ++)
			if(crossings[i] < from || crossings[i] > to)
				crossings[i] = Double.NaN;
		return crossings;
	}

	private static double[] hiddenCrossingsAnywhere(final double[] times, final double[] heights, final DoubleUnaryOperator height,
			final double accuracy, final int maxIterations){
		final double[] crossings = {Double.NaN, Double.NaN};
		for(int i = 1; i < times.length - 1; i ++){
			final double before = heights[i - 1];
			final double current = heights[i];
			final double after = heights[i + 1];
			final boolean maximum = (current >= before && current >= after && before <= 0. && after <= 0.);
			final boolean minimum = (current <= before && current <= after && before > 0. && after > 0.);
			if(!maximum && !minimum)
				continue;

			// the extremum of the height inside the two steps: golden section search of the maximum of +/- height
			final double sign = (maximum? 1.: -1.);
			double low = times[i - 1];
			double high = times[i + 1];
			//one of the two interior points is reused at every step, so the height is evaluated once per iteration
			double left = high - INVERSE_GOLDEN_RATIO * (high - low);
			double right = low + INVERSE_GOLDEN_RATIO * (high - low);
			double leftValue = sign * height.applyAsDouble(left);
			double rightValue = sign * height.applyAsDouble(right);
			for(int k = 0; k < MAX_ITERATIONS && high - low > EXTREMUM_ACCURACY; k ++){
				if(leftValue < rightValue){
					low = left;
					left = right;
					leftValue = rightValue;
					right = low + INVERSE_GOLDEN_RATIO * (high - low);
					rightValue = sign * height.applyAsDouble(right);
				}
				else{
					high = right;
					right = left;
					rightValue = leftValue;
					left = high - INVERSE_GOLDEN_RATIO * (high - low);
					leftValue = sign * height.applyAsDouble(left);
				}
			}
			final double extremumTime = (low + high) / 2.;
			final double extremum = height.applyAsDouble(extremumTime);
			if(maximum && extremum > 0.){
				crossings[0] = IllinoisSolver.solve(times[i - 1], extremumTime, accuracy, maxIterations, height);
				crossings[1] = IllinoisSolver.solve(extremumTime, times[i + 1], accuracy, maxIterations, height);
				return crossings;
			}
			if(minimum && extremum <= 0.){
				crossings[1] = IllinoisSolver.solve(times[i - 1], extremumTime, accuracy, maxIterations, height);
				crossings[0] = IllinoisSolver.solve(extremumTime, times[i + 1], accuracy, maxIterations, height);
				return crossings;
			}
		}
		return crossings;
	}

}

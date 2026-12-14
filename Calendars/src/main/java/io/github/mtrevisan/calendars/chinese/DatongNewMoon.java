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
package io.github.mtrevisan.calendars.chinese;


/**
 * The true new moon of the Shoushi system (1280), used without changes by the Datong calendar of the Ming (lunar years 1369-1644),
 * after Y. Li and C. Z. Zhang, "Chinese syzygy calculation established in the 13th century", Astronomy &amp; Astrophysics 332,
 * 1142 (1998), and Y. T. Liu, <i>The Datong calendar</i> (https://ytliu0.github.io/ChineseCalendar/MingCalendar.html), whose equation
 * D1 is used: the mean new moon plus the sum of the corrections of the Sun and of the Moon divided by the velocity of the Moon.
 * <p>
 * The times are days since midnight, in the apparent solar time of Beijing; as a Julian Date the day {@code D} (its Julian Day
 * Number) at {@code f} of the day is {@code D + f}, that is, the local Julian Date is {@code D + f - 0.5}.
 * </p>
 * <p>
 * <b>Open (keep until decided).</b> The new moons follow the Shoushi method (Li and Zhang 1998): the engine agrees with Liu's table on
 * 3409 of 3413 months (1369-1644, leap months included, see {@code LiuMingTableTest}). The four left (N1370 m2, N1378 m8, N1495 m7,
 * N1497 m10) are the conjunctions that Liu could not decide with the imperial calendars: the engine has the day of his equation D1,
 * the printed books and his table the other one. If a surviving calendar decides one of them, pin it in
 * {@code ChineseSinicaMingTableTest} and update {@code LiuMingTableTest}.
 * </p>
 */
final class DatongNewMoon{

	/** The tropical year of the Datong calendar [day] (Suishi). */
	private static final double YEAR = 365.2425;
	/** The synodic month [day] (Shuoshi). */
	private static final double MONTH = 29.530593;
	/** The anomalistic month [day] (Zhuanzhong). */
	private static final double ANOMALISTIC_MONTH = 27.5546;
	/** The xian per day: one xian is 0.082 day, 336 of them an anomalistic month. */
	private static final double XIAN_PER_DAY = 1. / 0.082;
	/** The winter solstice of 1280, the epoch: Julian Day Number of its day plus the fraction of day (Qiying 55.06, 14 December, Julian). */
	private static final double EPOCH_WINTER_SOLSTICE = 2_188_926. + 0.06;
	/** The mean new moon before it: the 23rd November 1280 (Julian) at 0.855 of the day (Runying 20.205 days before the epoch). */
	private static final double EPOCH_NEW_MOON = 2_188_905. + 0.855;
	/** Days from the perigee to the epoch (Zhuanying). */
	private static final double EPOCH_ANOMALY = 13.0205;
	private static final double SOLAR_AMPLITUDE_DAYS = 2.4014;
	/** The Julian Date offset between the day number and the local Julian Date (that begins at noon). */
	private static final double LOCAL_JD_OFFSET = 0.5;


	private DatongNewMoon(){}


	/**
	 * @param localJd a Julian Date, in the local time of the calendar
	 * @return the local Julian Date of the first true new moon after the given date
	 */
	static double nextAfter(final double localJd){
		int k = (int)StrictMath.floor((localJd + LOCAL_JD_OFFSET - EPOCH_NEW_MOON) / MONTH) - 1;
		double newMoon = trueNewMoon(k);
		while(newMoon - LOCAL_JD_OFFSET <= localJd){
			k ++;
			newMoon = trueNewMoon(k);
		}
		return newMoon - LOCAL_JD_OFFSET;
	}

	/** The true new moon number {@code k} (0 is the one of November 1280): day number plus fraction of day. */
	private static double trueNewMoon(final int k){
		final double mean = EPOCH_NEW_MOON + k * MONTH;
		final double solarTime = floorMod(mean - EPOCH_WINTER_SOLSTICE, YEAR);
		final double anomaly = floorMod(mean - EPOCH_WINTER_SOLSTICE + EPOCH_ANOMALY, ANOMALISTIC_MONTH);
		return mean + (solarCorrection(solarTime) + lunarCorrection(anomaly)) / (XIAN_PER_DAY * lunarVelocity(anomaly));
	}

	private static double floorMod(final double x, final double y){
		return x - y * StrictMath.floor(x / y);
	}

	/** The correction of the motion of the Sun T(t) [degree], t the days since the winter solstice. */
	private static double solarCorrection(final double t){
		final double quarter = 0.25 * YEAR - SOLAR_AMPLITUDE_DAYS;
		if(t < quarter)
			return solarFirst(t);
		if(t < 0.5 * YEAR)
			return solarSecond(0.5 * YEAR - t);
		if(t < 0.75 * YEAR + SOLAR_AMPLITUDE_DAYS)
			return -solarSecond(t - 0.5 * YEAR);
		return -solarFirst(YEAR - t);
	}

	private static double solarFirst(final double c){
		return 1.e-8 * (5_133_200. - (31. * c + 24_600.) * c) * c;
	}

	private static double solarSecond(final double c){
		return 1.e-8 * (4_870_600. - (27. * c + 22_100.) * c) * c;
	}

	/** The correction of the motion of the Moon S(t') [degree], t' the days since the perigee. */
	private static double lunarCorrection(final double t){
		if(t < 0.25 * ANOMALISTIC_MONTH)
			return -lunar(XIAN_PER_DAY * t);
		if(t < 0.5 * ANOMALISTIC_MONTH)
			return -lunar(XIAN_PER_DAY * (0.5 * ANOMALISTIC_MONTH - t));
		if(t < 0.75 * ANOMALISTIC_MONTH)
			return lunar(XIAN_PER_DAY * (t - 0.5 * ANOMALISTIC_MONTH));
		return lunar(XIAN_PER_DAY * (ANOMALISTIC_MONTH - t));
	}

	private static double lunar(final double d){
		return 1.e-8 * (11_110_000. - (325. * d + 28_100.) * d) * d;
	}

	/** The velocity of the Moon V(t') [degree per xian], t' the days since the perigee. */
	private static double lunarVelocity(final double t){
		final double half = 0.5 * ANOMALISTIC_MONTH;
		if(t < 6.6420)
			return 1.0962 + q(XIAN_PER_DAY * t);
		if(t < 7.0520){
			final double g = XIAN_PER_DAY * t;
			return 1.0962 + q(g) + 0.002 * (g - 81.);
		}
		if(t < half)
			return 1.0962 - q(XIAN_PER_DAY * (half - t) - 1.);
		if(t < 20.4193)
			return 1.0962 - q(XIAN_PER_DAY * (t - half));
		if(t < 20.8293){
			final double g = XIAN_PER_DAY * (t - half);
			return 1.0962 - q(g) - 0.002 * (g - 81.);
		}
		return 1.0962 + q(XIAN_PER_DAY * (ANOMALISTIC_MONTH - t) - 1.);
	}

	private static double q(final double g){
		return 0.11081575 - 0.0005815 * g - 0.00000975 * g * (g - 1.);
	}

}

/**
 * Copyright (c) 2023 Mauro Trevisan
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

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Locale;


/**
 * A collection of convenience methods for working with {@link String} objects.
 */
public final class StringHelper{

	private StringHelper(){}


	public static String degreeToHMSString(final double degree, final int precision){
		return sexagesimal(degree / JulianDate.DEGREES_PER_HOUR, precision, "h ", "m ", "s");
	}

	public static String degreeToDegMinSecString(final double degree, final int precision){
		return sexagesimal(degree, precision, "° ", "' ", "\"");
	}

	/**
	 * Formats a value as units, minutes and seconds. The total is rounded to the requested precision first, so that the
	 * seconds never show 60 (the carry goes to the minutes and the units), and the sign is kept even when the units are 0.
	 */
	@SuppressWarnings("NumericCastThatLosesPrecision")
	private static String sexagesimal(final double value, final int precision, final String unitSign, final String minuteSign,
			final String secondSign){
		final long scale = Math.round(Math.pow(10., Math.max(precision, 0)));
		final long minuteUnits = Math.round(JulianDate.MINUTES_PER_HOUR * scale);
		final long totalUnits = Math.round(Math.abs(value) * JulianDate.MINUTES_PER_HOUR * JulianDate.MINUTES_PER_HOUR * scale);
		final long secondUnits = totalUnits % minuteUnits;
		final long totalMinutes = totalUnits / minuteUnits;
		final long minute = totalMinutes % (long)JulianDate.MINUTES_PER_HOUR;
		final long unit = totalMinutes / (long)JulianDate.MINUTES_PER_HOUR;

		final DecimalFormat df = decimalFormat(precision);
		return (value < 0. && totalUnits > 0? "-": "") + unit + unitSign + minute + minuteSign + df.format((double)secondUnits / scale)
			+ secondSign;
	}

	public static DecimalFormat decimalFormat(final int precision){
		final DecimalFormat df = (DecimalFormat)NumberFormat.getNumberInstance(Locale.US);
		df.setGroupingUsed(false);
		df.setMaximumFractionDigits(precision);
		return df;
	}

}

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
package io.github.mtrevisan.familylegacy.colors;


/**
 * How far two colours are (CIE76 on CIELAB, D65: about 2 is the smallest difference that is seen, 10 or more tells two colours at a
 * glance, 20 or more tells them apart even small, as a legend swatch) and how well a text reads on a background (WCAG contrast ratio:
 * 4.5 is the minimum for normal text). Colours are {@code 0xRRGGBB}.
 */
public final class ColorMetrics{

	private static final double WHITE_X = 0.95047;
	private static final double WHITE_Z = 1.08883;


	private ColorMetrics(){}


	/** @return	The distance between the two colours, as the eye sees them (CIE76). */
	public static double distance(final int rgb1, final int rgb2){
		final double[] a = lab(rgb1);
		final double[] b = lab(rgb2);
		return Math.sqrt(Math.pow(a[0] - b[0], 2.) + Math.pow(a[1] - b[1], 2.) + Math.pow(a[2] - b[2], 2.));
	}

	/** @return	The distance between the two colours as seen with the deficiency. */
	public static double distance(final int rgb1, final int rgb2, final ColorVisionDeficiency deficiency){
		return distance(deficiency.simulate(rgb1), deficiency.simulate(rgb2));
	}

	/** @return	The contrast ratio of the two colours, from 1 (the same) to 21 (black on white). */
	public static double contrast(final int rgb1, final int rgb2){
		final double l1 = luminance(rgb1);
		final double l2 = luminance(rgb2);
		return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
	}

	/** @return	The relative luminance of the colour, from 0 to 1. */
	public static double luminance(final int rgb){
		return 0.2126 * toLinear((rgb >> 16) & 0xFF) + 0.7152 * toLinear((rgb >> 8) & 0xFF) + 0.0722 * toLinear(rgb & 0xFF);
	}

	static double toLinear(final int channel){
		final double value = channel / 255.;
		return (value <= 0.04045? value / 12.92: Math.pow((value + 0.055) / 1.055, 2.4));
	}

	static int fromLinear(final double linear){
		final double value = Math.clamp(linear, 0., 1.);
		final double encoded = (value <= 0.0031308? 12.92 * value: 1.055 * Math.pow(value, 1. / 2.4) - 0.055);
		return (int)Math.round(encoded * 255.);
	}

	private static double[] lab(final int rgb){
		final double r = toLinear((rgb >> 16) & 0xFF);
		final double g = toLinear((rgb >> 8) & 0xFF);
		final double b = toLinear(rgb & 0xFF);
		final double x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / WHITE_X;
		final double y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b;
		final double z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / WHITE_Z;
		final double fx = pivot(x);
		final double fy = pivot(y);
		final double fz = pivot(z);
		return new double[]{116. * fy - 16., 500. * (fx - fy), 200. * (fy - fz)};
	}

	private static double pivot(final double t){
		return (t > 0.008856? Math.cbrt(t): 7.787 * t + 16. / 116.);
	}

}

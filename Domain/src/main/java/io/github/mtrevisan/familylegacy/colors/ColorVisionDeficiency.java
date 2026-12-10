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
 * The three kinds of dichromacy (a colour of the three that the eye mixes is missing), as a simulation: what a colour looks like to
 * someone who has it. Used to check that the colours of a {@link ColorTheme} can be told apart, and to preview a theme.
 * <p>
 * The matrices are the ones of Machado, Oliveira and Fernandes (2009) for the full severity, applied to linear RGB.
 */
public enum ColorVisionDeficiency{

	/** No red cones: reds look dark and are confused with greens and browns. */
	PROTANOPIA(new double[][]{
		{0.152286, 1.052583, -0.204868},
		{0.114503, 0.786281, 0.099216},
		{-0.003882, -0.048116, 1.051998}}),
	/** No green cones: the most common one, the same confusion as the protanopia but without the dark reds. */
	DEUTERANOPIA(new double[][]{
		{0.367322, 0.860646, -0.227968},
		{0.280085, 0.672501, 0.047413},
		{-0.011820, 0.042940, 0.968881}}),
	/** No blue cones (rare): blues are confused with greens, yellows with violets. */
	TRITANOPIA(new double[][]{
		{1.255528, -0.076749, -0.178779},
		{-0.078411, 0.930809, 0.147602},
		{0.004733, 0.691367, 0.303900}});


	private final double[][] matrix;


	ColorVisionDeficiency(final double[][] matrix){
		this.matrix = matrix;
	}


	/**
	 * @param rgb	The colour as {@code 0xRRGGBB}.
	 * @return	The colour as seen with this deficiency, {@code 0xRRGGBB}.
	 */
	public int simulate(final int rgb){
		final double[] linear = {ColorMetrics.toLinear((rgb >> 16) & 0xFF), ColorMetrics.toLinear((rgb >> 8) & 0xFF),
			ColorMetrics.toLinear(rgb & 0xFF)};
		final int[] out = new int[3];
		for(int row = 0; row < 3; row ++)
			out[row] = ColorMetrics.fromLinear(matrix[row][0] * linear[0] + matrix[row][1] * linear[1] + matrix[row][2] * linear[2]);
		return (out[0] << 16) | (out[1] << 8) | out[2];
	}

}

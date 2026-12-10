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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;


/**
 * The few colours of the report renderers (PDF, Word, HTML, ePub, site). They are blues and greys that carry no meaning (nothing is
 * told by a colour alone), so they are not roles of the palette; this test keeps them readable, also for the people who see colours
 * differently. The values are the ones in the renderers: change both.
 */
class ReportColorsTest{

	private static final int WHITE = 0xFFFFFF;
	private static final int DARK_PAGE = 0x16181D;
	private static final double READABLE = ColorChecks.READABLE;

	/** The colours of text on a white page: PDF, Word, HTML, ePub, site (light). */
	private static final Map<String, Integer> TEXT = Map.of(
		"heading", 0x1F3864,
		"minor heading", 0x404040,
		"muted", 0x595959,
		"link of the site", 0x1F3864,
		"link of Word", 0x0563C1);


	@Test
	void theTextIsReadableOnThePage(){
		for(final Map.Entry<String, Integer> entry : TEXT.entrySet())
			Assertions.assertTrue(ColorMetrics.contrast(entry.getValue(), WHITE) >= READABLE, entry.getKey());
		//the site in dark mode
		Assertions.assertTrue(ColorMetrics.contrast(0x9DB7EE, DARK_PAGE) >= READABLE, "link in dark mode");
		Assertions.assertTrue(ColorMetrics.contrast(0xA8A8A8, DARK_PAGE) >= READABLE, "muted in dark mode");
	}

	@Test
	void theHighlightStandsOutAndKeepsTheTextReadableForEveryone(){
		final int highlight = 0xFFF176;
		Assertions.assertTrue(ColorMetrics.contrast(highlight, 0x000000) >= READABLE);
		Assertions.assertTrue(ColorMetrics.contrast(highlight, 0x222222) >= READABLE);
		for(final ColorVisionDeficiency deficiency : ColorVisionDeficiency.values())
			Assertions.assertTrue(ColorMetrics.distance(WHITE, highlight, deficiency) >= ColorChecks.APART - 0.5, deficiency.name());
	}

	@Test
	void theHeadingIsToldFromTheBodyTextByMoreThanTheColour(){
		//a heading is also bigger and bold: the colour is only a help, but it still differs for every kind of vision
		for(final ColorVisionDeficiency deficiency : ColorVisionDeficiency.values())
			Assertions.assertTrue(ColorMetrics.distance(0x1F3864, 0x222222, deficiency) >= ColorChecks.APART, deficiency.name());
	}

}

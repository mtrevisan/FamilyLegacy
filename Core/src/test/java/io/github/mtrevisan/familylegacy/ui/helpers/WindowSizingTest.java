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
package io.github.mtrevisan.familylegacy.ui.helpers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.Dimension;
import java.awt.Rectangle;


/** A window is never larger than the usable part of the screen, nor out of it; a saved place that is off every screen is not used. */
class WindowSizingTest{

	private static final Rectangle SCREEN = new Rectangle(0, 0, 1280, 720);


	@Test
	void aWindowThatFitsIsLeftAsItIs(){
		final Rectangle window = new Rectangle(100, 80, 800, 500);

		Assertions.assertEquals(window, WindowSizing.fitted(window, SCREEN));
	}

	@Test
	void aWindowLargerThanTheScreenIsShrunkAndBroughtBack(){
		final Rectangle fitted = WindowSizing.fitted(new Rectangle(300, 200, 1200, 740), SCREEN);

		Assertions.assertTrue(fitted.width <= SCREEN.width && fitted.height < SCREEN.height);
		Assertions.assertTrue(SCREEN.contains(fitted));
	}

	@Test
	void aWindowOutsideTheScreenIsBroughtInside(){
		final Rectangle fitted = WindowSizing.fitted(new Rectangle(-500, 900, 600, 400), SCREEN);

		Assertions.assertTrue(SCREEN.contains(fitted));
	}

	@Test
	void theMinimumSizeIsNeverLargerThanTheWindow(){
		Assertions.assertEquals(new Dimension(360, 260), WindowSizing.minimumSize(new Dimension(900, 600), SCREEN));
		Assertions.assertEquals(new Dimension(300, 200), WindowSizing.minimumSize(new Dimension(300, 200), SCREEN));
	}

	@Test
	void aSavedPlaceOffEveryScreenIsNotUsed(){
		final Rectangle[] screens = {SCREEN, new Rectangle(1280, 0, 1920, 1080)};

		Assertions.assertTrue(WindowSizing.isOnAScreen(new Rectangle(1500, 100, 800, 600), screens));
		Assertions.assertFalse(WindowSizing.isOnAScreen(new Rectangle(4000, 100, 800, 600), screens));
		//only a sliver of it on a screen cannot be grabbed
		Assertions.assertFalse(WindowSizing.isOnAScreen(new Rectangle(-790, 100, 800, 600), screens));
	}

}

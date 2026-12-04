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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.UIManager;
import java.awt.Color;


/** A colour of a light palette is the same in the light theme and turns into a dark one, of the same hue, in the dark theme. */
class ThemedColorTest{

	private Color panel;


	@BeforeEach
	void rememberThePanel(){
		panel = UIManager.getColor("Panel.background");
	}

	@AfterEach
	void putThePanelBack(){
		UIManager.put("Panel.background", panel);
		ThemeColors.refresh();
	}

	private static void theme(final boolean dark){
		UIManager.put("Panel.background", new Color(dark? 0x2B2B2B: 0xEEEEEE));
		ThemeColors.refresh();
	}


	@Test
	void inTheLightThemeTheColourIsAsItWasMade(){
		theme(false);
		final Color color = ThemedColor.of(248, 246, 240, 200);

		Assertions.assertEquals(0xC8F8F6F0, color.getRGB());
		Assertions.assertEquals(248, color.getRed());
		Assertions.assertEquals(200, color.getAlpha());
	}

	@Test
	void inTheDarkThemeALightBackgroundBecomesDarkAndDarkTextBecomesLight(){
		theme(true);
		final Color background = ThemedColor.of(248, 246, 240);
		final Color text = ThemedColor.of(50, 40, 30);

		Assertions.assertTrue(ThemeColors.luminance(background) < 0.35);
		Assertions.assertTrue(ThemeColors.luminance(text) > 0.65);
	}

	@Test
	void theMidTonesStayWhereTheyAreAndTheAlphaIsKept(){
		theme(true);
		final Color blue = ThemedColor.of(70, 120, 190, 128);
		final double luminance = ThemeColors.luminance(blue);

		Assertions.assertTrue(luminance > 0.3 && luminance < 0.7);
		Assertions.assertEquals(128, blue.getAlpha());
		//still blue
		Assertions.assertTrue(blue.getBlue() > blue.getRed());
	}

	@Test
	void aGreyStaysGrey(){
		theme(true);
		final Color grey = ThemedColor.of(230, 230, 230);

		Assertions.assertEquals(grey.getRed(), grey.getGreen());
		Assertions.assertEquals(grey.getGreen(), grey.getBlue());
	}

}

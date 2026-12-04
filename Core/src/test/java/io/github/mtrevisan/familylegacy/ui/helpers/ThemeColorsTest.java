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


/** The colours that the code chooses read on both a light and a dark background. */
class ThemeColorsTest{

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


	@Test
	void theThemeIsDarkWhenThePanelsAre(){
		UIManager.put("Panel.background", new Color(0x2B2B2B));
		ThemeColors.refresh();
		Assertions.assertTrue(ThemeColors.isDark());

		UIManager.put("Panel.background", new Color(0xEEEEEE));
		ThemeColors.refresh();
		Assertions.assertFalse(ThemeColors.isDark());
	}

	@Test
	void theStateColoursAreLighterInTheDarkThemeThanInTheLightOne(){
		UIManager.put("Panel.background", new Color(0xEEEEEE));
		ThemeColors.refresh();
		final double lightError = ThemeColors.luminance(ThemeColors.error());
		final double lightOk = ThemeColors.luminance(ThemeColors.ok());
		UIManager.put("Panel.background", new Color(0x2B2B2B));
		ThemeColors.refresh();

		Assertions.assertTrue(ThemeColors.luminance(ThemeColors.error()) > lightError);
		Assertions.assertTrue(ThemeColors.luminance(ThemeColors.ok()) > lightOk);
	}

	@Test
	void aColourIsWrittenAsHtmlWithSixDigits(){
		Assertions.assertEquals("#1a7f1a", ThemeColors.hex(new Color(0x1A7F1A)));
		Assertions.assertEquals("#000005", ThemeColors.hex(new Color(5)));
	}

}

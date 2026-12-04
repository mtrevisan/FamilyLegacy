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
package io.github.mtrevisan.familylegacy.ui.preferences;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The operating system is dark if what it prints says so; if it prints nothing or something else, it is not. */
class SystemThemeTest{

	@Test
	void windowsIsDarkWhenAppsUseLightThemeIsZero(){
		final String dark = "\r\nHKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize\r\n"
			+ "    AppsUseLightTheme    REG_DWORD    0x0\r\n\r\n";
		final String light = dark.replace("0x0", "0x1");

		Assertions.assertTrue(SystemTheme.isWindowsDark(dark));
		Assertions.assertFalse(SystemTheme.isWindowsDark(light));
		Assertions.assertFalse(SystemTheme.isWindowsDark(""));
		Assertions.assertFalse(SystemTheme.isWindowsDark(null));
	}

	@Test
	void macIsDarkWhenTheInterfaceStyleIsDark(){
		Assertions.assertTrue(SystemTheme.isMacDark("Dark\n"));
		Assertions.assertFalse(SystemTheme.isMacDark(""));
		Assertions.assertFalse(SystemTheme.isMacDark(null));
	}

	@Test
	void gnomeIsDarkWhenTheColorSchemePrefersDark(){
		Assertions.assertTrue(SystemTheme.isGnomeDark("'prefer-dark'\n"));
		Assertions.assertFalse(SystemTheme.isGnomeDark("'default'\n"));
		Assertions.assertFalse(SystemTheme.isGnomeDark(null));
	}

	@Test
	void theModeIsReadFromItsNameAndTheSystemOneIsTheDefault(){
		Assertions.assertEquals(ThemeMode.DARK, ThemeMode.fromName("dark"));
		Assertions.assertEquals(ThemeMode.LIGHT, ThemeMode.fromName(" LIGHT "));
		Assertions.assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("nonsense"));
		Assertions.assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName(null));
	}

}

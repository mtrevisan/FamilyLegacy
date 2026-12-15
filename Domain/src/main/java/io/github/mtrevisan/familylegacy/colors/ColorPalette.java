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

import java.util.Objects;


/**
 * The {@link ColorTheme} in use: what the screens, the reports and the files that are written ask for the colour of a
 * {@link ColorRole}. It is chosen when the application starts (the views take their colours when they are built) and the writers of
 * files ask for it each time they write.
 */
public final class ColorPalette{

	private static volatile ColorTheme current = ColorTheme.STANDARD;


	private ColorPalette(){}


	public static ColorTheme current(){
		return current;
	}

	public static void use(final ColorTheme theme){
		current = Objects.requireNonNull(theme, "theme");
	}

	/** @return	The colour of the role for a light background, {@code 0xRRGGBB}. */
	public static int rgb(final ColorRole role){
		return current.rgb(role, false);
	}

	/** @return	The colour of the role, {@code 0xRRGGBB}. */
	public static int rgb(final ColorRole role, final boolean dark){
		return current.rgb(role, dark);
	}

	/** @return	The colour of the role for a light background as it is written in HTML, SVG and CSS ({@code #rrggbb}). */
	public static String hex(final ColorRole role){
		return hex(rgb(role));
	}

	/** @return	The colour as it is written in HTML, SVG and CSS ({@code #rrggbb}). */
	public static String hex(final int rgb){
		return String.format(java.util.Locale.ROOT, "#%06x", rgb & 0xFFFFFF);
	}

	/** @return	The colour of a free label, see {@link ColorTheme#categorical(int)}. */
	public static int categorical(final int index){
		return current.categorical(index);
	}

}

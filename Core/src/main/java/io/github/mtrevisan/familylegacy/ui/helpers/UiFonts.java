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


import javax.swing.UIManager;
import java.awt.Font;


/**
 * The one place where the font of the painted parts of the interface (panels, boxes, charts) is chosen: the font of the look and
 * feel (so installed font packs and the platform choice are followed), or the logical {@link Font#DIALOG} font if there is none.
 */
public final class UiFonts{

	private UiFonts(){}


	/**
	 * The look and feel font, derived to the given style and size.
	 *
	 * @param style	One of the {@link Font} style constants.
	 * @param size	The point size.
	 * @return	The font.
	 */
	public static Font of(final int style, final float size){
		final Font base = UIManager.getFont("Label.font");
		return (base != null
			? base.deriveFont(style, size)
			: new Font(Font.DIALOG, style, Math.round(size)));
	}

	/**
	 * A fixed-width font of the given size.
	 *
	 * @param size	The point size.
	 * @return	The font.
	 */
	public static Font monospaced(final float size){
		return new Font(Font.MONOSPACED, Font.PLAIN, Math.round(size));
	}

}

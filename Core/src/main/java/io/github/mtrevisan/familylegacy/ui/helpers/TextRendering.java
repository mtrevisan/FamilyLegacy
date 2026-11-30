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

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.util.Map;


/**
 * Makes the text that is drawn by hand ({@code drawString}) look as the text that Swing paints for its components.
 * <p>
 * A plain {@link Graphics2D} has no text smoothing, so the text is jagged; Swing smooths its own text with the setting of the desktop
 * (ClearType on Windows).
 */
public final class TextRendering{

	private TextRendering(){}


	/**
	 * Smooths the text of the graphics as the desktop does (ClearType, ...), or with the plain anti-aliasing if the desktop says
	 * nothing.
	 *
	 * @param g	The graphics to draw the text with, to be disposed by the caller (hints are set on it).
	 * @return	The same graphics.
	 */
	public static Graphics2D apply(final Graphics2D g){
		final Map<?, ?> desktopHints = (Map<?, ?>)Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
		if(desktopHints != null)
			g.addRenderingHints(desktopHints);
		else
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		return g;
	}

	/**
	 * Smooths the text with the gray anti-aliasing: for the images with a transparent background, where the colored fringes of
	 * ClearType would stay.
	 *
	 * @param g	The graphics to draw the text with.
	 * @return	The same graphics.
	 */
	public static Graphics2D applyGray(final Graphics2D g){
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_GASP);
		return g;
	}

}

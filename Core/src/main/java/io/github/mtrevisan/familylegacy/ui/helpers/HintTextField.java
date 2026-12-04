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

import org.apache.commons.lang3.StringUtils;

import javax.swing.JTextField;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;


/**
 * A text field that says what to do while it is empty, as a grey text that is drawn (and never part of the text): <em>(right-click to
 * set)</em> for the references, that are picked with the right button of the mouse.
 */
public class HintTextField extends JTextField{

	private String hint = StringUtils.EMPTY;


	public HintTextField(final int columns){
		super(columns);
	}

	public HintTextField(final String text, final int columns){
		super(text, columns);
	}


	/** @param hint	What the field says while it is empty (nothing if blank). */
	public void setHint(final String hint){
		this.hint = StringUtils.defaultString(hint);

		repaint();
	}

	/** @return	What the field says while it is empty. */
	public String getHint(){
		return hint;
	}


	@Override
	protected void paintComponent(final Graphics g){
		super.paintComponent(g);

		if(hint.isEmpty() || !getText().isEmpty())
			return;

		//the grey of the placeholder of the other reference fields (TextField.inactiveForeground is almost black on some look and feels)
		final Color color = UIManager.getColor("Label.disabledForeground");
		final Graphics2D g2 = (Graphics2D)g.create();
		try{
			//same text rendering of the text of the field (a bare drawString is not anti-aliased, so the hint looked jagged)
			TextRendering.apply(g2);

			g2.setColor(color != null? color: ThemeColors.muted());
			g2.setFont(getFont());
			final Insets insets = getInsets();
			final FontMetrics fm = g2.getFontMetrics();
			final int baseline = insets.top + (getHeight() - insets.top - insets.bottom + fm.getAscent() - fm.getDescent()) / 2;
			g2.drawString(hint, insets.left, baseline);
		}
		finally{
			g2.dispose();
		}
	}

}

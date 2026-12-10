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
package io.github.mtrevisan.familylegacy.ui.components.projections.dossier;

import io.github.mtrevisan.familylegacy.dossier.ProofStatus;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;


/**
 * The mark of the proof status of an entry: a shape with a sign in it, besides the colour, so that the status can be told also by who
 * does not see the colours well. Proven is a square with a tick, supported a disc, conflicting evidence a triangle with an exclamation
 * mark, disproven a square with a cross.
 */
final class ProofStatusIcon implements Icon{

	static final int SIZE = 12;

	private final ProofStatus status;


	ProofStatusIcon(final ProofStatus status){
		this.status = status;
	}


	@Override
	public void paintIcon(final Component c, final Graphics g, final int x, final int y){
		final Graphics2D g2 = (Graphics2D)g.create();
		try{
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			final Color color = ProofStatusColors.of(status);
			g2.setColor(color);
			switch(status){
				case PROVEN, DISPROVEN -> g2.fillRoundRect(x, y, SIZE, SIZE, 2, 2);
				case SUPPORTED -> g2.fillOval(x, y, SIZE, SIZE);
				case CONFLICTING -> g2.fill(new Polygon(new int[]{x + SIZE / 2, x + SIZE, x}, new int[]{y, y + SIZE, y + SIZE}, 3));
			}

			g2.setColor(Color.WHITE);
			g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			switch(status){
				case PROVEN -> {
					g2.drawLine(x + 3, y + 6, x + 5, y + 8);
					g2.drawLine(x + 5, y + 8, x + 9, y + 3);
				}
				case DISPROVEN -> {
					g2.drawLine(x + 3, y + 3, x + 9, y + 9);
					g2.drawLine(x + 9, y + 3, x + 3, y + 9);
				}
				case CONFLICTING -> {
					g2.drawLine(x + SIZE / 2, y + 5, x + SIZE / 2, y + 8);
					g2.drawLine(x + SIZE / 2, y + 10, x + SIZE / 2, y + 10);
				}
				case SUPPORTED -> g2.fillOval(x + 4, y + 4, 4, 4);
			}
		}
		finally{
			g2.dispose();
		}
	}

	@Override
	public int getIconWidth(){
		return SIZE;
	}

	@Override
	public int getIconHeight(){
		return SIZE;
	}

}

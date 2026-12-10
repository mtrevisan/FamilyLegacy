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
package io.github.mtrevisan.familylegacy.ui.components;

import io.github.mtrevisan.familylegacy.io.model.readers.ResearchQuestionReader;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;

import javax.swing.JLabel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;


/**
 * A JLabel that draws a status icon based on the current status.
 * Can be overridden by subclasses for custom drawing.
 */
class StatusIconLabel extends JLabel{

	private String status = ResearchQuestionReader.ENUM_STATUS_OPEN;


	public void setStatus(final String status){
		this.status = (status != null? status: ResearchQuestionReader.ENUM_STATUS_OPEN);
	}


	@Override
	protected void paintComponent(final Graphics g){
		super.paintComponent(g);

		final Graphics2D g2 = (Graphics2D)g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		final int size = Math.min(getWidth(), getHeight());
		final int x = (getWidth() - size) >> 1;
		final int y = (getHeight() - size) >> 1;

		// Delegate to status-specific drawing
		drawStatusIcon(g2, x, y, size);

		g2.dispose();
	}

	/**
	 * Draws the status icon. Can be overridden by subclasses to customize appearance.
	 *
	 * @param g2	the Graphics2D context
	 * @param x	the x coordinate of the icon
	 * @param y	the y coordinate of the icon
	 * @param size	the size of the icon (width = height)
	 */
	protected void drawStatusIcon(final Graphics2D g2, final int x, final int y, final int size){
		final int margin = size / 6;
		final int drawSize = size - 2 * margin;
		final int drawX = x + margin;
		final int drawY = y + margin;

		switch(status){
			case ResearchQuestionReader.ENUM_STATUS_OPEN -> {
				// Red circle
				g2.setColor(ThemeColors.error());
				g2.fillOval(drawX, drawY, drawSize, drawSize);
				g2.setColor(ThemedColor.of(Color.BLACK));
				g2.drawOval(drawX, drawY, drawSize, drawSize);
			}
			case ResearchQuestionReader.ENUM_STATUS_ON_HOLD -> {
				// Orange/yellow circle
				g2.setColor(ThemeColors.warning());
				g2.fillOval(drawX, drawY, drawSize, drawSize);
				g2.setColor(ThemedColor.of(Color.BLACK));
				g2.drawOval(drawX, drawY, drawSize, drawSize);
				// Small horizontal line inside (pause icon)
				g2.setColor(ThemedColor.of(Color.WHITE));
				final int lineWidth = drawSize >> 2;
				final int lineHeight = drawSize >> 1;
				final int lineX = drawX + ((drawSize - lineWidth) >> 1);
				final int lineY = drawY + ((drawSize - lineHeight) >> 1);
				g2.fillRect(lineX, lineY, lineWidth, lineHeight);
			}
			case ResearchQuestionReader.ENUM_STATUS_RESOLVED -> {
				// Green square
				g2.setColor(ThemeColors.ok());
				g2.fillRect(drawX, drawY, drawSize, drawSize);
				g2.setColor(ThemedColor.of(Color.BLACK));
				g2.drawRect(drawX, drawY, drawSize, drawSize);
				// White checkmark inside
				g2.setColor(ThemedColor.of(Color.WHITE));
				g2.setStroke(new BasicStroke(2.f));
				final int cx = drawX + (drawSize >> 1);
				final int cy = drawY + (drawSize >> 1);
				g2.drawLine(cx - (drawSize >> 2), cy,
					cx - (drawSize >> 3), cy + (drawSize >> 2));
				g2.drawLine(cx - (drawSize >> 3), cy + (drawSize >> 2),
					cx + drawSize / 3, cy - (drawSize >> 2));
			}
			case ResearchQuestionReader.ENUM_STATUS_ABANDONED -> {
				// White square with red X
				g2.setColor(ThemedColor.of(Color.WHITE));
				g2.fillRect(drawX, drawY, drawSize, drawSize);
				g2.setColor(ThemedColor.of(Color.BLACK));
				g2.drawRect(drawX, drawY, drawSize, drawSize);
				// Red X
				g2.setColor(ThemeColors.error());
				g2.setStroke(new BasicStroke(2.5f));
				int marginCross = drawSize >> 2;
				g2.drawLine(drawX + marginCross, drawY + marginCross,
					drawX + drawSize - marginCross, drawY + drawSize - marginCross);
				g2.drawLine(drawX + drawSize - marginCross, drawY + marginCross,
					drawX + marginCross, drawY + drawSize - marginCross);
			}
			default -> {
				// Gray circle for unknown
				g2.setColor(ThemedColor.of(Color.GRAY));
				g2.fillOval(drawX, drawY, drawSize, drawSize);
				g2.setColor(ThemedColor.of(Color.BLACK));
				g2.drawOval(drawX, drawY, drawSize, drawSize);
			}
		}
	}

}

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

import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;


/**
 * The clickable bar on top of a collapsible section of a dossier: a triangle (right when collapsed, down when expanded) and the
 * title; it highlights under the mouse.
 */
final class DossierSectionHeader extends JPanel{

	private final JLabel title;
	private final ArrowIndicator arrowIndicator = new ArrowIndicator();
	private final Runnable onClickAction;
	private MouseAdapter forwarder;


	/**
	 * @param text	The title of the section.
	 * @param onClick	What to do when the bar is clicked (toggle the section).
	 */
	DossierSectionHeader(final String text, final Runnable onClick){
		super(new MigLayout("ins 6 10 6 10,fillx", "[]4[grow]", "[]"));

		this.onClickAction = onClick;

		setBackground(DossierStyle.HEADER_BACKGROUND);
		setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, DossierStyle.HEADER_BORDER));
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

		title = new JLabel(text);
		title.setFont(DossierStyle.HEADER_FONT);
		title.setForeground(DossierStyle.HEADER_TEXT);

		add(arrowIndicator);
		add(title, "growx");

		addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				onClick.run();
			}

			@Override
			public void mouseEntered(final MouseEvent e){
				setBackground(DossierStyle.HEADER_BACKGROUND_HOVER);
			}

			@Override
			public void mouseExited(final MouseEvent e){
				setBackground(DossierStyle.HEADER_BACKGROUND);
			}
		});
	}


	void setExpanded(final boolean expanded){
		arrowIndicator.setExpanded(expanded);
	}

	void setTitleToolTip(final String text){
		title.setToolTipText(text);
		//a label with a tooltip has its own mouse listener (the tooltip manager), so the events no longer reach the header: forward them
		if(forwarder == null){
			forwarder = new MouseAdapter(){
				@Override
				public void mouseClicked(final MouseEvent e){
					onClickAction.run();
				}
			};
			title.addMouseListener(forwarder);
		}
	}


	/**
	 * Small triangle indicator shown next to a section title.
	 * <p>
	 * The triangle is drawn with {@link java.awt.geom.Path2D} rather than with a Unicode geometric-shape glyph, because those
	 * characters are not present in every platform font and would render as replacement boxes on some systems (including Tahoma on
	 * certain Windows configurations).
	 * </p>
	 */
	private static final class ArrowIndicator extends JComponent{

		/** Side of the triangle, in pixels. */
		private static final int SIZE = 8;
		/** Vertical padding used to center the triangle in the header. */
		private static final int PADDING_Y = 4;

		private boolean expanded;


		ArrowIndicator(){
			setOpaque(false);
			setPreferredSize(new Dimension(SIZE, SIZE + 2 * PADDING_Y));
		}

		void setExpanded(final boolean expanded){
			if(this.expanded != expanded){
				this.expanded = expanded;

				repaint();
			}
		}

		@Override
		protected void paintComponent(final Graphics g){
			if(!(g instanceof Graphics2D g2))
				return;
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			final int x = Math.max(0, (getWidth() - SIZE) / 2);
			final int y = Math.max(0, (getHeight() - SIZE) / 2);

			final Path2D.Double path = new Path2D.Double();
			if(expanded){
				//downward triangle
				path.moveTo(x, y);
				path.lineTo(x + SIZE, y);
				path.lineTo(x + SIZE / 2., y + SIZE);
			}
			else{
				//rightward triangle
				path.moveTo(x, y);
				path.lineTo(x, y + SIZE);
				path.lineTo(x + SIZE, y + SIZE / 2.);
			}
			path.closePath();

			g2.setColor(DossierStyle.HEADER_TEXT);
			g2.fill(path);
		}

	}

}

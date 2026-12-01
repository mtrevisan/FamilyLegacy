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
package io.github.mtrevisan.familylegacy.ui.components.markdown;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;


/**
 * A grid of cells to choose the size of a table: moving the mouse over it (or the arrows) marks the cells from the first one to the one
 * under the pointer, and the label says how many rows and columns they are; a click (or Enter) chooses, Esc closes it (and nothing else).
 */
public final class TableSizePicker extends JPanel{

	/** The size of the grid. */
	static final int MAX_ROWS = 8;
	static final int MAX_COLUMNS = 8;
	private static final int CELL = 18;
	private static final int GAP = 3;
	private static final int MARGIN = 8;
	private static final int LABEL_HEIGHT = 22;
	private static final int INITIAL = 3;

	private final BiConsumer<Integer, Integer> onChosen;
	private final JPopupMenu popup;
	private int rows = INITIAL;
	private int columns = INITIAL;


	TableSizePicker(final JPopupMenu popup, final BiConsumer<Integer, Integer> onChosen){
		this.popup = popup;
		this.onChosen = onChosen;

		setFocusable(true);
		setPreferredSize(new Dimension(2 * MARGIN + MAX_COLUMNS * (CELL + GAP) - GAP,
			2 * MARGIN + MAX_ROWS * (CELL + GAP) - GAP + LABEL_HEIGHT));

		final MouseAdapter mouse = new MouseAdapter(){
			@Override
			public void mouseMoved(final MouseEvent e){
				mark(e.getX(), e.getY());
			}

			@Override
			public void mouseClicked(final MouseEvent e){
				mark(e.getX(), e.getY());
				choose();
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);

		bind(KeyEvent.VK_LEFT, () -> step(0, -1));
		bind(KeyEvent.VK_RIGHT, () -> step(0, 1));
		bind(KeyEvent.VK_UP, () -> step(-1, 0));
		bind(KeyEvent.VK_DOWN, () -> step(1, 0));
		bind(KeyEvent.VK_ENTER, this::choose);
		//(Esc closes the picker, and the editor that holds it stays: the key is taken here)
		bind(KeyEvent.VK_ESCAPE, () -> popup.setVisible(false));
	}


	/**
	 * Shows the picker under a component.
	 *
	 * @param invoker	The component the picker is shown under (the button of the toolbar).
	 * @param onChosen	What to do with the size chosen: the number of rows (the headers are one) and of columns.
	 */
	public static void show(final JComponent invoker, final BiConsumer<Integer, Integer> onChosen){
		final JPopupMenu popup = new JPopupMenu();
		final TableSizePicker picker = new TableSizePicker(popup, onChosen);
		popup.add(picker);
		popup.show(invoker, 0, invoker.getHeight());
		picker.requestFocusInWindow();
	}


	int getRows(){
		return rows;
	}

	int getColumns(){
		return columns;
	}

	/** Marks the cells up to the one at a point of the grid. */
	void mark(final int x, final int y){
		final int column = Math.max(1, Math.min(MAX_COLUMNS, (x - MARGIN) / (CELL + GAP) + 1));
		final int row = Math.max(1, Math.min(MAX_ROWS, (y - MARGIN) / (CELL + GAP) + 1));
		select(row, column);
	}

	void step(final int rowStep, final int columnStep){
		select(rows + rowStep, columns + columnStep);
	}

	void choose(){
		popup.setVisible(false);
		onChosen.accept(rows, columns);
	}

	private void select(final int row, final int column){
		final int newRows = Math.max(1, Math.min(MAX_ROWS, row));
		final int newColumns = Math.max(1, Math.min(MAX_COLUMNS, column));
		if(newRows != rows || newColumns != columns){
			rows = newRows;
			columns = newColumns;
			repaint();
		}
	}

	private void bind(final int keyCode, final Runnable action){
		final Object name = "table." + keyCode;
		getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(keyCode, 0), name);
		getActionMap().put(name, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				action.run();
			}
		});
	}


	@Override
	protected void paintComponent(final Graphics graphics){
		super.paintComponent(graphics);

		final Graphics2D g = (Graphics2D)graphics.create();
		try{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			final Color base = getForeground();
			final Color accent = javax.swing.UIManager.getColor("Component.focusColor") != null?
				javax.swing.UIManager.getColor("Component.focusColor"): new Color(0x3875D7);
			for(int row = 1; row <= MAX_ROWS; row ++)
				for(int column = 1; column <= MAX_COLUMNS; column ++){
					final int x = MARGIN + (column - 1) * (CELL + GAP);
					final int y = MARGIN + (row - 1) * (CELL + GAP);
					final boolean marked = (row <= rows && column <= columns);
					g.setColor(marked? new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 90): new Color(0, 0, 0, 0));
					g.fillRect(x, y, CELL, CELL);
					g.setColor(marked? accent: new Color(base.getRed(), base.getGreen(), base.getBlue(), 110));
					g.drawRect(x, y, CELL, CELL);
				}

			final String label = rows + " × " + columns;
			final FontMetrics metrics = g.getFontMetrics();
			g.setColor(base);
			g.drawString(label, (getWidth() - metrics.stringWidth(label)) / 2,
				getHeight() - MARGIN / 2 - (LABEL_HEIGHT - metrics.getAscent()) / 2);
		}
		finally{
			g.dispose();
		}
	}

}

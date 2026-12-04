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
package io.github.mtrevisan.familylegacy.ui.tools.sources;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.reports.PedigreeCompleteness;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.IntConsumer;


/**
 * The pedigree as a matrix: a row for each generation, the positions of the generation (the Ahnentafel numbers) from the father's side
 * to the mother's, each cell as wide as the positions of the last generation that stand under it, so that the parents are above their
 * parents. A cell is coloured by how well the person is proven, and also tells it with a sign (the colour alone is not enough); a
 * missing parent is dashed, a person met again (pedigree collapse) is hatched.
 * <p>
 * A click selects a cell, a double-click asks to open it (the person, or the child of a missing parent). The panel only draws what it is
 * given.
 */
final class PedigreeMatrixPanel extends JPanel implements Scrollable{

	/** The sign that says the level, where the colour is not seen. */
	static String sign(final PedigreeCompleteness.Level level){
		return switch(level){
			case SOLID -> "++";
			case CITED -> "+";
			case UNDOCUMENTED -> "?";
			case CONFLICT -> "!";
			case MISSING -> "–";
			case NONE -> StringUtils.EMPTY;
		};
	}

	/** The colour that fills a cell of the level, {@code null} for none. */
	static Color fill(final PedigreeCompleteness.Level level){
		final Color background = ThemeColors.row();
		return switch(level){
			case SOLID -> blend(ThemeColors.ok(), background, 0.55f);
			case CITED -> blend(ThemeColors.ok(), background, 0.22f);
			case UNDOCUMENTED -> blend(ThemeColors.warning(), background, 0.5f);
			case CONFLICT -> blend(ThemeColors.error(), background, 0.5f);
			case MISSING -> ThemeColors.missing();
			case NONE -> null;
		};
	}

	private static Color blend(final Color color, final Color background, final float share){
		return new Color(
			Math.round(color.getRed() * share + background.getRed() * (1.f - share)),
			Math.round(color.getGreen() * share + background.getGreen() * (1.f - share)),
			Math.round(color.getBlue() * share + background.getBlue() * (1.f - share)));
	}

	static String levelLabel(final PedigreeCompleteness.Level level){
		return I18N.t("text.pedigree_completeness.level." + level.name().toLowerCase(Locale.ROOT));
	}


	private static final int GUTTER = 120;
	private static final int ROW_HEIGHT = 72;
	private static final int MARGIN = 4;
	/** The narrowest a column of the last generation can be drawn, in pixels. */
	private static final int MIN_COLUMN = 16;
	/** A cell this wide has room for the name written across; a narrower one has it written upwards. */
	private static final int WIDE_CELL = 64;
	private static final int SIGN_ROOM = 16;
	private static final float[] DASH = {4.f, 3.f};


	private final Function<FLEFRecord, String> describer;

	private PedigreeCompleteness pedigree;
	private int selected;


	/**
	 * @param describer	Gives the text that names a person.
	 * @param onOpen	What to do when a position is double-clicked, given its number.
	 * @param onSelect	What to do when a position is clicked, given its number.
	 */
	PedigreeMatrixPanel(final Function<FLEFRecord, String> describer, final IntConsumer onOpen, final IntConsumer onSelect){
		this.describer = describer;

		setOpaque(true);
		setBackground(ThemeColors.row());
		ToolTipManager.sharedInstance().registerComponent(this);

		addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(!SwingUtilities.isLeftMouseButton(e))
					return;

				final int number = numberAt(e.getX(), e.getY());
				if(number == 0)
					return;

				select(number);
				onSelect.accept(number);
				if(e.getClickCount() == 2)
					onOpen.accept(number);
			}
		});
		addMouseMotionListener(new MouseAdapter(){
			@Override
			public void mouseMoved(final MouseEvent e){
				final int number = numberAt(e.getX(), e.getY());
				setCursor(number != 0? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR): Cursor.getDefaultCursor());
			}
		});
	}


	/** Shows a pedigree ({@code null} for none), with no selected position. */
	void setPedigree(final PedigreeCompleteness pedigree){
		this.pedigree = pedigree;
		selected = 0;
		revalidate();
		repaint();
	}

	/** Selects a position (0 for none). */
	void select(final int number){
		selected = number;
		repaint();
	}

	int selectedNumber(){
		return selected;
	}


	@Override
	public void updateUI(){
		super.updateUI();
		setBackground(ThemeColors.row());
	}

	@Override
	public Dimension getPreferredSize(){
		if(pedigree == null)
			return new Dimension(GUTTER + 2 * MARGIN + MIN_COLUMN, ROW_HEIGHT);

		return new Dimension(GUTTER + 2 * MARGIN + leaves() * MIN_COLUMN, pedigree.generations().size() * ROW_HEIGHT + 2 * MARGIN);
	}

	private int leaves(){
		return 1 << (pedigree.generations().size() - 1);
	}

	/** @return	The rectangle of a position, in the coordinates of the panel. */
	Rectangle bounds(final int number){
		final int row = 31 - Integer.numberOfLeadingZeros(number);
		final int index = number - (1 << row);
		final int depth = pedigree.generations().size() - 1;
		final int span = 1 << (depth - row);
		final double column = (double)(getWidth() - GUTTER - 2 * MARGIN) / leaves();
		final int x1 = GUTTER + MARGIN + (int)Math.round(index * span * column);
		final int x2 = GUTTER + MARGIN + (int)Math.round((index + 1) * span * column);
		return new Rectangle(x1 + 1, MARGIN + row * ROW_HEIGHT + 1, Math.max(1, x2 - x1 - 2), ROW_HEIGHT - 2);
	}

	/** @return	The number of the position at the point, 0 if there is none (or the position is not expected). */
	int numberAt(final int x, final int y){
		if(pedigree == null)
			return 0;

		final int row = (y - MARGIN) / ROW_HEIGHT;
		if(y < MARGIN || row >= pedigree.generations().size())
			return 0;

		for(final PedigreeCompleteness.Cell cell : pedigree.generations().get(row).cells())
			if(cell.level() != PedigreeCompleteness.Level.NONE && bounds(cell.number()).contains(x, y))
				return cell.number();
		return 0;
	}

	@Override
	public String getToolTipText(final MouseEvent e){
		final int number = numberAt(e.getX(), e.getY());
		if(number == 0)
			return null;

		final PedigreeCompleteness.Cell cell = pedigree.cell(number);
		final List<String> paragraphs = new ArrayList<>(5);
		final int generation = 31 - Integer.numberOfLeadingZeros(number);
		if(cell.isKnown())
			paragraphs.add(describe(cell.person()));
		else
			paragraphs.add(missingText(cell));
		paragraphs.add(I18N.tf("text.pedigree_completeness.tip.position", number, generation) + StringUtils.LF
			+ levelLabel(cell.level()) + (cell.weight() > 0? StringUtils.SPACE + I18N.tf("text.pedigree_completeness.tip.weight", cell.weight()): StringUtils.EMPTY));
		if(cell.isRepeated())
			paragraphs.add(I18N.tf("text.pedigree_completeness.tip.repeated", cell.repeatOf()));
		paragraphs.add(I18N.t("text.pedigree_completeness.tip.open"));
		return GUIHelper.tooltipHtml(paragraphs.toArray(new String[0]));
	}

	/** @return	"Father of X" or "Mother of X", for the position of a parent that is not known. */
	String missingText(final PedigreeCompleteness.Cell cell){
		return I18N.tf(cell.isFatherSide()? "text.pedigree_completeness.father_of": "text.pedigree_completeness.mother_of",
			(cell.child() != null? describe(cell.child()): StringUtils.EMPTY));
	}

	private String describe(final FLEFRecord record){
		return StringUtils.normalizeSpace(describer.apply(record));
	}


	@Override
	protected void paintComponent(final Graphics graphics){
		super.paintComponent(graphics);
		if(pedigree == null)
			return;

		final Graphics2D g = (Graphics2D)graphics.create();
		try{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

			for(final PedigreeCompleteness.Generation generation : pedigree.generations()){
				paintGutter(g, generation);
				for(final PedigreeCompleteness.Cell cell : generation.cells())
					if(cell.level() != PedigreeCompleteness.Level.NONE)
						paintCell(g, cell);
			}
		}
		finally{
			g.dispose();
		}
	}

	private void paintGutter(final Graphics2D g, final PedigreeCompleteness.Generation generation){
		final int top = MARGIN + generation.index() * ROW_HEIGHT;
		g.setColor(ThemeColors.text());
		final FontMetrics metrics = g.getFontMetrics();
		final String title = (generation.index() == 0
			? I18N.t("text.pedigree_completeness.generation.root")
			: I18N.tf("text.pedigree_completeness.generation", generation.index()));
		g.drawString(title, MARGIN + 2, top + ROW_HEIGHT / 2 - 2);

		g.setColor(ThemeColors.muted());
		final String known = (generation.index() == 0
			? StringUtils.EMPTY
			: I18N.tf("text.pedigree_completeness.generation.known", generation.known(), generation.positions(),
				String.format(Locale.ROOT, "%.0f%%", generation.knownPercentage())));
		g.drawString(known, MARGIN + 2, top + ROW_HEIGHT / 2 - 2 + metrics.getHeight());
	}

	private void paintCell(final Graphics2D g, final PedigreeCompleteness.Cell cell){
		final Rectangle box = bounds(cell.number());
		final PedigreeCompleteness.Level level = cell.level();

		final Color fill = fill(level);
		if(fill != null){
			g.setColor(fill);
			g.fillRect(box.x, box.y, box.width, box.height);
		}
		if(cell.isRepeated())
			hatch(g, box);

		final boolean isSelected = (cell.number() == selected);
		if(level == PedigreeCompleteness.Level.MISSING && !isSelected){
			g.setColor(ThemeColors.muted());
			g.setStroke(new BasicStroke(1.f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.f, DASH, 0.f));
		}
		else{
			g.setColor(isSelected? ThemeColors.link(): ThemeColors.border());
			g.setStroke(new BasicStroke(isSelected? 2.f: 1.f));
		}
		g.drawRect(box.x, box.y, box.width - 1, box.height - 1);
		g.setStroke(new BasicStroke(1.f));

		final Graphics2D clipped = (Graphics2D)g.create();
		try{
			clipped.clipRect(box.x + 1, box.y + 1, box.width - 2, box.height - 2);
			clipped.setColor(ThemeColors.text());
			writeCell(clipped, cell, box);
		}
		finally{
			clipped.dispose();
		}
	}

	/** A person met again is crossed by diagonal lines. */
	private static void hatch(final Graphics2D g, final Rectangle box){
		final Graphics2D hatched = (Graphics2D)g.create();
		try{
			hatched.clipRect(box.x, box.y, box.width, box.height);
			final Color text = ThemeColors.text();
			hatched.setColor(new Color(text.getRed(), text.getGreen(), text.getBlue(), 60));
			for(int offset = -box.height; offset < box.width; offset += 7)
				hatched.drawLine(box.x + offset, box.y + box.height, box.x + offset + box.height, box.y);
		}
		finally{
			hatched.dispose();
		}
	}

	private void writeCell(final Graphics2D g, final PedigreeCompleteness.Cell cell, final Rectangle box){
		final Font plain = g.getFont();
		final Font bold = plain.deriveFont(Font.BOLD);
		final String sign = sign(cell.level());

		if(box.width >= WIDE_CELL){
			//across: the sign, the position and the name below
			g.setFont(bold);
			final FontMetrics boldMetrics = g.getFontMetrics();
			g.drawString(sign, box.x + (box.width - boldMetrics.stringWidth(sign)) / 2, box.y + boldMetrics.getAscent() + 2);

			g.setFont(plain);
			final FontMetrics metrics = g.getFontMetrics();
			String number = "#" + cell.number();
			if(cell.isRepeated())
				number += " = #" + cell.repeatOf();
			int y = box.y + SIGN_ROOM + metrics.getAscent();
			g.drawString(number, box.x + 3, y);

			final String text = (cell.isKnown()? describe(cell.person()): missingText(cell));
			for(final String line : wrap(text, metrics, box.width - 6, (box.y + box.height - y) / metrics.getHeight())){
				y += metrics.getHeight();
				g.drawString(line, box.x + 3, y);
			}
		}
		else if(box.width >= 4){
			//upwards: the sign at the top, the name from the bottom (when the cell is wide enough for a line of text)
			g.setFont(bold);
			final FontMetrics boldMetrics = g.getFontMetrics();
			g.drawString(sign, box.x + Math.max(1, (box.width - boldMetrics.stringWidth(sign)) / 2), box.y + boldMetrics.getAscent() + 2);

			g.setFont(plain);
			final FontMetrics metrics = g.getFontMetrics();
			if(box.width < metrics.getHeight() - 1)
				return;

			final String text = "#" + cell.number() + (cell.isKnown()? " " + describe(cell.person()): StringUtils.EMPTY);
			final int room = box.height - SIGN_ROOM - 6;
			final String fitted = fit(text, metrics, room);
			final int x = box.x + (box.width + metrics.getAscent() - metrics.getDescent()) / 2;
			g.rotate(-Math.PI / 2., x, box.y + box.height - 3);
			g.drawString(fitted, x, box.y + box.height - 3);
		}
	}

	/** Cuts the text into at most {@code maxLines} lines that fit the width, the last one ending in an ellipsis if text is left over. */
	private static List<String> wrap(final String text, final FontMetrics metrics, final int width, final int maxLines){
		final List<String> lines = new ArrayList<>(Math.max(maxLines, 0));
		if(maxLines <= 0)
			return lines;

		final String[] words = StringUtils.split(text, ' ');
		final StringBuilder line = new StringBuilder();
		int index = 0;
		while(index < words.length && lines.size() < maxLines){
			final String candidate = (line.isEmpty()? words[index]: line + " " + words[index]);
			if(metrics.stringWidth(candidate) <= width || line.isEmpty()){
				line.setLength(0);
				line.append(candidate);
				index ++;
			}
			else{
				lines.add(line.toString());
				line.setLength(0);
			}
		}
		if(!line.isEmpty() && lines.size() < maxLines)
			lines.add(line.toString());

		final boolean cut = (index < words.length);
		for(int i = 0; i < lines.size(); i ++)
			lines.set(i, fit(lines.get(i) + (cut && i == lines.size() - 1? " " + StringUtils.join(words, ' ', index, words.length): StringUtils.EMPTY),
				metrics, width));
		return lines;
	}

	/** @return	The text as it is if it fits, else cut with an ellipsis. */
	private static String fit(final String text, final FontMetrics metrics, final int width){
		if(metrics.stringWidth(text) <= width)
			return text;

		final String ellipsis = "…";
		final int room = width - metrics.stringWidth(ellipsis);
		int end = text.length();
		while(end > 0 && metrics.stringWidth(text.substring(0, end)) > room)
			end --;
		return text.substring(0, end).stripTrailing() + ellipsis;
	}


	/* ======================================================================
	 *                          Scrollable
	 * ====================================================================== */

	@Override
	public Dimension getPreferredScrollableViewportSize(){
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(final Rectangle visibleRect, final int orientation, final int direction){
		return (orientation == SwingConstants.VERTICAL? ROW_HEIGHT / 4: MIN_COLUMN);
	}

	@Override
	public int getScrollableBlockIncrement(final Rectangle visibleRect, final int orientation, final int direction){
		return (orientation == SwingConstants.VERTICAL? visibleRect.height: visibleRect.width);
	}

	/** The panel fills the width of the window when there is room, and scrolls when the columns would be too narrow. */
	@Override
	public boolean getScrollableTracksViewportWidth(){
		return (getParent() instanceof JViewport viewport && viewport.getWidth() > getPreferredSize().width);
	}

	@Override
	public boolean getScrollableTracksViewportHeight(){
		return (getParent() instanceof JViewport viewport && viewport.getHeight() > getPreferredSize().height);
	}

}

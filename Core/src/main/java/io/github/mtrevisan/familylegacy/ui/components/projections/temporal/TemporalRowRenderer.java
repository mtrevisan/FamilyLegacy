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
package io.github.mtrevisan.familylegacy.ui.components.projections.temporal;

import io.github.mtrevisan.familylegacy.colors.ColorMetrics;
import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.temporal.TemporalEntry;
import io.github.mtrevisan.familylegacy.temporal.TemporalProjectionLayout;
import io.github.mtrevisan.familylegacy.temporal.TemporalRow;
import io.github.mtrevisan.familylegacy.temporal.TemporalTrackType;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import org.apache.commons.lang3.StringUtils;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Locale;
import java.util.Map;


/**
 * Draws a single row of the temporal timelines: the row header
 * (label column) and all the track entries.
 * <p>
 * Entries are drawn only when they intersect the visible window; the
 * intersection test is delegated to
 * {@link TemporalAxis#spanToRect(TemporalSpan, int, int)}, which returns
 * {@code null} for out‑of‑range spans.
 */
public final class TemporalRowRenderer{

	/** Background of the row header area. */
	public static final Color COLOR_HEADER_BACKGROUND = ThemedColor.of(244, 240, 232);

	/** Background of a selected row's header. */
	public static final Color COLOR_HEADER_SELECTED = ThemedColor.of(230, 218, 196);

	/** Border between two row headers. */
	public static final Color COLOR_HEADER_BORDER = ThemedColor.of(214, 208, 196);

	/** Color of the row label text. */
	public static final Color COLOR_LABEL = ThemedColor.of(50, 40, 30);

	/** Base color for the {@link TemporalTrackType#LIFESPAN} track: the bar of a life. */
	public static final Color COLOR_LIFESPAN = ThemedColor.of(ColorPalette.rgb(ColorRole.TRACK_LIFESPAN));

	/** Base color for the {@link TemporalTrackType#EVENT} track. */
	public static final Color COLOR_EVENT = ThemedColor.of(ColorPalette.rgb(ColorRole.TRACK_EVENT));

	/** Base color for the {@link TemporalTrackType#ATTRIBUTE} track. */
	public static final Color COLOR_ATTRIBUTE = ThemedColor.of(ColorPalette.rgb(ColorRole.TRACK_ATTRIBUTE));

	/** Base color for the {@link TemporalTrackType#CONTEXT} track. */
	public static final Color COLOR_CONTEXT = ThemedColor.of(ColorPalette.rgb(ColorRole.TRACK_CONTEXT));

	/** Background of a selected row in the content area (behind the entries). */
	public static final Color COLOR_CONTENT_SELECTED = ThemedColor.of(238, 230, 214);

	/** Font for the row labels. */
	private static final Font FONT_LABEL = new Font("Tahoma", Font.PLAIN, 13);


	private static final int LABEL_PADDING = 6;
	/** The narrowest bar that has the role written in it. */
	private static final int MIN_ROLE_WIDTH = 14;
	private static final String TRUNCATION_SUFFIX = I18N.t("dialog.ellipsis");


	private TemporalRowRenderer(){
	}


	/**
	 * Draws only the row header (label column).
	 */
	public static void drawRowHeader(final Graphics2D g, final TemporalRow row,
		final TemporalProjectionLayout.RowLayout rowLayout, final Rectangle headerBounds,
		final boolean selected){
		if(g == null || row == null || rowLayout == null || headerBounds == null)
			return;
		drawHeader(g, row, headerBounds, rowLayout.y(), rowLayout.height(), selected);
	}

	/**
	 * Draws only the entry bars of a row.
	 */
	public static void drawRowTracks(final Graphics2D g, final TemporalRow row,
		final TemporalProjectionLayout.RowLayout rowLayout, final TemporalAxis axis,
		final Rectangle contentBounds, final boolean selected){
		if(g == null || row == null || rowLayout == null || axis == null || contentBounds == null)
			return;
		if(row.collapsed())
			return;
		drawTracks(g, row, rowLayout, axis, contentBounds, selected);
	}

	/**
	 * Draws the selection background of a row across the whole temporal
	 * content area. Must be called before {@link #drawRowTracks}, so that the
	 * entries are drawn on top of the selection.
	 *
	 * @param g             the graphics context
	 * @param rowLayout     the row layout
	 * @param contentBounds the rectangle of the temporal content
	 * @param selected      whether the row is currently selected
	 */
	public static void drawRowSelectionBackground(final Graphics2D g,
		final TemporalProjectionLayout.RowLayout rowLayout, final Rectangle contentBounds,
		final boolean selected){
		if(!selected || g == null || rowLayout == null || contentBounds == null)
			return;
		g.setColor(COLOR_CONTENT_SELECTED);
		g.fillRect(contentBounds.x, contentBounds.y + rowLayout.y(),
			contentBounds.width, rowLayout.height());
	}


	/* ======================================================================
	 *                          Header
	 * ====================================================================== */

	private static void drawHeader(final Graphics2D g, final TemporalRow row,
		final Rectangle headerBounds, final int screenY, final int rowHeight, final boolean selected){
		// Background
		g.setColor(selected? COLOR_HEADER_SELECTED: COLOR_HEADER_BACKGROUND);
		g.fillRect(headerBounds.x, screenY, headerBounds.width, rowHeight);

		// Top border
		g.setColor(COLOR_HEADER_BORDER);
		g.setStroke(new BasicStroke(1f));
		g.drawLine(headerBounds.x, screenY, headerBounds.x + headerBounds.width - 1, screenY);

		// Label
		final Font originalFont = g.getFont();
		try{
			g.setFont(FONT_LABEL);
			g.setColor(COLOR_LABEL);
			final FontMetrics fm = g.getFontMetrics();
			final String rawLabel = row.entity().displayLabel();
			final String label = truncate(g, rawLabel, headerBounds.width - 2 * LABEL_PADDING);
			final int labelY = screenY + fm.getAscent() + (rowHeight - fm.getHeight()) / 2;
			g.drawString(label, headerBounds.x + LABEL_PADDING, labelY);
		}
		finally{
			g.setFont(originalFont);
		}
	}

	private static String truncate(final Graphics2D g, final String text, final int maxWidth){
		if(text == null)
			return StringUtils.EMPTY;

		final FontMetrics fm = g.getFontMetrics();
		if(fm.stringWidth(text) <= maxWidth)
			return text;

		final int suffixWidth = fm.stringWidth(TRUNCATION_SUFFIX);
		int end = text.length();
		while(end > 0 && fm.stringWidth(text.substring(0, end)) + suffixWidth > maxWidth)
			end --;
		return (end > 0? text.substring(0, end) + TRUNCATION_SUFFIX: TRUNCATION_SUFFIX);
	}


	/* ======================================================================
	 *                          Tracks
	 * ====================================================================== */

	private static void drawTracks(final Graphics2D g, final TemporalRow row,
		final TemporalProjectionLayout.RowLayout rowLayout, final TemporalAxis axis,
		final Rectangle contentBounds, final boolean selected){
		for(final Map.Entry<TemporalTrackType, TemporalProjectionLayout.TrackLayout> trackEntry
			: rowLayout.tracks().entrySet()){
			final TemporalTrackType trackType = trackEntry.getKey();
			final TemporalProjectionLayout.TrackLayout trackLayout = trackEntry.getValue();
			final Color baseColor = colorForTrack(trackType);

			for(final TemporalEntry entry : trackLayout.entryLane().keySet()){
				final int entryY = contentBounds.y + trackLayout.entryY(entry);
				final Rectangle rect = axis.spanToRect(entry.span(), entryY,
					TemporalProjectionLayout.ENTRY_HEIGHT);
				if(rect == null)
					continue;
				rect.x += contentBounds.x;
				//a membership is colored by its role
				final Color color = (trackType == TemporalTrackType.MEMBERSHIP? TemporalRoleColors.of(entry.role()): baseColor);
				TemporalSpanRenderer.drawSpan(g, rect, entry.span(), color, selected, entry.hasNegativeEvidence());
					if(trackType == TemporalTrackType.MEMBERSHIP)
						drawRoleName(g, rect, entry.role(), color);
			}
		}
	}


	/**
	 * Writes the role in its bar (the whole word if it fits, else its initial): the colour of a role is one of 12, so it cannot be the only
	 * sign of the role (two roles can share it, and some people tell few colours apart).
	 */
	private static void drawRoleName(final Graphics2D g, final Rectangle rect, final String role, final Color color){
		if(StringUtils.isBlank(role) || rect.width < MIN_ROLE_WIDTH)
			return;

		final Graphics2D g2 = (Graphics2D)g.create();
		try{
			g2.setFont(g2.getFont().deriveFont(Font.BOLD, Math.max(8.f, rect.height - 5.f)));
			final FontMetrics fm = g2.getFontMetrics();
			String text = role.strip();
			final int available = rect.width - 6;
			if(fm.stringWidth(text) > available)
				text = text.substring(0, text.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
			if(fm.stringWidth(text) > available)
				return;

			final int rgb = color.getRGB() & 0xFFFFFF;
			g2.setColor(ColorMetrics.contrast(rgb, 0x000000) >= ColorMetrics.contrast(rgb, 0xFFFFFF)? Color.BLACK: Color.WHITE);
			g2.clipRect(rect.x, rect.y, rect.width, rect.height);
			g2.drawString(text, rect.x + 3, rect.y + ((rect.height - fm.getHeight()) >> 1) + fm.getAscent());
		}
		finally{
			g2.dispose();
		}
	}


	/* ======================================================================
	 *                          Track palette
	 * ====================================================================== */

	/**
	 * Returns the base color for entries of the given track type.
	 *
	 * @param type the track type (must not be {@code null})
	 * @return the base color
	 */
	public static Color colorForTrack(final TemporalTrackType type){
		return switch(type){
			case LIFESPAN -> COLOR_LIFESPAN;
			case EVENT -> COLOR_EVENT;
			case ATTRIBUTE -> COLOR_ATTRIBUTE;
			case CONTEXT -> COLOR_CONTEXT;
			case MEMBERSHIP -> TemporalRoleColors.NO_ROLE;
		};
	}

}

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
package io.github.mtrevisan.familylegacy.temporal;

import io.github.mtrevisan.familylegacy.colors.ColorMetrics;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;


/**
 * A {@link TemporalProjectionModel} as a list of drawing primitives (lines, rectangles and texts, in pixels, the origin at the top left):
 * the same rows, tracks, bars and background bands that the temporal timelines show on the screen, laid out by
 * {@link TemporalProjectionLayout}, on a fixed axis that goes from the start to the end of the model.
 * <p>
 * It knows nothing of the format it is written in: {@link TemporalSvgWriter} writes it as SVG, and the PDF writer of the application draws it
 * on a page.
 * </p>
 */
public final class TemporalDrawing{

	private static final long UNIX_EPOCH_JDN = 2_440_588L;
	/** The width of a drawing when none is asked for. */
	public static final int DEFAULT_WIDTH = 1200;
	private static final int MIN_WIDTH = 480;
	private static final int RIGHT_MARGIN = 24;
	private static final int AXIS_HEIGHT = 34;
	private static final int BOTTOM_MARGIN = 16;
	private static final int MIN_TICK_SPACING = 64;
	private static final int[] TICK_STEPS = {1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500, 1000, 2000, 5000};
	private static final int BAND_LABEL_LINES = 3;
	private static final double CHAR_WIDTH = 0.55;

	private static final String COLOR_BAND_HISTORIC = "#d2b48c";
	private static final String COLOR_BAND_CULTURAL = "#aabedc";
	private static final String COLOR_HEADER = "#f4f0e8";
	private static final String COLOR_BORDER = "#d6d0c4";
	private static final String COLOR_TEXT = "#32281e";
	private static final String COLOR_GRID = "#e4e0d8";
	private static final String COLOR_BAND_TEXT = "#6e6450";
	private static final String COLOR_WHITE = "#ffffff";
	private static final String COLOR_BLACK = "#000000";
	/** The narrowest bar that has the role of a membership written in it. */
	private static final double MIN_ROLE_WIDTH = 14.;


	/** What a drawing is made of; the colors are {@code #rrggbb}. */
	public sealed interface Shape permits Line, Rect, Text, Group{}

	/** A straight line. */
	public record Line(double x1, double y1, double x2, double y2, String stroke) implements Shape{}

	/**
	 * A rectangle.
	 *
	 * @param fillOpacity	From 0 to 1.
	 * @param stroke	The color of the outline, {@code null} for none.
	 * @param dashed	Whether the outline is dashed.
	 */
	public record Rect(double x, double y, double width, double height, double radius, String fill, double fillOpacity, String stroke,
			boolean dashed) implements Shape{}

	/**
	 * A text, its baseline at {@code y}.
	 *
	 * @param middle	Whether {@code x} is the middle of the text and not its start.
	 */
	public record Text(double x, double y, int size, String fill, boolean italic, boolean middle, String text) implements Shape{}

	/** Shapes that go together, with the tooltip of the whole. */
	public record Group(String title, List<Shape> shapes) implements Shape{}

	/**
	 * @param width	The width in pixels.
	 * @param height	The height in pixels.
	 * @param shapes	What is drawn, from the back to the front.
	 */
	public record Drawing(int width, int height, List<Shape> shapes){

		public Drawing{
			shapes = List.copyOf(shapes);
		}

	}


	private TemporalDrawing(){}


	/**
	 * @param model	The model to draw.
	 * @param width	The width of the drawing in pixels (at least 480).
	 * @return	The drawing: with no shapes if the model is empty.
	 */
	public static Drawing of(final TemporalProjectionModel model, final int width){
		final int totalWidth = Math.max(MIN_WIDTH, width);
		final TemporalProjectionLayout layout = new TemporalProjectionLayout();
		layout.compute(model);

		final int headerWidth = TemporalProjectionLayout.ROW_HEADER_WIDTH;
		final int contentWidth = totalWidth - headerWidth - RIGHT_MARGIN;
		final int contentHeight = layout.totalHeight();
		final int totalHeight = AXIS_HEIGHT + Math.max(contentHeight, 20) + BOTTOM_MARGIN;

		final List<Shape> shapes = new ArrayList<>();
		if(model == null || model.isEmpty() || !model.hasDomain())
			return new Drawing(totalWidth, totalHeight, shapes);

		final long domainStart = model.domainStart().jdn();
		final long domainEnd = Math.max(model.domainEnd().jdn(), domainStart + 1);
		//a little room at both sides, so that the first and the last bars are not on the edge
		final long padding = Math.max(30L, (domainEnd - domainStart) / 50L);
		final Axis axis = new Axis(domainStart - padding, domainEnd + padding, headerWidth, contentWidth);

		drawGrid(shapes, axis, contentHeight);
		drawBands(shapes, model.bands(), axis, contentHeight);
		for(final TemporalProjectionLayout.RowLayout rowLayout : layout.rows()){
			final TemporalRow row = model.findRow(rowLayout.entity());
			if(row != null)
				drawRow(shapes, row, rowLayout, axis, headerWidth);
		}
		drawAxis(shapes, axis);
		return new Drawing(totalWidth, totalHeight, shapes);
	}


	/* ======================================================================
	 *                          Drawing
	 * ====================================================================== */

	private static void drawGrid(final List<Shape> shapes, final Axis axis, final int contentHeight){
		final int step = tickStep(axis);
		for(int year = firstTick(axis, step); jdnOfYear(year) <= axis.end; year += step){
			final double x = axis.x(jdnOfYear(year));
			if(x < axis.left)
				continue;

			shapes.add(new Line(x, AXIS_HEIGHT, x, AXIS_HEIGHT + contentHeight, COLOR_GRID));
		}
	}

	private static void drawAxis(final List<Shape> shapes, final Axis axis){
		shapes.add(new Line(axis.left, AXIS_HEIGHT, axis.left + axis.width, AXIS_HEIGHT, COLOR_TEXT));
		//the dates of every calendar are put on the same line: the proleptic Gregorian one
		shapes.add(new Text(axis.left + 2, AXIS_HEIGHT - 22, 9, COLOR_TEXT, true, false, I18N.t("label.axis.calendar")));
		final int step = tickStep(axis);
		for(int year = firstTick(axis, step); jdnOfYear(year) <= axis.end; year += step){
			final double x = axis.x(jdnOfYear(year));
			if(x < axis.left)
				continue;

			shapes.add(new Line(x, AXIS_HEIGHT - 5, x, AXIS_HEIGHT, COLOR_TEXT));
			shapes.add(new Text(x, AXIS_HEIGHT - 9, 11, COLOR_TEXT, false, true, String.valueOf(year)));
		}
	}

	private static void drawBands(final List<Shape> shapes, final List<TemporalContextBand> bands, final Axis axis, final int contentHeight){
		int index = 0;
		for(final TemporalContextBand band : bands){
			final double x1 = axis.x(band.span().minJdn());
			final double x2 = axis.x(Lifetime.lastDay(band.span()));
			final double width = Math.max(x2 - x1, 2);
			final boolean historic = (band.entity().type() != TemporalEntityType.CULTURAL_NORM);
			final String label = (band.label().isEmpty()? band.kind(): band.label());

			final List<Shape> parts = new ArrayList<>(2);
			parts.add(new Rect(x1, AXIS_HEIGHT, width, Math.max(contentHeight, 20), 0, (historic? COLOR_BAND_HISTORIC: COLOR_BAND_CULTURAL),
				0.25, COLOR_BORDER, false));
			if(!label.isEmpty() && width >= 24)
				parts.add(new Text(x1 + 3, AXIS_HEIGHT + 11 + (index % BAND_LABEL_LINES) * 11, 10, COLOR_BAND_TEXT, true, false,
					fit(label, width - 6, 10)));
			shapes.add(new Group(label + " (" + band.span() + ")", parts));
			index ++;
		}
	}

	private static void drawRow(final List<Shape> shapes, final TemporalRow row, final TemporalProjectionLayout.RowLayout rowLayout,
			final Axis axis, final int headerWidth){
		final int top = AXIS_HEIGHT + rowLayout.y();
		shapes.add(new Rect(0, top, headerWidth, rowLayout.height(), 0, COLOR_HEADER, 1, COLOR_BORDER, false));
		shapes.add(new Text(6, top + rowLayout.height() / 2 + 5, 13, COLOR_TEXT, false, false,
			fit(row.entity().displayLabel(), headerWidth - 12, 13)));

		for(final Map.Entry<TemporalTrackType, TemporalProjectionLayout.TrackLayout> trackEntry : rowLayout.tracks().entrySet()){
			final TemporalTrackType type = trackEntry.getKey();
			final TemporalProjectionLayout.TrackLayout track = trackEntry.getValue();
			for(final TemporalEntry entry : track.entryLane().keySet())
				drawEntry(shapes, entry, type, AXIS_HEIGHT + track.entryY(entry), axis);
		}
	}

	private static void drawEntry(final List<Shape> shapes, final TemporalEntry entry, final TemporalTrackType type, final int y,
			final Axis axis){
		final TemporalSpan span = entry.span();
		final double x1 = axis.x(span.minJdn());
		final double x2 = axis.x(Lifetime.lastDay(span));
		//a day or a month is a few pixels wide: it has to be seen
		final double width = Math.max(x2 - x1, span.isPoint()? 6: 3);
		final String label = (entry.label().isEmpty()? entry.type(): entry.label());
		final boolean approximate = span.isApproximate();

		final boolean hasRole = (type == TemporalTrackType.MEMBERSHIP && entry.role() != null && !entry.role().isBlank());
		final int fillRgb = (hasRole? ColorPalette.categorical(roleIndex(entry.role())): ColorPalette.rgb(roleOf(type)));
		final String fill = ColorPalette.hex(fillRgb);

		final List<Shape> parts = new ArrayList<>(3);
		parts.add(new Rect(x1, y, width, TemporalProjectionLayout.ENTRY_HEIGHT, 2, fill, (approximate? 0.55: 1),
			(approximate? fill: null), approximate));
		if(hasRole && width > MIN_ROLE_WIDTH){
			//the role is written in its bar (the colour is one of 12: it cannot be the only sign of the role)
			final String ink = (ColorMetrics.contrast(fillRgb, 0x000000) >= ColorMetrics.contrast(fillRgb, 0xFFFFFF)? COLOR_BLACK: COLOR_WHITE);
			final String full = entry.role().strip();
			final String text = (full.length() * 10 * CHAR_WIDTH <= width - 6? full: full.substring(0, full.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT));
			parts.add(new Text(x1 + 3, y + 11, 10, ink, false, false, text));
		}
		if(type == TemporalTrackType.LIFESPAN){
			if(width > 40)
				parts.add(new Text(x1 + 4, y + 11, 10, COLOR_WHITE, false, false, fit(label, width - 8, 10)));
		}
		else if(!label.isEmpty())
			parts.add(new Text(x1 + width + 3, y + 11, 10, COLOR_TEXT, false, false, label));
		shapes.add(new Group(label + " (" + span + ")", parts));
	}

	private static ColorRole roleOf(final TemporalTrackType type){
		return switch(type){
			case LIFESPAN -> ColorRole.TRACK_LIFESPAN;
			case EVENT -> ColorRole.TRACK_EVENT;
			case ATTRIBUTE -> ColorRole.TRACK_ATTRIBUTE;
			case CONTEXT -> ColorRole.TRACK_CONTEXT;
			case MEMBERSHIP -> ColorRole.TRACK_NO_ROLE;
		};
	}

	/**
	 * @param role	The role of a membership (free text).
	 * @return	The index of its colour among the {@link ColorTheme#CATEGORICAL_COUNT}: the same role has always the same one, whatever its case.
	 */
	public static int roleIndex(final String role){
		return Math.floorMod(role.strip().toLowerCase(Locale.ROOT).hashCode(), ColorTheme.CATEGORICAL_COUNT);
	}


	/* ======================================================================
	 *                          Axis
	 * ====================================================================== */

	/** The year step of the ticks: the smallest one that keeps the labels apart. */
	private static int tickStep(final Axis axis){
		final double pixelsPerYear = axis.width / Math.max(1.0, (axis.end - axis.start) / 365.2425);
		for(final int step : TICK_STEPS)
			if(step * pixelsPerYear >= MIN_TICK_SPACING)
				return step;
		return TICK_STEPS[TICK_STEPS.length - 1];
	}

	private static int firstTick(final Axis axis, final int step){
		final int year = LocalDate.ofEpochDay(axis.start - UNIX_EPOCH_JDN).getYear();
		return Math.floorDiv(year, step) * step;
	}

	private static long jdnOfYear(final int year){
		return LocalDate.of(year, 1, 1).toEpochDay() + UNIX_EPOCH_JDN;
	}


	/**
	 * The horizontal axis: the days are mapped on the width linearly, and an open side (the largest and the smallest day) goes to the edge.
	 */
	private record Axis(long start, long end, int left, int width){

		double x(final long jdn){
			if(jdn == Long.MIN_VALUE)
				return left;
			if(jdn == Long.MAX_VALUE)
				return left + width;

			final double ratio = (double)(jdn - start) / (double)(end - start);
			return left + Math.clamp(ratio, 0., 1.) * width;
		}

	}


	/** @return	The text cut to fit in the width (an estimate: there are no font metrics here), with an ellipsis if it was cut. */
	private static String fit(final String text, final double width, final int fontSize){
		final int maxChars = (int)Math.max(1, width / (fontSize * CHAR_WIDTH));
		if(text.length() <= maxChars)
			return text;

		return text.substring(0, Math.max(0, maxChars - 1)) + "…";
	}

}

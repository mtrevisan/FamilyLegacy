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

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DatePrecision;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpanKind;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;


/**
 * Draws a single {@link TemporalSpan} with the exhaustive visual encoding
 * required by the FLEF protocol.
 * <p>
 * Encoding rules:
 * <ul>
 *   <li>{@link TemporalSpanKind#POINT} with fine precision
 *       ({@link DatePrecision#DAY}, {@link DatePrecision#MONTH},
 *       {@link DatePrecision#YEAR}) — a filled diamond marker at the
 *       midpoint of the rectangle.</li>
 *   <li>{@link TemporalSpanKind#POINT} with reduced precision
 *       ({@link DatePrecision#DECADE}, {@link DatePrecision#CENTURY}) —
 *       a shaded bar with a symmetric gradient from the center outwards.</li>
 *   <li>{@link TemporalSpanKind#BOUNDED} — a bar with faded extremities
 *       (uncertainty about the exact bounds).</li>
 *   <li>{@link TemporalSpanKind#SPANNING} — a bar with sharp extremities
 *       (actual duration).</li>
 *   <li>{@link TemporalSpan#isApproximate()} — a soft halo behind the
 *       marker or bar.</li>
 *   <li>{@link TemporalSpan#status()} — a bar of a span that has {@code ended} is fainter and has a dashed
 *       outline; {@code active} and {@code unknown} (the status of events and attributes) are drawn as they
 *       always were, so a point marker is never changed.</li>
 *   <li>negative evidence ({@code evidence_type = negative}) — the body is
 *       faded and crossed out: a diagonal hatch over bars, an X over point
 *       markers, so that "the sources attest the absence" is not read as a
 *       regular occurrence.</li>
 * </ul>
 */
public final class TemporalSpanRenderer{

	/** Color of a selected span. */
	public static final Color COLOR_SELECTED = ThemedColor.of(ColorPalette.rgb(ColorRole.SELECTION));

	/** Halo color for approximate spans. */
	public static final Color COLOR_APPROX_HALO = ThemedColor.of(255, 200, 100, 70);


	private static final int MARKER_MIN_SIZE = 6;
	private static final int CORNER_ARC = 3;
	private static final int HALO_PADDING = 4;
	private static final int FADE_WIDTH = 12;
	private static final int NEGATIVE_ALPHA = 90;
	private static final int ENDED_ALPHA = 150;
	private static final int HATCH_SPACING = 5;
	private static final BasicStroke THIN_STROKE = new BasicStroke(1f);
	private static final BasicStroke BOUNDED_STROKE = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f,
		new float[]{4f, 3f}, 0f);
	private static final BasicStroke ENDED_STROKE = new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f,
		new float[]{5f, 3f}, 0f);
	private static final BasicStroke CROSS_STROKE = new BasicStroke(1.5f);


	private TemporalSpanRenderer(){
	}


	/**
	 * Draws a single span into the given screen rectangle.
	 *
	 * @param g         the graphics context
	 * @param rect      the screen rectangle (already translated to absolute coordinates)
	 * @param span      the span to draw (must not be {@code null})
	 * @param baseColor the base color, chosen by the caller based on the track
	 * @param selected  whether the span is currently selected
	 */
	public static void drawSpan(final Graphics2D g, final Rectangle rect, final TemporalSpan span,
		final Color baseColor, final boolean selected){
		drawSpan(g, rect, span, baseColor, selected, false);
	}

	/**
	 * Draws a single span into the given screen rectangle.
	 *
	 * @param g         the graphics context
	 * @param rect      the screen rectangle (already translated to absolute coordinates)
	 * @param span      the span to draw (must not be {@code null})
	 * @param baseColor the base color, chosen by the caller based on the track
	 * @param selected  whether the span is currently selected
	 * @param negative  whether the assertion is backed by negative evidence (the absence is attested)
	 */
	public static void drawSpan(final Graphics2D g, final Rectangle rect, final TemporalSpan span,
		final Color baseColor, final boolean selected, final boolean negative){
		if(g == null || rect == null || span == null || baseColor == null)
			return;

		final Color color = (selected? COLOR_SELECTED: baseColor);
		final boolean ended = TemporalSpan.STATUS_ENDED.equals(span.status());
		final Color bodyColor = (negative? withAlpha(color, NEGATIVE_ALPHA): (ended? withAlpha(color, ENDED_ALPHA): color));

		final Paint originalPaint = g.getPaint();
		final Stroke originalStroke = g.getStroke();
		try{
			// 1. Approximate halo (behind everything)
			if(span.isApproximate())
				drawApproximationHalo(g, rect);

			// 2. Body
			switch(span.kind()){
				case POINT -> {
					if(span.start().isReduced())
						drawReducedPrecisionBar(g, rect, bodyColor);
					else
						drawPointMarker(g, rect, bodyColor);
				}
				case BOUNDED -> drawBoundedBar(g, rect, bodyColor);
				case SPANNING -> drawSpanningBar(g, rect, bodyColor);
			}

			// 3. Ended: dashed outline over the bar
			if(ended && !(span.kind() == TemporalSpanKind.POINT && !span.start().isReduced()))
				drawEndedOutline(g, rect, color);

			// 4. Negative evidence (crossed out, on top of the body)
			if(negative){
				if(span.kind() == TemporalSpanKind.POINT && !span.start().isReduced())
					drawNegativeCross(g, rect, color);
				else
					drawNegativeHatch(g, rect, color);
			}
		}
		finally{
			g.setPaint(originalPaint);
			g.setStroke(originalStroke);
		}
	}


	/* ======================================================================
	 *                          Bodies
	 * ====================================================================== */

	/**
	 * @param rect  The rectangle of the span, as the axis gives it.
	 * @param span  The span.
	 * @return	The area that answers to the mouse: the one drawn (a diamond is wider than the day it marks, that is one pixel or so), so
	 * 	that every marker can be pointed at.
	 */
	public static Rectangle hitBounds(final Rectangle rect, final TemporalSpan span){
		if(span == null || !span.isPoint() || span.start().isReduced())
			return rect;

		final int half = Math.max(MARKER_MIN_SIZE, rect.height / 2);
		final int cx = rect.x + rect.width / 2;
		final int cy = rect.y + rect.height / 2;
		return new Rectangle(cx - half, cy - half, 2 * half + 1, 2 * half + 1);
	}

	private static void drawPointMarker(final Graphics2D g, final Rectangle rect, final Color color){
		final int cx = rect.x + rect.width / 2;
		final int cy = rect.y + rect.height / 2;
		final int half = Math.max(MARKER_MIN_SIZE, rect.height / 2);

		final Path2D diamond = new Path2D.Double();
		diamond.moveTo(cx, cy - half);
		diamond.lineTo(cx + half, cy);
		diamond.lineTo(cx, cy + half);
		diamond.lineTo(cx - half, cy);
		diamond.closePath();

		g.setColor(color);
		g.fill(diamond);
	}

	private static void drawReducedPrecisionBar(final Graphics2D g, final Rectangle rect, final Color color){
		// Symmetric gradient: transparent at the ends, solid at the center.
		final GradientPaint gradient = new GradientPaint(
			rect.x, 0, withAlpha(color, 60),
			rect.x + rect.width / 2f, 0, color,
			true);
		g.setPaint(gradient);
		g.fillRoundRect(rect.x, rect.y, rect.width, rect.height, CORNER_ARC, CORNER_ARC);

		g.setColor(color);
		g.setStroke(THIN_STROKE);
		g.drawRoundRect(rect.x, rect.y, rect.width, rect.height, CORNER_ARC, CORNER_ARC);
	}

	private static void drawSpanningBar(final Graphics2D g, final Rectangle rect, final Color color){
		g.setColor(color);
		g.fillRoundRect(rect.x, rect.y, rect.width, rect.height, CORNER_ARC, CORNER_ARC);

		g.setColor(darken(color, 0.7f));
		g.setStroke(THIN_STROKE);
		g.drawRoundRect(rect.x, rect.y, rect.width, rect.height, CORNER_ARC, CORNER_ARC);
	}

	private static void drawBoundedBar(final Graphics2D g, final Rectangle rect, final Color color){
		// Solid body, then fade both ends to suggest uncertainty.
		g.setColor(color);
		g.fillRoundRect(rect.x, rect.y, rect.width, rect.height, CORNER_ARC, CORNER_ARC);

		final int fade = Math.clamp(rect.width / 3, 2, FADE_WIDTH);

		// Left fade
		final GradientPaint leftFade = new GradientPaint(
			rect.x, 0, withAlpha(color, 0),
			rect.x + fade, 0, withAlpha(color, 255));
		g.setPaint(leftFade);
		g.fillRect(rect.x, rect.y, fade, rect.height);

		// Right fade
		final GradientPaint rightFade = new GradientPaint(
			rect.x + rect.width - fade, 0, withAlpha(color, 255),
			rect.x + rect.width, 0, withAlpha(color, 0));
		g.setPaint(rightFade);
		g.fillRect(rect.x + rect.width - fade, rect.y, fade, rect.height);

		// Dashed outline to reinforce the "uncertainty" reading.
		g.setColor(darken(color, 0.7f));
		g.setStroke(BOUNDED_STROKE);
		g.drawRoundRect(rect.x, rect.y, rect.width, rect.height, CORNER_ARC, CORNER_ARC);
	}

	private static void drawEndedOutline(final Graphics2D g, final Rectangle rect, final Color color){
		g.setColor(darken(withAlpha(color, 255), 0.6f));
		g.setStroke(ENDED_STROKE);
		g.drawRoundRect(rect.x, rect.y, rect.width, rect.height, CORNER_ARC, CORNER_ARC);
	}

	/**
	 * @param color	The color of a marker or bar.
	 * @return	The color the body of a negative-evidence marker or bar is drawn with (faded).
	 */
	public static Color negativeBody(final Color color){
		return withAlpha(color, NEGATIVE_ALPHA);
	}

	/**
	 * Crosses out a marker (an X), as {@link #drawSpan(Graphics2D, Rectangle, TemporalSpan, Color, boolean, boolean)} does for a point.
	 *
	 * @param g       The graphics context.
	 * @param cx      The X of the center of the marker.
	 * @param cy      The Y of the center of the marker.
	 * @param half    The half size of the X.
	 * @param color   The base color of the marker.
	 */
	public static void drawNegativeCross(final Graphics2D g, final int cx, final int cy, final int half, final Color color){
		final Stroke originalStroke = g.getStroke();
		g.setColor(darken(withAlpha(color, 255), 0.6f));
		g.setStroke(CROSS_STROKE);
		g.drawLine(cx - half, cy - half, cx + half, cy + half);
		g.drawLine(cx - half, cy + half, cx + half, cy - half);
		g.setStroke(originalStroke);
	}

	/**
	 * Hatches a bar with diagonal lines, as {@link #drawSpan(Graphics2D, Rectangle, TemporalSpan, Color, boolean, boolean)} does for
	 * a bar.
	 *
	 * @param g       The graphics context.
	 * @param rect    The rectangle of the bar.
	 * @param color   The base color of the bar.
	 */
	public static void drawNegativeHatch(final Graphics2D g, final Rectangle rect, final Color color){
		final Stroke originalStroke = g.getStroke();
		drawNegativeHatchImpl(g, rect, color);
		g.setStroke(originalStroke);
	}

	private static void drawNegativeHatchImpl(final Graphics2D g, final Rectangle rect, final Color color){
		final Shape originalClip = g.getClip();
		g.clipRect(rect.x, rect.y, rect.width + 1, rect.height + 1);
		g.setColor(darken(withAlpha(color, 255), 0.6f));
		g.setStroke(THIN_STROKE);
		for(int x = rect.x - rect.height; x < rect.x + rect.width; x += HATCH_SPACING)
			g.drawLine(x, rect.y + rect.height, x + rect.height, rect.y);
		g.setClip(originalClip);

		g.drawRoundRect(rect.x, rect.y, rect.width, rect.height, CORNER_ARC, CORNER_ARC);
	}

	private static void drawNegativeCross(final Graphics2D g, final Rectangle rect, final Color color){
		drawNegativeCross(g, rect.x + rect.width / 2, rect.y + rect.height / 2, Math.max(MARKER_MIN_SIZE, rect.height / 2), color);
	}

	private static void drawApproximationHalo(final Graphics2D g, final Rectangle rect){
		g.setColor(COLOR_APPROX_HALO);
		g.fill(new Ellipse2D.Double(
			rect.x - HALO_PADDING,
			rect.y - HALO_PADDING,
			rect.width + 2. * HALO_PADDING,
			rect.height + 2. * HALO_PADDING));
	}


	/* ======================================================================
	 *                          Color helpers
	 * ====================================================================== */

	static Color withAlpha(final Color color, final int alpha){
		return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
	}

	static Color darken(final Color color, final float factor){
		return new Color(
			Math.max(0, (int)(color.getRed() * factor)),
			Math.max(0, (int)(color.getGreen() * factor)),
			Math.max(0, (int)(color.getBlue() * factor)),
			color.getAlpha());
	}

}

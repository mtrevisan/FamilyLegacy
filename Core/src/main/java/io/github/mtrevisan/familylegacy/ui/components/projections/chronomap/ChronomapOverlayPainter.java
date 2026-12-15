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
package io.github.mtrevisan.familylegacy.ui.components.projections.chronomap;

import io.github.mtrevisan.familylegacy.chronomap.ChronomapIndex;
import io.github.mtrevisan.familylegacy.chronomap.ChronomapIndex.GeoAnchor;
import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.GeoCoordinate;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.privacy.PrivacyResolver;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.ui.components.lists.PrivacyBadge;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import org.apache.commons.lang3.StringUtils;
import org.jxmapviewer.JXMapViewer;
import org.jxmapviewer.viewer.GeoPosition;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Marker layer with uncertainty circles and dynamic directional indicators during transit.
 * <p>
 * The layer supports a "selected" state driven by a shared
 * {@link WorkspaceSelection}: the marker whose owner identifier matches
 * the current selection is drawn with a thicker, brighter border so that
 * the user can spot it at a glance.
 */
public final class ChronomapOverlayPainter implements ChronomapLayer{

	private static final Color MARKER_BORDER = ThemedColor.of(20, 20, 20);
	private static final Color SELECTED_BORDER = ThemedColor.of(ColorPalette.rgb(ColorRole.SELECTION));
	//the map tiles are light in every theme, so the names are dark with a light halo whatever the theme of the application is
	private static final Color LABEL_COLOR = new Color(20, 20, 20);
	private static final Color LABEL_SHADOW = new Color(255, 255, 255, 235);
	private static final int MARKER_RADIUS = 6;
	private static final float SELECTED_BORDER_WIDTH = 2.5f;
	private static final BasicStroke THIN_STROKE = new BasicStroke(1f);
	private static final BasicStroke BUBBLE_BORDER_STROKE = new BasicStroke(2f);
	private static final BasicStroke SELECTED_STROKE = new BasicStroke(SELECTED_BORDER_WIDTH);
	private static final BasicStroke UNCERTAINTY_STROKE = new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10.f,
		new float[]{4.f, 4.f}, 0.f);
	private static final BasicStroke ROUTE_STROKE = new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10.f,
		new float[]{5.f, 5.f}, 0.f);
	private static final BasicStroke MOVING_BORDER_STROKE = new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.f,
		new float[]{3.f, 3.f}, 0.f);
	private static final float LABEL_FONT_SIZE = 11f;
	private static final int UNCERTAINTY_FILL_ALPHA = 35;
	private static final int UNCERTAINTY_OUTLINE_ALPHA = 160;

	/** Fonts derived from the font of the graphics, made once for each base font (painting happens on the EDT only). */
	private static Font derivedBase;
	private static Font derivedBold;
	private static Font derivedPlain;

	/** Markers closer than this (pixels, grid cell side) are merged into a numbered bubble. */
	static final int CLUSTER_CELL_PX = 28;
	private static final int MAX_LABELS = 150;
	private static final int MAX_LABEL_CHARS = 24;
	private static final Color BUBBLE_FILL = ThemedColor.of(52, 120, 190, 215);
	private static final Color BUBBLE_BORDER = ThemedColor.of(255, 255, 255, 230);
	private static final Color BUBBLE_TEXT = ThemedColor.of(255, 255, 255);

	private static final double EARTH_CIRCUMFERENCE = 40_075_016.686;

	/** The circle of uncertainty is never bigger than this (meters): the place of a country is not a place the map can show. */
	static final double MAX_UNCERTAINTY_METERS = 100_000.;


	private final FLEFModel model;
	private final ChronomapIndex index;
	private int totalMapZoom;

	private final List<String> visibleIds = new ArrayList<>();
	private double currentTime;
	private Set<String> enabledEventTypes;
	private boolean visible = true;
	private boolean showUncertainty = true;

	/**
	 * Identifier of the currently selected individual, or {@code null}
	 * when nothing is selected. Set through
	 * {@link #setSelectedId(String)} by the enclosing workspace.
	 */
	private String selectedId;

	private final Map<String, String> labelCache = new HashMap<>();
	/** The privacy of the individuals, resolved once for each rebuild of the visible individuals and not for each marker and paint. */
	private final Map<String, PrivacyResolver.Effective> privacyCache = new HashMap<>();
	/** The bubbles drawn by the last paint, for the hit test. */
	private List<ClusterHit> lastClusters = List.of();

	/** A bubble standing for several markers: centre, radius and the members. */
	public record ClusterHit(int x, int y, int radius, List<String> ids){}

	/** {@code x} and {@code y} are viewport pixels (they move with a pan), {@code worldX} and {@code worldY} are map pixels at the current zoom. */
	private record MarkerItem(String id, int x, int y, int worldX, int worldY, InterpolatedPosition state, GeoCoordinate pos,
		boolean selected){}

	public record InterpolatedPosition(
		GeoCoordinate coordinate,
		GeoCoordinate fromCoordinate,
		GeoCoordinate toCoordinate,
		Double screenHeading,
		boolean isMoving
	){}


	public ChronomapOverlayPainter(final FLEFModel model, final ChronomapIndex index){
		this.model = model;
		this.index = index;
	}


	public void setVisibleIndividuals(final List<String> ids){
		visibleIds.clear();
		labelCache.clear();
		privacyCache.clear();
		if(ids != null)
			visibleIds.addAll(ids);
	}

	public void setCurrentTime(final double jdn){
		this.currentTime = jdn;
	}

	public void setEnabledEventTypes(final Set<String> types){
		this.enabledEventTypes = (types != null? Set.copyOf(types): null);
	}

	public void setShowUncertainty(final boolean showUncertainty){
		this.showUncertainty = showUncertainty;
	}

	/**
	 * Sets the identifier of the selected individual. Passing
	 * {@code null} clears the selection. The change takes effect at the
	 * next repaint.
	 */
	public void setSelectedId(final String id){
		this.selectedId = id;
	}

	public String getSelectedId(){
		return selectedId;
	}

	public List<String> getVisibleIndividuals(){
		return visibleIds;
	}

	@Override
	public String getName(){
		return I18N.t("text.chronomap.markers");
	}

	@Override
	public boolean isVisible(){
		return visible;
	}

	@Override
	public void setVisible(final boolean visible){
		this.visible = visible;
	}

	@Override
	public void setTotalMapZoom(final int totalMapZoom){
		this.totalMapZoom = totalMapZoom;
	}

	@Override
	public void paint(final Graphics2D g, final JXMapViewer map, final int w, final int h){
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		final List<MarkerItem> items = new ArrayList<>(visibleIds.size());
		for(int k = 0; k < visibleIds.size(); k ++){
			final String id = visibleIds.get(k);
			final List<GeoAnchor> anchors = anchorsOf(id);
			if(anchors.isEmpty())
				continue;

			// Liveness is checked here, not inside interpolatePosition,
			// because interpolatePosition is a pure geometric function and
			// must not depend on the index. The shared test uses the
			// life-event index, so a birth event without coordinates still
			// counts.
			if(!index.isAliveAt(id, currentTime))
				continue;

			final InterpolatedPosition state = interpolatePosition(map, anchors, currentTime);
			if(state == null)
				continue;

			final GeoCoordinate pos = state.coordinate();
			final Point2D p = map.convertGeoPositionToPoint(new GeoPosition(pos.latitude(), pos.longitude()));
			final Point2D world = map.getTileFactory().geoToPixel(new GeoPosition(pos.latitude(), pos.longitude()), map.getZoom());
			items.add(new MarkerItem(id, (int)p.getX(), (int)p.getY(), (int)world.getX(), (int)world.getY(), state, pos,
				selectedId != null && selectedId.equals(id)));
		}

		//the selected and the moving markers are always drawn on their own, the others are merged when they overlap
		final List<MarkerItem> singles = new ArrayList<>();
		final List<MarkerItem> mergeable = new ArrayList<>(items.size());
		for(final MarkerItem item : items)
			(item.selected || item.state.isMoving()? singles: mergeable).add(item);

		final int[] xs = new int[mergeable.size()];
		final int[] ys = new int[mergeable.size()];
		for(int i = 0; i < xs.length; i ++){
			//the cells are laid on the map, not on the window, or a pan would move the points from a cell to the next one
			xs[i] = mergeable.get(i).worldX;
			ys[i] = mergeable.get(i).worldY;
		}
		final List<ClusterHit> clusters = new ArrayList<>();
		for(final List<Integer> group : cluster(xs, ys, CLUSTER_CELL_PX)){
			if(group.size() == 1){
				singles.add(mergeable.get(group.getFirst()));
				continue;
			}

			long sumX = 0, sumY = 0;
			final List<String> ids = new ArrayList<>(group.size());
			for(final int i : group){
				sumX += mergeable.get(i).x;
				sumY += mergeable.get(i).y;
				ids.add(mergeable.get(i).id);
			}
			clusters.add(new ClusterHit((int)(sumX / group.size()), (int)(sumY / group.size()), bubbleRadius(group.size()), ids));
		}
		lastClusters = clusters;

		//the selected marker goes on top
		singles.sort((a, b) -> Boolean.compare(a.selected, b.selected));

		final List<Rectangle> occupied = new ArrayList<>(clusters.size());
		for(final ClusterHit c : clusters){
			drawBubble(g, c);
			occupied.add(new Rectangle(c.x - c.radius, c.y - c.radius, c.radius * 2, c.radius * 2));
		}

		Color uncertaintyFill = null;
		Color uncertaintyOutline = null;
		if(showUncertainty){
			final Color uncertainty = new Color(ColorPalette.rgb(ColorRole.SELECTION));
			uncertaintyFill = new Color(uncertainty.getRed(), uncertainty.getGreen(), uncertainty.getBlue(), UNCERTAINTY_FILL_ALPHA);
			uncertaintyOutline = new Color(uncertainty.getRed(), uncertainty.getGreen(), uncertainty.getBlue(),
				UNCERTAINTY_OUTLINE_ALPHA);
		}
		for(int k = 0; k < singles.size(); k ++){
			final MarkerItem item = singles.get(k);
			if(showUncertainty && item.pos.uncertainty() > 0.)
				drawUncertaintyCircle(g, map, item.pos, item.x, item.y, totalMapZoom, w, h, uncertaintyFill, uncertaintyOutline);

			final Color color = colorFor(item.id);
			if(item.state.isMoving()){
				drawGreatCircleRoute(g, map, item.state.fromCoordinate(), item.state.toCoordinate(), color);

				drawMovingMarker(g, item.x, item.y, item.state.screenHeading(), color, item.selected);
			}
			else
				drawMarker(g, item.x, item.y, item.id, color, item.selected);

			//a ring signals a restricted or confidential individual or group
			PrivacyBadge.paintRing(g, privacyOf(item.id), item.x, item.y, MARKER_RADIUS);
		}

		drawLabels(g, singles, occupied, w, h);
	}

	/**
	 * Groups points that fall in the same square cell of the given side.
	 *
	 * @param xs	The x of the points, in pixels.
	 * @param ys	The y of the points, in pixels.
	 * @param cellPx	The side of a cell, in pixels.
	 * @return	The groups, as indices into the arrays, in order of first appearance.
	 */
	static List<List<Integer>> cluster(final int[] xs, final int[] ys, final int cellPx){
		return cluster(xs, ys, xs.length, cellPx);
	}

	/**
	 * Groups the first {@code count} points that fall in the same square cell of the given side (the arrays may be longer, so that
	 * they can be reused between paints).
	 *
	 * @param xs	The x of the points, in pixels.
	 * @param ys	The y of the points, in pixels.
	 * @param count	The number of points to take into account.
	 * @param cellPx	The side of a cell, in pixels.
	 * @return	The groups, as indices into the arrays, in order of first appearance.
	 */
	static List<List<Integer>> cluster(final int[] xs, final int[] ys, final int count, final int cellPx){
		final Map<Long, List<Integer>> cells = new LinkedHashMap<>();
		for(int i = 0; i < count; i ++){
			final long key = ((long)Math.floorDiv(xs[i], cellPx) << 32) ^ (Math.floorDiv(ys[i], cellPx) & 0xFFFF_FFFFL);
			cells.computeIfAbsent(key, k -> new ArrayList<>(2)).add(i);
		}
		return new ArrayList<>(cells.values());
	}

	static int bubbleRadius(final int count){
		return 9 + (int)(4. * Math.log10(count));
	}

	/**
	 * @param x	The x of the click, in pixels.
	 * @param y	The y of the click, in pixels.
	 * @return	The bubble drawn at the point by the last paint, or {@code null}.
	 */
	public ClusterHit clusterAt(final int x, final int y){
		for(final ClusterHit c : lastClusters)
			if(Math.hypot(c.x - x, c.y - y) <= c.radius)
				return c;
		return null;
	}

	static void drawBubble(final Graphics2D g, final ClusterHit c){
		final Ellipse2D.Double shape = new Ellipse2D.Double(c.x - c.radius, c.y - c.radius, c.radius * 2, c.radius * 2);
		g.setColor(BUBBLE_FILL);
		g.fill(shape);
		g.setColor(BUBBLE_BORDER);
		g.setStroke(BUBBLE_BORDER_STROKE);
		g.draw(shape);
		g.setStroke(THIN_STROKE);

		final String text = Integer.toString(c.ids.size());
		g.setFont(derivedFont(g.getFont(), true));
		final FontMetrics fm = g.getFontMetrics();
		g.setColor(BUBBLE_TEXT);
		g.drawString(text, c.x - fm.stringWidth(text) / 2, c.y + (fm.getAscent() - fm.getDescent()) / 2);
	}

	/** @return	The given font in the size of the labels, bold or plain; the same instance as long as the base font does not change. */
	private static Font derivedFont(final Font base, final boolean bold){
		if(!base.equals(derivedBase)){
			derivedBase = base;
			derivedBold = base.deriveFont(Font.BOLD, LABEL_FONT_SIZE);
			derivedPlain = base.deriveFont(Font.PLAIN, LABEL_FONT_SIZE);
		}
		return (bold? derivedBold: derivedPlain);
	}

	/** A label to place next to a marker of the given radius; {@code selected} labels are bold and never skipped. */
	record LabelRequest(int x, int y, int markerRadius, String text, boolean selected){}

	private void drawLabels(final Graphics2D g, final List<MarkerItem> singles, final List<Rectangle> occupied, final int w,
			final int h){
		final List<LabelRequest> ordered = new ArrayList<>(singles.size());
		for(final MarkerItem item : singles)
			if(item.selected)
				ordered.add(new LabelRequest(item.x, item.y, MARKER_RADIUS, shortLabelFor(item.id), true));
		for(final MarkerItem item : singles)
			if(!item.selected && item.state.isMoving())
				ordered.add(new LabelRequest(item.x, item.y, MARKER_RADIUS, shortLabelFor(item.id), false));
		for(final MarkerItem item : singles)
			if(!item.selected && !item.state.isMoving())
				ordered.add(new LabelRequest(item.x, item.y, MARKER_RADIUS, shortLabelFor(item.id), false));

		placeLabels(g, ordered, occupied, w, h, LABEL_COLOR, LABEL_SHADOW);
	}

	/**
	 * Draws the labels in the order given (the most important first), skipping those that would cover one already drawn or one of
	 * the {@code occupied} areas (the bubbles): a crowded area shows fewer names, and more of them as the user zooms in. Shared by the
	 * 2D map and the globe.
	 */
	static void placeLabels(final Graphics2D g, final List<LabelRequest> ordered, final List<Rectangle> occupied, final int w,
			final int h, final Color textColor, final Color shadowColor){
		int drawn = 0;
		final Font boldFont = derivedFont(g.getFont(), true);
		final Font plainFont = derivedFont(g.getFont(), false);
		final FontMetrics boldMetrics = g.getFontMetrics(boldFont);
		final FontMetrics plainMetrics = g.getFontMetrics(plainFont);
		for(int k = 0; k < ordered.size(); k ++){
			final LabelRequest item = ordered.get(k);
			if(item.x < -200 || item.x > w + 200 || item.y < -20 || item.y > h + 20)
				continue;
			if(!item.selected && drawn >= MAX_LABELS)
				continue;

			final String label = item.text;
			if(label == null || label.isEmpty())
				continue;

			g.setFont(item.selected? boldFont: plainFont);
			final FontMetrics fm = (item.selected? boldMetrics: plainMetrics);
			final int tx = item.x + item.markerRadius + 3;
			final int ty = item.y + fm.getAscent() / 2 - 1;
			final Rectangle box = new Rectangle(tx - 1, ty - fm.getAscent(), fm.stringWidth(label) + 3, fm.getHeight());
			if(!item.selected){
				boolean overlaps = false;
				for(int m = 0; m < occupied.size(); m ++)
					if(occupied.get(m).intersects(box)){
						overlaps = true;
						break;
					}
				if(overlaps)
					continue;
			}
			occupied.add(box);
			drawn ++;

			//a halo all around the text, not a shadow on one side only: the name stays readable on roads, borders and green areas
			g.setColor(shadowColor);
			for(int dx = -1; dx <= 1; dx ++)
				for(int dy = -1; dy <= 1; dy ++)
					if(dx != 0 || dy != 0)
						g.drawString(label, tx + dx, ty + dy);
			g.setColor(textColor);
			g.drawString(label, tx, ty);
		}
	}

	/** The label of the marker: the name alone, without the identifier, shortened, and cached between repaints. */
	/** The effective privacy of the individual, resolved once until the visible individuals are rebuilt. */
	private PrivacyResolver.Effective privacyOf(final String id){
		return privacyCache.computeIfAbsent(id, k -> PrivacyService.resolver(model)
			.describe(model.getRecordById(k)));
	}

	String shortLabelFor(final String id){
		return labelCache.computeIfAbsent(id, k -> {
			String text = labelFor(k);
			if(text == null)
				return "";
			final int bracket = text.lastIndexOf(" [");
			if(bracket > 0 && text.endsWith("]"))
				text = text.substring(0, bracket);
			return StringUtils.abbreviate(text, "…", MAX_LABEL_CHARS);
		});
	}

	/**
	 * Resolves the geometric position of a marker at the given time, from
	 * the anchors alone.
	 * <p>
	 * The method is a pure function of the anchors and the time: it does
	 * not know whether the owner is alive. Liveness is decided by the
	 * caller through {@link ChronomapIndex#isAliveAt(String, double)},
	 * which uses the life-event index and is therefore more accurate than
	 * anything derivable from the anchors alone.
	 * <p>
	 * Resolution order:
	 * <ol>
	 *   <li>an event happening exactly at {@code time};</li>
	 *   <li>an attribute whose validity interval contains {@code time};</li>
	 *   <li>the last anchor before {@code time}, when the time is past it;</li>
	 *   <li>the first anchor after {@code time}, when the time is before it;</li>
	 *   <li>interpolation along a great-circle arc between the two
	 *       surrounding anchors;</li>
	 *   <li>{@code null} when the anchor list is empty.</li>
	 * </ol>
	 */
	public static InterpolatedPosition interpolatePosition(final JXMapViewer map,
		final List<GeoAnchor> anchors, final double time){
		if(anchors.isEmpty())
			return null;

		// 1. Exact event match.
		for(final GeoAnchor a : anchors)
			if(a.startJdn() == a.endJdn() && a.startJdn() == time)
				return new InterpolatedPosition(a.position(), null, null, null, false);

		// 2. Inside an attribute interval.
		for(final GeoAnchor a : anchors)
			if(time >= a.startJdn() && time <= a.endJdn())
				return new InterpolatedPosition(a.position(), null, null, null, false);

		// 3. Find the closest anchors around the current time.
		GeoAnchor before = null;
		GeoAnchor after = null;
		for(final GeoAnchor a : anchors){
			if(a.endJdn() < time && (before == null || a.endJdn() > before.endJdn()))
				before = a;
			if(a.startJdn() > time && (after == null || a.startJdn() < after.startJdn()))
				after = a;
		}

		// 4. Past the last anchor: stay at the last known position.
		if(before == null && after == null)
			return null;
		if(before == null)
			return new InterpolatedPosition(after.position(), null, null, null, false);
		if(after == null)
			return new InterpolatedPosition(before.position(), null, null, null, false);

		// 5. Interpolate between the two surrounding anchors.
		final long gapStart = before.endJdn();
		final long gapEnd = after.startJdn();
		if(gapEnd <= gapStart)
			return new InterpolatedPosition(before.position(), null, null, null, false);

		double t = (time - gapStart) / (double)(gapEnd - gapStart);
		t = Math.clamp(t, 0., 1.);

		final GeoCoordinate p1 = before.position();
		final GeoCoordinate p2 = after.position();
		if(p1.latitude() == p2.latitude() && p1.longitude() == p2.longitude())
			return new InterpolatedPosition(p1, null, null, null, false);

		final double[] latLon = slerp(p1.latitude(), p1.longitude(), p2.latitude(), p2.longitude(), t);
		final int uncert = (int)Math.ceil(interpolate(p1.uncertainty(), p2.uncertainty(), t));
		final GeoCoordinate currentCoord = new GeoCoordinate(latLon[0], latLon[1], uncert);

		// 6. Screen-space heading for the moving marker, when a map is given.
		Double screenHeading = null;
		if(map != null){
			final double deltaT = 0.005;
			final double tNext = Math.min(1., t + deltaT);
			final double[] latLonNext = slerp(p1.latitude(), p1.longitude(), p2.latitude(), p2.longitude(), tNext);

			final Point2D pCurrentScreen = map.convertGeoPositionToPoint(
				new GeoPosition(latLon[0], latLon[1]));
			final Point2D pNextScreen = map.convertGeoPositionToPoint(
				new GeoPosition(latLonNext[0], latLonNext[1]));

			final double dx = pNextScreen.getX() - pCurrentScreen.getX();
			final double dy = pNextScreen.getY() - pCurrentScreen.getY();
			screenHeading = Math.toDegrees(Math.atan2(dy, dx));
		}

		return new InterpolatedPosition(currentCoord, p1, p2, screenHeading, true);
	}

	private static void drawUncertaintyCircle(final Graphics2D g, final JXMapViewer map,
			final GeoCoordinate pos, final int centerX, final int centerY, final int totalMapZoom, final int w, final int h,
			final Color fillColor, final Color outlineColor){
		final double pixelRadius = pixelRadius(pos.uncertainty(), pos.latitude(), totalMapZoom - map.getZoom());

		final Shape area = uncertaintyArea(centerX, centerY, pixelRadius, w, h);
		if(area == null)
			return;

		g.setColor(fillColor);
		g.fill(area);

		//the outline of a circle that covers the whole map cannot be seen
		if(area instanceof Ellipse2D){
			g.setColor(outlineColor);
			g.setStroke(UNCERTAINTY_STROKE);
			g.draw(area);
			g.setStroke(THIN_STROKE);
		}
	}

	/**
	 * The radius of the circle of uncertainty on the screen.
	 * <p>
	 * The uncertainty of the place of a whole country or continent would cover half the globe, which says nothing: it is drawn as
	 * if it were {@link #MAX_UNCERTAINTY_METERS}.
	 *
	 * @param uncertaintyMeters	The uncertainty of the place (meters).
	 * @param latitude	The latitude of the place (degrees).
	 * @param zoomLevel	The zoom level, as OpenStreetMap numbers it (the bigger, the closer).
	 * @return	The radius (pixels); enormous at the poles, where a meter has (almost) no width.
	 */
	static double pixelRadius(final double uncertaintyMeters, final double latitude, final int zoomLevel){
		final double metersPerPixel = getMetersPerPixel(latitude, zoomLevel);
		return (metersPerPixel > 0.? Math.min(uncertaintyMeters, MAX_UNCERTAINTY_METERS) / metersPerPixel: Double.POSITIVE_INFINITY);
	}

	/**
	 * What of the circle of uncertainty has to be drawn. A circle that is huge on the screen (the uncertainty of a region at a high
	 * zoom is many thousands of pixels wide) is not drawn as such: it is slow to draw, and its size does not fit an {@code int}.
	 *
	 * @param x	The x of the center of the circle, in the map.
	 * @param y	The y of the center of the circle, in the map.
	 * @param radius	The radius of the circle (pixels); it may be infinite.
	 * @param w	The width of the map.
	 * @param h	The height of the map.
	 * @return	{@code null} if there is nothing to draw (the circle is smaller than a pixel, or it is out of the map), the whole map if
	 * 	the circle covers it, the circle otherwise.
	 */
	static Shape uncertaintyArea(final double x, final double y, final double radius, final int w, final int h){
		if(!(radius >= 1.))
			return null;

		//the closest and the farthest points of the map from the center
		final double nearest = Math.hypot(Math.max(Math.max(-x, x - w), 0.), Math.max(Math.max(-y, y - h), 0.));
		if(nearest > radius)
			return null;
		final double farthest = Math.hypot(Math.max(x, w - x), Math.max(y, h - y));
		if(radius >= farthest)
			return new Rectangle2D.Double(0., 0., w, h);

		return new Ellipse2D.Double(x - radius, y - radius, 2. * radius, 2. * radius);
	}

	private static double getMetersPerPixel(final double latitude, final int zoomLevel){
		return (EARTH_CIRCUMFERENCE * Math.cos(Math.toRadians(latitude))) / (256. * Math.pow(2, zoomLevel));
	}

	private void drawGreatCircleRoute(final Graphics2D g, final JXMapViewer map,
		final GeoCoordinate p1, final GeoCoordinate p2, final Color color){
		final Graphics2D g2 = (Graphics2D)g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 90));
		g2.setStroke(ROUTE_STROKE);

		final int steps = 30;
		Point2D prevPoint = null;
		for(int i = 0; i <= steps; i ++){
			final double t = i / (double)steps;
			final double[] latLon = slerp(p1.latitude(), p1.longitude(), p2.latitude(), p2.longitude(), t);
			final Point2D currentPoint = map.convertGeoPositionToPoint(new GeoPosition(latLon[0], latLon[1]));

			if(prevPoint != null)
				g2.drawLine((int)prevPoint.getX(), (int)prevPoint.getY(), (int)currentPoint.getX(), (int)currentPoint.getY());
			prevPoint = currentPoint;
		}

		g2.dispose();
	}

	private void drawMovingMarker(final Graphics2D g, final int x, final int y,
		final Double screenHeading, final Color color, final boolean selected){
		final Graphics2D g2 = (Graphics2D)g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		g2.translate(x, y);
		if(screenHeading != null)
			// Align coordinate frame: +X points in direction of motion
			g2.rotate(Math.toRadians(screenHeading));

		// 1. Motion trail behind marker (-X axis)
		final int trailLength = MARKER_RADIUS * 4;
		final GradientPaint trailGradient = new GradientPaint(
			0, 0, new Color(color.getRed(), color.getGreen(), color.getBlue(), 140),
			-trailLength, 0, new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)
		);
		g2.setPaint(trailGradient);
		final Polygon trail = new Polygon();
		trail.addPoint(0, -MARKER_RADIUS + 2);
		trail.addPoint(0, MARKER_RADIUS - 2);
		trail.addPoint(-trailLength, 0);
		g2.fill(trail);

		// 2. Elongated ellipse: major diameter along trajectory (X axis)
		final int height = MARKER_RADIUS * 2 - 2;  // Transverse diameter (Y axis)
		final int width = MARKER_RADIUS * 3 + 2;   // Trajectory diameter (X axis)
		final Ellipse2D.Double ellipse = new Ellipse2D.Double(-width / 2., -height / 2., width, height);

		g2.setColor(color);
		g2.fill(ellipse);

		// 3. Border: thicker and orange when selected.
		g2.setColor(selected? SELECTED_BORDER: MARKER_BORDER);
		g2.setStroke(selected? SELECTED_STROKE: MOVING_BORDER_STROKE);
		g2.draw(ellipse);

		g2.dispose();
	}

	private void drawMarker(final Graphics2D g, final int x, final int y, final String id, final Color color,
			final boolean selected){
		final Shape shape = markerShape(x, y, MARKER_RADIUS);
		g.setColor(color);
		g.fill(shape);

		// Selection ring: thicker and orange, otherwise the default thin
		// dark border.
		g.setColor(selected? SELECTED_BORDER: MARKER_BORDER);
		g.setStroke(selected? SELECTED_STROKE: THIN_STROKE);
		g.draw(shape);
		g.setStroke(THIN_STROKE);
	}

	/** @return	The outline of a marker: a dot. */
	public static Shape markerShape(final double x, final double y, final double radius){
		return new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius);
	}

	/**
	 * The anchors of an individual that pass the event type filter. Every consumer of the anchors (2D markers, 3D globe, hit test,
	 * view fitting) must use this and not the index directly, or the filter is ignored there.
	 *
	 * @param id	The identifier of the individual.
	 * @return	The anchors to take into account.
	 */
	public List<GeoAnchor> anchorsOf(final String id){
		return filterAnchors(index.anchorsOf(id), enabledEventTypes);
	}

	/**
	 * @param anchors	The anchors.
	 * @param enabledTypes	The event types to keep: {@code null} keeps everything, an empty set removes every event.
	 * @return	The anchors that are not events, plus the events of an enabled type.
	 */
	static List<GeoAnchor> filterAnchors(final List<GeoAnchor> anchors, final Set<String> enabledTypes){
		if(enabledTypes == null)
			return anchors;

		final List<GeoAnchor> result = new ArrayList<>(anchors.size());
		for(final GeoAnchor a : anchors){
			final String kind = a.kind();
			if(!kind.startsWith("event:") || enabledTypes.contains(kind.substring("event:".length())))
				result.add(a);
		}
		return result;
	}

	private static double[] slerp(final double lat1, final double lon1,
		final double lat2, final double lon2, final double t){
		final double phi1 = Math.toRadians(lat1), lam1 = Math.toRadians(lon1);
		final double phi2 = Math.toRadians(lat2), lam2 = Math.toRadians(lon2);

		final double x1 = Math.cos(phi1) * Math.cos(lam1);
		final double y1 = Math.cos(phi1) * Math.sin(lam1);
		final double z1 = Math.sin(phi1);
		final double x2 = Math.cos(phi2) * Math.cos(lam2);
		final double y2 = Math.cos(phi2) * Math.sin(lam2);
		final double z2 = Math.sin(phi2);

		double dot = x1 * x2 + y1 * y2 + z1 * z2;
		dot = Math.clamp(dot, -1., 1.);
		final double omega = Math.acos(dot);
		if(omega < 1.e-9)
			return new double[]{lat1, lon1};

		if(Math.abs(lon2 - lon1) > 180.)
			//the shortest arc crosses the antimeridian: on a flat map the marker would vanish on one edge and reappear on the opposite
			//one, so it goes straight across the map (the same way the line is drawn)
			return new double[]{lat1 + (lat2 - lat1) * t, lon1 + (lon2 - lon1) * t};

		final double sinOmega = Math.sin(omega);
		final double a = Math.sin((1. - t) * omega) / sinOmega;
		final double b = Math.sin(t * omega) / sinOmega;
		final double x = a * x1 + b * x2;
		final double y = a * y1 + b * y2;
		final double z = a * z1 + b * z2;
		final double lat = Math.toDegrees(Math.atan2(z, Math.sqrt(x * x + y * y)));
		final double lon = Math.toDegrees(Math.atan2(y, x));
		return new double[]{lat, lon};
	}

	private static double interpolate(final double x1, final double x2, final double t){
		return x1 + (x2 - x1) * t;
	}

	/**
	 * Returns the colour of the dot of the given owner: the one of the sex of the person (blue, pink, grey when it is not known), the
	 * same in the 2D map and in the 3D globe, and following the colour theme.
	 */
	public Color colorFor(final String id){
		SexType sex;
		try{
			sex = PreferredSex.of(model.getRecordById(id), model);
		}
		catch(final RuntimeException ignored){
			sex = SexType.UNKNOWN;
		}
		final ColorRole role = switch(sex){
			case MALE -> ColorRole.SEX_MALE;
			case FEMALE -> ColorRole.SEX_FEMALE;
			default -> null;
		};
		if(role == null)
			return new Color(0x8C8C8C);

		//the colour of the box is a pastel: it is made vivid, to read as a dot on a map
		final int rgb = ColorPalette.rgb(role);
		final float[] hsb = Color.RGBtoHSB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, null);
		return Color.getHSBColor(hsb[0], Math.min(1f, hsb[1] * 2.5f + 0.2f), 0.8f);
	}

	/**
	 * Returns the display label for the given owner: the individual's
	 * display name when it can be resolved, the raw id otherwise. Used by
	 * both the 2D marker layer and the 3D globe panel.
	 */
	public String labelFor(final String id){
		try{
			return IndividualHandler.getInstance()
				.getDisplayText(model.getRecordById(id), model);
		}
		catch(final RuntimeException ignored){
			return id;
		}
	}

}

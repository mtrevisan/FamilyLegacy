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

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.helpers.ComponentOrientations;
import org.jxmapviewer.viewer.DefaultTileFactory;
import org.jxmapviewer.viewer.Tile;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;


/**
 * Pseudo-3D globe view of the OpenStreetMap tile pyramid.
 * <p>
 * The panel reuses the same {@link DefaultTileFactory} as the 2D
 * {@code JXMapViewer}, so the tile cache is shared and no additional
 * network requests are issued. The projection is an orthographic
 * sphere: the viewer is conceptually at infinity along the +x axis of
 * a coordinate frame rotated so that the current camera center sits at
 * (1, 0, 0).
 * <p>
 * Each 256×256 tile is subdivided into an 8×8 grid of sub-quads. Every
 * sub-quad is projected individually and drawn with an affine transform
 * clipped to its destination parallelogram. At this subdivision level
 * the sphere curvature is visually smooth and the affine approximation
 * per sub-quad is imperceptible.
 */
public final class Pseudo3DGlobePanel extends JPanel{

	private static final int TILE_SIZE = 256;
	private static final int SUBDIVISIONS = 8;
	private static final int MAX_OSM_ZOOM = 7;
	/** How many zoom levels up a tile that is not loaded yet looks for a stand-in. */
	private static final int MAX_FALLBACK_LEVELS = 3;

	/** Warm dark brown at the edges of the panel, in tune with the beige of the rest of the application. */
	private static final Color BACKGROUND = new Color(20, 16, 12);
	/** Slightly lighter warm brown at the centre of the panel (vignette). */
	private static final Color BACKGROUND_CENTER = new Color(27, 22, 17);
	/** Faint, desaturated glow just outside the globe, fading to transparent (atmosphere): a hint, not a lamp. */
	private static final Color HALO_COLOR = new Color(150, 130, 105, 38);
	private static final Color HALO_TRANSPARENT = new Color(150, 130, 105, 0);
	/** Extent of the halo, as a multiple of the globe radius. */
	private static final double HALO_EXTENT = 1.10;
	/** Colour of the sea of the OpenStreetMap tiles, to fill where there are no tiles (polar caps). */
	private static final Color OCEAN_COLOR = new Color(170, 211, 223);
	/** Colour of the land of the OpenStreetMap tiles (Antarctica). */
	private static final Color LAND_COLOR = new Color(242, 239, 233);
	/** A little above the last parallel of the tiles (±85.0511°), so that the tiles cover the seam. */
	private static final double SOUTH_CAP_LATITUDE = -84.8;
	private static final int SOUTH_CAP_STEPS = 180;
	private static final Color LIMB_COLOR = new Color(200, 185, 160, 90);
	private static final Color MARKER_BORDER = new Color(20, 20, 20);
	private static final Color MARKER_LABEL = Color.WHITE;
	private static final Color MARKER_LABEL_SHADOW = new Color(0, 0, 0, 200);
	private static final int MARKER_RADIUS = 5;
	private static final BasicStroke LIMB_STROKE = new BasicStroke(1.5f);
	private static final BasicStroke ROUTE_STROKE = new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10.f,
		new float[]{5.f, 5.f}, 0.f);
	private static final int ROUTE_STEPS = 40;
	private static final int ROUTE_ALPHA = 160;
	private static final float[] VIGNETTE_FRACTIONS = {0.f, 1.f};
	private static final Color[] VIGNETTE_COLORS = {BACKGROUND_CENTER, BACKGROUND};
	private static final float[] HALO_FRACTIONS = {0.f, (float)(1. / HALO_EXTENT), 1.f};
	private static final Color[] HALO_COLORS = {HALO_COLOR, HALO_COLOR, HALO_TRANSPARENT};
	private static final int GRID = SUBDIVISIONS + 1;
	/** Corner is on the visible side. */
	private static final byte CORNER_VISIBLE = 0;
	/** Corner is on the far side, projected onto the limb. */
	private static final byte CORNER_LIMB = 1;
	/** Corner is on the far side and cannot be projected onto the limb. */
	private static final byte CORNER_NONE = 2;

	/**
	 * Pixels by which each projected sub-quad is expanded outward from its
	 * centroid before being clipped and drawn. Without this expansion,
	 * antialiased clip edges of adjacent sub-quads meet without overlap,
	 * and the panel background shows through as a thin dark line along
	 * every shared edge. The value is deliberately small: it is enough to
	 * cover the antialiased boundary, and small enough that the resulting
	 * geometric distortion is invisible.
	 */
	private static final double QUAD_EXPANSION_PX = 1.45;


	/**
	 * A marker rendered on the globe. Coordinates are in decimal
	 * degrees. The label (short, drawn next to the marker) may be {@code null} or empty; the tooltip is the full text, with the
	 * identifier.
	 */
	public record GlobeMarker(String id, double latitude, double longitude, Color color, String label, String tooltip){}

	/** The route of a person who is travelling, from where they left to where they are going, in decimal degrees. */
	public record GlobeRoute(double fromLatitude, double fromLongitude, double toLatitude, double toLongitude, Color color){}

	/** A bubble drawn by the last paint: where it is on the screen, where it stands on the globe, and how many people it holds. */
	private record GlobeBubble(int x, int y, int radius, double latitude, double longitude, List<String> ids, boolean sameSpot){}

	/** A single marker drawn by the last paint, for the tooltip. */
	private record DrawnMarker(int x, int y, String id, String tooltip){}


	private final DefaultTileFactory tileFactory;
	private final int totalMapZoom;

	private double centerLatDeg = 45.;
	private double centerLonDeg = 12.;
	private double radiusPx = 300.;
	private final double minRadiusPx = 40.;
	private final double maxRadiusPx = 5000.;

	private Point dragStart;
	private double dragStartLat;
	private double dragStartLon;

	private List<GlobeMarker> markers = List.of();
	private List<GlobeRoute> routes = List.of();
	private String selectedId;
	/** Called with the id of the individual whose marker has been clicked. */
	private Consumer<String> markerListener = id -> {};
	/** Called with the ids of a bubble that cannot be told apart by zooming, and the point where the list should appear. */
	private BiConsumer<List<String>, Point> bubbleListener = (ids, point) -> {};
	private List<GlobeBubble> lastBubbles = List.of();
	private List<DrawnMarker> lastMarkers = List.of();

	/** Tiles already subscribed for "loaded" events, to avoid duplicates. */
	private final Set<Tile> listenedTiles = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

	//buffers reused by every paint (the EDT is the only thread that paints)
	private final Ellipse2D.Double disk = new Ellipse2D.Double();
	private final int[] tileRange = new int[4];
	private final Path2D.Double capPath = new Path2D.Double();
	private final double[] scratchPoint = new double[2];
	private final double[] gridLat = new double[GRID];
	private final double[] gridLon = new double[GRID];
	private final double[] gridX = new double[GRID * GRID];
	private final double[] gridY = new double[GRID * GRID];
	private final byte[] gridState = new byte[GRID * GRID];
	private final double[] quad = new double[8];
	private final Path2D.Double clipQuad = new Path2D.Double();
	private final AffineTransform quadTransform = new AffineTransform();
	private final Line2D.Double routeSegment = new Line2D.Double();
	private final Ellipse2D.Double selectionHalo = new Ellipse2D.Double();
	private final Ellipse2D.Double markerDot = new Ellipse2D.Double();
	private Color[] routeColors = new Color[0];
	private GlobeMarker[] shownMarkers = new GlobeMarker[0];
	private double[] shownX = new double[0];
	private double[] shownY = new double[0];
	private int[] clusterX = new int[0];
	private int[] clusterY = new int[0];


	public Pseudo3DGlobePanel(final DefaultTileFactory tileFactory){
		//a map, a globe, a time axis: drawn the same way whatever the language is
		ComponentOrientations.keepLeftToRight(this);
		this.tileFactory = tileFactory;
		this.totalMapZoom = tileFactory.getInfo()
			.getTotalMapZoom();

		setBackground(BACKGROUND);
		setOpaque(true);
		setPreferredSize(new Dimension(800, 600));
		installListeners();
	}


	/* ======================================================================
	 *                          Public API
	 * ====================================================================== */

	public void setCenter(final double latDeg, final double lonDeg){
		this.centerLatDeg = clamp(latDeg, -89.99, 89.99);
		this.centerLonDeg = normalizeLon(lonDeg);

		repaint();
	}

	public void setRadius(final double radiusPx){
		this.radiusPx = clamp(radiusPx, minRadiusPx, maxRadiusPx);

		repaint();
	}

	public void setMarkers(final List<GlobeMarker> markers){
		this.markers = (markers != null? List.copyOf(markers): List.of());

		repaint();
	}

	public void setRoutes(final List<GlobeRoute> routes){
		this.routes = (routes != null? List.copyOf(routes): List.of());
		//the translucent colour of each route is made once, not at every paint
		routeColors = new Color[this.routes.size()];
		for(int i = 0; i < routeColors.length; i ++){
			final Color c = this.routes.get(i).color();
			routeColors[i] = new Color(c.getRed(), c.getGreen(), c.getBlue(), ROUTE_ALPHA);
		}

		repaint();
	}

	/** Sets the individual whose marker is highlighted. */
	public void setSelectedId(final String id){
		this.selectedId = id;

		repaint();
	}

	public void setMarkerListener(final Consumer<String> listener){
		this.markerListener = (listener != null? listener: id -> {});
	}

	public void setBubbleListener(final BiConsumer<List<String>, Point> listener){
		this.bubbleListener = (listener != null? listener: (ids, point) -> {});
	}

	/**
	 * Radius that shows, at the given latitude, the same scale of the 2D map at the given OSM zoom level (the world is
	 * {@code 256 * 2^zoom} pixels wide there, and the Mercator scale grows as {@code 1 / cos(latitude)}).
	 */
	public static double radiusForOsmZoom(final double osmZoom, final double latitudeDeg){
		final double cos = Math.max(Math.cos(Math.toRadians(latitudeDeg)), 0.05);
		return Math.clamp(TILE_SIZE * Math.pow(2., osmZoom) / (2. * Math.PI * cos), 40., 5000.);
	}

	/** Inverse of {@link #radiusForOsmZoom(double, double)}: the (fractional) OSM zoom level the globe is showing. */
	public double osmZoomForCurrentRadius(){
		final double cos = Math.max(Math.cos(Math.toRadians(centerLatDeg)), 0.05);
		return Math.log(2. * Math.PI * cos * radiusPx / TILE_SIZE) / Math.log(2.);
	}

	public double getCenterLat(){
		return centerLatDeg;
	}

	public double getCenterLon(){
		return centerLonDeg;
	}

	public double getRadius(){
		return radiusPx;
	}


	/* ======================================================================
	 *                          Painting
	 * ====================================================================== */

	@Override
	protected void paintComponent(final Graphics g){
		super.paintComponent(g);

		if(!(g instanceof Graphics2D g2))
			return;

		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

		final int w = getWidth();
		final int h = getHeight();
		final double cx = w / 2.;
		final double cy = h / 2.;

		// 1. Panel background: warm vignette, lighter at the centre.
		g2.setColor(BACKGROUND);
		g2.fillRect(0, 0, w, h);
		final float vignetteRadius = (float)Math.max(1., Math.hypot(cx, cy));
		g2.setPaint(new RadialGradientPaint((float)cx, (float)cy, vignetteRadius, VIGNETTE_FRACTIONS, VIGNETTE_COLORS));
		g2.fillRect(0, 0, w, h);

		// 1b. Atmosphere halo around the globe. The part under the globe is covered by the ocean disk and the tiles.
		final float haloRadius = (float)(radiusPx * HALO_EXTENT);
		g2.setPaint(new RadialGradientPaint((float)cx, (float)cy, haloRadius, HALO_FRACTIONS, HALO_COLORS));
		disk.setFrame(cx - haloRadius, cy - haloRadius, 2. * haloRadius, 2. * haloRadius);
		g2.fill(disk);

		// 2. Ocean disk. The Web Mercator tile pyramid stops at ±85.0511°,
		//    so the polar caps have no tiles. Filling the visible hemisphere
		//    with the ocean color before drawing the tiles makes the poles
		//    appear as a flat "no data" area instead of showing the dark
		//    panel background through the gaps (the black ellipse at the pole).
		g2.setColor(OCEAN_COLOR);
		disk.setFrame(cx - radiusPx, cy - radiusPx, 2 * radiusPx, 2 * radiusPx);
		g2.fill(disk);

		// 3. Pre-compute the rotation constants once per frame.
		final int osmZoom = computeZoomForRadius(radiusPx);
		final double lonc = Math.toRadians(centerLonDeg);
		final double phic = Math.toRadians(centerLatDeg);
		final double cosL = Math.cos(lonc), sinL = Math.sin(lonc);
		final double cosP = Math.cos(phic), sinP = Math.sin(phic);

		// 3b. The south polar cap is Antarctica, white like the land of the tiles; the north one stays ocean.
		fillSouthPolarCap(g2, cosL, sinL, cosP, sinP, cx, cy);

		// 4. Only iterate over the tiles that can possibly intersect the
		//    visible portion of the globe. At high zoom levels this reduces
		//    the number of iterations from tens of thousands to a few dozen.
		computeVisibleTileRange(osmZoom, w, h, tileRange);
		final int txMin = tileRange[0];
		final int txMax = tileRange[1];
		final int tyMin = tileRange[2];
		final int tyMax = tileRange[3];

		for(int ty = tyMin; ty <= tyMax; ty ++)
			for(int tx = txMin; tx <= txMax; tx ++)
				drawTile(g2, tx, ty, osmZoom, cosL, sinL, cosP, sinP, cx, cy);

		// 5. Sphere limb: a thin ring at the outer edge.
		g2.setColor(LIMB_COLOR);
		g2.setStroke(LIMB_STROKE);
		disk.setFrame(cx - radiusPx, cy - radiusPx, 2 * radiusPx, 2 * radiusPx);
		g2.draw(disk);

		// 6. Markers on top.
		drawMarkers(g2, cosL, sinL, cosP, sinP, cx, cy);
	}


	/**
	 * Fills with the land colour the part of the south polar cap (below the last parallel covered by the tiles) that is on the
	 * visible side. The parallel is projected point by point; the points on the far side are put on the limb, so that the visible
	 * part of the cap is closed by the edge of the disk.
	 */
	private void fillSouthPolarCap(final Graphics2D g2, final double cosL, final double sinL, final double cosP, final double sinP,
			final double cx, final double cy){
		final Path2D cap = capPath;
		cap.reset();
		final double[] p = scratchPoint;
		int visible = 0;
		for(int i = 0; i < SOUTH_CAP_STEPS; i ++){
			final double lon = -180. + 360. * i / SOUTH_CAP_STEPS;
			if(projectToScreen(SOUTH_CAP_LATITUDE, lon, cosL, sinL, cosP, sinP, cx, cy, radiusPx, p))
				visible ++;
			else if(!projectToLimb(SOUTH_CAP_LATITUDE, lon, cosL, sinL, cosP, sinP, cx, cy, radiusPx, p))
				continue;

			if(i == 0)
				cap.moveTo(p[0], p[1]);
			else
				cap.lineTo(p[0], p[1]);
		}
		//a parallel wholly behind the globe would be flattened onto the whole limb: nothing of the cap is seen
		if(visible == 0)
			return;

		cap.closePath();
		g2.setColor(LAND_COLOR);
		g2.fill(cap);
	}


	/* ======================================================================
	 *                          Tile drawing
	 * ====================================================================== */

	private void drawTile(final Graphics2D g2, final int tx, final int ty, final int osmZoom,
			final double cosL, final double sinL, final double cosP, final double sinP,
			final double cx, final double cy){
		final int jxZoom = totalMapZoom - osmZoom;
		final Tile tile = tileFactory.getTile(tx, ty, jxZoom);
		if(tile == null)
			return;

		BufferedImage img = null;
		//how many levels above the tile the image comes from: 0 when the tile itself is loaded
		int shift = 0;
		if(tile.isLoaded())
			img = tile.getImage();
		else{
			TileRepaint.repaintWhenLoaded(listenedTiles, tile, this);

			//while the tile is on its way, the blurred part of a tile of a lower zoom already loaded stands in its place, so the
			//globe is never seen with holes that fill one at a time
			for(int a = 1; a <= MAX_FALLBACK_LEVELS && a <= osmZoom; a ++){
				final Tile ancestor = tileFactory.getTile(tx >> a, ty >> a, jxZoom + a);
				if(ancestor != null && ancestor.isLoaded() && ancestor.getImage() != null){
					img = ancestor.getImage();
					shift = a;
					break;
				}
			}
		}
		if(img == null)
			return;
		final int shiftMask = (1 << shift) - 1;
		final int offsetX = (tx & shiftMask) * TILE_SIZE;
		final int offsetY = (ty & shiftMask) * TILE_SIZE;

		final int sub = TILE_SIZE / SUBDIVISIONS;
		final double pxBase = tx * (double)TILE_SIZE;
		final double pyBase = ty * (double)TILE_SIZE;

		//each corner of the grid is shared by up to four sub-quads: it is projected once
		for(int k = 0; k < GRID; k ++){
			gridLon[k] = pixelToLon(pxBase + k * (double)sub, osmZoom);
			gridLat[k] = pixelToLat(pyBase + k * (double)sub, osmZoom);
		}
		final double[] p = scratchPoint;
		for(int j = 0; j < GRID; j ++)
			for(int i = 0; i < GRID; i ++){
				final int idx = j * GRID + i;
				if(projectToScreen(gridLat[j], gridLon[i], cosL, sinL, cosP, sinP, cx, cy, radiusPx, p))
					gridState[idx] = CORNER_VISIBLE;
				else if(projectToLimb(gridLat[j], gridLon[i], cosL, sinL, cosP, sinP, cx, cy, radiusPx, p))
					gridState[idx] = CORNER_LIMB;
				else{
					gridState[idx] = CORNER_NONE;
					continue;
				}
				gridX[idx] = p[0];
				gridY[idx] = p[1];
			}

		for(int j = 0; j < SUBDIVISIONS; j ++)
			for(int i = 0; i < SUBDIVISIONS; i ++){
				final int tl = j * GRID + i;
				final int tr = tl + 1;
				final int bl = tl + GRID;
				final int br = bl + 1;

				// Count how many corners are on the visible side.
				int visible = 0;
				if(gridState[tl] == CORNER_VISIBLE) visible ++;
				if(gridState[tr] == CORNER_VISIBLE) visible ++;
				if(gridState[br] == CORNER_VISIBLE) visible ++;
				if(gridState[bl] == CORNER_VISIBLE) visible ++;

				// All four corners on the far side: the sub-quad is completely
				// behind the globe and contributes nothing.
				if(visible == 0)
					continue;

				// Some corners are on the far side: they were projected onto the limb
				// so the visible portion of the sub-quad still reaches the edge
				// of the disk, instead of being dropped entirely.
				if(gridState[tl] == CORNER_NONE || gridState[tr] == CORNER_NONE || gridState[br] == CORNER_NONE
						|| gridState[bl] == CORNER_NONE)
					continue;

				final double sx0 = i * (double)sub;
				final double sy0 = j * (double)sub;
				final double sx1 = sx0 + sub;
				final double sy1 = sy0 + sub;

				drawTexturedQuad(g2, img, sx0, sy0, sx1, sy1, (offsetX + (int)sx0) >> shift, (offsetY + (int)sy0) >> shift,
					(offsetX + (int)sx1) >> shift, (offsetY + (int)sy1) >> shift, tl, tr, br, bl);
			}
	}

	/**
	 * Draws the sub-rectangle {@code (sx0, sy0)-(sx1, sy1)} of the given
	 * image onto the parallelogram defined by the four projected corners (indices into the corner grid of the tile being drawn).
	 * <p>
	 * The transform is an affine approximation built from three corners
	 * (top-left, top-right, bottom-left); the fourth corner
	 * (bottom-right) is only used as the clip boundary. With sub-quads
	 * small enough, the residual projective error is invisible.
	 * <p>
	 * The destination quad is expanded outward from its centroid by
	 * {@link #QUAD_EXPANSION_PX} before the transform and the clip are
	 * computed. This makes adjacent sub-quads overlap slightly, so the
	 * antialiased boundaries of neighboring quads do not leave a
	 * background-colored seam between them.
	 */
	private void drawTexturedQuad(final Graphics2D g2, final BufferedImage img,
		final double sx0, final double sy0, final double sx1, final double sy1,
		final int srcX0, final int srcY0, final int srcX1, final int srcY1,
		final int tl, final int tr, final int br, final int bl){
		final double dw = sx1 - sx0;
		final double dh = sy1 - sy0;
		if(dw <= 0. || dh <= 0.)
			return;

		// Expand the destination quad outward from its centroid. The source
		// rectangle is left unchanged, so the image content is scaled up
		// very slightly - imperceptible at the expansion magnitude used here.
		final double[] q = quad;
		expandQuad(tl, tr, br, bl, QUAD_EXPANSION_PX, q);
		final double eTLx = q[0], eTLy = q[1];
		final double eTRx = q[2], eTRy = q[3];
		final double eBRx = q[4], eBRy = q[5];
		final double eBLx = q[6], eBLy = q[7];

		final double m00 = (eTRx - eTLx) / dw;
		final double m10 = (eTRy - eTLy) / dw;
		final double m01 = (eBLx - eTLx) / dh;
		final double m11 = (eBLy - eTLy) / dh;
		final double b0 = eTLx - m00 * sx0 - m01 * sy0;
		final double b1 = eTLy - m10 * sx0 - m11 * sy0;

		quadTransform.setTransform(m00, m10, m01, m11, b0, b1);

		clipQuad.reset();
		clipQuad.moveTo(eTLx, eTLy);
		clipQuad.lineTo(eTRx, eTRy);
		clipQuad.lineTo(eBRx, eBRy);
		clipQuad.lineTo(eBLx, eBLy);
		clipQuad.closePath();

		final Shape oldClip = g2.getClip();
		final AffineTransform oldTransform = g2.getTransform();
		try{
			g2.clip(clipQuad);
			g2.transform(quadTransform);
			g2.drawImage(img,
				(int)sx0, (int)sy0, (int)sx1, (int)sy1,
				srcX0, srcY0, srcX1, srcY1,
				null);
		}
		finally{
			g2.setTransform(oldTransform);
			g2.setClip(oldClip);
		}
	}

	/**
	 * Expands a quadrilateral of the corner grid outward from its centroid by the given number
	 * of pixels. Each corner is moved along the ray that connects the
	 * centroid to the corner itself, so the shape stays similar to the
	 * original and no corner crosses another.
	 *
	 * @param tl       index of the top-left corner
	 * @param tr       index of the top-right corner
	 * @param br       index of the bottom-right corner
	 * @param bl       index of the bottom-left corner
	 * @param expandPx expansion distance, in pixels; may be zero
	 * @param out      receives the four expanded corners as {@code [tlx, tly, trx, try, brx, bry, blx, bly]}
	 */
	private void expandQuad(final int tl, final int tr, final int br, final int bl, final double expandPx, final double[] out){
		final double cx = (gridX[tl] + gridX[tr] + gridX[br] + gridX[bl]) / 4.;
		final double cy = (gridY[tl] + gridY[tr] + gridY[br] + gridY[bl]) / 4.;

		expandCorner(gridX[tl], gridY[tl], cx, cy, expandPx, out, 0);
		expandCorner(gridX[tr], gridY[tr], cx, cy, expandPx, out, 2);
		expandCorner(gridX[br], gridY[br], cx, cy, expandPx, out, 4);
		expandCorner(gridX[bl], gridY[bl], cx, cy, expandPx, out, 6);
	}

	/**
	 * Moves a single corner outward from the given center by the given
	 * number of pixels. When the corner coincides with the center (a
	 * degenerate quad), it is left unchanged.
	 */
	private static void expandCorner(final double px, final double py, final double cx, final double cy, final double expandPx,
			final double[] out, final int offset){
		final double dx = px - cx;
		final double dy = py - cy;
		final double len = Math.hypot(dx, dy);
		if(len < 1.e-9){
			out[offset] = px;
			out[offset + 1] = py;
			return;
		}

		final double scale = (len + expandPx) / len;
		out[offset] = cx + dx * scale;
		out[offset + 1] = cy + dy * scale;
	}


	/* ======================================================================
	 *                          Markers
	 * ====================================================================== */

	private void drawMarkers(final Graphics2D g2, final double cosL, final double sinL,
		final double cosP, final double sinP, final double cx, final double cy){
		drawRoutes(g2, cosL, sinL, cosP, sinP, cx, cy);

		//the buffers grow only when there are more markers than ever before
		final int total = markers.size();
		if(shownMarkers.length < total){
			shownMarkers = new GlobeMarker[total];
			shownX = new double[total];
			shownY = new double[total];
			clusterX = new int[total];
			clusterY = new int[total];
		}

		//only the near hemisphere
		final double[] p = scratchPoint;
		int n = 0;
		GlobeMarker selected = null;
		double selectedX = 0., selectedY = 0.;
		for(int k = 0; k < total; k ++){
			final GlobeMarker m = markers.get(k);
			if(!projectToScreen(m.latitude(), m.longitude(), cosL, sinL, cosP, sinP, cx, cy, radiusPx, p))
				continue;

			//the selected marker is always drawn on its own, as in the 2D map
			if(selectedId != null && selectedId.equals(m.id())){
				selected = m;
				selectedX = p[0];
				selectedY = p[1];
				continue;
			}
			shownMarkers[n] = m;
			shownX[n] = p[0];
			shownY[n] = p[1];
			n ++;
		}

		//the cells are laid on the sphere (in degrees, so many degrees as a cell is wide at the centre of the view), not on the window:
		//rotating the globe must not move a marker from a cell to the next one
		final double pxPerDeg = radiusPx / 90.;
		for(int i = 0; i < n; i ++){
			final GlobeMarker m = shownMarkers[i];
			clusterY[i] = (int)Math.floor(m.latitude() * pxPerDeg);
			final int band = Math.floorDiv(clusterY[i], ChronomapOverlayPainter.CLUSTER_CELL_PX);
			final double bandLat = (band + 0.5) * ChronomapOverlayPainter.CLUSTER_CELL_PX / pxPerDeg;
			clusterX[i] = (int)Math.floor(m.longitude() * pxPerDeg * Math.max(Math.cos(Math.toRadians(bandLat)), 0.05));
		}

		final List<GlobeBubble> bubbles = new ArrayList<>();
		final List<DrawnMarker> singles = new ArrayList<>();
		final List<ChronomapOverlayPainter.LabelRequest> labels = new ArrayList<>();
		for(final List<Integer> group : ChronomapOverlayPainter.cluster(clusterX, clusterY, n, ChronomapOverlayPainter.CLUSTER_CELL_PX)){
			if(group.size() == 1){
				final int i = group.getFirst();
				final GlobeMarker m = shownMarkers[i];
				final double x = shownX[i];
				final double y = shownY[i];
				g2.setColor(m.color());
				markerDot.setFrame(x - MARKER_RADIUS, y - MARKER_RADIUS, 2. * MARKER_RADIUS, 2. * MARKER_RADIUS);
				g2.fill(markerDot);
				g2.setColor(MARKER_BORDER);
				g2.draw(markerDot);

				singles.add(new DrawnMarker((int)x, (int)y, m.id(), m.tooltip()));
				labels.add(new ChronomapOverlayPainter.LabelRequest((int)x, (int)y, MARKER_RADIUS, m.label(), false));
				continue;
			}

			double sumX = 0., sumY = 0., sumLat = 0., sumLon = 0.;
			final List<String> ids = new ArrayList<>(group.size());
			final GlobeMarker first = shownMarkers[group.getFirst()];
			boolean sameSpot = true;
			for(final int i : group){
				final GlobeMarker gm = shownMarkers[i];
				sameSpot &= (Math.abs(gm.latitude() - first.latitude()) < 1.e-6
					&& Math.abs(gm.longitude() - first.longitude()) < 1.e-6);
				sumX += shownX[i];
				sumY += shownY[i];
				sumLat += gm.latitude();
				sumLon += gm.longitude();
				ids.add(gm.id());
			}
			final int size = group.size();
			final ChronomapOverlayPainter.ClusterHit hit = new ChronomapOverlayPainter.ClusterHit((int)(sumX / size),
				(int)(sumY / size), ChronomapOverlayPainter.bubbleRadius(size), ids);
			bubbles.add(new GlobeBubble(hit.x(), hit.y(), hit.radius(), sumLat / size, sumLon / size, ids, sameSpot));
			ChronomapOverlayPainter.drawBubble(g2, hit);
		}
		Arrays.fill(shownMarkers, 0, n, null);
		if(selected != null){
			final double x = selectedX;
			final double y = selectedY;
			g2.setColor(Color.WHITE);
			selectionHalo.setFrame(x - MARKER_RADIUS - 4., y - MARKER_RADIUS - 4., 2. * (MARKER_RADIUS + 4.),
				2. * (MARKER_RADIUS + 4.));
			g2.fill(selectionHalo);
			g2.setColor(selected.color());
			markerDot.setFrame(x - (MARKER_RADIUS + 1), y - (MARKER_RADIUS + 1), 2 * (MARKER_RADIUS + 1), 2 * (MARKER_RADIUS + 1));
			g2.fill(markerDot);
			g2.setColor(MARKER_BORDER);
			g2.draw(markerDot);

			singles.add(new DrawnMarker((int)x, (int)y, selected.id(), selected.tooltip()));
			labels.add(new ChronomapOverlayPainter.LabelRequest((int)x, (int)y, MARKER_RADIUS, selected.label(), false));
		}
		lastBubbles = bubbles;
		lastMarkers = singles;

		final List<Rectangle> occupied = new ArrayList<>(bubbles.size());
		for(final GlobeBubble b : bubbles)
			occupied.add(new Rectangle(b.x - b.radius, b.y - b.radius, b.radius * 2, b.radius * 2));
		ChronomapOverlayPainter.placeLabels(g2, labels, occupied, getWidth(), getHeight(), MARKER_LABEL, MARKER_LABEL_SHADOW);
	}

	/** Draws the great-circle arc of each travelling person, dashed, only where it lies on the near hemisphere. */
	private void drawRoutes(final Graphics2D g2, final double cosL, final double sinL,
			final double cosP, final double sinP, final double cx, final double cy){
		if(routes.isEmpty())
			return;

		final Graphics2D g = (Graphics2D)g2.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setStroke(ROUTE_STROKE);
		final double[] p = scratchPoint;
		for(int k = 0; k < routes.size(); k ++){
			final GlobeRoute r = routes.get(k);
			final double phi1 = Math.toRadians(r.fromLatitude()), lam1 = Math.toRadians(r.fromLongitude());
			final double phi2 = Math.toRadians(r.toLatitude()), lam2 = Math.toRadians(r.toLongitude());
			final double x1 = Math.cos(phi1) * Math.cos(lam1), y1 = Math.cos(phi1) * Math.sin(lam1), z1 = Math.sin(phi1);
			final double x2 = Math.cos(phi2) * Math.cos(lam2), y2 = Math.cos(phi2) * Math.sin(lam2), z2 = Math.sin(phi2);
			final double omega = Math.acos(Math.clamp(x1 * x2 + y1 * y2 + z1 * z2, -1., 1.));
			if(omega < 1.e-9)
				continue;

			g.setColor(routeColors[k]);
			final double sinOmega = Math.sin(omega);
			boolean hasPrev = false;
			double prevX = 0., prevY = 0.;
			for(int i = 0; i <= ROUTE_STEPS; i ++){
				final double t = i / (double)ROUTE_STEPS;
				final double a = Math.sin((1. - t) * omega) / sinOmega;
				final double b = Math.sin(t * omega) / sinOmega;
				final double x = a * x1 + b * x2, y = a * y1 + b * y2, z = a * z1 + b * z2;
				final double lat = Math.toDegrees(Math.atan2(z, Math.hypot(x, y)));
				final double lon = Math.toDegrees(Math.atan2(y, x));
				final boolean onNearSide = projectToScreen(lat, lon, cosL, sinL, cosP, sinP, cx, cy, radiusPx, p);
				if(onNearSide && hasPrev){
					routeSegment.setLine(prevX, prevY, p[0], p[1]);
					g.draw(routeSegment);
				}
				hasPrev = onNearSide;
				prevX = p[0];
				prevY = p[1];
			}
		}
		g.dispose();
	}

	/** @return	The tooltip of the bubble or of the marker at the point, or {@code null} when there is none. */
	private String tooltipAt(final int x, final int y){
		for(final GlobeBubble b : lastBubbles)
			if(Math.hypot(b.x - x, b.y - y) <= b.radius)
				return I18N.t("text.chronomap.bubble.tooltip").replace("{0}", Integer.toString(b.ids.size()));

		DrawnMarker best = null;
		double bestDistance = MARKER_RADIUS + 3;
		for(final DrawnMarker m : lastMarkers){
			final double d = Math.hypot(m.x - x, m.y - y);
			if(d < bestDistance){
				bestDistance = d;
				best = m;
			}
		}
		return (best != null? best.tooltip: null);
	}

	/**
	 * A click on a bubble brings it to the centre and one zoom level closer, as in the 2D map; when the people in it cannot be
	 * told apart (same place, or already at the closest level) their list is offered. A click on a marker selects it.
	 */
	private void clickAt(final int x, final int y){
		for(final GlobeBubble b : lastBubbles)
			if(Math.hypot(b.x - x, b.y - y) <= b.radius){
				final boolean closest = (radiusPx >= maxRadiusPx);
				if(!b.sameSpot && !closest){
					centerLatDeg = clamp(b.latitude, -89.99, 89.99);
					centerLonDeg = normalizeLon(b.longitude);
					radiusPx = clamp(radiusPx * 2., minRadiusPx, maxRadiusPx);
					repaint();
				}
				if(b.sameSpot || closest)
					bubbleListener.accept(b.ids, new Point(x, y));
				return;
			}

		DrawnMarker best = null;
		double bestDistance = MARKER_RADIUS + 3;
		for(final DrawnMarker m : lastMarkers){
			final double d = Math.hypot(m.x - x, m.y - y);
			if(d < bestDistance){
				bestDistance = d;
				best = m;
			}
		}
		if(best != null)
			markerListener.accept(best.id);
	}


	/* ======================================================================
	 *                          Projection
	 * ====================================================================== */

	/**
	 * Projects a point on the sphere to screen coordinates, using an
	 * orthographic projection. Returns {@code null} when the point lies
	 * on the far hemisphere.
	 * <p>
	 * The rotation brings the camera center to {@code (1, 0, 0)} in the
	 * sphere frame, so that the visible hemisphere is exactly
	 * {@code x2 > 0}. Screen X is the rotated Y axis, screen Y is the
	 * negated rotated Z axis (so the globe's north is up).
	 */
	private static boolean projectToScreen(final double latDeg, final double lonDeg,
			final double cosL, final double sinL, final double cosP, final double sinP,
			final double cx, final double cy, final double R, final double[] out){
		final double phi = Math.toRadians(latDeg);
		final double lambda = Math.toRadians(lonDeg);
		final double cosPhi = Math.cos(phi);

		final double x = cosPhi * Math.cos(lambda);
		final double y = cosPhi * Math.sin(lambda);
		final double z = Math.sin(phi);

		// Rotation around z by -centerLon, then around y by +centerLat.
		final double x1 = cosL * x + sinL * y;
		final double y1 = -sinL * x + cosL * y;
		final double z1 = z;

		final double x2 = cosP * x1 + sinP * z1;
		final double y2 = y1;
		final double z2 = -sinP * x1 + cosP * z1;

		if(x2 <= 0.)
			return false;

		out[0] = cx + R * y2;
		out[1] = cy - R * z2;
		return true;
	}

	/**
	 * Projects a point on the far hemisphere onto the visible limb.
	 * <p>
	 * Used by the tile renderer to keep sub-quads that straddle the edge
	 * of the visible disk. When one or more corners of a sub-quad lie on
	 * the far side, projecting them onto the limb preserves the shape of
	 * the visible portion, so the tile reaches the edge of the globe
	 * instead of being dropped.
	 * <p>
	 * The limb is the great circle {@code x2 = 0} in the rotated frame.
	 * The limb point in the direction of the given geographic location is
	 * obtained by normalizing the {@code (y2, z2)} component.
	 *
	 * @return the screen coordinates of the limb point, or {@code null}
	 *         when the direction is degenerate
	 */
	private static boolean projectToLimb(final double latDeg, final double lonDeg,
			final double cosL, final double sinL, final double cosP, final double sinP,
			final double cx, final double cy, final double R, final double[] out){
		final double phi = Math.toRadians(latDeg);
		final double lambda = Math.toRadians(lonDeg);
		final double cosPhi = Math.cos(phi);

		final double x = cosPhi * Math.cos(lambda);
		final double y = cosPhi * Math.sin(lambda);
		final double z = Math.sin(phi);

		final double x1 = cosL * x + sinL * y;
		final double y1 = -sinL * x + cosL * y;
		final double z1 = z;

		final double y2 = y1;
		final double z2 = -sinP * x1 + cosP * z1;

		final double norm = Math.hypot(y2, z2);
		if(norm < 1.e-9)
			return false;

		out[0] = cx + R * (y2 / norm);
		out[1] = cy - R * (z2 / norm);
		return true;
	}

	/**
	 * Web Mercator inverse of the horizontal axis: world-pixel column at the given OSM zoom
	 * level to the longitude (degrees).
	 */
	private static double pixelToLon(final double px, final int osmZoom){
		final double worldSize = TILE_SIZE * (double)(1 << osmZoom);
		return (px / worldSize) * 360. - 180.;
	}

	/** Web Mercator inverse of the vertical axis: world-pixel row at the given OSM zoom level to the latitude (degrees). */
	private static double pixelToLat(final double py, final int osmZoom){
		final double worldSize = TILE_SIZE * (double)(1 << osmZoom);
		final double n = Math.PI - 2. * Math.PI * py / worldSize;
		return Math.toDegrees(Math.atan(Math.sinh(n)));
	}

	/**
	 * Converts a longitude to a tile column index at the given OSM zoom.
	 */
	private static int lonToTileX(final double lon, final int osmZoom){
		final double worldSize = TILE_SIZE * (double)(1 << osmZoom);
		final double px = (lon + 180.) / 360. * worldSize;
		return (int)Math.floor(px / TILE_SIZE);
	}

	/**
	 * Converts a latitude to a tile row index at the given OSM zoom.
	 * Higher latitude means lower row index (tiles are indexed top-down).
	 * The latitude is clamped to the Web Mercator valid range.
	 */
	private static int latToTileY(final double lat, final int osmZoom){
		final double worldSize = TILE_SIZE * (double)(1 << osmZoom);
		final double latRad = Math.toRadians(Math.clamp(lat, -85.0511, 85.0511));
		final double py = (1. - Math.log(Math.tan(latRad) + 1. / Math.cos(latRad)) / Math.PI) / 2. * worldSize;
		return (int)Math.floor(py / TILE_SIZE);
	}

	/**
	 * Computes the inclusive range of tile indices that can possibly
	 * intersect the visible portion of the globe.
	 * <p>
	 * The visible portion of the sphere is a spherical cap centered on the
	 * current camera center. The cap's angular radius is derived from the
	 * ratio between the maximum screen distance from the panel center and
	 * the globe radius. That cap is then converted to a conservative
	 * lat/lon bounding box, which in turn is converted to tile indices at
	 * the requested zoom.
	 * <p>
	 * The bounding box is deliberately over-inclusive (one tile of margin
	 * on each side, and the longitude extent is computed at the latitude
	 * closest to the pole), so no tile that should be drawn is excluded.
	 * The result is stored as {@code [txMin, txMax, tyMin, tyMax]}.
	 *
	 * @param osmZoom the OSM zoom level
	 * @param w       the panel width
	 * @param h       the panel height
	 * @param out     receives the tile range
	 */
	private void computeVisibleTileRange(final int osmZoom, final int w, final int h, final int[] out){
		final int numTiles = 1 << osmZoom;

		// Full range: no filtering needed at low zoom levels, where the
		// number of tiles is small.
		if(osmZoom <= 3){
			setRange(out, 0, numTiles - 1, 0, numTiles - 1);
			return;
		}

		final double cx = w / 2.;
		final double cy = h / 2.;
		final double maxDx = Math.max(cx, w - cx);
		final double maxDy = Math.max(cy, h - cy);
		final double dMax = Math.hypot(maxDx, maxDy);

		// Angular radius of the visible cap, in degrees.
		final double sinDelta = Math.min(1., dMax / radiusPx);
		final double deltaDeg = Math.toDegrees(Math.asin(sinDelta));

		// If the cap spans almost the entire visible hemisphere, skip the
		// filter: it would not reduce the count.
		if(deltaDeg >= 89.){
			setRange(out, 0, numTiles - 1, 0, numTiles - 1);
			return;
		}

		// One tile of margin, in degrees, on each side.
		final double tileDeg = 360. / numTiles;

		final double latMin = Math.max(-85.05, centerLatDeg - deltaDeg - tileDeg);
		final double latMax = Math.min(85.05, centerLatDeg + deltaDeg + tileDeg);

		// Longitude extent: use the pole-facing latitude of the cap, where
		// the cap spans the widest longitude range.
		final double polewardLat = Math.min(89., Math.abs(centerLatDeg) + deltaDeg);
		final double cosPoleward = Math.max(1.e-3, Math.cos(Math.toRadians(polewardLat)));
		final double deltaLon = deltaDeg / cosPoleward + tileDeg;

		final int tyMin = Math.max(0, latToTileY(latMax, osmZoom));
		final int tyMax = Math.min(numTiles - 1, latToTileY(latMin, osmZoom));

		int txMin;
		int txMax;
		if(deltaLon >= 180.){
			// The cap wraps around the pole, covering all longitudes.
			txMin = 0;
			txMax = numTiles - 1;
		}
		else{
			final double lonMin = centerLonDeg - deltaLon;
			final double lonMax = centerLonDeg + deltaLon;
			if(lonMin < -180. || lonMax > 180.){
				// Wraps around the antimeridian. Conservative: take the
				// full range, which is safe and rarely encountered.
				txMin = 0;
				txMax = numTiles - 1;
			}
			else{
				txMin = Math.max(0, lonToTileX(lonMin, osmZoom));
				txMax = Math.min(numTiles - 1, lonToTileX(lonMax, osmZoom));
			}
		}

		setRange(out, txMin, txMax, tyMin, tyMax);
	}

	private static void setRange(final int[] out, final int txMin, final int txMax, final int tyMin, final int tyMax){
		out[0] = txMin;
		out[1] = txMax;
		out[2] = tyMin;
		out[3] = tyMax;
	}


	/* ======================================================================
	 *                          Interaction
	 * ====================================================================== */

	private void installListeners(){
		final MouseAdapter adapter = new MouseAdapter(){
			@Override
			public void mousePressed(final MouseEvent e){
				if(!SwingUtilities.isLeftMouseButton(e))
					return;

				dragStart = e.getPoint();
				dragStartLat = centerLatDeg;
				dragStartLon = centerLonDeg;
				setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
			}

			@Override
			public void mouseClicked(final MouseEvent e){
				if(SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1)
					clickAt(e.getX(), e.getY());
			}

			@Override
			public void mouseMoved(final MouseEvent e){
				setToolTipText(tooltipAt(e.getX(), e.getY()));
			}

			@Override
			public void mouseReleased(final MouseEvent e){
				dragStart = null;
				setCursor(Cursor.getDefaultCursor());
			}

			@Override
			public void mouseDragged(final MouseEvent e){
				if(dragStart == null)
					return;

				final int dx = e.getX() - dragStart.x;
				final int dy = e.getY() - dragStart.y;

				// 90° of arc = one radius on screen, so degrees-per-pixel
				// is 90 / R. This makes the globe feel "sticky" at any size.
				final double degPerPx = 90. / radiusPx;

				centerLonDeg = normalizeLon(dragStartLon - dx * degPerPx);
				centerLatDeg = clamp(dragStartLat + dy * degPerPx, -89.99, 89.99);

				repaint();
			}

			@Override
			public void mouseWheelMoved(final MouseWheelEvent e){
				//one notch is one zoom level, as in the 2D map
				final double factor = Math.pow(2., -e.getPreciseWheelRotation());
				radiusPx = clamp(radiusPx * factor, minRadiusPx, maxRadiusPx);

				repaint();
			}
		};
		addMouseListener(adapter);
		addMouseMotionListener(adapter);
		addMouseWheelListener(adapter);
	}


	/* ======================================================================
	 *                          Helpers
	 * ====================================================================== */

	/**
	 * Chooses the OSM zoom level that best matches the current globe
	 * radius. The equator on screen is about {@code 2πR} pixels long;
	 * the tile pyramid at zoom Z is {@code 256 · 2^Z} pixels long. The
	 * chosen zoom is the closest power of two. Capped at
	 * {@link #MAX_OSM_ZOOM} to keep the number of tiles manageable.
	 */
	private static int computeZoomForRadius(final double radiusPx){
		final double target = 2. * Math.PI * radiusPx;
		final int zoom = (int)Math.round(Math.log(target / TILE_SIZE) / Math.log(2));
		return Math.clamp(zoom, 0, MAX_OSM_ZOOM);
	}

	private static double clamp(final double v, final double min, final double max){
		return Math.clamp(v, min, max);
	}

	private static double normalizeLon(final double lon){
		double l = lon;
		while(l < -180.)
			l += 360.;
		while(l > 180.)
			l -= 360.;
		return l;
	}

}

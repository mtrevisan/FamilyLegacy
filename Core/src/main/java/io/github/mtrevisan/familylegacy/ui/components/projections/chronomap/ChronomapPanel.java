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
import io.github.mtrevisan.familylegacy.chronomap.PlaceCoordinateResolver;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.GeoCoordinate;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.ComponentOrientations;
import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;
import org.jxmapviewer.JXMapViewer;
import org.jxmapviewer.OSMTileFactoryInfo;
import org.jxmapviewer.input.PanMouseInputListener;
import org.jxmapviewer.input.ZoomMouseWheelListenerCursor;
import org.jxmapviewer.viewer.GeoPosition;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.MouseInputListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Panel that shows a map of the places where the events of the visible
 * individuals happened, filtered by a zoomable timeline.
 *
 * <p>The panel can be used standalone (it owns its own timeline, which
 * is embedded at the bottom of the panel) or as part of a
 * {@link ChronomapWorkspace} (it receives a shared timeline and a
 * shared {@link WorkspaceSelection} from outside). In the latter case
 * the timeline is not embedded, because the workspace installs it
 * below both the map and the list.</p>
 *
 * <p><b>View modes.</b> The center component can be either the 2D
 * {@link JXMapViewer} or the pseudo-3D {@link Pseudo3DGlobePanel}. The
 * two views share the same tile factory and the same geographic center
 * of the panel: switching mode preserves the coordinate that sits at
 * the center of the panel, so the transition does not move the user's
 * focus. The mode is controlled by the {@code 2D} and {@code 3D}
 * toggle buttons and by the {@code Ctrl+2} and {@code Ctrl+3}
 * shortcuts.</p>
 *
 * <p><b>Historical maps and base map.</b> The modern OpenStreetMap
 * layer is the <em>base map</em> of the {@link JXMapViewer}: it is
 * always enabled and is not exposed as a layer. Historical maps are
 * rendered as semi-transparent overlays on top of the base map, via a
 * {@link MapWarperTileOverlayPainter} inserted at the bottom of the
 * layer stack (below images and markers). The overlay's
 * {@link MapWarperTileFactoryInfo} is built with the <em>same</em>
 * {@code totalMapZoom} as the OSM factory, so that world-pixel
 * coordinates coincide and the overlay lines up with the base map.</p>
 */
public class ChronomapPanel extends JPanel{

	// Global view constants
	private static final GeoPosition WORLD_CENTER = new GeoPosition(0., 0.);
	private static final int WORLD_ZOOM = 18;

	/** Radius in pixels within which a click is considered a marker hit. */
	private static final int MARKER_HIT_RADIUS_PX = 10;
	/** Zoom level (2D map, smaller is closer) used to center on an individual. */
	private static final int FOCUS_ZOOM = 4;
	private static final int BUBBLE_MENU_ROWS = 20;
	/** Minimum globe radius, as a fraction of the smaller side of the viewport, used to center on an individual. */
	private static final double FOCUS_GLOBE_RADIUS_FACTOR = 1.5;

	/** Action key for the {@code Alt+2} shortcut (show the 2D map). */
	private static final String ACTION_SHOW_2D = "show2D";
	/** Action key for the {@code Alt+3} shortcut (show the 3D globe). */
	private static final String ACTION_SHOW_3D = "show3D";


	private final ChronomapIndex index;
	/** Told when the index is rebuilt; taken off the index when the panel leaves the screen (the index may be shared and outlive it). */
	private final Runnable rebuildListener = () -> SwingUtilities.invokeLater(this::populateEventTypeMenu);
	private final ChronomapTimeline timeline;
	private final WorkspaceSelection selection;
	private final boolean ownsTimeline;

	private final JXMapViewer mapViewer = new JXMapViewer();

	private CancellableTileFactory osmTileFactory;
	private HistoricalMapOverlays historicalMaps;


	private final ChronomapLayerManager layerManager = new ChronomapLayerManager();
	private final ChronomapOverlayPainter markerLayer;
	private final ChronomapImageOverlayLayer imageLayer;

	private final JCheckBox showUncertaintyCheckBox = new JCheckBox(I18N.t("checkbox.show_uncertainty"), true);

	private final Map<String, JCheckBoxMenuItem> eventTypeItems = new LinkedHashMap<>();
	private final JPopupMenu eventsMenu = new JPopupMenu();

	/* ======================================================================
	 *                          View mode
	 * ====================================================================== */

	/**
	 * {@code true} when the 3D globe is replacing the 2D map as the
	 * center component. Controlled by the {@code 2D} and {@code 3D}
	 * toggle buttons and by the {@code Ctrl+2} / {@code Ctrl+3}
	 * shortcuts.
	 */
	private boolean globeModeActive;

	/** The zoom level of the 2D map, and the radius of the globe that was made from it, when the globe was last shown. */
	private int zoomOfMapWhenGlobeShown = Integer.MIN_VALUE;
	private double globeRadiusWhenGlobeShown;

	/**
	 * The 3D globe instance, created lazily on the first switch to 3D.
	 * Kept alive so that the camera state (center, radius) survives a
	 * switch back to the 2D map.
	 */
	private Pseudo3DGlobePanel globePanel;

	/**
	 * The two view toggle buttons. They belong to the same
	 * {@link ButtonGroup}, so exactly one is selected at any time and
	 * the selected one reflects the current mode. The group is kept as
	 * a field so the selection can be updated programmatically when the
	 * view is switched from the keyboard.
	 */
	private final JToggleButton button2D = new JToggleButton("2D");
	private final JToggleButton button3D = new JToggleButton("3D");
	private final ButtonGroup viewModeGroup = new ButtonGroup();

	private final JButton resetButton = new JButton(I18N.t("button.reset_view"));
	/** True while the map is exactly in the state produced by the last {@link #resetView()}. */
	private boolean viewIsReset;
	private boolean applyingReset;
	private final JButton geocodeButton = new JButton(I18N.t("button.geocode_places"));
	private final JButton retryGeocodeButton = new JButton(I18N.t("button.geocode_retry"));
	private final GeocodingProgressPanel geocodingProgress = new GeocodingProgressPanel();
	private SwingWorker<Integer, ?> geocodingWorker;



	/* ======================================================================
	 *                          Factories
	 * ====================================================================== */

	/**
	 * Creates a standalone panel with its own timeline and no shared
	 * selection. The timeline is embedded at the bottom of the panel.
	 */
	public static ChronomapPanel create(final FLEFModel model){
		final Path cacheFile = Path.of(System.getProperty("user.home"), ".familylegacy", "geocoding.properties");
		final PlaceCoordinateResolver placeResolver = new PlaceCoordinateResolver(model, cacheFile);
		final ChronomapIndex index = new ChronomapIndex(model, placeResolver);
		return create(model, index, placeResolver);
	}

	/**
	 * Creates a standalone panel using an externally supplied index and
	 * resolver. The timeline is created internally.
	 */
	public static ChronomapPanel create(final FLEFModel model, final ChronomapIndex index,
			final PlaceCoordinateResolver placeResolver){
		return new ChronomapPanel(model, index, placeResolver, null, null);
	}

	/**
	 * Creates a panel that shares the given timeline and selection with
	 * other views. The timeline is not embedded, because the enclosing
	 * workspace installs it below the split pane.
	 */
	public static ChronomapPanel create(final FLEFModel model, final ChronomapIndex index,
			final PlaceCoordinateResolver placeResolver, final ChronomapTimeline timeline,
			final WorkspaceSelection selection){
		return new ChronomapPanel(model, index, placeResolver, timeline, selection);
	}


	private ChronomapPanel(final FLEFModel model, final ChronomapIndex index,
			final PlaceCoordinateResolver placeResolver, final ChronomapTimeline timeline,
			final WorkspaceSelection selection){
		//a map, a globe, a time axis: drawn the same way whatever the language is
		ComponentOrientations.keepLeftToRight(this);
		this.index = index;
		this.markerLayer = new ChronomapOverlayPainter(model, index);
		this.imageLayer = new ChronomapImageOverlayLayer();

		// A null timeline means "standalone": the panel creates and owns
		// its own, and embeds it in its layout. A non-null timeline is
		// shared with the workspace, which is responsible for embedding it.
		this.ownsTimeline = (timeline == null);
		this.timeline = (timeline != null? timeline: new ChronomapTimeline());
		this.selection = selection;

		// Painting order (bottom-to-top):
		//   1. historical map overlay (inserted later at index 0)
		//   2. image overlays
		//   3. markers (with labels and trails)
		// The modern base map is the viewer's tile factory, always below
		// all layers.
		layerManager.addLayer(imageLayer);
		layerManager.addLayer(markerLayer);

		setupViewButtons();

		configureTileFactory();
		buildUI();
		configureInteraction();
		wireSelection();
		setupViewShortcuts();

		this.timeline.withTimeListener(jdn -> {
			markerLayer.setCurrentTime(jdn);
			historicalMaps.setCurrentTime(jdn);

			if(globeModeActive)
				refreshGlobeMarkers();

			mapViewer.repaint();
		});

		final long[] range = index.computeGlobalDateRange();
		if(range != null && range[0] < range[1])
			// setDomain automatically defaults to range[1] (most recent date)
			// and notifies timeListener to sync markerLayer and overlay.
			this.timeline.setDomain(range[0], range[1]);

		showUncertaintyCheckBox.addActionListener(e -> {
			markerLayer.setShowUncertainty(showUncertaintyCheckBox.isSelected());

			mapViewer.repaint();
		});

		geocodeButton.setToolTipText(I18N.t("tooltip.geocode_places"));
		geocodeButton.addActionListener(e -> startGeocoding(placeResolver));
		retryGeocodeButton.setToolTipText(I18N.t("tooltip.geocode_retry"));
		retryGeocodeButton.addActionListener(e -> {
			final JPopupMenu menu = new JPopupMenu();
			final JMenuItem retryFailed = new JMenuItem(I18N.t("menu.geocode_retry_failed"));
			retryFailed.addActionListener(ev -> {
				placeResolver.forgetFailures();
				startGeocoding(placeResolver);
			});
			menu.add(retryFailed);
			final JMenuItem retryAll = new JMenuItem(I18N.t("menu.geocode_retry_all"));
			retryAll.addActionListener(ev -> {
				placeResolver.forgetAll();
				index.rebuild();
				mapViewer.repaint();
				if(globeModeActive)
					refreshGlobeMarkers();
				startGeocoding(placeResolver);
			});
			menu.add(retryAll);
			menu.show(retryGeocodeButton, 0, retryGeocodeButton.getHeight());
		});
		startGeocoding(placeResolver);

		//every tile factory has its own pool of threads and its cache of tiles: they are released with the window
		addHierarchyListener(e -> {
			if((e.getChangeFlags() & HierarchyEvent.DISPLAYABILITY_CHANGED) != 0 && !isDisplayable())
				releaseTileFactories();
		});
	}

	/** Starts the geocoding of the unresolved places, unless a run is already in progress. */
	private void startGeocoding(final PlaceCoordinateResolver placeResolver){
		if(geocodingWorker != null && !geocodingWorker.isDone())
			return;

		geocodingWorker = GeocodingWorker.start(geocodingProgress, placeResolver, () -> {
			index.rebuild();

			mapViewer.repaint();

			if(globeModeActive)
				refreshGlobeMarkers();
		});

		//the button is enabled only if there is something left to geocode, and no run is in progress
		geocodeButton.setEnabled(false);
		//the retry is possible whenever no run is in progress (the results of a run can be thrown away)
		retryGeocodeButton.setEnabled(geocodingWorker == null);
		if(geocodingWorker != null)
			geocodingWorker.addPropertyChangeListener(evt -> {
				if("state".equals(evt.getPropertyName()) && evt.getNewValue() == SwingWorker.StateValue.DONE)
					SwingUtilities.invokeLater(() -> {
						geocodeButton.setEnabled(placeResolver.hasMissingPlaces());
						retryGeocodeButton.setEnabled(true);
					});
			});
	}

	@Override
	public void addNotify(){
		super.addNotify();

		//(a panel that is shown again is told again; the listener is a set member, so adding it twice does no harm to the count)
		index.removeRebuildListener(rebuildListener);
		index.addRebuildListener(rebuildListener);
	}

	@Override
	public void removeNotify(){
		index.removeRebuildListener(rebuildListener);

		super.removeNotify();
	}

	/** The tile factories recreate their pool of threads when they are needed again, so releasing them is always safe. */
	private void releaseTileFactories(){
		if(osmTileFactory != null)
			osmTileFactory.dispose();
		historicalMaps.dispose();
	}


	/* ======================================================================
	 *                          Selection wiring
	 * ====================================================================== */

	/**
	 * Wires the shared selection so that:
	 * <ul>
	 *   <li>a selection made elsewhere highlights the marker on the map;</li>
	 *   <li>a single click on a marker selects the individual in the
	 *       workspace, which in turn highlights the row in the list.</li>
	 * </ul>
	 * Does nothing when no shared selection has been provided.
	 */
	private void wireSelection(){
		if(selection == null)
			return;

		// Selection made outside: highlight the marker.
		selection.addListener(id -> {
			markerLayer.setSelectedId(id);
			if(globePanel != null)
				globePanel.setSelectedId(id);

			mapViewer.repaint();
		});

		// Request made outside (e.g. "Center on map" in the agora): center and zoom on the individual.
		selection.addFocusListener(this::focusOnIndividual);

		// Click on the map: hit-test markers and select the closest one.
		mapViewer.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(!SwingUtilities.isLeftMouseButton(e))
					return;
				if(e.getClickCount() != 1)
					return;

				//a bubble covers the markers under it: it is opened first
				final ChronomapOverlayPainter.ClusterHit bubble = markerLayer.clusterAt(e.getX(), e.getY());
				if(bubble != null){
					openBubble(bubble, e.getX(), e.getY());
					return;
				}

				final String hit = findMarkerAt(e.getX(), e.getY());
				if(hit != null)
					selection.select(hit);
			}
		});
	}

	/** @return	The tooltip of the bubble or of the marker at the point, or {@code null} when there is none. */
	private String markerTooltip(final int x, final int y){
		final ChronomapOverlayPainter.ClusterHit bubble = markerLayer.clusterAt(x, y);
		if(bubble != null)
			return I18N.t("text.chronomap.bubble.tooltip").replace("{0}", Integer.toString(bubble.ids().size()));

		final String id = findMarkerAt(x, y);
		return (id != null? markerLayer.labelFor(id): null);
	}

	/**
	 * Zooms on the members of a bubble; when the zoom cannot separate them (same place, or already at the closest level) it lists
	 * their names in a menu, so that each one can be selected.
	 */
	private void openBubble(final ChronomapOverlayPainter.ClusterHit bubble, final int x, final int y){
		final double now = timeline.getCurrentTime();
		final Set<GeoPosition> points = new LinkedHashSet<>();
		for(final String id : bubble.ids()){
			final ChronomapOverlayPainter.InterpolatedPosition state = ChronomapOverlayPainter.interpolatePosition(mapViewer,
				markerLayer.anchorsOf(id), now);
			if(state != null)
				points.add(new GeoPosition(state.coordinate().latitude(), state.coordinate().longitude()));
		}

		final int zoomBefore = mapViewer.getZoom();
		if(points.size() > 1){
			mapViewer.zoomToBestFit(points, 0.8);
			//a smaller zoom value is a closer view
			if(mapViewer.getZoom() < zoomBefore)
				return;
		}

		showPeopleMenu(mapViewer, new ArrayList<>(bubble.ids()), x, y);
	}

	/** Lists the names of the people in a menu at the point, so that each one can be selected (map and globe alike). */
	private void showPeopleMenu(final Component invoker, final List<String> ids, final int x, final int y){
		//the list scrolls when it is long, so that nobody is left out
		final JPopupMenu menu = new JPopupMenu();
		final DefaultListModel<String> labels = new DefaultListModel<>();
		for(final String id : ids)
			labels.addElement(markerLayer.labelFor(id));
		final JList<String> list = new JList<>(labels);
		list.setVisibleRowCount(Math.min(ids.size(), BUBBLE_MENU_ROWS));
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseReleased(final MouseEvent e){
				final int row = list.locationToIndex(e.getPoint());
				if(row < 0 || !list.getCellBounds(row, row).contains(e.getPoint()))
					return;

				menu.setVisible(false);
				selection.select(ids.get(row));
			}
		});
		list.addMouseMotionListener(new MouseAdapter(){
			@Override
			public void mouseMoved(final MouseEvent e){
				list.setSelectedIndex(list.locationToIndex(e.getPoint()));
			}
		});
		//keys: arrows move, Enter chooses, Esc closes
		list.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "choose");
		list.getActionMap().put("choose", new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				final int row = list.getSelectedIndex();
				if(row >= 0){
					menu.setVisible(false);
					selection.select(ids.get(row));
				}
			}
		});
		list.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
		list.getActionMap().put("close", new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				menu.setVisible(false);
			}
		});
		list.setSelectedIndex(0);
		menu.add(new JScrollPane(list));
		menu.setFocusable(true);
		menu.show(invoker, x, y);
		SwingUtilities.invokeLater(list::requestFocusInWindow);
	}

	/**
	 * Centers the view on the position of the individual at the current time, and zooms in (never out) to a regional level.
	 * Does nothing if the individual cannot be placed (no anchors, or not alive at the current time).
	 */
	private void focusOnIndividual(final String id){
		final List<ChronomapIndex.GeoAnchor> anchors = markerLayer.anchorsOf(id);
		if(anchors.isEmpty() || !index.isAliveAt(id, timeline.getCurrentTime()))
			return;

		final ChronomapOverlayPainter.InterpolatedPosition state = ChronomapOverlayPainter.interpolatePosition(null, anchors,
			timeline.getCurrentTime());
		if(state == null)
			return;

		final GeoCoordinate pos = state.coordinate();
		if(pos == null || !Double.isFinite(pos.latitude()) || !Double.isFinite(pos.longitude())
				|| Math.abs(pos.latitude()) > 90. || Math.abs(pos.longitude()) > 180.)
			return;

		if(globeModeActive){
			globePanel.setCenter(pos.latitude(), pos.longitude());
			final int viewportMin = Math.min(getWidth(), getHeight());
			globePanel.setRadius(Math.max(globePanel.getRadius(), viewportMin * FOCUS_GLOBE_RADIUS_FACTOR));

			refreshGlobeMarkers();
			globePanel.repaint();
		}
		else{
			mapViewer.setAddressLocation(new GeoPosition(pos.latitude(), pos.longitude()));
			//a smaller zoom value is a closer view
			mapViewer.setZoom(Math.min(mapViewer.getZoom(), FOCUS_ZOOM));
		}
	}

	/**
	 * Returns the id of the closest visible marker within
	 * {@link #MARKER_HIT_RADIUS_PX} pixels of the given point, or
	 * {@code null} when no marker is near enough.
	 * <p>
	 * The liveness test is applied before the geometric distance, so
	 * markers that the paint pipeline decided not to draw (because the
	 * owner is dead or not yet born at the current time) cannot be hit.
	 */
	private String findMarkerAt(final int x, final int y){
		final double now = timeline.getCurrentTime();
		String bestId = null;
		double bestDistance = MARKER_HIT_RADIUS_PX;

		for(final String id : markerLayer.getVisibleIndividuals()){
			final List<ChronomapIndex.GeoAnchor> anchors = markerLayer.anchorsOf(id);
			if(anchors.isEmpty())
				continue;

			if(!index.isAliveAt(id, now))
				continue;

			final ChronomapOverlayPainter.InterpolatedPosition state =
				ChronomapOverlayPainter.interpolatePosition(mapViewer, anchors, now);
			if(state == null)
				continue;

			final GeoCoordinate pos = state.coordinate();
			final Point2D p = mapViewer.convertGeoPositionToPoint(
				new GeoPosition(pos.latitude(), pos.longitude()));
			final double d = p.distance(x, y);
			if(d < bestDistance){
				bestDistance = d;
				bestId = id;
			}
		}
		return bestId;
	}

	/* ======================================================================
	 *                          Public API
	 * ====================================================================== */

	public void setIndividuals(final Collection<String> ids){
		final List<String> visible = (ids != null? List.copyOf(ids): List.of());
		markerLayer.setVisibleIndividuals(visible);

		if(globeModeActive)
			refreshGlobeMarkers();

		mapViewer.repaint();

		resetView();
	}

	/**
	 * @param types	The event types to show: {@code null} shows all of them, an empty set none (only the attributes remain).
	 */
	public void setEnabledEventTypes(final Set<String> types){
		markerLayer.setEnabledEventTypes(types);

		if(globeModeActive)
			refreshGlobeMarkers();
		mapViewer.repaint();
	}

	public void addImageOverlay(final Image image, final GeoPosition northWest, final GeoPosition southEast,
			final float alpha){
		imageLayer.addOverlay(image, northWest, southEast, alpha);

		mapViewer.repaint();
	}

	public void clearImageOverlays(){
		imageLayer.clearOverlays();

		mapViewer.repaint();
	}

	public List<ChronomapLayer> layers(){
		return layerManager.layers();
	}

	public void setLayerVisible(final ChronomapLayer layer, final boolean visible){
		layerManager.setVisible(layer, visible);

		mapViewer.repaint();
	}

	public void resetView(){
		final double now = timeline.getCurrentTime();
		final Set<GeoPosition> points = new LinkedHashSet<>();

		// Collect current position at 'now' for all visible individuals
		for(final String id : markerLayer.getVisibleIndividuals()){
			final List<ChronomapIndex.GeoAnchor> anchors = markerLayer.anchorsOf(id);
			if(anchors.isEmpty())
				continue;
			if(!index.isAliveAt(id, now))
				continue;

			final ChronomapOverlayPainter.InterpolatedPosition state =
				ChronomapOverlayPainter.interpolatePosition(null, anchors, now);
			if(state == null)
				continue;

			final GeoCoordinate pos = state.coordinate();
			points.add(new GeoPosition(pos.latitude(), pos.longitude()));
		}

		SwingUtilities.invokeLater(() -> {
			applyingReset = true;
			try{
				if(points.isEmpty()){
					mapViewer.setAddressLocation(WORLD_CENTER);
					mapViewer.setZoom(WORLD_ZOOM);
				}
				else if(points.size() == 1){
					mapViewer.setAddressLocation(points.iterator().next());
					mapViewer.setZoom(8);
				}
				else
					mapViewer.zoomToBestFit(points, 0.85);

				timeline.resetZoom();
			}
			finally{
				applyingReset = false;
			}
			viewIsReset = true;
			resetButton.setEnabled(!globeModeActive && !viewIsReset);
		});
	}


	/* ======================================================================
	 *                          View mode
	 * ====================================================================== */

	/**
	 * Configures the two view toggle buttons. They belong to the same
	 * group, so exactly one is always selected. The 2D button is the
	 * initial selection, matching the initial state of the panel.
	 */
	private void setupViewButtons(){
		button2D.setToolTipText(I18N.t("tooltip.map_2d"));
		button3D.setToolTipText(I18N.t("tooltip.globe_3d"));

		viewModeGroup.add(button2D);
		viewModeGroup.add(button3D);
		button2D.setSelected(true);

		button2D.addActionListener(e -> show2D());
		button3D.addActionListener(e -> show3D());
	}

	/**
	 * Installs the two view-switch shortcuts:
	 * <ul>
	 *   <li>{@code Alt+2}: forces the 2D map view;</li>
	 *   <li>{@code Alt+3}: forces the pseudo-3D globe view.</li>
	 * </ul>
	 * The two bindings are explicit, not a single toggle. The bindings
	 * are registered on the panel's
	 * {@link JComponent#WHEN_IN_FOCUSED_WINDOW} map, so they fire
	 * whenever the focus is anywhere inside the panel.
	 */
	private void setupViewShortcuts(){
		final InputMap inputMap = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
		final ActionMap actionMap = getActionMap();

		inputMap.put(ShortcutRegistry.CHRONOMAP_TOGGLE_2D.keyStroke(), ACTION_SHOW_2D);
		actionMap.put(ACTION_SHOW_2D, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				show2D();
			}
		});

		inputMap.put(ShortcutRegistry.CHRONOMAP_TOGGLE_3D.keyStroke(), ACTION_SHOW_3D);
		actionMap.put(ACTION_SHOW_3D, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				show3D();
			}
		});
	}

	/**
	 * Shows the 2D map view. Does nothing when the 2D map is already
	 * active.
	 * <p>
	 * Before switching, the 2D map is re-centered on the current globe
	 * center, so the geographic coordinate at the center of the panel is
	 * preserved across the transition. Without this, rotating the globe
	 * and then pressing {@code Alt+2} would show the map centered on
	 * the last 2D position, which could be on the other side of the
	 * world.
	 */
	private void show2D(){
		if(!globeModeActive){
			// Already in 2D. Ensure the toggle reflects it: this handles
			// the edge case where the keyboard shortcut was used instead
			// of the button.
			button2D.setSelected(true);

			return;
		}

		if(globePanel != null){
			//the same scale as the globe: the zoom level of the map that shows the same size of the world
			final int totalMapZoom = osmTileFactory.getInfo().getTotalMapZoom();
			final int zoom = Math.clamp(totalMapZoom - (int)Math.round(globePanel.osmZoomForCurrentRadius()),
				osmTileFactory.getInfo().getMinimumZoomLevel(), osmTileFactory.getInfo().getMaximumZoomLevel());
			//the globe cannot show the closest levels: when the map has not been zoomed meanwhile, its zoom is left as it was
			if(zoom != mapViewer.getZoom() && !(mapViewer.getZoom() == zoomOfMapWhenGlobeShown && globeRadiusWhenGlobeShown == globePanel.getRadius()))
				mapViewer.setZoom(zoom);
			final GeoPosition globeCenter = new GeoPosition(
				globePanel.getCenterLat(),
				globePanel.getCenterLon());
			mapViewer.setAddressLocation(globeCenter);
		}

		globeModeActive = false;
		button2D.setSelected(true);
		swapCenterComponent();

		resetButton.setEnabled(!viewIsReset);
	}

	/**
	 * Shows the pseudo-3D globe view. Does nothing when the globe is
	 * already active.
	 * <p>
	 * On the first activation, the globe panel is created and the camera
	 * is positioned to match the current 2D map center, so the
	 * transition keeps the same geographic point at the center of the
	 * panel.
	 */
	private void show3D(){
		if(globeModeActive){
			button3D.setSelected(true);

			return;
		}

		if(globePanel == null){
			globePanel = new Pseudo3DGlobePanel(osmTileFactory);
			globePanel.setSelectedId(selection.get());
			globePanel.setMarkerListener(selection::select);
			globePanel.setBubbleListener((ids, point) -> showPeopleMenu(globePanel, ids, point.x, point.y));
		}

		// Sync camera: the current map center becomes the globe center.
		// This is the symmetric counterpart of the setAddressLocation
		// call in show2D, and together they keep the center of the panel
		// pinned to the same geographic coordinate across every switch.
		final GeoPosition mapCenter = mapViewer.getCenterPosition();
		globePanel.setCenter(mapCenter.getLatitude(), mapCenter.getLongitude());

		// Approximate radius from the viewport size: the globe fills
		// about 80% of the smaller dimension, leaving a small margin for
		// the horizon ring.
		// The scale is the one of the map (same zoom level, same size of the things at the centre), not a fraction of the window.
		final int totalMapZoom = osmTileFactory.getInfo().getTotalMapZoom();
		globePanel.setRadius(Pseudo3DGlobePanel.radiusForOsmZoom(totalMapZoom - mapViewer.getZoom(), mapCenter.getLatitude()));
		zoomOfMapWhenGlobeShown = mapViewer.getZoom();
		globeRadiusWhenGlobeShown = globePanel.getRadius();

		refreshGlobeMarkers();

		globeModeActive = true;
		button3D.setSelected(true);
		swapCenterComponent();

		resetButton.setEnabled(false);
	}

	/**
	 * Replaces the center component with the one that matches the
	 * current mode: the 2D {@link JXMapViewer} or the
	 * {@link Pseudo3DGlobePanel}. The south (timeline) and north
	 * (toolbar) components are left in place.
	 */
	private void swapCenterComponent(){
		remove(mapViewer);
		if(globePanel != null)
			remove(globePanel);

		add((globeModeActive? globePanel: mapViewer), BorderLayout.CENTER);

		revalidate();
		repaint();
	}

	/**
	 * Recomputes the set of markers to show on the globe, using the
	 * same liveness test and interpolation as the 2D overlay. Called
	 * whenever the timeline moves, the visible set changes, or the globe
	 * is first shown.
	 */
	private void refreshGlobeMarkers(){
		if(globePanel == null)
			return;

		final double now = timeline.getCurrentTime();
		final List<Pseudo3DGlobePanel.GlobeMarker> markers = new ArrayList<>();
		final List<Pseudo3DGlobePanel.GlobeRoute> routes = new ArrayList<>();

		for(final String id : markerLayer.getVisibleIndividuals()){
			final List<ChronomapIndex.GeoAnchor> anchors = markerLayer.anchorsOf(id);
			if(anchors.isEmpty())
				continue;
			if(!index.isAliveAt(id, now))
				continue;

			final ChronomapOverlayPainter.InterpolatedPosition state =
				ChronomapOverlayPainter.interpolatePosition(null, anchors, now);
			if(state == null)
				continue;

			if(state.isMoving())
				routes.add(new Pseudo3DGlobePanel.GlobeRoute(state.fromCoordinate().latitude(), state.fromCoordinate().longitude(),
					state.toCoordinate().latitude(), state.toCoordinate().longitude(), markerLayer.colorFor(id)));

			final GeoCoordinate pos = state.coordinate();
			markers.add(new Pseudo3DGlobePanel.GlobeMarker(
				id, pos.latitude(), pos.longitude(),
				markerLayer.colorFor(id),
				markerLayer.shortLabelFor(id),
				markerLayer.labelFor(id)));
		}

		globePanel.setRoutes(routes);
		globePanel.setMarkers(markers);
	}


	/* ======================================================================
	 *                          UI
	 * ====================================================================== */

	private void buildUI(){
		setLayout(new BorderLayout());

		// Timeline is embedded only when this panel owns it. In the
		// workspace the timeline is installed by the workspace itself,
		// below both the map and the list.
		if(ownsTimeline){
			final JPanel south = new JPanel(new BorderLayout());
			south.add(timeline, BorderLayout.CENTER);
			add(south, BorderLayout.SOUTH);
		}

		final JPanel toolbar = new JPanel();
		resetButton.addActionListener(e -> resetView());
		toolbar.add(resetButton);
		toolbar.add(geocodeButton);
		toolbar.add(retryGeocodeButton);

		toolbar.add(button2D);
		toolbar.add(button3D);
		toolbar.add(historicalMaps.createButton());
		toolbar.add(createLayersButton());
		toolbar.add(createEventsButton());
		toolbar.add(showUncertaintyCheckBox);

		add(mapViewer, BorderLayout.CENTER);

		//the progress of the geocoding is shown under the toolbar, and it can be stopped from there
		final JPanel north = new JPanel(new BorderLayout());
		north.add(toolbar, BorderLayout.NORTH);
		north.add(geocodingProgress, BorderLayout.SOUTH);
		add(north, BorderLayout.NORTH);
	}


	private JButton createLayersButton(){
		final JButton button = new JButton(I18N.t("button.layers"));
		final JPopupMenu menu = new JPopupMenu();

		button.addActionListener(e -> {
			menu.removeAll();
			for(final ChronomapLayer layer : layerManager.layers()){
				final JCheckBoxMenuItem item = new JCheckBoxMenuItem(layer.getName(), layer.isVisible());
				item.addActionListener(ev -> {
					layer.setVisible(item.isSelected());

					mapViewer.repaint();
				});
				menu.add(item);
			}
			menu.show(button, 0, button.getHeight());
		});

		return button;
	}

	private JButton createEventsButton(){
		final JButton button = new JButton(I18N.t("button.events"));

		populateEventTypeMenu();
		//the geocoding adds the events of the newly placed places: their types must appear in the menu
		index.addRebuildListener(rebuildListener);

		button.addActionListener(e -> eventsMenu.show(button, 0, button.getHeight()));
		return button;
	}

	/** Fills the menu with the event types of the index, keeping unchecked the ones that were unchecked. */
	private void populateEventTypeMenu(){
		final Set<String> hidden = new LinkedHashSet<>();
		for(final Map.Entry<String, JCheckBoxMenuItem> e : eventTypeItems.entrySet())
			if(!e.getValue().isSelected())
				hidden.add(e.getKey());

		eventsMenu.removeAll();
		eventTypeItems.clear();
		for(final String type : index.eventTypes()){
			final JCheckBoxMenuItem item = new JCheckBoxMenuItem(type, !hidden.contains(type));
			item.addActionListener(e -> applyEventFilterFromUi());
			eventTypeItems.put(type, item);
			eventsMenu.add(item);
		}

		if(eventTypeItems.isEmpty()){
			final JCheckBoxMenuItem empty = new JCheckBoxMenuItem(I18N.t("text.chronomap.no_events"));
			empty.setEnabled(false);
			eventsMenu.add(empty);
		}

		applyEventFilterFromUi();
	}

	private void applyEventFilterFromUi(){
		final Set<String> enabled = new LinkedHashSet<>();
		for(final Map.Entry<String, JCheckBoxMenuItem> e : eventTypeItems.entrySet())
			if(e.getValue().isSelected())
				enabled.add(e.getKey());

		setEnabledEventTypes(enabled.size() == eventTypeItems.size()? null: enabled);
	}

	private void configureTileFactory(){
		// OpenStreetMap is the permanent base map: it is never replaced by
		// a historical map, which is instead drawn as an overlay on top.
		final OSMTileFactoryInfo osmInfo = new OSMTileFactoryInfo("OpenStreetMap", "https://tile.openstreetmap.org");
		osmTileFactory = HistoricalMapOverlays.createTileFactory(osmInfo);
		final int totalMapZoom = osmTileFactory.getInfo()
			.getTotalMapZoom();
		markerLayer.setTotalMapZoom(totalMapZoom);
		historicalMaps = new HistoricalMapOverlays(mapViewer, layerManager, osmTileFactory, timeline::getCurrentTime);


		mapViewer.setTileFactory(osmTileFactory);
		mapViewer.setAddressLocation(WORLD_CENTER);
		mapViewer.setZoom(WORLD_ZOOM);
		mapViewer.setOverlayPainter(layerManager);
	}

	private void configureInteraction(){
		final MouseInputListener pan = new PanMouseInputListener(mapViewer);
		mapViewer.addMouseListener(pan);
		mapViewer.addMouseMotionListener(pan);
		mapViewer.addMouseWheelListener(new ZoomMouseWheelListenerCursor(mapViewer));

		//the name with the identifier, or the number of people in a bubble, under the pointer
		mapViewer.addMouseMotionListener(new MouseAdapter(){
			@Override
			public void mouseMoved(final MouseEvent e){
				mapViewer.setToolTipText(markerTooltip(e.getX(), e.getY()));
			}
		});

		//any pan or zoom made by the user makes "Reset view" meaningful again
		mapViewer.addPropertyChangeListener(evt -> {
			final String name = evt.getPropertyName();
			if(applyingReset || !("center".equals(name) || "zoom".equals(name)))
				return;

			viewIsReset = false;
			if(!globeModeActive)
				resetButton.setEnabled(true);
		});

		// Trigger auto map selection passing current timeline JDN when viewport center changes
	}


	/* ======================================================================
	 *                          Standalone demo
	 * ====================================================================== */

	static void main(final String[] args) throws IOException{
		final FLEFModel model = ChronomapDemo.load();

		SwingUtilities.invokeLater(() -> {
			final ChronomapPanel panel = create(model);
			panel.setIndividuals(PrivacyService.visible(model, model.getRecordsByType(IndividualHandler.TYPE))
				.stream()
				.map(FLEFRecord::getId)
				.toList());

			final JFrame frame = new JFrame("Chronomap");
			frame.add(panel, BorderLayout.CENTER);
			frame.setSize(1000, 720);
			frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
			frame.setLocationRelativeTo(null);
			frame.setVisible(true);
		});
	}

}

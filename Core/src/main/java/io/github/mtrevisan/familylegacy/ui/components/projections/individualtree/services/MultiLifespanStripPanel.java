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
package io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.services;

import io.github.mtrevisan.familylegacy.chronomap.TemporalAttributeIndex;
import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.groups.LifespanComparisonBuilder;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.EvidenceQualifiersReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.JulianDay;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyResolver;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.temporal.TemporalContextBand;
import io.github.mtrevisan.familylegacy.temporal.TimeLabels;
import io.github.mtrevisan.familylegacy.tree.EventIndex;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.ReportDialog;
import io.github.mtrevisan.familylegacy.ui.components.lists.PrivacyBadge;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.RowRanges;
import io.github.mtrevisan.familylegacy.ui.components.projections.temporal.TemporalAxis;
import io.github.mtrevisan.familylegacy.ui.components.projections.temporal.TemporalContextRenderer;
import io.github.mtrevisan.familylegacy.ui.components.projections.temporal.TemporalSpanRenderer;
import io.github.mtrevisan.familylegacy.ui.handlers.EventHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RecordTypeHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.TextTruncation;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import io.github.mtrevisan.familylegacy.ui.helpers.UiFonts;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * Horizontal strip of lifespans, one row per individual.
 * <p>
 * The strip shares a single temporal axis across all rows, so that the
 * lifetimes of different people are directly comparable: the user sees at
 * a glance who was alive at the same time, whose life overlapped whose,
 * and where the events of each life are concentrated.
 * <p>
 * Each row contains:
 * <ul>
 *   <li>the individual's name, on the left;</li>
 *   <li>one thin colored band per attribute with a validity interval
 *       (residence, occupation, title, …), drawn above the lifespan bar;</li>
 *   <li>a bar spanning from the earliest to the latest dated event of
 *       that individual;</li>
 *   <li>one marker per dated event, placed at its date and colored by
 *       event type.</li>
 * </ul>
 * The background of the content area is banded by century: even
 * centuries use the base color, odd centuries use a slightly darker
 * shade, so the user can quickly tell where the visible window sits on
 * the timeline.
 * <p>
 * Interaction:
 * <ul>
 *   <li><b>hover</b> — tooltip with the event type, date and place;
 *       rows whose lifespan overlaps the hovered row are highlighted
 *       with a blue strip on the left edge, while rows that do not
 *       overlap are dimmed;</li>
 *   <li><b>single click on an attribute band</b> — opens the edit
 *       dialog for the underlying attribute record;</li>
 *   <li><b>double-click on an event marker</b> — opens the edit dialog
 *       for the underlying event record; the strip rebuilds its index
 *       and refreshes after a successful edit.</li>
 * </ul>
 * The strip is meant to be embedded as a collapsible panel at the bottom
 * of a view. It never modifies the model directly.
 */
public final class MultiLifespanStripPanel extends JPanel{

	/** Height of a single row, in pixels. */
	private static final int ROW_HEIGHT = 18;
	/** Width of the name column, in pixels. */
	private static final int NAME_WIDTH = 160;
	/** Height of the axis, in pixels. */
	private static final int AXIS_HEIGHT = 20;
	/** Radius of an event marker, in pixels. */
	private static final int MARKER_RADIUS = 3;
	/** Left and right padding of the strip, in pixels. */
	private static final int PADDING = 8;
	/** Height of the bar representing a lifespan, in pixels. */
	private static final int BAR_HEIGHT = 4;
	/** Height of an attribute band, in pixels. */
	private static final int BAND_HEIGHT = 3;
	/** Vertical offset of the band strip inside a row. */
	private static final int BAND_Y_OFFSET = 2;
	/** Width of the overlap indicator strip, in pixels. */
	private static final int OVERLAP_STRIP_WIDTH = 3;

	/** Dead zone for the drag, in pixels. */
	private static final int DRAG_DEAD_ZONE_PX = 3;
	/** Zoom step multiplier applied to the visible span on each wheel rotation. */
	private static final double ZOOM_STEP = 1.15;

	private static final Font NAME_FONT = UiFonts.of(Font.PLAIN, 11);
	private static final Font AXIS_FONT = UiFonts.of(Font.PLAIN, 10);
	private static final Font EMPTY_FONT = UiFonts.of(Font.ITALIC, 12);
	private static final BasicStroke GRID_STROKE = new BasicStroke(1f);

	private static final Color BACKGROUND = ThemedColor.of(248, 246, 240);
	private static final Color NAME_COLOR = ThemedColor.of(50, 40, 30);
	private static final Color AXIS_BACKGROUND = ThemedColor.of(242, 240, 234);
	private static final Color AXIS_LINE = ThemedColor.of(140, 130, 110);
	private static final Color AXIS_LABEL = ThemedColor.of(80, 70, 50);
	private static final Color GRID = ThemedColor.of(228, 225, 218);
	private static final Color BAR_COLOR = ThemedColor.of(180, 178, 170, 200);
	private static final Color BAR_BORDER = ThemedColor.of(120, 118, 110);
	private static final Color EMPTY_MESSAGE = ThemedColor.of(140, 130, 120);
	private static final Color ROW_HIGHLIGHT = ThemedColor.of(240, 236, 226);

	/** Faint shade used to band odd centuries in the content area. */
	private static final Color ERA_BAND = ThemedColor.of(232, 228, 220, 200);
	/** Blue strip drawn on the left edge of rows that overlap the hovered row. */
	private static final Color OVERLAP_STRIP = ThemedColor.of(90, 140, 210, 220);
	/** White overlay used to dim rows that do not overlap the hovered row. */
	private static final Color DIM_OVERLAY = ThemedColor.of(252, 250, 245, 200);


	/**
	 * One individual represented in the strip, with the resolved name,
	 * the list of dated events, and the list of time-bounded attributes.
	 *
	 * @param id         the individual id
	 * @param name       the display name
	 * @param events     the dated events of this individual
	 * @param attributes the time-bounded attributes of this individual
	 * @param minJdn     the JDN of the earliest dated item
	 * @param maxJdn     the JDN of the latest dated item
	 */
	private record Row(String id, String name, List<EventIndex.EventDatum> events,
							 List<TemporalAttributeIndex.AttributeDatum> attributes, long minJdn, long maxJdn, Set<String> negativeIds){

		/** @return	{@code true} if the event or attribute with the given id is backed by negative evidence. */
		boolean isNegative(final String recordId){
			return negativeIds.contains(recordId);
		}
	}


	private final FLEFModel model;

	/**
	 * Event index over the whole model. Built when the strip is shown and rebuilt after an edit,
	 * so it is not final (and it is {@code null} until the strip is shown for the first time).
	 */
	private EventIndex eventIndex;
	private final TemporalAttributeIndex attributeIndex;

	private final StripCanvas canvas;
	private final JScrollPane scrollPane;

	private TemporalAxis axis;
	private List<Row> rows = List.of();
	/** The privacy of the individuals and of their events, resolved once for each rebuild of the rows and not at every paint. */
	private final Map<String, PrivacyResolver.Effective> privacyCache = new HashMap<>();
	//colours by type, valid for one paint (the colour theme may change between paints)
	private final Map<String, Color> typeColorCache = new HashMap<>();
	private final Map<String, Color> attributeColorCache = new HashMap<>();
	private final Map<String, Color> attributeBorderCache = new HashMap<>();
	/** The historic events and cultural norms of the places of the individuals, behind the rows. */
	private List<TemporalContextBand> bands = List.of();
	private List<String> currentIds = List.of();
	/** {@code true} while the strip is shown but its content has not been computed yet. */
	private boolean busy;

	private int hoveredRowIndex = -1;
	private EventIndex.EventDatum hoveredEvent;
	private TemporalAttributeIndex.AttributeDatum hoveredAttribute;

	/**
	 * For every row, {@code true} when its lifespan overlaps the
	 * currently hovered row. Set to {@code null} when no row is hovered.
	 */
	private boolean[] overlapFlags;

	/** Anchor for horizontal panning with the left mouse button. */
	private Point dragAnchor;


	/**
	 * Constructor.
	 *
	 * @param model the FLEF model (must not be {@code null})
	 */
	public MultiLifespanStripPanel(final FLEFModel model){
		this.model = model;
		//the event index is built when the strip is first shown (setIndividuals), not for a strip that stays collapsed
		this.attributeIndex = new TemporalAttributeIndex(model, null);
		this.axis = new TemporalAxis(null, null);

		this.canvas = new StripCanvas();
		this.scrollPane = new JScrollPane(canvas,
			ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
			ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		this.scrollPane.setBorder(null);
		this.scrollPane.getVerticalScrollBar()
			.setUnitIncrement(GUIHelper.SCROLLBAR_UNIT_INCREMENT);

		setLayout(new BorderLayout());
		add(scrollPane, BorderLayout.CENTER);

		// Default height: enough for about 8 rows plus the axis. The
		// caller can override via setPreferredSize.
		setPreferredSize(new Dimension(0, AXIS_HEIGHT + 8 * ROW_HEIGHT + 16));
		setMinimumSize(new Dimension(0, AXIS_HEIGHT + 2 * ROW_HEIGHT + 16));

		ToolTipManager.sharedInstance()
			.registerComponent(canvas);
		installListeners();
	}


	/* ======================================================================
	 *                          Public API
	 * ====================================================================== */

	/**
	 * Sets the individuals to display. Duplicates are silently ignored,
	 * and individuals with no dated items are excluded from the strip
	 * entirely, because they would produce empty rows.
	 *
	 * @param ids the individual ids (may be {@code null}, in which case
	 *            the strip is emptied)
	 */
	public void setIndividuals(final Collection<String> ids){
		currentIds = (ids != null? List.copyOf(new LinkedHashSet<>(ids)): List.of());

		//a hidden strip is not computed: it is when it is shown (the model may be edited in the meantime, so the indices are rebuilt then)
		if(!isVisible())
			return;

		//the model may have been edited since the indices were built (by the tree, for example)
		eventIndex = EventIndex.of(model);
		attributeIndex.rebuild();

		final List<Row> newRows = new ArrayList<>(currentIds.size());
		NormalizedDate min = null;
		NormalizedDate max = null;

		for(final String id : currentIds){
			final List<EventIndex.EventDatum> dated = new ArrayList<>();
			long rowMin = Long.MAX_VALUE;
			long rowMax = Long.MIN_VALUE;
			for(final EventIndex.EventDatum e : eventIndex.eventsOf(id)){
				if(!e.hasDate())
					continue;

				dated.add(e);
				rowMin = Math.min(rowMin, e.date().jdn());
				rowMax = Math.max(rowMax, e.date().jdn());
				if(min == null || e.date().compareTo(min) < 0)
					min = e.date();
				if(max == null || e.date().compareTo(max) > 0)
					max = e.date();
			}

			final List<TemporalAttributeIndex.AttributeDatum> attributes = attributeIndex.attributesOf(id);
			for(final TemporalAttributeIndex.AttributeDatum a : attributes){
				if(a.hasFrom())
					rowMin = Math.min(rowMin, a.fromJdn());
				if(a.hasTo())
					rowMax = Math.max(rowMax, a.toJdn());
			}

			//nothing to place on the axis (attributes without any date, for example)
			if(rowMin > rowMax)
				continue;

			dated.sort(Comparator.comparing(EventIndex.EventDatum::date));

			final String name = resolveName(id);
			final Set<String> negativeIds = new HashSet<>();
			for(final EventIndex.EventDatum e : dated)
				if(hasNegativeEvidence(e.id()))
					negativeIds.add(e.id());
			for(final TemporalAttributeIndex.AttributeDatum a : attributes)
				if(hasNegativeEvidence(a.id()))
					negativeIds.add(a.id());
			newRows.add(new Row(id, name, dated, attributes, rowMin, rowMax, negativeIds));
		}

		// Sort by earliest date, then by name, to give a stable display
		// order that matches the chronological flow.
		newRows.sort(Comparator
			.comparingLong(Row::minJdn)
			.thenComparing(Row::name, String.CASE_INSENSITIVE_ORDER));

		this.rows = newRows;
		privacyCache.clear();
		bands = (min != null && max != null
			? LifespanComparisonBuilder.contextBandsOf(model, newRows.stream().map(Row::id).toList(), min, max)
			: List.of());
		this.axis = new TemporalAxis(min, max);
		this.hoveredRowIndex = -1;
		this.hoveredEvent = null;
		this.hoveredAttribute = null;
		this.overlapFlags = null;

		canvas.revalidate();
		canvas.repaint();
	}


	@Override
	public void setVisible(final boolean visible){
		final boolean shown = (visible && !isVisible());
		super.setVisible(visible);

		if(shown)
			setIndividuals(currentIds);
	}

	/**
	 * Shows the strip with a "calculating" message and without computing anything: the caller lets it be painted and then calls
	 * {@link #finishShowing()}.
	 */
	public void showBusy(){
		busy = true;
		rows = List.of();
		privacyCache.clear();
		super.setVisible(true);
		canvas.repaint();
	}

	/** Computes the content of a strip shown by {@link #showBusy()}. */
	public void finishShowing(){
		if(!busy)
			return;

		//(setIndividuals computes nothing if the strip was hidden again meanwhile)
		busy = false;
		setIndividuals(currentIds);
	}


	/* ======================================================================
	 *                          Interaction
	 * ====================================================================== */

	private void installListeners(){
		final MouseAdapter adapter = new MouseAdapter(){
			@Override
			public void mouseMoved(final MouseEvent e){
				final int row = rowAt(e.getY());
				final EventIndex.EventDatum ev = (row >= 0? eventAt(row, e.getX()): null);
				final TemporalAttributeIndex.AttributeDatum attr =
					(row >= 0 && ev == null? attributeAt(row, e.getX()): null);

				final boolean rowChanged = (row != hoveredRowIndex);
				if(rowChanged){
					hoveredRowIndex = row;
					updateOverlaps(row);
				}

				if(ev != hoveredEvent || attr != hoveredAttribute){
					hoveredEvent = ev;
					hoveredAttribute = attr;

					final boolean clickable = (ev != null || attr != null);
					canvas.setCursor(clickable
						? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
						: Cursor.getDefaultCursor());

					canvas.repaint();
				}
				else if(rowChanged)
					canvas.repaint();
			}

			@Override
			public void mouseExited(final MouseEvent e){
				hoveredRowIndex = -1;
				hoveredEvent = null;
				hoveredAttribute = null;
				overlapFlags = null;
				canvas.setCursor(Cursor.getDefaultCursor());

				canvas.repaint();
			}

			@Override
			public void mousePressed(final MouseEvent e){
				if(SwingUtilities.isLeftMouseButton(e))
					dragAnchor = e.getPoint();
			}

			@Override
			public void mouseDragged(final MouseEvent e){
				if(dragAnchor == null || !SwingUtilities.isLeftMouseButton(e))
					return;

				final int dx = e.getX() - dragAnchor.x;
				if(Math.abs(dx) < DRAG_DEAD_ZONE_PX)
					return;

				panByPixels(dx);
				dragAnchor = e.getPoint();
			}

			@Override
			public void mouseReleased(final MouseEvent e){
				dragAnchor = null;
			}

			@Override
			public void mouseClicked(final MouseEvent e){
				if(!SwingUtilities.isLeftMouseButton(e))
					return;

				final int row = rowAt(e.getY());
				if(row < 0){
					// Click on the axis area: reset the zoom to the full
					// domain, providing a natural "zoom out all the way"
					// gesture.
					resetZoom();

					return;
				}

				// Single click on an attribute band: open the attribute
				// edit dialog. The band strip is at the top of the row,
				// above the lifespan bar.
				if(e.getClickCount() == 1){
					final int localY = e.getY() - (AXIS_HEIGHT + row * ROW_HEIGHT);
					if(localY >= BAND_Y_OFFSET && localY < BAND_Y_OFFSET + BAND_HEIGHT){
						final TemporalAttributeIndex.AttributeDatum attr = attributeAt(row, e.getX());
						if(attr != null && !attr.id().isEmpty()){
							openAttributeEditDialog(attr);

							return;
						}
					}
				}

				// Double-click on an event marker: open the event edit dialog.
				if(e.getClickCount() == 2){
					final EventIndex.EventDatum hit = eventAt(row, e.getX());
					if(hit != null)
						openEventEditDialog(hit);
				}
			}
		};
		canvas.addMouseListener(adapter);
		canvas.addMouseMotionListener(adapter);

		canvas.addMouseWheelListener(this::onMouseWheel);
	}

	/**
	 * Recomputes the overlap flags for every row with respect to the
	 * given hovered row. Two rows overlap when their {@code [minJdn,
	 * maxJdn]} intervals intersect. When the hovered row is {@code -1}
	 * or out of range, the flags are cleared.
	 *
	 * @param hoveredRow the index of the hovered row, or {@code -1}
	 */
	private void updateOverlaps(final int hoveredRow){
		if(hoveredRow < 0 || hoveredRow >= rows.size()){
			overlapFlags = null;

			return;
		}

		final Row ref = rows.get(hoveredRow);
		final long refMin = ref.minJdn();
		final long refMax = ref.maxJdn();

		final boolean[] flags = new boolean[rows.size()];
		for(int i = 0; i < rows.size(); i ++){
			if(i == hoveredRow){
				flags[i] = true;

				continue;
			}
			final Row r = rows.get(i);
			flags[i] = !(r.maxJdn() < refMin || r.minJdn() > refMax);
		}
		overlapFlags = flags;
	}

	/**
	 * Handles the mouse wheel.
	 * <p>
	 * With Ctrl/Cmd the wheel zooms the temporal axis anchored at the
	 * cursor. Without modifiers, the event is forwarded explicitly to
	 * the enclosing {@link JScrollPane}: Swing does not bubble wheel
	 * events from a component that has a wheel listener registered, so
	 * the forwarding must be done manually for vertical scrolling to
	 * keep working.
	 *
	 * @param e the wheel event
	 */
	private void onMouseWheel(final MouseWheelEvent e){
		if(e.isControlDown() || e.isMetaDown()){
			e.consume();

			final int rotations = e.getWheelRotation();
			if(rotations != 0)
				zoomAtCursor(rotations < 0, e.getX());

			return;
		}

		final JScrollBar bar = scrollPane.getVerticalScrollBar();
		if(bar == null || !bar.isVisible())
			return;

		final int direction = (e.getWheelRotation() < 0? -1: 1);
		final int increment = (e.getScrollType() == MouseWheelEvent.WHEEL_UNIT_SCROLL
			? bar.getUnitIncrement(direction) * e.getUnitsToScroll()
			: bar.getBlockIncrement(direction) * e.getWheelRotation());
		bar.setValue(bar.getValue() + increment);

		e.consume();
	}

	/**
	 * Zooms the visible window in or out, keeping the date under the
	 * given X coordinate fixed.
	 *
	 * @param zoomIn  {@code true} to zoom in, {@code false} to zoom out
	 * @param cursorX the X coordinate of the anchor point, relative to
	 *                the whole strip
	 */
	private void zoomAtCursor(final boolean zoomIn, final int cursorX){
		if(axis.isEmpty())
			return;

		// Translate the cursor X into the content coordinate system (the
		// axis works in content pixels, not in strip pixels).
		final int contentX = cursorX - PADDING - NAME_WIDTH;
		if(contentX < 0)
			return;

		final long span = axis.visibleEndJdn() - axis.visibleStartJdn();
		if(zoomIn && span <= 2L)
			return;

		final long anchorJdn = axis.xToJdn(contentX);
		final double ratio = (double)(anchorJdn - axis.visibleStartJdn()) / (double)span;

		final long newSpan = Math.max(2L, (long)(span * (zoomIn? 1. / ZOOM_STEP: ZOOM_STEP)));
		final long newStart = anchorJdn - (long)(newSpan * ratio);
		axis.setVisibleRange(newStart, newStart + newSpan);

		canvas.repaint();
	}

	/**
	 * Pans the visible window horizontally by the given pixel amount. The
	 * amount is converted to days using the current visible span and the
	 * content width, so the pan is consistent at any zoom level.
	 *
	 * @param dxPixels the horizontal displacement in pixels
	 */
	private void panByPixels(final int dxPixels){
		if(axis.isEmpty())
			return;

		final long span = axis.visibleEndJdn() - axis.visibleStartJdn();
		if(span <= 0L)
			return;

		final int contentWidth = Math.max(1, canvas.getWidth() - 2 * PADDING - NAME_WIDTH);
		final long deltaJdn = -(long)((double)dxPixels * span / contentWidth);
		if(deltaJdn == 0L && dxPixels != 0)
			return;

		axis.pan(deltaJdn);

		canvas.repaint();
	}

	/**
	 * Resets the visible window to the full domain, discarding any zoom
	 * or pan the user has applied.
	 */
	private void resetZoom(){
		if(axis.isEmpty())
			return;

		axis.fitToDomain();

		canvas.repaint();
	}

	/**
	 * Returns the index of the row that contains the given Y coordinate,
	 * or {@code -1} if the coordinate is outside the content area.
	 */
	private int rowAt(final int y){
		if(y < AXIS_HEIGHT)
			return -1;

		final int row = (y - AXIS_HEIGHT) / ROW_HEIGHT;
		return (row < rows.size()? row: -1);
	}

	/**
	 * Returns the event marker under the given point, or {@code null}.
	 */
	private EventIndex.EventDatum eventAt(final int rowIndex, final int x){
		if(rowIndex < 0 || rowIndex >= rows.size())
			return null;

		final Row row = rows.get(rowIndex);
		final int contentX = x - PADDING - NAME_WIDTH;
		if(contentX < 0)
			return null;

		final int contentWidth = Math.max(1, canvas.getWidth() - 2 * PADDING - NAME_WIDTH);
		axis.setViewportWidth(contentWidth);

		EventIndex.EventDatum best = null;
		int bestDist = MARKER_RADIUS + 4;
		for(final EventIndex.EventDatum e : row.events()){
			final int ex = axis.jdnToX(e.date().jdn());
			final int d = Math.abs(ex - contentX);
			if(d < bestDist){
				bestDist = d;
				best = e;
			}
		}
		return best;
	}

	private TemporalAttributeIndex.AttributeDatum attributeAt(final int rowIndex, final int x){
		if(rowIndex < 0 || rowIndex >= rows.size())
			return null;

		final Row row = rows.get(rowIndex);
		final int contentX = x - PADDING - NAME_WIDTH;
		if(contentX < 0)
			return null;

		final int contentWidth = Math.max(1, canvas.getWidth() - 2 * PADDING - NAME_WIDTH);
		axis.setViewportWidth(contentWidth);

		for(final TemporalAttributeIndex.AttributeDatum a : row.attributes()){
			final long aFrom = (a.hasFrom()? a.fromJdn(): row.minJdn());
			final long aTo = (a.hasTo()? a.toJdn(): row.maxJdn());
			final int ax1 = axis.jdnToX(aFrom);
			final int ax2 = axis.jdnToX(aTo);
			if(contentX >= ax1 && contentX <= ax2)
				return a;
		}
		return null;
	}


	/* ======================================================================
	 *                          Edit
	 * ====================================================================== */

	/**
	 * Opens the edit dialog for the given event and, when the edit is
	 * saved, rebuilds the internal index and re-applies the current
	 * individuals so that the strip reflects the updated data.
	 *
	 * @param event the event to edit (must not be {@code null})
	 */
	private void openEventEditDialog(final EventIndex.EventDatum event){
		final FLEFRecord record = model.getRecordById(event.id());
		if(record == null)
			return;

		final Window owner = SwingUtilities.getWindowAncestor(this);
		final RecordDialog dialog = EventHandler.getInstance()
			.createEditDialog(owner, model, record);
		dialog.setVisible(true);

		if(dialog.isSaved())
			rebuildAndRefresh();
	}

	/**
	 * Opens the edit dialog for the given attribute. The record type is
	 * resolved from the model, so the method works for both individual
	 * and group attributes.
	 *
	 * @param attribute the attribute to edit (must not be {@code null})
	 */
	private void openAttributeEditDialog(final TemporalAttributeIndex.AttributeDatum attribute){
		final FLEFRecord record = model.getRecordById(attribute.id());
		if(record == null)
			return;

		final RecordTypeHandler<?> handler = HandlerRegistry.getHandler(record.getTag());
		final Window owner = SwingUtilities.getWindowAncestor(this);
		final RecordDialog dialog = handler.createEditDialog(owner, model, record);
		dialog.setVisible(true);

		if(dialog.isSaved())
			rebuildAndRefresh();
	}

	/** Rebuilds both indices and re-applies the current individuals. */
	private void rebuildAndRefresh(){
		//setIndividuals rebuilds the indices
		setIndividuals(currentIds);
	}


	/* ======================================================================
	 *                          Canvas
	 * ====================================================================== */

	private final class StripCanvas extends JPanel{

		StripCanvas(){
			setBackground(BACKGROUND);
			setOpaque(true);
		}

		@Override
		public Dimension getPreferredSize(){
			final int rowsHeight = Math.max(1, rows.size()) * ROW_HEIGHT;
			return new Dimension(800, AXIS_HEIGHT + rowsHeight + 12);
		}

		@Override
		public String getToolTipText(final MouseEvent event){
			final int row = rowAt(event.getY());
			if(row < 0)
				// Empty axis area: help the user discover the zoom gestures.
				return I18N.t("text.tip.zoom");

			// Attribute band first: it is at the top of the row.
			final int localY = event.getY() - (AXIS_HEIGHT + row * ROW_HEIGHT);
			if(localY >= BAND_Y_OFFSET && localY < BAND_Y_OFFSET + BAND_HEIGHT){
				final TemporalAttributeIndex.AttributeDatum a = attributeAt(row, event.getX());
				if(a != null){
					final StringBuilder sb = new StringBuilder("<html><b>")
						.append(escape(rows.get(row).name()))
						.append("</b><br>")
						.append(escape(a.type()));
					if(!a.value().isEmpty())
						sb.append(": ").append(escape(a.value()));
					if(a.hasFrom() || a.hasTo()){
						sb.append("<br>");
						if(a.hasFrom())
							sb.append(I18N.tf("text.tip.from", escape(formatDate(a.fromJdn()))));
						if(a.hasTo()){
							if(a.hasFrom())
								sb.append(StringUtils.SPACE);
							sb.append(I18N.tf("text.tip.until", escape(formatDate(a.toJdn()))));
						}
					}
					if(rows.get(row).isNegative(a.id()))
						sb.append("<br><i>").append(I18N.t("text.tip.negative_evidence")).append("</i>");
					sb.append("<br><i>").append(I18N.t("text.tip.edit_click")).append("</i></html>");
					return sb.toString();
				}
			}

			final EventIndex.EventDatum e = eventAt(row, event.getX());
			if(e == null)
				return bandsTooltip(event.getX());

			final StringBuilder sb = new StringBuilder("<html><b>")
				.append(escape(rows.get(row).name()))
				.append("</b><br>")
				.append(escape(e.type()));
			if(e.hasDate())
				sb.append(" — ").append(escape(formatDate(e.date())));
			if(e.hasPlace())
				sb.append("<br>").append(I18N.l("tooltip.field.place")).append(StringUtils.SPACE).append(escape(e.placeName()));
			final String privacy = PrivacyBadge.tooltip(PrivacyService.resolver(model)
				.describe(model.getRecordById(e.id())));
			if(privacy != null)
				sb.append("<br>").append(I18N.l("tooltip.field.privacy")).append(StringUtils.SPACE).append(escape(privacy));
			if(rows.get(row).isNegative(e.id()))
				sb.append("<br><i>").append(I18N.t("text.tip.negative_evidence")).append("</i>");
			sb.append("<br><i>").append(I18N.t("text.tip.edit_double")).append("</i></html>");
			return sb.toString();
		}

		/** @return	The historic events and norms that cover the day under the cursor, {@code null} if there is none. */
		private String bandsTooltip(final int x){
			if(bands.isEmpty() || axis.isEmpty())
				return null;

			final long jdn = axis.xToJdn(x - (PADDING + NAME_WIDTH));
			final StringBuilder sb = new StringBuilder("<html>");
			int count = 0;
			for(final TemporalContextBand band : bands)
				if(band.covers(jdn)){
					sb.append(count ++ > 0? "<br>": StringUtils.EMPTY)
						.append("<b>")
						.append(escape(band.label().isEmpty()? band.kind(): band.label()))
						.append("</b>")
						.append(band.hasPlace()? " (" + escape(RecordDisplay.describe(band.place(), model)) + ")": StringUtils.EMPTY);
				}
			return (count > 0? sb.append("</html>").toString(): null);
		}

		@Override
		protected void paintComponent(final Graphics g){
			super.paintComponent(g);

			if(!(g instanceof Graphics2D g2))
				return;

			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			final int width = getWidth();
			final int height = getHeight();
			g2.setColor(BACKGROUND);
			g2.fillRect(0, 0, width, height);

			if(busy || rows.isEmpty()){
				//centered in the part of the canvas the user actually sees (the canvas may be taller or shorter than the viewport)
				final Rectangle visibleArea = getVisibleRect();
				g2.translate(visibleArea.x, visibleArea.y);
				paintEmptyMessage(g2, visibleArea.width, visibleArea.height);
				g2.translate(-visibleArea.x, -visibleArea.y);

				return;
			}

			final Rectangle contentBounds = new Rectangle(PADDING + NAME_WIDTH, 0,
				Math.max(1, width - 2 * PADDING - NAME_WIDTH), height);
			axis.setViewportWidth(contentBounds.width);

			paintEraBands(g2, contentBounds);
			paintContextBands(g2, contentBounds);
			paintAxis(g2, contentBounds);
			paintRows(g2, contentBounds);
		}

		private void paintEmptyMessage(final Graphics2D g2, final int width, final int height){
			g2.setFont(EMPTY_FONT);
			g2.setColor(EMPTY_MESSAGE);
			final FontMetrics fm = g2.getFontMetrics();
			final String msg = I18N.t(busy? "text.lifespan.calculating": "text.lifespan.no_events");
			final int tw = fm.stringWidth(msg);
			g2.drawString(msg, (width - tw) / 2, height / 2 + fm.getAscent() / 2);
		}

		/**
		 * Paints the century bands on the content area. Even centuries
		 * keep the base background, odd centuries use a slightly darker
		 * shade, so the user can quickly tell where the visible window
		 * sits on the timeline.
		 */
		private void paintEraBands(final Graphics2D g2, final Rectangle contentBounds){
			if(axis.isEmpty())
				return;

			final long startJdn = axis.visibleStartJdn();
			final long endJdn = axis.visibleEndJdn();
			final int startYear = JulianDay.toGregorian(startJdn)[0];
			final int endYear = JulianDay.toGregorian(endJdn)[0];

			final int firstCentury = Math.floorDiv(startYear, 100) * 100;
			final int lastCentury = Math.floorDiv(endYear, 100) * 100;

			for(int centuryStart = firstCentury; centuryStart <= lastCentury; centuryStart += 100){
				// Alternate: odd centuries get the band, even centuries
				// keep the base background.
				if((Math.floorDiv(centuryStart, 100) & 1) == 0)
					continue;

				final long centuryStartJdn = Math.max(gregorianToJdn(centuryStart, 1, 1), startJdn);
				final long centuryEndJdn = Math.min(gregorianToJdn(centuryStart + 100, 1, 1), endJdn);
				if(centuryEndJdn <= centuryStartJdn)
					continue;

				final int x1 = contentBounds.x + axis.jdnToX(centuryStartJdn);
				final int x2 = contentBounds.x + axis.jdnToX(centuryEndJdn);
				if(x2 <= x1)
					continue;

				g2.setColor(ERA_BAND);
				g2.fillRect(x1, 0, x2 - x1, getHeight());
			}
		}

		/** Paints the historic events and cultural norms behind the rows, under the axis, not over the names. */
		private void paintContextBands(final Graphics2D g2, final Rectangle contentBounds){
			if(bands.isEmpty() || axis.isEmpty())
				return;

			final Shape originalClip = g2.getClip();
			g2.setClip(new Rectangle(contentBounds.x, AXIS_HEIGHT, contentBounds.width, getHeight() - AXIS_HEIGHT));
			TemporalContextRenderer.drawBands(g2, bands, axis,
				new Rectangle(contentBounds.x, AXIS_HEIGHT, contentBounds.width, Math.max(1, rows.size() * ROW_HEIGHT)));
			g2.setClip(originalClip);
		}

		private void paintAxis(final Graphics2D g2, final Rectangle contentBounds){
			g2.setColor(AXIS_BACKGROUND);
			g2.fillRect(0, 0, getWidth(), AXIS_HEIGHT);
			g2.setColor(AXIS_LINE);
			g2.drawLine(contentBounds.x, AXIS_HEIGHT - 1,
				contentBounds.x + contentBounds.width, AXIS_HEIGHT - 1);

			g2.setFont(AXIS_FONT);
			final FontMetrics fm = g2.getFontMetrics();
			for(final TemporalAxis.Tick tick : axis.computeTicks()){
				final int x = contentBounds.x + tick.x();
				if(x < contentBounds.x || x > contentBounds.x + contentBounds.width)
					continue;
				g2.setColor(AXIS_LINE);
				g2.drawLine(x, AXIS_HEIGHT - 5,
					x, AXIS_HEIGHT);
				g2.setColor(AXIS_LABEL);
				final int tw = fm.stringWidth(tick.label());
				g2.drawString(tick.label(), x - tw / 2, fm.getAscent() + 1);
			}
		}

		private void paintRows(final Graphics2D g2, final Rectangle contentBounds){
			final int barYOffset = (ROW_HEIGHT - BAR_HEIGHT) / 2;

			// Save the current clip so that we can restrict the drawing of
			// bars and markers to the content area. Without this clip,
			// when the zoom moves the visible window the bars would extend
			// into the name column, overlapping the labels.
			final Shape originalClip = g2.getClip();

			//only the rows that touch the clip (a scroll repaints the viewport at every step) are painted
			final Rectangle clipBounds = g2.getClipBounds();
			final int firstRow = (clipBounds != null? RowRanges.firstRow(clipBounds.y, AXIS_HEIGHT, ROW_HEIGHT): 0);
			final int lastRow = (clipBounds != null
				? RowRanges.lastRow(clipBounds.y, clipBounds.height, AXIS_HEIGHT, ROW_HEIGHT, rows.size())
				: rows.size() - 1);
			final List<TemporalAxis.Tick> ticks = axis.computeTicks();
			final Color markerBorder = ThemedColor.of(Color.WHITE);
			typeColorCache.clear();
			attributeColorCache.clear();
			attributeBorderCache.clear();

			for(int i = firstRow; i <= lastRow; i ++){
				final Row row = rows.get(i);
				final int y = AXIS_HEIGHT + i * ROW_HEIGHT;
				final boolean hovered = (i == hoveredRowIndex);
				final boolean dimmed = (hoveredRowIndex >= 0 && !hovered
					&& overlapFlags != null && !overlapFlags[i]);
				final boolean overlapping = (hoveredRowIndex >= 0 && !hovered
					&& overlapFlags != null && overlapFlags[i]);

				// Row background: drawn across the full width, so it also
				// covers the name column when the row is hovered.
				if(hovered){
					g2.setColor(ROW_HIGHLIGHT);
					g2.fillRect(0, y, getWidth(), ROW_HEIGHT);
				}

				// Name: drawn outside the content clip.
				g2.setClip(originalClip);
				g2.setFont(NAME_FONT);
				g2.setColor(NAME_COLOR);
				final FontMetrics fm = g2.getFontMetrics();
				//a padlock signals a restricted or confidential individual
				final PrivacyBadge badge = PrivacyBadge.of(privacyOf(row.id()));
				final int badgeWidth = (badge != null? badge.getIconWidth() + 4: 0);
				final String name = truncate(fm, row.name(), NAME_WIDTH - 10 - badgeWidth);
				g2.drawString(name, PADDING, y + (ROW_HEIGHT + fm.getAscent()) / 2 - 1);
				if(badge != null)
					badge.paintIcon(this, g2, NAME_WIDTH - 6 - badge.getIconWidth(), y + (ROW_HEIGHT - badge.getIconHeight()) / 2);

				// From here on, restrict the drawing to the content area.
				final Rectangle rowContentClip = new Rectangle(
					contentBounds.x, y, contentBounds.width, ROW_HEIGHT);
				g2.setClip(rowContentClip);

				// Faint vertical grid on the content area.
				g2.setColor(GRID);
				g2.setStroke(GRID_STROKE);
				for(int t = 0; t < ticks.size(); t ++){
					final int x = contentBounds.x + ticks.get(t).x();
					g2.drawLine(x, y,
						x, y + ROW_HEIGHT);
				}

				// Attribute bands, above the lifespan bar.
				for(final TemporalAttributeIndex.AttributeDatum a : row.attributes()){
					final long aFrom = (a.hasFrom()? a.fromJdn(): row.minJdn());
					final long aTo = (a.hasTo()? a.toJdn(): row.maxJdn());
					final int ax1 = contentBounds.x + axis.jdnToX(aFrom);
					final int ax2 = contentBounds.x + axis.jdnToX(aTo);
					final int aw = Math.max(2, ax2 - ax1);
					final int by = y + BAND_Y_OFFSET;
					final boolean negative = row.isNegative(a.id());
					final Color attributeColor = attributeColorCache.computeIfAbsent(a.type(), MultiLifespanStripPanel::attributeColor);
					g2.setColor(negative? TemporalSpanRenderer.negativeBody(attributeColor): attributeColor);
					g2.fillRoundRect(ax1, by, aw, BAND_HEIGHT, BAND_HEIGHT, BAND_HEIGHT);
					g2.setColor(attributeBorderCache.computeIfAbsent(a.type(), MultiLifespanStripPanel::attributeBorderColor));
					g2.drawRoundRect(ax1, by, aw, BAND_HEIGHT, BAND_HEIGHT, BAND_HEIGHT);
					if(negative)
						TemporalSpanRenderer.drawNegativeHatch(g2, new Rectangle(ax1, by, aw, BAND_HEIGHT), attributeColor);
				}

				// Lifespan bar.
				final int barX1 = contentBounds.x + axis.jdnToX(row.minJdn());
				final int barX2 = contentBounds.x + axis.jdnToX(row.maxJdn());
				final int barY = y + barYOffset;
				final int barWidth = Math.max(2, barX2 - barX1);
				g2.setColor(BAR_COLOR);
				g2.fillRoundRect(barX1, barY, barWidth, BAR_HEIGHT, BAR_HEIGHT, BAR_HEIGHT);
				g2.setColor(BAR_BORDER);
				g2.drawRoundRect(barX1, barY, barWidth, BAR_HEIGHT, BAR_HEIGHT, BAR_HEIGHT);

				// Event markers.
				final int centerY = y + ROW_HEIGHT / 2;
				for(final EventIndex.EventDatum e : row.events()){
					final int ex = contentBounds.x + axis.jdnToX(e.date().jdn());
					final boolean isHovered = (hoveredEvent != null && hoveredEvent.id().equals(e.id()));
					final int r = MARKER_RADIUS + (isHovered? 2: 0);
					final boolean negative = row.isNegative(e.id());
					final Color markerColor = typeColorCache.computeIfAbsent(e.type(), MultiLifespanStripPanel::typeColor);
					g2.setColor(negative? TemporalSpanRenderer.negativeBody(markerColor): markerColor);
					g2.fillOval(ex - r, centerY - r, 2 * r, 2 * r);
					g2.setColor(markerBorder);
					g2.drawOval(ex - r, centerY - r, 2 * r, 2 * r);
					if(negative)
						TemporalSpanRenderer.drawNegativeCross(g2, ex, centerY, r + 1, markerColor);
					//a ring signals a restricted or confidential event
					PrivacyBadge.paintRing(g2, privacyOf(e.id()), ex, centerY, r);
				}

				// Overlap strip: blue bar on the left edge of the content
				// area for rows whose lifespan overlaps the hovered one.
				if(overlapping){
					g2.setColor(OVERLAP_STRIP);
					g2.fillRect(contentBounds.x, y, OVERLAP_STRIP_WIDTH, ROW_HEIGHT);
				}

				// Dim overlay: white veil on the content area of rows that
				// do not overlap the hovered one.
				if(dimmed){
					g2.setColor(DIM_OVERLAY);
					g2.fillRect(contentBounds.x, y, contentBounds.width, ROW_HEIGHT);
				}
			}

			// Restore the original clip when done.
			g2.setClip(originalClip);
		}
	}


	/* ======================================================================
	 *                          Helpers
	 * ====================================================================== */

	/** The effective privacy of the record, resolved once until the rows are rebuilt. */
	private PrivacyResolver.Effective privacyOf(final String id){
		return privacyCache.computeIfAbsent(id, k -> PrivacyService.resolver(model)
			.describe(model.getRecordById(k)));
	}

	private String resolveName(final String id){
		final FLEFRecord record = model.getRecordById(id);
		if(record == null)
			return id;

		try{
			final String text = IndividualHandler.getInstance()
				.getDisplayText(record, model);
			return (text != null && !text.isBlank()? text: id);
		}
		catch(final RuntimeException ignored){
			return id;
		}
	}

	/** @return	{@code true} if the record has an evidence qualifier with {@code evidence_type = negative}. */
	private boolean hasNegativeEvidence(final String recordId){
		final FLEFRecord record = (recordId != null && !recordId.isEmpty()? model.getRecordById(recordId): null);
		return (record != null
			&& EvidenceQualifiersReader.isNegative(FLEFRecordHelper.findChild(record, EvidenceQualifiersReader.TAG_EVIDENCE)));
	}

	private static Color typeColor(final String type){
		if(type == null)
			return ThemedColor.of(120, 120, 120);

		return ThemeColors.label(type.hashCode(),
			() -> Color.getHSBColor(Math.floorMod(type.hashCode(), 360) / 360f, 0.55f, 0.80f));
	}

	private static Color attributeColor(final String type){
		if(type == null)
			return attributeBand(ColorRole.ATTRIBUTE_OTHER);

		final String t = type.toLowerCase(Locale.ROOT);
		if(t.contains("residence") || t.contains("citizenship") || t.contains("nationality"))
			return attributeBand(ColorRole.ATTRIBUTE_PLACE);
		if(t.contains("occupation") || t.contains("education") || t.contains("literacy") || t.contains("apprenticeship") || t.contains("title")
			|| t.contains("military"))
			return attributeBand(ColorRole.ATTRIBUTE_WORK);
		if(t.contains("religion") || t.contains("caste") || t.contains("ethnicity") || t.contains("social"))
			return attributeBand(ColorRole.ATTRIBUTE_BELIEF);
		if(t.contains("characteristic") || t.contains("language") || t.contains("children") || t.contains("marriages")
			|| t.contains("possession") || t.contains("national_id"))
			return attributeBand(ColorRole.ATTRIBUTE_TRAIT);
		return attributeBand(ColorRole.ATTRIBUTE_OTHER);
	}

	/** The colour of the role of the set in use, a little see-through. */
	private static Color attributeBand(final ColorRole role){
		final int rgb = ColorPalette.rgb(role);
		return ThemedColor.of((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 200);
	}

	private static Color attributeBorderColor(final String type){
		final Color base = attributeColor(type);
		return new Color(
			Math.max(0, base.getRed() - 60),
			Math.max(0, base.getGreen() - 60),
			Math.max(0, base.getBlue() - 60),
			220);
	}

	private static String formatDate(final NormalizedDate date){
		return TimeLabels.dateCompact(date);
	}

	private static String formatDate(final long jdn){
		return TimeLabels.day(jdn);
	}

	private static String truncate(final FontMetrics fm, final String text, final int maxWidth){
		if(text == null)
			return StringUtils.EMPTY;

		if(fm.stringWidth(text) <= maxWidth)
			return text;

		return TextTruncation.fit(fm, text, maxWidth, I18N.t("dialog.ellipsis"));
	}

	private static String escape(final String s){
		return ReportDialog.escape(s);
	}

	/**
	 * Converts a Gregorian date to a JDN. Used to compute the century
	 * boundaries for the era bands.
	 */
	private static long gregorianToJdn(final int year, final int month, final int day){
		final long a = (14L - month) / 12L;
		final long y = year + 4800L - a;
		final long m = month + 12L * a - 3L;
		return day + (153L * m + 2L) / 5L + 365L * y + y / 4L - y / 100L + y / 400L - 32045L;
	}

}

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

import io.github.mtrevisan.familylegacy.dossier.DossierEntry;
import io.github.mtrevisan.familylegacy.dossier.DossierSectionType;
import io.github.mtrevisan.familylegacy.dossier.IndividualDossier;
import io.github.mtrevisan.familylegacy.dossier.IndividualDossierService;
import io.github.mtrevisan.familylegacy.dossier.InlineEdits;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.privacy.PrivacyResolver;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.quickentry.CitationBatch;
import io.github.mtrevisan.familylegacy.social.FanResult;
import io.github.mtrevisan.familylegacy.social.FanService;
import io.github.mtrevisan.familylegacy.tree.OrderPreferences;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.lists.PrivacyBadge;
import io.github.mtrevisan.familylegacy.ui.components.quickentry.CiteOnSeveralDialog;
import io.github.mtrevisan.familylegacy.ui.features.FeatureVisibilityService;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.RecordTypeHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;


/**
 * Panel that shows the complete FLEF dossier of a single individual.
 * <p>
 * The panel is organized in collapsible sections, one per
 * {@link DossierSectionType}. Each section shows the entries produced by
 * {@link IndividualDossierService}: label, value, optional subtitle, and
 * an optional evidence badge.
 * <p>
 * <b>Interaction.</b>
 * <ul>
 *   <li>a single click on a section header expands or collapses the section;</li>
 *   <li>a click on a row that carries a backing record opens the edit dialog for that record, on the right tab and with the focus on the right component;</li>
 *   <li>after a successful edit the dossier is rebuilt, so the panel reflects the change immediately.</li>
 * </ul>
 * <p>
 * The panel is designed to be attached as a side panel to any of the
 * projection views (ancestor tree, Sugiyama graph, ego network). The
 * caller is responsible for invoking {@link #setIndividual(String)} when
 * the user selects an individual in the host view.
 */
public class IndividualDossierPanel extends JPanel{

	static final Color HEADER_BACKGROUND = ThemedColor.of(240, 236, 228);
	static final Color HEADER_BACKGROUND_HOVER = ThemedColor.of(232, 226, 214);
	static final Color HEADER_BORDER = ThemedColor.of(210, 205, 195);
	static final Color HEADER_TEXT = ThemedColor.of(40, 35, 25);
	static final Color SECTION_BACKGROUND = ThemedColor.of(250, 249, 245);
	static final Color ROW_BACKGROUND_ALT = ThemedColor.of(246, 244, 238);
	static final Color ROW_BACKGROUND_HOVER = ThemedColor.of(238, 232, 218);
	/** The rows ticked with Ctrl+click, to cite them together. */
	private static final Color ROW_BACKGROUND_TICKED = ThemedColor.of(214, 226, 244);
	private static final Color LABEL_COLOR = ThemedColor.of(60, 55, 45);
	static final Color VALUE_COLOR = ThemedColor.of(30, 30, 30);
	static final Color SUBTITLE_COLOR = ThemedColor.of(120, 115, 100);
	private static final Color EVIDENCE_COLOR = ThemedColor.of(90, 120, 90);
	static final Color LINK_COLOR = ThemedColor.of(30, 80, 180);
	static final Color EMPTY_COLOR = ThemedColor.of(140, 130, 120);

	static final Font HEADER_FONT = new Font("Tahoma", Font.BOLD, 12);
	private static final Font LABEL_FONT = new Font("Tahoma", Font.BOLD, 11);
	static final Font VALUE_FONT = new Font("Tahoma", Font.PLAIN, 12);
	static final Font SUBTITLE_FONT = new Font("Tahoma", Font.ITALIC, 10);
	private static final Font EVIDENCE_FONT = new Font("Tahoma", Font.PLAIN, 9);
	private static final Font TITLE_FONT = new Font("Tahoma", Font.BOLD, 14);
	private static final Font EMPTY_FONT = new Font("Tahoma", Font.ITALIC, 12);

	private static final int LABEL_WIDTH = 110;

	private static final String PROPERTY_DOSSIER = "dossier";


	private final FLEFModel model;
	private final IndividualDossierService service;
	private final FanService fanService;

	/** Content panel: rebuilt on every {@link #setIndividual(String)}. */
	private final JPanel contentPanel = new ContentPanel();

	private final JLabel titleLabel = new JLabel();
	private final JLabel subtitleLabel = new JLabel();

	/** Section collapse state, preserved across reloads. */
	private final Map<DossierSectionType, Boolean> expandedState = new EnumMap<>(DossierSectionType.class);
	/** Whether the FAN table (it is not a section of the dossier) is open: it starts closed. */
	private boolean fanExpanded;
	/** The records of the rows ticked with Ctrl+click (events, attributes, relationships), to put one citation on all. */
	private final Set<FLEFRecord> ticked = Collections.newSetFromMap(new IdentityHashMap<>());


	/** Rebuilds the dossier when the user changes the order of its sections. */
	private final Runnable orderListener = this::refresh;


	/** Gives up the row that is being edited in place (puts the row back), if there is one. */
	private Runnable cancelInlineEdit = () -> {};

	/** What to do after a record was edited from the dossier (the other views show it too). */
	private Runnable onRecordEdited = () -> {};

	/** Shows an individual in the views (a click on the name of a relative in the relationships). */
	private Consumer<String> onNavigate = id -> {};


	public IndividualDossierPanel(final FLEFModel model){
		this.model = model;
		this.service = new IndividualDossierService(model);
		this.fanService = new FanService(model);

		buildUI();
		showEmpty();
	}


	/* ======================================================================
	 *                          Public API
	 * ====================================================================== */

	/** Sets what shows an individual in the views, when the user clicks the name of a relative in the relationships. */
	public void setOnNavigate(final Consumer<String> onNavigate){
		this.onNavigate = onNavigate;
	}

	/** Sets what is done after a record was edited and saved from the dossier, so that the other views are refreshed. */
	public void setOnRecordEdited(final Runnable onRecordEdited){
		this.onRecordEdited = onRecordEdited;
	}

	/**
	 * Populates the panel with the dossier of the given individual. A
	 * {@code null} or unknown id clears the panel.
	 *
	 * @param individualId the individual id; may be {@code null}
	 */
	public void setIndividual(final String individualId){
		final IndividualDossier dossier = service.build(individualId);
		if(dossier.isEmpty()){
			showEmpty();

			return;
		}

		showDossier(dossier);
	}

	/**
	 * Rebuilds the currently displayed dossier, refreshing every section
	 * from the model. Call this after an edit performed elsewhere.
	 */
	public void refresh(){
		final IndividualDossier current = (IndividualDossier)getClientProperty(PROPERTY_DOSSIER);
		if(current == null || current.isEmpty())
			return;

		final String id = current.individual()
			.getId();
		if(id != null)
			setIndividual(id);
	}

	/**
	 * Returns the id of the individual currently shown in the dossier, or
	 * {@code null} when no individual is selected.
	 *
	 * @return the current individual id, or {@code null}
	 */
	public String getCurrentIndividualId(){
		final IndividualDossier dossier = (IndividualDossier)getClientProperty(PROPERTY_DOSSIER);
		return (dossier != null && !dossier.isEmpty()
			? dossier.individual().getId()
			: null);
	}


	@Override
	public void addNotify(){
		super.addNotify();

		OrderPreferences.addListener(orderListener);
	}

	@Override
	public void removeNotify(){
		OrderPreferences.removeListener(orderListener);

		super.removeNotify();
	}


	/* ======================================================================
	 *                          UI construction
	 * ====================================================================== */

	private void buildUI(){
		setLayout(new BorderLayout());
		setBackground(SECTION_BACKGROUND);

		final JPanel header = new JPanel(new MigLayout("ins 8,gapy 2,fillx", "[grow]", "[]0[]"));
		header.setBackground(HEADER_BACKGROUND);
		header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, HEADER_BORDER));
		titleLabel.setFont(TITLE_FONT);
		titleLabel.setForeground(HEADER_TEXT);
		subtitleLabel.setFont(SUBTITLE_FONT);
		subtitleLabel.setForeground(SUBTITLE_COLOR);
		header.add(titleLabel, "growx,wrap");
		header.add(subtitleLabel, "growx");
		add(header, BorderLayout.NORTH);

		final JScrollPane scroll = new JScrollPane(contentPanel,
			JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar()
			.setUnitIncrement(GUIHelper.SCROLLBAR_UNIT_INCREMENT);
		scroll.getViewport()
			.setBackground(SECTION_BACKGROUND);
		add(scroll, BorderLayout.CENTER);

		setPreferredSize(new Dimension(360, 700));
	}

	private void showEmpty(){
		titleLabel.setText(I18N.t("text.dossier"));
		subtitleLabel.setText(StringUtils.EMPTY);
		cancelInlineEdit = () -> {};
		contentPanel.removeAll();
		final JLabel empty = new JLabel(I18N.t("label.select_individual"));
		empty.setFont(EMPTY_FONT);
		empty.setForeground(EMPTY_COLOR);
		contentPanel.add(empty, "gapleft 12,gaptop 12");

		contentPanel.revalidate();
		contentPanel.repaint();

		putClientProperty(PROPERTY_DOSSIER, IndividualDossier.empty());
	}

	private void showDossier(final IndividualDossier dossier){
		putClientProperty(PROPERTY_DOSSIER, dossier);
		ticked.clear();
		//(the row that was edited is gone with the rows)
		cancelInlineEdit = () -> {};

		titleLabel.setText(dossier.displayName());
		final StringBuilder subtitle = new StringBuilder();
		final List<DossierEntry> identity = dossier.entriesOf(DossierSectionType.IDENTITY);
		for(final DossierEntry e : identity)
			if(I18N.t("text.dossier.vital").equals(e.label()) && !e.value()
				.isEmpty()){
				subtitle.append(e.value());
				break;
			}
		subtitleLabel.setText(subtitle.toString());

		contentPanel.removeAll();
		for(final DossierSectionType type : DossierSectionType.values()){
			//the FAN table is between the relationships and the sources: who appears together with the individual in the documents
			if(type == DossierSectionType.SOURCES)
				addFanSection(dossier.individual().getId());

			final List<DossierEntry> entries = dossier.entriesOf(type);
			if(entries.isEmpty())
				continue;
			final SectionPanel section = new SectionPanel(type, entries);
			contentPanel.add(section, "growx");
		}

		if(contentPanel.getComponentCount() == 0){
			final JLabel empty = new JLabel(I18N.t("label.no_records_individual"));
			empty.setFont(EMPTY_FONT);
			empty.setForeground(EMPTY_COLOR);
			contentPanel.add(empty, "gapleft 12,gaptop 12");
		}

		contentPanel.revalidate();
		contentPanel.repaint();
	}


	private void addFanSection(final String individualId){
		final FanResult fan = fanService.build(individualId);
		if(fan.isEmpty())
			return;

		contentPanel.add(new FanSectionPanel(model, fan, this::openRecord, fanExpanded, expanded -> fanExpanded = expanded), "growx");
	}

	/**
	 * Opens the editor of a record, as the click on a row of the dossier does; the dossier is rebuilt if the record was saved.
	 *
	 * @param record the record to edit
	 */
	private void openRecord(final FLEFRecord record){
		final RecordTypeHandler<?> handler = HandlerRegistry.getHandler(record.getTag());
		final Window owner = SwingUtilities.getWindowAncestor(this);
		final RecordDialog dialog = handler.createEditDialog(owner, model, record);
		dialog.setVisible(true);

		if(dialog.isSaved()){
			refresh();
			onRecordEdited.run();
		}
	}


	/**
	 * The content of the scroll pane: it is as wide as the visible area, so that a long row (a path, a note) is clipped instead of
	 * making the whole dossier wider than the window, and the tables of the sections fit.
	 */
	private static final class ContentPanel extends JPanel implements Scrollable{

		ContentPanel(){
			super(new MigLayout("ins 0,wrap 1,fillx", "[0::,grow,fill]", "[]0[]"));
		}


		@Override
		public Dimension getPreferredScrollableViewportSize(){
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(final Rectangle visibleRect, final int orientation, final int direction){
			return GUIHelper.SCROLLBAR_UNIT_INCREMENT;
		}

		@Override
		public int getScrollableBlockIncrement(final Rectangle visibleRect, final int orientation, final int direction){
			return (orientation == SwingConstants.VERTICAL? visibleRect.height: visibleRect.width);
		}

		@Override
		public boolean getScrollableTracksViewportWidth(){
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight(){
			return false;
		}

	}


	/* ======================================================================
	 *                          Section panel
	 * ====================================================================== */

	/**
	 * A single collapsible section. The header is a clickable bar that
	 * toggles the visibility of the content. The content is a vertical
	 * stack of entry rows.
	 */
	private final class SectionPanel extends JPanel{

		private final DossierSectionType sectionType;
		private final JPanel headerBar;
		private final JPanel contentArea;
		private final ArrowIndicator arrowIndicator;


		SectionPanel(final DossierSectionType type, final List<DossierEntry> entries){
			this.sectionType = type;

			setLayout(new BorderLayout());
			setBackground(SECTION_BACKGROUND);

			// Header bar.
			this.headerBar = new JPanel(new MigLayout("ins 6 10 6 10,fillx", "[]4[grow]", "[]"));
			headerBar.setBackground(HEADER_BACKGROUND);
			headerBar.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, HEADER_BORDER));
			headerBar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

			this.arrowIndicator = new ArrowIndicator();

			final JLabel title = new JLabel(type.getDisplayLabel() + " (" + entries.size() + ")");
			title.setFont(HEADER_FONT);
			title.setForeground(HEADER_TEXT);

			headerBar.add(arrowIndicator);
			headerBar.add(title, "growx");

			headerBar.addMouseListener(new MouseAdapter(){
				@Override
				public void mouseClicked(final MouseEvent e){
					toggle();
				}

				@Override
				public void mouseEntered(final MouseEvent e){
					headerBar.setBackground(HEADER_BACKGROUND_HOVER);
				}

				@Override
				public void mouseExited(final MouseEvent e){
					headerBar.setBackground(HEADER_BACKGROUND);
				}
			});

			// Content area.
			this.contentArea = new JPanel(new MigLayout("ins 0,fillx,wrap 1", "[grow,fill]", "[]"));
			contentArea.setBackground(SECTION_BACKGROUND);

			int rowIndex = 0;
			for(final DossierEntry entry : entries){
				final EntryRow row = new EntryRow(entry, (rowIndex % 2 == 1));
				contentArea.add(row, "growx");
				rowIndex ++;
			}

			add(headerBar, BorderLayout.NORTH);
			add(contentArea, BorderLayout.CENTER);

			// Restore the expanded state, defaulting to expanded for the
			// first two sections and collapsed for the rest.
			final Boolean expanded = expandedState.getOrDefault(sectionType, null);
			final boolean initial = (expanded != null
				? expanded
				: (type == DossierSectionType.IDENTITY || type == DossierSectionType.EVENTS));
			setExpanded(initial);
		}

		private void toggle(){
			setExpanded(!contentArea.isVisible());
			expandedState.put(sectionType, contentArea.isVisible());
		}

		private void setExpanded(final boolean expanded){
			contentArea.setVisible(expanded);
			arrowIndicator.setExpanded(expanded);

			revalidate();
			repaint();
		}
	}


	/**
	 * Small triangle indicator shown next to a section title.
	 * <p>
	 * The triangle is drawn with {@link java.awt.geom.Path2D} rather than with
	 * a Unicode geometric-shape glyph, because those characters are not
	 * present in every platform font and would render as replacement boxes on
	 * some systems (including Tahoma on certain Windows configurations).
	 * <p>
	 * The indicator is a fixed-size component: right-pointing when collapsed,
	 * down-pointing when expanded.
	 */
	static final class ArrowIndicator extends JComponent{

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
				// Downward triangle.
				path.moveTo(x, y);
				path.lineTo(x + SIZE, y);
				path.lineTo(x + SIZE / 2., y + SIZE);
			}
			else{
				// Rightward triangle.
				path.moveTo(x, y);
				path.lineTo(x, y + SIZE);
				path.lineTo(x + SIZE, y + SIZE / 2.);
			}
			path.closePath();

			g2.setColor(HEADER_TEXT);
			g2.fill(path);
		}

	}

	/* ======================================================================
	 *                          Entry row
	 * ====================================================================== */

	/**
	 * A single row inside a section: label on the left, value on the
	 * right, optional subtitle underneath the value, optional evidence
	 * badge on the far right.
	 * <p>
	 * When the entry carries a backing record, a click opens the
	 * standard edit dialog for that record.
	 */
	private final class EntryRow extends JPanel{

		private final DossierEntry entry;
		private final Color baseBackground;
		/** The label that is a link to an individual, {@code null} if the row has none. */
		private JLabel linkLabel;


		EntryRow(final DossierEntry entry, final boolean alternate){
			this.entry = entry;
			this.baseBackground = (alternate? ROW_BACKGROUND_ALT: SECTION_BACKGROUND);

			// Four columns: proof-status dot, label, value, evidence badge.
			setLayout(new MigLayout("ins 4 10 4 10,gapx 6,fillx",
				"[8!][" + LABEL_WIDTH + "!][grow,fill][]", "[]0[]"));
			setBackground(baseBackground);

			//the proof status of a conclusion and the evidence badge tell about the evidence analysis: they are for the advanced level
			final boolean evidenceShown = FeatureVisibilityService.shared().isVisible(UxLevel.ADVANCED);
			// Proof-status dot: colored square, nullable.
			if(evidenceShown && entry.hasProofStatus()){
				final JLabel dot = new JLabel();
				dot.setOpaque(true);
				dot.setBackground(ProofStatusColors.of(entry.proofStatus()));
				dot.setBorder(BorderFactory.createLineBorder(
					ProofStatusColors.of(entry.proofStatus()).darker()));
				dot.setPreferredSize(new Dimension(8, 8));
				dot.setToolTipText(I18N.tf("tooltip.proof_status", entry.proofStatus().code()));
				add(dot, "aligny center");
			}
			else{
				add(new JLabel(), "aligny center");
			}

			final JLabel labelLabel = new JLabel(entry.label());
			labelLabel.setFont(LABEL_FONT);
			labelLabel.setForeground(LABEL_COLOR);

			final JLabel valueLabel = new JLabel(entry.value());
			valueLabel.setFont(VALUE_FONT);
			valueLabel.setForeground(entry.isEditable()? LINK_COLOR: VALUE_COLOR);
			if(entry.editRecord() != null){
				//a padlock signals a restricted or confidential record
				final PrivacyResolver.Effective privacy = PrivacyService.resolver(model)
					.describe(entry.editRecord());
				valueLabel.setIcon(PrivacyBadge.of(privacy));
				valueLabel.setToolTipText(PrivacyBadge.tooltip(privacy));
			}

			final JLabel subtitleLabel = new JLabel(entry.subtitle());
			subtitleLabel.setFont(SUBTITLE_FONT);
			subtitleLabel.setForeground(SUBTITLE_COLOR);
			subtitleLabel.setVisible(entry.hasSubtitle());

			final JLabel evidenceLabel = new JLabel(entry.evidenceBadge());
			evidenceLabel.setFont(EVIDENCE_FONT);
			evidenceLabel.setForeground(EVIDENCE_COLOR);
			evidenceLabel.setVisible(evidenceShown && entry.hasEvidenceBadge());

			add(labelLabel);
			add(valueLabel, "growx,wrap");
			if(entry.hasSubtitle())
				add(subtitleLabel, "cell 2 1,growx,wrap");
			add(evidenceLabel, "cell 3 0 1 2,aligny center");

			if(entry.hasLink()){
				//the name of a relative: a click on it shows the relative in the views, a click on the rest of the row opens the editor
				linkLabel = valueLabel;
				valueLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				valueLabel.setForeground(LINK_COLOR);
				valueLabel.setText("<html><u>" + escape(entry.value()) + "</u></html>");
				final String tip = I18N.tf("tooltip.dossier.go_to", entry.value());
				valueLabel.setToolTipText(valueLabel.getToolTipText() != null? valueLabel.getToolTipText() + " · " + tip: tip);
				valueLabel.addMouseListener(new MouseAdapter(){
					@Override
					public void mouseClicked(final MouseEvent e){
						if(SwingUtilities.isLeftMouseButton(e))
							onNavigate.accept(entry.linkId());
					}
				});
			}

			if(entry.isEditable()){
				setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				//a row that opens the editor on a given tab can also open the record as it is: tell it
				final boolean inline = (InlineEdits.kindOf(entry) != InlineEdits.Kind.NONE);
				if(entry.tab() != null || inline){
					final String hint = I18N.t(inline? "tooltip.dossier.edit_inline": "tooltip.dossier.open_row");
					final String current = valueLabel.getToolTipText();
					valueLabel.setToolTipText(current != null? current + " · " + hint: hint);
					labelLabel.setToolTipText(hint);
					subtitleLabel.setToolTipText(hint);
				}
				attachRecursively(this, this);
			}
		}


		/** @return	The background the row has when the mouse is not on it. */
		private Color restColor(){
			return (entry.editRecord() != null && ticked.contains(entry.editRecord())? ROW_BACKGROUND_TICKED: baseBackground);
		}

		private void highlight(final Color color){
			setBackground(color);

			for(final Component c : getComponents())
				if(c instanceof JLabel)
					c.setBackground(color);

			repaint();
		}

		/**
		 * Recursively attaches the mouse listener of the parent row to
		 * every child component, so that hovering or clicking on
		 * the labels is handled by the same row.
		 */
		private void attachRecursively(final Component component, final EntryRow row){
			component.addMouseListener(new MouseAdapter(){
				@Override
				public void mouseClicked(final MouseEvent e){
					//(the click on a link is the one of the link)
					if(component == linkLabel || !SwingUtilities.isLeftMouseButton(e))
						return;

					//Ctrl+click ticks the row (to cite several records together) instead of opening it
					if(e.isControlDown() && CitationBatch.isCitable(entry.editRecord()))
						toggleTick();
					//a simple row is edited here, beside the view (Shift+click opens the editor of its record)
					else if(!e.isShiftDown() && InlineEdits.kindOf(entry) != InlineEdits.Kind.NONE)
						beginInlineEdit();
					else
						openEditDialog(e.isShiftDown());
				}

				@Override
				public void mousePressed(final MouseEvent e){
					showMenu(e);
				}

				@Override
				public void mouseReleased(final MouseEvent e){
					showMenu(e);
				}

				@Override
				public void mouseEntered(final MouseEvent e){
					highlight(ROW_BACKGROUND_HOVER);
				}

				@Override
				public void mouseExited(final MouseEvent e){
					// Only clear the highlight when leaving the row as a
					// whole, not when moving between children.
					final Point p = SwingUtilities.convertPoint(component, e.getPoint(), row);
					if(p.x < 0 || p.y < 0 || p.x >= row.getWidth() || p.y >= row.getHeight())
						highlight(restColor());
				}
			});
			if(component instanceof Container container)
				for(final Component child : container.getComponents())
					attachRecursively(child, row);
		}

		/** Replaces the row with its editor, until Enter saves or Esc discards. */
		private void beginInlineEdit(){
			final Container parent = getParent();
			final String individualId = getCurrentIndividualId();
			if(parent == null || individualId == null)
				return;

			//(the row that was being edited comes back)
			cancelInlineEdit.run();

			int index = 0;
			while(index < parent.getComponentCount() && parent.getComponent(index) != this)
				index ++;
			final InlineRowEditor[] editor = new InlineRowEditor[1];
			final Runnable restore = () -> {
				cancelInlineEdit = () -> {};
				//(nothing to put back if the dossier was rebuilt meanwhile)
				int at = 0;
				while(at < parent.getComponentCount() && parent.getComponent(at) != editor[0])
					at ++;
				if(at == parent.getComponentCount())
					return;

				parent.remove(at);
				parent.add(this, "growx", at);
				parent.revalidate();
				parent.repaint();
			};
			editor[0] = new InlineRowEditor(SwingUtilities.getWindowAncestor(IndividualDossierPanel.this), model, entry, individualId,
				saved -> {
					if(saved){
						cancelInlineEdit = () -> {};
						refresh();
						onRecordEdited.run();
					}
					else
						restore.run();
				},
				() -> openEditDialog(false));
			parent.remove(this);
			parent.add(editor[0], "growx", index);
			cancelInlineEdit = restore;
			parent.revalidate();
			parent.repaint();
			editor[0].focusFirst();
		}

		private void toggleTick(){
			final FLEFRecord record = entry.editRecord();
			if(!ticked.remove(record))
				ticked.add(record);
			highlight(ticked.contains(record)? ROW_BACKGROUND_TICKED: ROW_BACKGROUND_HOVER);
		}

		/** The menu of the row: the citation of the ticked rows (or of this one) on several records. */
		private void showMenu(final MouseEvent e){
			if(!e.isPopupTrigger() || !CitationBatch.isCitable(entry.editRecord()))
				return;

			final JPopupMenu menu = new JPopupMenu();
			final JMenuItem item = new JMenuItem(I18N.t("popupmenu.cite_on_several"));
			item.setToolTipText(I18N.t("popupmenu.cite_on_several.tooltip"));
			item.addActionListener(event -> citeOnSeveral(entry.editRecord()));
			menu.add(item);
			menu.show(e.getComponent(), e.getX(), e.getY());
		}

		/**
		 * @param plain	Whether to open the record as it is, on its first tab, instead of jumping to the tab and the item of the row
		 * 	(for a note row: the event, attribute... the note belongs to, instead of the note).
		 */
		private void openEditDialog(final boolean plain){
			final FLEFRecord record = entry.editRecord();
			if(record == null)
				return;

			final RecordTypeHandler<?> handler = HandlerRegistry.getHandler(record.getTag());
			final Window owner = SwingUtilities.getWindowAncestor(IndividualDossierPanel.this);
			final RecordDialog dialog = handler.createEditDialog(owner, model, record);
			//the editor opens on the tab the row belongs to, with the focus on the very thing the row is about
			if(!plain && entry.tab() != null)
				dialog.showEntry(entry.tab(), entry.focus());
			dialog.setVisible(true);

			if(dialog.isSaved()){
				refresh();
				onRecordEdited.run();
			}
		}
	}


	/**
	 * Opens the dialog that puts one citation on several records of the dossier: the ticked ones, or the one of the row if none is.
	 *
	 * @param clicked	The record of the row of the menu.
	 */
	private void citeOnSeveral(final FLEFRecord clicked){
		final IndividualDossier dossier = (IndividualDossier)getClientProperty(PROPERTY_DOSSIER);
		if(dossier == null || dossier.isEmpty())
			return;

		final List<CiteOnSeveralDialog.Candidate> candidates = new ArrayList<>();
		final Set<FLEFRecord> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		for(final DossierSectionType type : DossierSectionType.values())
			for(final DossierEntry entry : dossier.entriesOf(type))
				if(CitationBatch.isCitable(entry.editRecord()) && seen.add(entry.editRecord()))
					candidates.add(new CiteOnSeveralDialog.Candidate(entry.editRecord(),
						entry.label() + (entry.value().isEmpty()? StringUtils.EMPTY: ": " + entry.value())));

		final Set<FLEFRecord> preselected = Collections.newSetFromMap(new IdentityHashMap<>());
		preselected.addAll(ticked.isEmpty()? List.of(clicked): ticked);
		final CitationBatch.Applied applied = CiteOnSeveralDialog.show(SwingUtilities.getWindowAncestor(this), model, candidates, preselected);
		if(applied != null){
			refresh();
			onRecordEdited.run();
		}
	}

	/** @return	The text as it can be in the HTML of a label. */
	private static String escape(final String text){
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	static void main(final String[] args) throws IOException{
		try{
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		}
		catch(final Exception ignored){}

		final String modelUri = "/tests/TGMZ.flef";
		final String individualId = "I1";

		final String content;
		try(final InputStream is = IndividualDossierPanel.class.getResourceAsStream(modelUri)){
			content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}

		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(content);

		SwingUtilities.invokeLater(() -> {
			final IndividualDossierPanel panel = new IndividualDossierPanel(model);
			panel.setIndividual(individualId);

			final JFrame frame = new JFrame("Individual Dossier");
			frame.setLayout(new BorderLayout());
			frame.add(panel, BorderLayout.CENTER);
			frame.setSize(420, 800);
			frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
			frame.setLocationRelativeTo(null);
			frame.setVisible(true);
		});
	}

}

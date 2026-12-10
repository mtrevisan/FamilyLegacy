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
import io.github.mtrevisan.familylegacy.dossier.GroupDossier;
import io.github.mtrevisan.familylegacy.dossier.GroupDossierSectionType;
import io.github.mtrevisan.familylegacy.dossier.GroupDossierService;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.privacy.PrivacyResolver;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.tree.OrderPreferences;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.lists.PrivacyBadge;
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
import javax.swing.JPanel;
import javax.swing.JScrollPane;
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
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;


/**
 * Panel that shows the complete FLEF dossier of a single group.
 * <p>
 * Mirror of {@code IndividualDossierPanel}: collapsible sections, one per
 * {@link GroupDossierSectionType}. A click on a row opens the
 * standard edit dialog for the backing record.
 */
public class GroupDossierPanel extends JPanel{

	private static final Color HEADER_BACKGROUND = ThemedColor.of(240, 236, 228);
	private static final Color HEADER_BACKGROUND_HOVER = ThemedColor.of(232, 226, 214);
	private static final Color HEADER_BORDER = ThemedColor.of(210, 205, 195);
	private static final Color HEADER_TEXT = ThemedColor.of(40, 35, 25);
	private static final Color SECTION_BACKGROUND = ThemedColor.of(250, 249, 245);
	private static final Color ROW_BACKGROUND_ALT = ThemedColor.of(246, 244, 238);
	private static final Color ROW_BACKGROUND_HOVER = ThemedColor.of(238, 232, 218);
	private static final Color LABEL_COLOR = ThemedColor.of(60, 55, 45);
	private static final Color VALUE_COLOR = ThemedColor.of(30, 30, 30);
	private static final Color SUBTITLE_COLOR = ThemedColor.of(120, 115, 100);
	private static final Color EVIDENCE_COLOR = ThemedColor.of(90, 120, 90);
	private static final Color LINK_COLOR = ThemedColor.of(30, 80, 180);
	private static final Color EMPTY_COLOR = ThemedColor.of(140, 130, 120);

	private static final Font HEADER_FONT = new Font("Tahoma", Font.BOLD, 12);
	private static final Font LABEL_FONT = new Font("Tahoma", Font.BOLD, 11);
	private static final Font VALUE_FONT = new Font("Tahoma", Font.PLAIN, 12);
	private static final Font SUBTITLE_FONT = new Font("Tahoma", Font.ITALIC, 10);
	private static final Font EVIDENCE_FONT = new Font("Tahoma", Font.PLAIN, 9);
	private static final Font TITLE_FONT = new Font("Tahoma", Font.BOLD, 14);
	private static final Font EMPTY_FONT = new Font("Tahoma", Font.ITALIC, 12);

	private static final int LABEL_WIDTH = 110;

	private static final String PROPERTY_DOSSIER = "dossier";


	private final FLEFModel model;
	private final GroupDossierService service;

	private final JPanel contentPanel = new JPanel(new MigLayout("ins 0,wrap 1,fillx", "[grow,fill]", "[]0[]"));
	private final JLabel titleLabel = new JLabel();
	private final JLabel subtitleLabel = new JLabel();

	private final Map<GroupDossierSectionType, Boolean> expandedState =
		new EnumMap<>(GroupDossierSectionType.class);


	/** What to do after a record was edited from the dossier (the other views show it too). */
	private Runnable onRecordEdited = () -> {};

	/** Rebuilds the dossier when the user changes the order of its sections. */
	private final Runnable orderListener = this::refresh;


	public GroupDossierPanel(final FLEFModel model){
		this.model = model;
		this.service = new GroupDossierService(model);

		buildUI();
		showEmpty();
	}


	/** Sets what is done after a record was edited and saved from the dossier, so that the other views are refreshed. */
	public void setOnRecordEdited(final Runnable onRecordEdited){
		this.onRecordEdited = onRecordEdited;
	}

	public void setGroup(final String groupId){
		final GroupDossier dossier = service.build(groupId);
		if(dossier.isEmpty()){
			showEmpty();

			return;
		}
		showDossier(dossier);
	}

	public void refresh(){
		final GroupDossier current = (GroupDossier)getClientProperty(PROPERTY_DOSSIER);
		if(current == null || current.isEmpty())
			return;

		final String id = current.group()
			.getId();
		if(id != null)
			setGroup(id);
	}

	/**
	 * Returns the id of the group currently shown in the dossier, or
	 * {@code null} when no group is selected.
	 *
	 * @return the current group id, or {@code null}
	 */
	public String getCurrentGroupId(){
		final GroupDossier dossier = (GroupDossier)getClientProperty(PROPERTY_DOSSIER);
		return (dossier != null && !dossier.isEmpty()
			? dossier.group().getId()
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
		titleLabel.setText(I18N.t("text.group_dossier"));
		subtitleLabel.setText(StringUtils.EMPTY);
		contentPanel.removeAll();
		final JLabel empty = new JLabel(I18N.t("label.select_group"));
		empty.setFont(EMPTY_FONT);
		empty.setForeground(EMPTY_COLOR);
		contentPanel.add(empty, "gapbefore 12,gaptop 12");

		contentPanel.revalidate();
		contentPanel.repaint();

		putClientProperty(PROPERTY_DOSSIER, GroupDossier.empty());
	}

	private void showDossier(final GroupDossier dossier){
		putClientProperty(PROPERTY_DOSSIER, dossier);

		titleLabel.setText(dossier.displayName());
		subtitleLabel.setText(StringUtils.EMPTY);

		contentPanel.removeAll();
		for(final GroupDossierSectionType type : GroupDossierSectionType.values()){
			final List<DossierEntry> entries = dossier.entriesOf(type);
			if(entries.isEmpty())
				continue;
			contentPanel.add(new SectionPanel(type, entries), "growx");
		}
		if(contentPanel.getComponentCount() == 0){
			final JLabel empty = new JLabel(I18N.t("label.no_records_group"));
			empty.setFont(EMPTY_FONT);
			empty.setForeground(EMPTY_COLOR);
			contentPanel.add(empty, "gapbefore 12,gaptop 12");
		}

		contentPanel.revalidate();
		contentPanel.repaint();
	}


	/* ======================================================================
	 *                          Section panel
	 * ====================================================================== */

	private final class SectionPanel extends JPanel{

		private final GroupDossierSectionType sectionType;
		private final JPanel contentArea;
		private final ArrowIndicator arrowIndicator;


		SectionPanel(final GroupDossierSectionType type, final List<DossierEntry> entries){
			this.sectionType = type;

			setLayout(new BorderLayout());
			setBackground(SECTION_BACKGROUND);

			final JPanel headerBar = new JPanel(new MigLayout("ins 6 10 6 10,fillx", "[]4[grow]", "[]"));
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

			this.contentArea = new JPanel(new MigLayout("ins 0,fillx,wrap 1", "[grow,fill]", "[]"));
			contentArea.setBackground(SECTION_BACKGROUND);

			int rowIndex = 0;
			for(final DossierEntry entry : entries){
				contentArea.add(new EntryRow(entry, (rowIndex % 2 == 1)), "growx");
				rowIndex ++;
			}

			add(headerBar, BorderLayout.NORTH);
			add(contentArea, BorderLayout.CENTER);

			final Boolean expanded = expandedState.getOrDefault(sectionType, null);
			final boolean initial = (expanded != null? expanded: type == GroupDossierSectionType.IDENTITY);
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


	/* ======================================================================
	 *                          Entry row
	 * ====================================================================== */

	private final class EntryRow extends JPanel{

		private final DossierEntry entry;
		private final Color baseBackground;


		EntryRow(final DossierEntry entry, final boolean alternate){
			this.entry = entry;
			this.baseBackground = (alternate? ROW_BACKGROUND_ALT: SECTION_BACKGROUND);

			setLayout(new MigLayout("ins 4 10 4 10,gapx 6,fillx",
				"[" + LABEL_WIDTH + "!][grow,fill][]", "[]0[]"));
			setBackground(baseBackground);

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
			//(the evidence badge tells about the evidence analysis: it is for the advanced level)
			evidenceLabel.setVisible(entry.hasEvidenceBadge() && FeatureVisibilityService.shared().isVisible(UxLevel.ADVANCED));

			add(labelLabel);
			add(valueLabel, "growx,wrap");
			if(entry.hasSubtitle())
				add(subtitleLabel, "cell 1 1,growx,wrap");
			add(evidenceLabel, "cell 2 0 1 2,aligny center");

			if(entry.isEditable()){
				setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				//a row that opens the editor on a given tab can also open the record as it is: tell it
				if(entry.tab() != null){
					final String hint = I18N.t("tooltip.dossier.open_row");
					final String current = valueLabel.getToolTipText();
					valueLabel.setToolTipText(current != null? current + " · " + hint: hint);
					labelLabel.setToolTipText(hint);
					subtitleLabel.setToolTipText(hint);
				}
				attachRecursively(this);
			}
		}

		private void attachRecursively(final Component component){
			component.addMouseListener(new MouseAdapter(){
				@Override
				public void mouseClicked(final MouseEvent e){
					if(SwingUtilities.isLeftMouseButton(e))
						openEditDialog(e.isShiftDown());
				}

				@Override
				public void mouseEntered(final MouseEvent e){
					setBackground(ROW_BACKGROUND_HOVER);
				}

				@Override
				public void mouseExited(final MouseEvent e){
					setBackground(baseBackground);
				}
			});
			if(component instanceof Container container)
				for(final Component child : container.getComponents())
					attachRecursively(child);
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
			final Window owner = SwingUtilities.getWindowAncestor(GroupDossierPanel.this);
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


	/* ======================================================================
	 *                          Arrow indicator
	 * ====================================================================== */

	private static final class ArrowIndicator extends JComponent{

		private static final int SIZE = 8;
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
				path.moveTo(x, y);
				path.lineTo(x + SIZE, y);
				path.lineTo(x + SIZE / 2., y + SIZE);
			}
			else{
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
	 *                          Bootstrap
	 * ====================================================================== */

	static void main(final String[] args) throws IOException{
		try{
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		}
		catch(final Exception ignored){}

		final String content;
		try(final InputStream is = GroupDossierPanel.class.getResourceAsStream("/tests/TGMZ.flef")){
			content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}

		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(content);

		SwingUtilities.invokeLater(() -> {
			final GroupDossierPanel panel = new GroupDossierPanel(model);
			panel.setGroup("G1");

			final JFrame frame = new JFrame("Group Dossier");
			frame.add(panel, BorderLayout.CENTER);
			frame.setSize(420, 800);
			frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
			frame.setLocationRelativeTo(null);
			frame.setVisible(true);
		});
	}

}

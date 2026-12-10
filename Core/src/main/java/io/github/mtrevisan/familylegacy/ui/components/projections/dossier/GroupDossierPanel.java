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
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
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
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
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
		setBackground(DossierStyle.SECTION_BACKGROUND);

		final JPanel header = new JPanel(new MigLayout("ins 8,gapy 2,fillx", "[grow]", "[]0[]"));
		header.setBackground(DossierStyle.HEADER_BACKGROUND);
		header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, DossierStyle.HEADER_BORDER));
		titleLabel.setFont(DossierStyle.TITLE_FONT);
		titleLabel.setForeground(DossierStyle.HEADER_TEXT);
		subtitleLabel.setFont(DossierStyle.SUBTITLE_FONT);
		subtitleLabel.setForeground(DossierStyle.SUBTITLE_COLOR);
		header.add(titleLabel, "growx,wrap");
		header.add(subtitleLabel, "growx");
		add(header, BorderLayout.NORTH);

		final JScrollPane scroll = new JScrollPane(contentPanel,
			JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar()
			.setUnitIncrement(GUIHelper.SCROLLBAR_UNIT_INCREMENT);
		scroll.getViewport()
			.setBackground(DossierStyle.SECTION_BACKGROUND);
		add(scroll, BorderLayout.CENTER);

		setPreferredSize(new Dimension(360, 700));
	}

	private void showEmpty(){
		titleLabel.setText(I18N.t("text.group_dossier"));
		subtitleLabel.setText(StringUtils.EMPTY);
		contentPanel.removeAll();
		final JLabel empty = new JLabel(I18N.t("label.select_group"));
		empty.setFont(DossierStyle.EMPTY_FONT);
		empty.setForeground(DossierStyle.EMPTY_COLOR);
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
			empty.setFont(DossierStyle.EMPTY_FONT);
			empty.setForeground(DossierStyle.EMPTY_COLOR);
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
		private final DossierSectionHeader header;


		SectionPanel(final GroupDossierSectionType type, final List<DossierEntry> entries){
			this.sectionType = type;

			setLayout(new BorderLayout());
			setBackground(DossierStyle.SECTION_BACKGROUND);

			this.header = new DossierSectionHeader(type.getDisplayLabel() + " (" + entries.size() + ")", this::toggle);

			this.contentArea = new JPanel(new MigLayout("ins 0,fillx,wrap 1", "[grow,fill]", "[]"));
			contentArea.setBackground(DossierStyle.SECTION_BACKGROUND);

			int rowIndex = 0;
			for(final DossierEntry entry : entries){
				contentArea.add(new EntryRow(entry, (rowIndex % 2 == 1)), "growx");
				rowIndex ++;
			}

			add(header, BorderLayout.NORTH);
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
			header.setExpanded(expanded);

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
			this.baseBackground = (alternate? DossierStyle.ROW_BACKGROUND_ALT: DossierStyle.SECTION_BACKGROUND);

			setLayout(new MigLayout("ins 4 10 4 10,gapx 6,fillx",
				"[" + DossierStyle.LABEL_WIDTH + "!][grow,fill][]", "[]0[]"));
			setBackground(baseBackground);

			final JLabel labelLabel = new JLabel(entry.label());
			labelLabel.setFont(DossierStyle.LABEL_FONT);
			labelLabel.setForeground(DossierStyle.LABEL_COLOR);

			final JLabel valueLabel = new JLabel(entry.value());
			valueLabel.setFont(DossierStyle.VALUE_FONT);
			valueLabel.setForeground(entry.isEditable()? DossierStyle.LINK_COLOR: DossierStyle.VALUE_COLOR);
			if(entry.editRecord() != null){
				//a padlock signals a restricted or confidential record
				final PrivacyResolver.Effective privacy = PrivacyService.resolver(model)
					.describe(entry.editRecord());
				valueLabel.setIcon(PrivacyBadge.of(privacy));
				valueLabel.setToolTipText(PrivacyBadge.tooltip(privacy));
			}

			final JLabel subtitleLabel = new JLabel(entry.subtitle());
			subtitleLabel.setFont(DossierStyle.SUBTITLE_FONT);
			subtitleLabel.setForeground(DossierStyle.SUBTITLE_COLOR);
			subtitleLabel.setVisible(entry.hasSubtitle());

			final JLabel evidenceLabel = new JLabel(entry.evidenceBadge());
			evidenceLabel.setFont(DossierStyle.EVIDENCE_FONT);
			evidenceLabel.setForeground(DossierStyle.EVIDENCE_COLOR);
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
					setBackground(DossierStyle.ROW_BACKGROUND_HOVER);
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

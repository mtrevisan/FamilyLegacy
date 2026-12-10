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
package io.github.mtrevisan.familylegacy.ui.tools.sources;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.sources.SourceHelper;
import io.github.mtrevisan.familylegacy.sources.SourceSupportGraph;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.RowTableModel;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;


/**
 * The bipartite view between the sources and the individuals and events: which sources support which people.
 * <ul>
 *   <li><b>Sources</b>: every source with how many individuals and events it documents, for how many of them it is the only support
 *   (<em>load-bearing</em>) and how many it is cited against; the sources cited for nobody are <em>isolated</em>. Selecting one lists
 *   below what it documents;</li>
 *   <li><b>Individuals and events</b>: every one with the number of sources that support it, and its status (unsupported, one source,
 *   corroborated). Selecting one lists below its sources.</li>
 * </ul>
 * Each list can be filtered by status. A double-click opens the record to fix it on the spot; the graph is read again afterwards. Nothing
 * here changes the file by itself. The graph comes from {@link SourceSupportGraph}.
 */
public final class SourceSupportDialog extends JDialog{

	private static final String ALL = "all";

	private final FLEFModel model;

	private final JComboBox<String> sourceFilter = filterCombo(SourceSupportGraph.SourceStatus.values(), "enum.source_support.source.");
	private final JComboBox<String> subjectFilter = filterCombo(SourceSupportGraph.SubjectStatus.values(), "enum.source_support.subject.");
	private final JLabel summary = new JLabel();
	private final JTabbedPane tabs = new JTabbedPane();
	private final JTable sourcesTable = ToolDialogs.createTable(new RowTableModel(new String[0], List.of()), null);
	private final JTable sourceLinksTable = ToolDialogs.createTable(new RowTableModel(new String[0], List.of()), null);
	private final JTable subjectsTable = ToolDialogs.createTable(new RowTableModel(new String[0], List.of()), null);
	private final JTable subjectLinksTable = ToolDialogs.createTable(new RowTableModel(new String[0], List.of()), null);

	private SourceSupportGraph graph;
	/** The records of the rows of the models of the tables. */
	private List<FLEFRecord> sourceRecords = List.of();
	private List<FLEFRecord> sourceLinkRecords = List.of();
	private List<FLEFRecord> subjectRecords = List.of();
	private List<FLEFRecord> subjectLinkRecords = List.of();
	private boolean loading;


	/**
	 * @param owner	The window the dialog is over.
	 * @param model	The model.
	 */
	public SourceSupportDialog(final Window owner, final FLEFModel model){
		super(owner, I18N.t("dialog.source_support.title"), ModalityType.APPLICATION_MODAL);

		ToolDialogs.installEscapeToClose(this);

		this.model = model;

		for(final JTable table : List.of(sourcesTable, sourceLinksTable, subjectsTable, subjectLinksTable))
			table.setAutoCreateRowSorter(true);
		sourcesTable.addMouseListener(opener(sourcesTable, () -> sourceRecords));
		sourceLinksTable.addMouseListener(opener(sourceLinksTable, () -> sourceLinkRecords));
		subjectsTable.addMouseListener(opener(subjectsTable, () -> subjectRecords));
		subjectLinksTable.addMouseListener(opener(subjectLinksTable, () -> subjectLinkRecords));
		sourcesTable.getSelectionModel()
			.addListSelectionListener(e -> {
				if(!e.getValueIsAdjusting() && !loading)
					showSourceLinks();
			});
		subjectsTable.getSelectionModel()
			.addListSelectionListener(e -> {
				if(!e.getValueIsAdjusting() && !loading)
					showSubjectLinks();
			});
		sourceFilter.addActionListener(e -> {
			if(!loading)
				showSources();
		});
		subjectFilter.addActionListener(e -> {
			if(!loading)
				showSubjects();
		});

		summary.setBorder(BorderFactory.createEmptyBorder(6, 8, 2, 8));
		final JLabel hint = new JLabel(I18N.t("text.source_support.hint"));
		hint.setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
		final JPanel header = new JPanel(new BorderLayout());
		header.add(summary, BorderLayout.NORTH);
		header.add(hint, BorderLayout.SOUTH);

		GUIHelper.addTab(tabs, I18N.t("tab.title.source_support_sources"), "source_support_sources",
			masterDetail(sourceFilter, sourcesTable, sourceLinksTable, "border.source_support_documents"));
		GUIHelper.addTab(tabs, I18N.t("tab.title.source_support_subjects"), "source_support_subjects",
			masterDetail(subjectFilter, subjectsTable, subjectLinksTable, "border.source_support_sources"));

		setLayout(new BorderLayout());
		add(header, BorderLayout.NORTH);
		add(tabs, BorderLayout.CENTER);

		reload();

		setPreferredSize(new Dimension(900, 600));
		pack();
		setLocationRelativeTo(owner);
	}


	private static <E extends Enum<E>> JComboBox<String> filterCombo(final E[] values, final String keyPrefix){
		final List<String> keys = new ArrayList<>(values.length + 1);
		keys.add(ALL);
		for(final E value : values)
			keys.add(value.name());
		final JComboBox<String> combo = new JComboBox<>(keys.toArray(new String[0]));
		combo.setRenderer((list, value, index, isSelected, cellHasFocus) -> {
			final JLabel label = new JLabel(ALL.equals(value)? I18N.t("text.source_support.all"): I18N.t(keyPrefix + ((String)value).toLowerCase(Locale.ROOT)));
			label.setOpaque(true);
			label.setBackground(isSelected? list.getSelectionBackground(): list.getBackground());
			label.setForeground(isSelected? list.getSelectionForeground(): list.getForeground());
			return label;
		});
		return combo;
	}

	private static JPanel masterDetail(final JComboBox<String> filter, final JTable master, final JTable detail, final String detailBorderKey){
		final JPanel filterBar = new JPanel(new BorderLayout(6, 0));
		filterBar.setBorder(BorderFactory.createEmptyBorder(6, 6, 4, 6));
		filterBar.add(GUIHelper.labelFor(I18N.l("text.source_support.status"), filter), BorderLayout.LINE_START);
		filterBar.add(filter, BorderLayout.CENTER);

		final JPanel top = new JPanel(new BorderLayout());
		top.add(filterBar, BorderLayout.NORTH);
		top.add(new JScrollPane(master), BorderLayout.CENTER);
		final JScrollPane below = new JScrollPane(detail);
		below.setBorder(BorderFactory.createTitledBorder(I18N.t(detailBorderKey)));

		final JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, below);
		split.setResizeWeight(0.6);
		split.setBorder(null);
		final JPanel tab = new JPanel(new BorderLayout());
		tab.add(split, BorderLayout.CENTER);
		return tab;
	}

	private MouseListener opener(final JTable table, final Supplier<List<FLEFRecord>> records){
		return new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(e.getClickCount() != 2 || table.getSelectedRow() < 0)
					return;

				final List<FLEFRecord> list = records.get();
				final int row = table.convertRowIndexToModel(table.getSelectedRow());
				if(row < list.size()){
					ToolDialogs.openRecordEditor(SourceSupportDialog.this, model, list.get(row));
					//what was edited can change the citations
					reload();
				}
			}
		};
	}


	/** Reads the model again. */
	private void reload(){
		loading = true;
		try{
			graph = SourceSupportGraph.of(model);
			showSources();
			showSubjects();
		}
		finally{
			loading = false;
		}
		showSourceLinks();
		showSubjectLinks();

		final long loadBearing = graph.sources().stream()
			.filter(entry -> entry.status() == SourceSupportGraph.SourceStatus.LOAD_BEARING)
			.count();
		final long isolated = graph.sources().stream()
			.filter(entry -> entry.status() == SourceSupportGraph.SourceStatus.ISOLATED)
			.count();
		final long unsupported = graph.subjects().stream()
			.filter(entry -> entry.status() == SourceSupportGraph.SubjectStatus.UNSUPPORTED)
			.count();
		summary.setText(I18N.tf("text.source_support.summary", graph.sources().size(), loadBearing, isolated, graph.subjects().size(),
			unsupported));
	}

	private void showSources(){
		final String chosen = (String)sourceFilter.getSelectedItem();
		final List<FLEFRecord> records = new ArrayList<>();
		final List<Object[]> rows = new ArrayList<>();
		for(final SourceSupportGraph.SourceEntry entry : graph.sources()){
			if(!ALL.equals(chosen) && !entry.status().name().equals(chosen))
				continue;

			records.add(entry.source());
			rows.add(new Object[]{SourceHelper.sourceTitle(entry.source()),
				I18N.t("enum.source_support.source." + entry.status().name().toLowerCase(Locale.ROOT)), entry.individuals(), entry.events(),
				entry.soleSupport(), entry.contradicts()});
		}
		sourceRecords = records;
		sourcesTable.setModel(new RowTableModel(new String[]{I18N.t("column.source"), I18N.t("column.source_support.status"),
			I18N.t("column.source_support.individuals"), I18N.t("column.source_support.events"), I18N.t("column.source_support.sole"),
			I18N.t("column.source_support.contradicts")}, rows));
		sourcesTable.getColumnModel().getColumn(0).setPreferredWidth(320);
		ToolDialogs.fixColumnWidth(sourcesTable, 1, 2, 3, 4, 5);
		showSourceLinks();
	}

	private void showSubjects(){
		final String chosen = (String)subjectFilter.getSelectedItem();
		final List<FLEFRecord> records = new ArrayList<>();
		final List<Object[]> rows = new ArrayList<>();
		for(final SourceSupportGraph.SubjectEntry entry : graph.subjects()){
			if(!ALL.equals(chosen) && !entry.status().name().equals(chosen))
				continue;

			records.add(entry.subject());
			rows.add(new Object[]{RecordDisplay.describe(entry.subject(), model),
				I18N.t("enum.source_support.subject." + entry.status().name().toLowerCase(Locale.ROOT)), entry.supporting(),
				entry.contradicting()});
		}
		subjectRecords = records;
		subjectsTable.setModel(new RowTableModel(new String[]{I18N.t("column.record"),
			I18N.t("column.source_support.status"), I18N.t("column.source_support.supporting"),
			I18N.t("column.source_support.contradicting")}, rows));
		subjectsTable.getColumnModel().getColumn(0).setPreferredWidth(420);
		ToolDialogs.fixColumnWidth(subjectsTable, 1, 2, 3);
		showSubjectLinks();
	}

	/** Lists what the selected source documents. */
	private void showSourceLinks(){
		final List<FLEFRecord> records = new ArrayList<>();
		final List<Object[]> rows = new ArrayList<>();
		final int viewRow = sourcesTable.getSelectedRow();
		if(viewRow >= 0){
			final FLEFRecord source = sourceRecords.get(sourcesTable.convertRowIndexToModel(viewRow));
			for(final SourceSupportGraph.Link link : graph.linksOfSource(source.getId())){
				records.add(link.subject());
				rows.add(new Object[]{RecordDisplay.describe(link.subject(), model), link.supports(),
					link.contradicts()});
			}
		}
		sourceLinkRecords = records;
		sourceLinksTable.setModel(new RowTableModel(new String[]{I18N.t("column.record"),
			I18N.t("column.source_support.supports"), I18N.t("column.source_support.contradicts")}, rows));
		sourceLinksTable.getColumnModel().getColumn(0).setPreferredWidth(420);
		ToolDialogs.fixColumnWidth(sourceLinksTable, 1, 2);
	}

	/** Lists the sources of the selected individual or event. */
	private void showSubjectLinks(){
		final List<FLEFRecord> records = new ArrayList<>();
		final List<Object[]> rows = new ArrayList<>();
		final int viewRow = subjectsTable.getSelectedRow();
		if(viewRow >= 0){
			final FLEFRecord subject = subjectRecords.get(subjectsTable.convertRowIndexToModel(viewRow));
			for(final SourceSupportGraph.Link link : graph.linksOfSubject(subject.getId())){
				records.add(link.source());
				rows.add(new Object[]{RecordDisplay.describe(link.source(), model), link.supports(),
					link.contradicts()});
			}
		}
		subjectLinkRecords = records;
		subjectLinksTable.setModel(new RowTableModel(new String[]{I18N.t("column.source"),
			I18N.t("column.source_support.supports"), I18N.t("column.source_support.contradicts")}, rows));
		subjectLinksTable.getColumnModel().getColumn(0).setPreferredWidth(420);
		ToolDialogs.fixColumnWidth(subjectLinksTable, 1, 2);
	}


	/** @return	The graph on screen. */
	SourceSupportGraph graph(){
		return graph;
	}

	JTable sourcesTable(){
		return sourcesTable;
	}

	JTable sourceLinksTable(){
		return sourceLinksTable;
	}

	JTable subjectsTable(){
		return subjectsTable;
	}

	JTable subjectLinksTable(){
		return subjectLinksTable;
	}

	JComboBox<String> sourceFilter(){
		return sourceFilter;
	}

	JComboBox<String> subjectFilter(){
		return subjectFilter;
	}

}

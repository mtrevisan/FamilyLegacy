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
package io.github.mtrevisan.familylegacy.ui.shell;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.individual.Branches;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.Modifications;
import io.github.mtrevisan.familylegacy.io.model.MarkedPeople;
import io.github.mtrevisan.familylegacy.io.model.RecordTags;
import io.github.mtrevisan.familylegacy.reports.PeopleList;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.SortableTable;
import io.github.mtrevisan.familylegacy.ui.components.searches.SearchBox;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import org.apache.commons.lang3.StringUtils;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;


/**
 * Non-modal window with everybody in the file as a sortable table (name, birth, place of birth, death, number of citations, whether the
 * parents are known), to browse the people instead of searching for one. The text box filters as the user types; the quick filters keep the
 * people that lack a birth date, the parents or any supporting citation (the rules of the documentation coverage).
 * <p>
 * Selecting a row shows the individual in the active view and in the sidebar (a short pause after the last selection, so that scrolling with
 * the arrow keys does not rebuild the view at every row). The list is read again whenever the window is activated, keeping the selection.
 * ESC closes it. Nothing is changed by the window.
 */
final class PeopleListDialog extends JDialog{

	/** The pause after the last selection before the view is moved (milliseconds). */
	private static final int SHOW_DELAY = 250;

	private static final int COLUMN_MARK = 0;
	private static final int COLUMN_NAME = 1;
	private static final int COLUMN_BIRTH = 2;
	private static final int COLUMN_PLACE = 3;
	private static final int COLUMN_DEATH = 4;
	private static final int COLUMN_CITATIONS = 5;
	private static final int COLUMN_PARENTS = 6;
	private static final int COLUMN_TAGS = 7;


	private final Supplier<FLEFModel> modelSupplier;
	private final Consumer<String> show;

	private final PeopleTableModel tableModel = new PeopleTableModel(this::isMarked, this::toggleMark);
	private final JTable table = new SortableTable(tableModel);
	/** The text filter, with the options of every search box (whole word, fuzzy, all the words). */
	private final SearchBox filterBox = new SearchBox(24, false);
	/** The first entry is no tag at all: everybody. */
	private final JComboBox<String> tagCombo = new JComboBox<>();
	private final JCheckBox noBirthDate = new JCheckBox(I18N.t("people_list.filter.no_birth_date"));
	private final JCheckBox noParents = new JCheckBox(I18N.t("people_list.filter.no_parents"));
	private final JCheckBox noSource = new JCheckBox(I18N.t("people_list.filter.no_source"));
	private final JCheckBox markedOnly = new JCheckBox(I18N.t("people_list.filter.marked_only"));
	private final JLabel count = new JLabel(StringUtils.SPACE);
	private final JButton markShown = new JButton(I18N.t("people_list.mark.shown"));
	private final JButton invert = new JButton(I18N.t("people_list.mark.invert"));
	private final JButton clearMarks = new JButton(I18N.t("people_list.mark.clear"));
	private final JButton markBranch = new JButton(I18N.t("people_list.mark.branch"));
	private final JButton tagMarked = new JButton(I18N.t("people_list.mark.tag"));
	private final Timer showTimer;

	private PeopleList list = new PeopleList(List.of());
	/** What the list was read from: the file, the counter of the changes, the tags and the marks. */
	private FLEFModel shownModel;
	private long shownStamp;
	private long shownTagsVersion;
	private int shownMarks;
	/** The rows that the filters let through. */
	private List<PeopleList.Row> shown = List.of();
	/** Set while the table is filled again: the selection that is put back is not a request to move the view. */
	private boolean updating;


	/**
	 * @param owner	The main window.
	 * @param modelSupplier	The model as it is now (it can be replaced by another file).
	 * @param show	Shows an individual, by id, in the views.
	 */
	PeopleListDialog(final Window owner, final Supplier<FLEFModel> modelSupplier, final Consumer<String> show){
		super(owner, I18N.t("people_list.title"), ModalityType.MODELESS);

		GUIHelper.installEscapeToClose(this);

		this.modelSupplier = modelSupplier;
		this.show = show;

		showTimer = new Timer(SHOW_DELAY, e -> showSelected());
		showTimer.setRepeats(false);

		table.setRowHeight(22);
		table.setAutoCreateRowSorter(true);
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		final int[] widths = {40, 220, 110, 200, 110, 70, 70, 160};
		for(int i = 0; i < widths.length; i ++)
			table.getColumnModel()
				.getColumn(i)
				.setPreferredWidth(widths[i]);
		table.getSelectionModel()
			.addListSelectionListener(e -> {
				if(!e.getValueIsAdjusting() && !updating && table.getSelectedRow() >= 0)
					showTimer.restart();
			});

		filterBox.field()
			.setToolTipText(I18N.t("people_list.filter.text.tooltip"));
		filterBox.onChange(this::applyFilter);
		tagCombo.setToolTipText(I18N.t("people_list.filter.tag.tooltip"));
		tagCombo.addActionListener(e -> {
			if(!updating)
				applyFilter();
		});
		for(final JCheckBox box : new JCheckBox[]{noBirthDate, noParents, noSource, markedOnly})
			box.addActionListener(e -> applyFilter());

		final JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEADING));
		filterPanel.add(GUIHelper.labelFor(I18N.l("people_list.filter.text"), filterBox.field()));
		filterPanel.add(filterBox);
		filterPanel.add(GUIHelper.labelFor(I18N.l("people_list.filter.tag"), tagCombo));
		filterPanel.add(tagCombo);
		filterPanel.add(noBirthDate);
		filterPanel.add(noParents);
		filterPanel.add(noSource);
		markedOnly.setToolTipText(I18N.t("people_list.filter.marked_only.tooltip"));
		filterPanel.add(markedOnly);

		setLayout(new BorderLayout(8, 8));
		add(filterPanel, BorderLayout.NORTH);
		add(new JScrollPane(table), BorderLayout.CENTER);
		markShown.setToolTipText(I18N.t("people_list.mark.shown.tooltip"));
		invert.setToolTipText(I18N.t("people_list.mark.invert.tooltip"));
		clearMarks.setToolTipText(I18N.t("people_list.mark.clear.tooltip"));
		markBranch.setToolTipText(I18N.t("people_list.mark.branch.tooltip"));
		tagMarked.setToolTipText(I18N.t("people_list.mark.tag.tooltip"));
		markShown.addActionListener(e -> markShown());
		invert.addActionListener(e -> invertShown());
		clearMarks.addActionListener(e -> {
			marks().clear();
			marksChanged();
		});
		tagMarked.addActionListener(e -> tagMarked());
		markBranch.addActionListener(e -> branchMenu().show(markBranch, 0, markBranch.getHeight()));
		add(GUIHelper.createStatusFooter(count, markShown, invert, clearMarks, markBranch, tagMarked), BorderLayout.SOUTH);

		addWindowListener(new WindowAdapter(){
			@Override
			public void windowActivated(final WindowEvent e){
				//(the list is rebuilt for the whole file: only if the file, or its tags, changed since it was read)
				final FLEFModel current = modelSupplier.get();
				if(current != shownModel || Modifications.current() != shownStamp || current.tags().version() != shownTagsVersion
						|| current.marks().ids().hashCode() != shownMarks)
					refresh();
			}
		});

		setPreferredSize(new Dimension(900, 520));
		pack();
		setLocationRelativeTo(owner);

		refresh();
	}


	/** Reads the model again, keeping the filters, the sorting and the selected person. */
	void refresh(){
		final FLEFModel model = modelSupplier.get();
		shownModel = model;
		shownStamp = Modifications.current();
		shownTagsVersion = model.tags().version();
		shownMarks = model.marks().ids().hashCode();
		//a person that is not in the file any more (deleted, or another file was opened) is not marked
		model.marks().retainOnly(model::hasRecord);
		list = PeopleList.of(model);
		fillTags();
		applyFilter();
	}

	/** Lists the tags that are in use, keeping the chosen one if it still is (otherwise everybody is shown). */
	private void fillTags(){
		final Object chosen = tagCombo.getSelectedItem();
		final DefaultComboBoxModel<String> tags = new DefaultComboBoxModel<>();
		tags.addElement(StringUtils.EMPTY);
		for(final String tag : list.tags())
			tags.addElement(tag);

		updating = true;
		try{
			tagCombo.setModel(tags);
			tagCombo.setSelectedItem(chosen != null && tags.getIndexOf(chosen) >= 0? chosen: StringUtils.EMPTY);
			tagCombo.setEnabled(tags.getSize() > 1);
		}
		finally{
			updating = false;
		}
	}

	private void applyFilter(){
		final Set<PeopleList.QuickFilter> filters = EnumSet.noneOf(PeopleList.QuickFilter.class);
		if(noBirthDate.isSelected())
			filters.add(PeopleList.QuickFilter.NO_BIRTH_DATE);
		if(noParents.isSelected())
			filters.add(PeopleList.QuickFilter.NO_PARENTS);
		if(noSource.isSelected())
			filters.add(PeopleList.QuickFilter.NO_SOURCE);

		final PeopleList.Row selected = selectedRow();
		final String selectedId = (selected != null? selected.individual().getId(): null);

		updating = true;
		try{
			final List<PeopleList.Row> found = list.filter(filterBox.query(), filterBox.modes(), filters, StringUtils.defaultIfEmpty((String)tagCombo.getSelectedItem(), null));
			final List<PeopleList.Row> rows = (markedOnly.isSelected()
				? found.stream()
					.filter(row -> isMarked(row.individual().getId()))
					.toList()
				: found);
			tableModel.setRows(rows);
			shown = rows;
			updateCount();

			if(selectedId != null)
				for(int row = 0; row < table.getRowCount(); row ++)
					if(selectedId.equals(tableModel.rowAt(table.convertRowIndexToModel(row)).individual().getId())){
						table.setRowSelectionInterval(row, row);
						table.scrollRectToVisible(table.getCellRect(row, 0, true));
						break;
					}
		}
		finally{
			updating = false;
		}
	}

	private MarkedPeople marks(){
		return modelSupplier.get()
			.marks();
	}

	private boolean isMarked(final String id){
		return marks().contains(id);
	}

	private void toggleMark(final String id){
		marks().toggle(id);
		marksChanged();
	}

	/** The marks changed: the ticks and the count are shown again. */
	private void marksChanged(){
		//with only the marked shown, a mark that is taken off (or put on by a branch) changes the rows
		if(markedOnly.isSelected())
			applyFilter();
		table.repaint();
		updateCount();
	}

	private void updateCount(){
		final int marked = marks().size();
		count.setText(I18N.tf("people_list.count", shown.size(), list.rows().size())
			+ (marked > 0? "   " + I18N.tf("people_list.marked", marked): StringUtils.EMPTY));
		final boolean any = (marked > 0);
		clearMarks.setEnabled(any);
		tagMarked.setEnabled(any);
		markShown.setEnabled(!shown.isEmpty());
		invert.setEnabled(!shown.isEmpty());
	}

	private List<String> shownIds(){
		return shown.stream()
			.map(row -> row.individual().getId())
			.toList();
	}

	private void markShown(){
		marks().add(shownIds());
		marksChanged();
	}

	private void invertShown(){
		marks().invert(shownIds());
		marksChanged();
	}

	/** The menu of the branches that can be marked: the ones of the selected person. */
	private JPopupMenu branchMenu(){
		final PeopleList.Row selected = selectedRow();
		final String id = (selected != null? selected.individual().getId(): null);
		final FLEFModel model = modelSupplier.get();

		final JPopupMenu menu = new JPopupMenu();
		addBranch(menu, "people_list.mark.branch.ancestors", id, () -> Branches.ancestors(model, id));
		addBranch(menu, "people_list.mark.branch.descendants", id, () -> Branches.descendants(model, id));
		addBranch(menu, "people_list.mark.branch.family", id, () -> Branches.family(model, id));
		return menu;
	}

	private void addBranch(final JPopupMenu menu, final String key, final String id, final Supplier<Set<String>> branch){
		final JMenuItem item = new JMenuItem(I18N.t(key));
		item.setEnabled(id != null);
		item.addActionListener(e -> {
			marks().add(branch.get());
			marksChanged();
		});
		menu.add(item);
	}

	/** Gives a tag to every marked person: a mark lives for the session, a tag stays, and the commands that take a tag (a report, an export) then take them. */
	private void tagMarked(){
		final String text = MessageDialogs.input(this, I18N.t("people_list.mark.tag.prompt"), I18N.t("people_list.mark.tag.title"), StringUtils.EMPTY);
		final List<String> tags = RecordTags.parse(text);
		if(tags.isEmpty())
			return;

		final FLEFModel model = modelSupplier.get();
		//(in one step: the tags are saved once, not once per person)
		model.tags()
			.addAll(marks().ids(), tags);
		refresh();
	}

	/** @return	The selected row (the table may be sorted: the view row is converted), {@code null} if none. */
	private PeopleList.Row selectedRow(){
		final int viewRow = table.getSelectedRow();
		return (viewRow >= 0? tableModel.rowAt(table.convertRowIndexToModel(viewRow)): null);
	}

	private void showSelected(){
		final PeopleList.Row row = selectedRow();
		if(row != null)
			show.accept(row.individual().getId());
	}


	/**
	 * A name to show, that sorts by its text: the nicknames are in italic (the text is HTML only if there is one).
	 */
	record NameCell(String text, String html) implements Comparable<NameCell>{

		static NameCell of(final PeopleList.Row row){
			boolean any = false;
			final StringBuilder html = new StringBuilder("<html>");
			for(final PeopleList.NameSegment segment : row.nameSegments()){
				if(html.length() > "<html>".length())
					html.append(' ');
				final String escaped = StringUtils.replaceEach(segment.text(), new String[]{"&", "<", ">"}, new String[]{"&amp;", "&lt;", "&gt;"});
				html.append(segment.nickname()? "<i>" + escaped + "</i>": escaped);
				any |= segment.nickname();
			}
			return new NameCell(row.name(), (any? html.append("</html>").toString(): null));
		}

		@Override
		public int compareTo(final NameCell other){
			return text.compareTo(other.text);
		}

		@Override
		public String toString(){
			return (html != null? html: text);
		}

	}

	/** A date to show, that sorts by the day it is and not by its text. */
	record DateCell(String text, long key) implements Comparable<DateCell>{

		@Override
		public int compareTo(final DateCell other){
			final int result = Long.compare(key, other.key);
			return (result != 0? result: text.compareTo(other.text));
		}

		@Override
		public String toString(){
			return text;
		}

	}


	private static final class PeopleTableModel extends AbstractTableModel{

		private static final String[] COLUMNS = {
			StringUtils.EMPTY, I18N.t("people_list.column.name"), I18N.t("people_list.column.birth"), I18N.t("people_list.column.place"),
			I18N.t("people_list.column.death"), I18N.t("people_list.column.citations"), I18N.t("people_list.column.parents"),
			I18N.t("people_list.column.tags")};

		private final Predicate<String> isMarked;
		private final Consumer<String> toggleMark;
		private List<PeopleList.Row> rows = new ArrayList<>();


		private PeopleTableModel(final Predicate<String> isMarked, final Consumer<String> toggleMark){
			this.isMarked = isMarked;
			this.toggleMark = toggleMark;
		}


		void setRows(final List<PeopleList.Row> rows){
			this.rows = rows;
			fireTableDataChanged();
		}

		PeopleList.Row rowAt(final int index){
			return rows.get(index);
		}

		@Override
		public int getRowCount(){
			return rows.size();
		}

		@Override
		public int getColumnCount(){
			return COLUMNS.length;
		}

		@Override
		public String getColumnName(final int column){
			return COLUMNS[column];
		}

		@Override
		public Class<?> getColumnClass(final int column){
			return switch(column){
				case COLUMN_MARK -> Boolean.class;
				case COLUMN_NAME -> NameCell.class;
				case COLUMN_BIRTH, COLUMN_DEATH -> DateCell.class;
				case COLUMN_CITATIONS -> Integer.class;
				default -> String.class;
			};
		}

		@Override
		public boolean isCellEditable(final int rowIndex, final int column){
			return (column == COLUMN_MARK);
		}

		@Override
		public void setValueAt(final Object value, final int rowIndex, final int column){
			if(column == COLUMN_MARK)
				toggleMark.accept(rows.get(rowIndex).individual().getId());
		}

		@Override
		public Object getValueAt(final int rowIndex, final int column){
			final PeopleList.Row row = rows.get(rowIndex);
			return switch(column){
				case COLUMN_MARK -> isMarked.test(row.individual().getId());
				case COLUMN_NAME -> NameCell.of(row);
				case COLUMN_BIRTH -> new DateCell(row.birthDate(), row.birthKey());
				case COLUMN_PLACE -> row.birthPlace();
				case COLUMN_DEATH -> new DateCell(row.deathDate(), row.deathKey());
				case COLUMN_CITATIONS -> row.citations();
				case COLUMN_PARENTS -> (row.hasParents()? I18N.t("people_list.yes"): StringUtils.EMPTY);
				case COLUMN_TAGS -> String.join(", ", row.tags());
				default -> null;
			};
		}

	}

}

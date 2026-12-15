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
package io.github.mtrevisan.familylegacy.ui.tools.validate;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFValidator;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.bindings.ComboBoxSearch;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.CyclingRowSorter;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.SortableTable;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.RecordTypeHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.ComponentOrientations;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.SymbolIcon;
import io.github.mtrevisan.familylegacy.ui.helpers.SymbolIcon.Symbol;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import org.apache.commons.lang3.StringUtils;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SortOrder;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import java.util.function.Supplier;


/**
 * Dialog that shows the report of a validation, grouped by the kind of problem.
 * <p>
 * The problems are in groups ("Circular parentage (2)", "Media files not found (300)"), because a file is corrected one kind of problem at
 * a time, and a kind that has hundreds of rows must not bury the others: the groups are closed when the report opens, so that the
 * kinds that there are, and how many problems each has, are what is seen first, and a group is opened or closed with a click on its
 * line (what was opened stays open when the report is made again). The groups with errors come first, then the ones with warnings only, and in each the smaller before the larger. A filter shows the errors
 * only, or the warnings only. What the grammar finds has no kind of its own, so it is grouped by the type of the record it is about.
 * <p>
 * Each row carries the severity, the message and, when applicable, the record the issue refers to, by what it is called. Rows with a
 * record are clickable: double-clicking them (or selecting them and pressing "Open record") opens the edit dialog for that record. The id
 * is provided by the validator as data, so no parsing of the message is needed here.
 * <p>
 * A detail panel at the bottom shows the full message of the selected row.
 */
public final class ValidationReportDialog extends JDialog{

	/** What the filter shows. */
	private enum Filter{
		ALL("text.validate.filter.all"), ERRORS("text.validate.filter.errors"), WARNINGS("text.validate.filter.warnings");

		private final String key;

		Filter(final String key){
			this.key = key;
		}

		boolean accepts(final FLEFValidator.ValidationError error){
			return switch(this){
				case ALL -> true;
				case ERRORS -> error.severity() == FLEFValidator.Severity.ERROR;
				case WARNINGS -> error.severity() == FLEFValidator.Severity.WARNING;
			};
		}

		@Override
		public String toString(){
			return I18N.t(key);
		}
	}


	private final FLEFModel model;
	private final Supplier<FLEFModel> viewSupplier;
	private final Validation validator;
	private SwingWorker<List<FLEFValidator.ValidationError>, Void> worker;
	/** How far the validation is: shown only while it runs, so that the report can open at once and the user sees it advance. */
	private final JProgressBar progressBar = new JProgressBar(0, 100);
	private final ErrorTableModel tableModel;
	private final JTable table;
	private final JTextArea detail = new JTextArea();
	private final JLabel summary = new JLabel();
	private final JComboBox<Filter> filter = ComboBoxSearch.searchable(new JComboBox<>(Filter.values()));
	private final JButton copy = new JButton(I18N.t("button.copy_all"));


	/** Validates a copy of the model, telling how far it got. */
	@FunctionalInterface
	public interface Validation{

		/**
		 * @param view	A copy of the model that nobody changes.
		 * @param progress	Told, from time to time, the share of the work done (0 to 1); may be called from the thread of the validation.
		 * @return	What was found.
		 */
		List<FLEFValidator.ValidationError> validate(FLEFModel view, DoubleConsumer progress);
	}


	/**
	 * The report of a validation that is still to be made: the dialog opens at once, with a progress bar, and shows what the validation
	 * finds when it is done. It is what the user sees of a long validation: where it is, and that something is happening.
	 *
	 * @param owner	The window that owns the dialog.
	 * @param model	The model of the document, that the records are opened in.
	 * @param viewSupplier	Gives a copy of the model as it is now, that nobody changes (call it on the event dispatch thread).
	 * @param validation	Validates the copy: it is called away from the event dispatch thread.
	 */
	public static ValidationReportDialog validating(final Window owner, final FLEFModel model, final Supplier<FLEFModel> viewSupplier,
			final Validation validation){
		return new ValidationReportDialog(owner, model, null, viewSupplier, validation);
	}

	/**
	 * @param owner	The window that owns the dialog.
	 * @param model	The model of the document, that the records are opened in.
	 * @param errors	What the validation found.
	 * @param viewSupplier	Gives a copy of the model as it is now, that nobody changes (call it on the event dispatch thread).
	 * @param validator	Validates a copy of the model: it is called away from the event dispatch thread.
	 */
	public ValidationReportDialog(final Window owner, final FLEFModel model, final List<FLEFValidator.ValidationError> errors,
			final Supplier<FLEFModel> viewSupplier, final Function<FLEFModel, List<FLEFValidator.ValidationError>> validator){
		this(owner, model, errors, viewSupplier, (view, progress) -> validator.apply(view));
	}

	private ValidationReportDialog(final Window owner, final FLEFModel model, final List<FLEFValidator.ValidationError> errors,
			final Supplier<FLEFModel> viewSupplier, final Validation validator){
		super(owner, I18N.t("dialog.validate.title"), ModalityType.APPLICATION_MODAL);

		ToolDialogs.installEscapeToClose(this);

		this.model = model;
		this.viewSupplier = viewSupplier;
		this.validator = validator;
		tableModel = new ErrorTableModel(model);
		table = new SortableTable(tableModel);
		//the sort works inside each group (the lines of the groups stay in place): the column the sorter keeps the groups with is not shown
		table.setRowSorter(new GroupedRowSorter(tableModel));
		table.removeColumn(table.getColumnModel().getColumn(ErrorTableModel.GROUP_COLUMN));

		table.setRowHeight(22);
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		//as in a tree: Left closes a group (or goes to it from a problem), Right opens it (or goes to its first problem)
		table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(ComponentOrientations.keyTowardsStart(), 0), "collapseGroup");
		table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(ComponentOrientations.keyTowardsEnd(), 0), "expandGroup");
		table.getActionMap().put("collapseGroup", new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				collapseSelected();
			}
		});
		table.getActionMap().put("expandGroup", new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				expandSelected();
			}
		});
		final TableColumnModel columnModel = table.getColumnModel();
		columnModel.getColumn(0).setPreferredWidth(80);
		columnModel.getColumn(1).setPreferredWidth(600);
		columnModel.getColumn(2).setPreferredWidth(220);
		table.setDefaultRenderer(Object.class, new ErrorRenderer());
		table.getSelectionModel()
			.addListSelectionListener(e -> onSelectionChanged());
		table.addMouseListener(new MouseAdapter(){
			//a click on the line of a group opens or closes it: on press, not on click, so that it works at the first click (a click
			//that moves a pixel, or that activates the window, is not reported as a click) and not only after the line is selected
			@Override
			public void mousePressed(final MouseEvent e){
				if(!SwingUtilities.isLeftMouseButton(e) || e.getClickCount() != 1)
					return;

				final int viewRow = table.rowAtPoint(e.getPoint());
				if(viewRow < 0)
					return;

				final int row = table.convertRowIndexToModel(viewRow);
				if(tableModel.isHeader(row))
					toggleGroupKeepingSelection(row);
			}

			//a double click on a problem opens its record
			@Override
			public void mouseClicked(final MouseEvent e){
				if(e.getClickCount() != 2)
					return;

				final int viewRow = table.rowAtPoint(e.getPoint());
				if(viewRow < 0)
					return;

				final int row = table.convertRowIndexToModel(viewRow);
				if(!tableModel.isHeader(row))
					openRecord(row);
			}
		});

		detail.setEditable(false);
		detail.setLineWrap(true);
		detail.setWrapStyleWord(true);
		detail.setFont(ThemeColors.monospaced());
		detail.setRows(4);
		detail.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

		filter.addActionListener(e -> {
			//(a searchable combo can have nothing selected while the text is being typed: the filter stays as it was)
			if(filter.getSelectedItem() == null)
				return;

			tableModel.setFilter((Filter)filter.getSelectedItem());
			detail.setText(StringUtils.EMPTY);
		});
		final JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 4));
		filterBar.add(GUIHelper.labelFor(I18N.l("text.validate.filter"), filter));
		filterBar.add(filter);

		copy.addActionListener(e -> copyToClipboard());
		copy.setEnabled(false);
		tableModel.addTableModelListener(e -> copy.setEnabled(!tableModel.groups().isEmpty()));

		final JPanel detailPanel = new JPanel(new BorderLayout());
		detailPanel.setBorder(BorderFactory.createTitledBorder(I18N.t("border.details")));
		detailPanel.add(new JScrollPane(detail), BorderLayout.CENTER);

		progressBar.setStringPainted(true);
		progressBar.setVisible(false);
		//how many problems there are, or how far the validation is, at the left as in every window with a table
		final JPanel status = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
		status.add(summary);
		status.add(progressBar);

		final JPanel south = new JPanel(new BorderLayout());
		south.add(detailPanel, BorderLayout.CENTER);
		south.add(GUIHelper.createStatusFooter(status, copy), BorderLayout.SOUTH);

		setLayout(new BorderLayout(8, 8));
		add(filterBar, BorderLayout.NORTH);
		add(new JScrollPane(table), BorderLayout.CENTER);
		add(south, BorderLayout.SOUTH);

		setPreferredSize(new Dimension(900, 620));
		pack();
		setLocationRelativeTo(owner);

		if(errors != null)
			show(errors);
		else
			//the report is open before the validation is done: it shows how far it is
			refresh();
	}

	@Override
	public void dispose(){
		//a validation that nobody waits for any more stops
		if(worker != null)
			worker.cancel(true);

		super.dispose();
	}


	/* ======================================================================
	 *                          Refresh
	 * ====================================================================== */

	/** Validates again, away from the event dispatch thread (the file can be big), on a copy of the model as it is now. */
	private void refresh(){
		//a validation that is running is replaced
		if(worker != null)
			worker.cancel(true);

		summary.setText(I18N.t("text.validate.running"));
		progressBar.setValue(0);
		progressBar.setVisible(true);

		final FLEFModel view = viewSupplier.get();
		final SwingWorker<List<FLEFValidator.ValidationError>, Void> current = new SwingWorker<>(){
			@Override
			protected List<FLEFValidator.ValidationError> doInBackground(){
				//setProgress is safe from this thread: the listener below receives the values on the event dispatch thread
				return validator.validate(view, fraction -> setProgress((int)Math.round(fraction * 100.)));
			}

			@Override
			protected void done(){
				if(isCancelled())
					return;

				progressBar.setVisible(false);
				try{
					show(get());
				}
				catch(final InterruptedException ex){
					Thread.currentThread().interrupt();
				}
				catch(final ExecutionException ex){
					final Throwable cause = (ex.getCause() != null? ex.getCause(): ex);
					summary.setText(I18N.l("dialog.validate.error") + StringUtils.SPACE + StringUtils.defaultString(cause.getMessage(), cause.toString()));
				}
			}
		};
		current.addPropertyChangeListener(event -> {
			if("progress".equals(event.getPropertyName()) && event.getSource() == worker)
				progressBar.setValue((Integer)event.getNewValue());
		});
		worker = current;
		current.execute();
	}

	/** @return	The line above the details: valid, or how many errors and warnings (a file with warnings only is valid). */
	static String summaryOf(final List<FLEFValidator.ValidationError> errors){
		final long warnings = errors.stream()
			.filter(error -> error.severity() == FLEFValidator.Severity.WARNING)
			.count();
		if(errors.isEmpty())
			return I18N.t("text.validate.valid");
		if(warnings == 0)
			return I18N.tf("text.validate.issues", errors.size());
		if(warnings == errors.size())
			return I18N.tf("text.validate.only_warnings", warnings);
		return I18N.tf("text.validate.issues.mixed", errors.size() - warnings, warnings);
	}

	private void show(final List<FLEFValidator.ValidationError> errors){
		tableModel.setErrors(errors);
		summary.setText(summaryOf(errors));
		detail.setText(StringUtils.EMPTY);
	}


	/* ======================================================================
	 *                          Selection and click
	 * ====================================================================== */

	private void toggleGroup(final int row){
		tableModel.toggle(row);
		detail.setText(StringUtils.EMPTY);
	}

	/** Left, as in a tree: closes the open group of the selected line, otherwise selects the group of the problem. */
	void collapseSelected(){
		final int viewRow = table.getSelectedRow();
		if(viewRow < 0)
			return;

		final int row = table.convertRowIndexToModel(viewRow);
		if(tableModel.isHeader(row)){
			if(!tableModel.isCollapsed(row))
				toggleGroupKeepingSelection(row);
			return;
		}

		for(int i = viewRow - 1; i >= 0; i --)
			if(tableModel.isHeader(table.convertRowIndexToModel(i))){
				table.setRowSelectionInterval(i, i);
				table.scrollRectToVisible(table.getCellRect(i, 0, true));
				return;
			}
	}

	/** Right, as in a tree: opens the closed group of the selected line, otherwise selects its first problem. */
	void expandSelected(){
		final int viewRow = table.getSelectedRow();
		if(viewRow < 0)
			return;

		final int row = table.convertRowIndexToModel(viewRow);
		if(!tableModel.isHeader(row))
			return;

		if(tableModel.isCollapsed(row)){
			toggleGroupKeepingSelection(row);
			return;
		}

		final int next = viewRow + 1;
		if(next < table.getRowCount() && !tableModel.isHeader(table.convertRowIndexToModel(next))){
			table.setRowSelectionInterval(next, next);
			table.scrollRectToVisible(table.getCellRect(next, 0, true));
		}
	}

	/** Opens or closes the group, and selects its line again (the table is rebuilt). */
	private void toggleGroupKeepingSelection(final int row){
		final String kind = tableModel.kindAt(row);
		toggleGroup(row);
		for(int i = 0; i < table.getRowCount(); i ++){
			final int modelRow = table.convertRowIndexToModel(i);
			if(tableModel.isHeader(modelRow) && kind.equals(tableModel.kindAt(modelRow))){
				table.setRowSelectionInterval(i, i);
				table.scrollRectToVisible(table.getCellRect(i, 0, true));
				return;
			}
		}
	}

	private void onSelectionChanged(){
		final int viewRow = table.getSelectedRow();
		final FLEFValidator.ValidationError err = tableModel.errorAt(viewRow >= 0? table.convertRowIndexToModel(viewRow): -1);
		if(err == null){
			detail.setText(StringUtils.EMPTY);

			return;
		}

		detail.setText(err.message());
		detail.setCaretPosition(0);
	}

	private void openRecord(final int row){
		final FLEFValidator.ValidationError err = tableModel.errorAt(row);
		if(err == null || !err.hasRecord())
			return;

		final FLEFRecord record = model.getRecordById(err.recordId());
		if(record == null){
			MessageDialogs.show(this,
				I18N.tf("message.record_not_in_model", err.recordId()), I18N.t("dialog.validate.title"), JOptionPane.WARNING_MESSAGE);

			return;
		}

		final RecordTypeHandler<?> handler = HandlerRegistry.getHandler(record.getTag());
		if(handler == null){
			MessageDialogs.show(this,
				I18N.tf("message.no_editor_for_type", record.getTag()), I18N.t("dialog.validate.title"), JOptionPane.WARNING_MESSAGE);

			return;
		}

		final RecordDialog dialog = handler.createEditDialog(this, model, record);
		dialog.setVisible(true);
		if(dialog.isSaved())
			refresh();
	}


	/* ======================================================================
	 *                          Clipboard
	 * ====================================================================== */

	private void copyToClipboard(){
		final StringBuilder sb = new StringBuilder();
		sb.append("=== ")
			.append(I18N.t("text.validate.report_title"))
			.append(" ===")
			.append(StringUtils.LF);
		for(final Group group : tableModel.groups()){
			sb.append(StringUtils.LF)
				.append("== ").append(group.label()).append(" (").append(group.errors().size()).append(") ==")
				.append(StringUtils.LF);
			for(final FLEFValidator.ValidationError e : group.errors()){
				sb.append("  • ")
					.append(e.severity() == FLEFValidator.Severity.WARNING? ComponentOrientations.isolated("[" + I18N.t("text.validate.warning") + "]") + StringUtils.SPACE: StringUtils.EMPTY)
					.append(e.message());
				if(e.hasRecord())
					sb.append("   ").append(ComponentOrientations.isolated("[" + e.recordId() + "]"));
				sb.append(StringUtils.LF);
			}
		}

		final StringSelection sel = new StringSelection(sb.toString());
		Toolkit.getDefaultToolkit()
			.getSystemClipboard()
			.setContents(sel, sel);
	}


	/* ======================================================================
	 *                          Groups
	 * ====================================================================== */

	/**
	 * The problems of one kind.
	 *
	 * @param kind	The key of the group.
	 * @param label	What the group is called.
	 * @param errors	Its problems, in the order they were found.
	 */
	record Group(String kind, String label, List<FLEFValidator.ValidationError> errors){

		/** @return	{@code true} if a problem of the group is an error: it is then an error group, otherwise a warning group. */
		boolean hasErrors(){
			return errors.stream()
				.anyMatch(error -> error.severity() == FLEFValidator.Severity.ERROR);
		}
	}

	/**
	 * Groups the problems by kind. What the grammar finds, which has no kind of its own, is grouped by the type of the record it is about
	 * (or "the file", if it is about no record).
	 *
	 * @param errors	The problems.
	 * @param model	The model, to know the type of a record.
	 * @return	The groups: the ones with errors first, then the ones with warnings only; in each the smaller before the larger, then by name.
	 */
	static List<Group> groupsOf(final List<FLEFValidator.ValidationError> errors, final FLEFModel model){
		final Map<String, List<FLEFValidator.ValidationError>> byKind = new LinkedHashMap<>();
		final Map<String, String> labels = new LinkedHashMap<>();
		for(final FLEFValidator.ValidationError error : errors){
			final String kind;
			final String label;
			if(!error.kind().isEmpty()){
				kind = error.kind();
				label = I18N.t("text.validate.kind." + kind, kind);
			}
			else{
				final FLEFRecord record = (error.hasRecord()? model.getRecordById(error.recordId()): null);
				if(record != null){
					kind = "grammar." + record.getTag().toLowerCase(Locale.ROOT);
					label = I18N.tf("text.validate.kind.grammar", I18N.t("confirmation.exist_record." + record.getTag().toLowerCase(Locale.ROOT),
						record.getTag()));
				}
				else{
					kind = "grammar";
					label = I18N.t("text.validate.kind.file");
				}
			}
			byKind.computeIfAbsent(kind, k -> new ArrayList<>())
				.add(error);
			labels.putIfAbsent(kind, label);
		}

		final List<Group> groups = new ArrayList<>();
		byKind.forEach((kind, list) -> groups.add(new Group(kind, labels.get(kind), list)));
		groups.sort(Comparator.comparing((Group group) -> !group.hasErrors())
			.thenComparingInt(group -> group.errors().size())
			.thenComparing(Group::label));
		return groups;
	}


	/* ======================================================================
	 *                          Table model and renderer
	 * ====================================================================== */

	/** A line of the table: the line of a group, or a problem. */
	private record Row(Group group, int groupIndex, FLEFValidator.ValidationError error, boolean collapsed){

		boolean isHeader(){
			return (error == null);
		}
	}

	private static final class ErrorTableModel extends AbstractTableModel{

		private static final String[] COLUMNS = {I18N.t("column.severity"), I18N.t("column.error"), I18N.t("column.record")};
		/** The column that is not shown: the position of the line (the group, and the line of the group before its problems). */
		static final int GROUP_COLUMN = COLUMNS.length;

		private final FLEFModel model;
		private List<FLEFValidator.ValidationError> errors = List.of();
		private Filter filter = Filter.ALL;
		/** The kinds that the user opened: every group is closed until then, also the ones that a new validation finds. */
		private final Set<String> opened = new HashSet<>();
		private List<Group> groups = List.of();
		private final List<Row> rows = new ArrayList<>();


		ErrorTableModel(final FLEFModel model){
			this.model = model;
		}


		void setErrors(final List<FLEFValidator.ValidationError> newErrors){
			errors = List.copyOf(newErrors);
			rebuild();
		}

		void setFilter(final Filter newFilter){
			filter = newFilter;
			rebuild();
		}

		/** Opens the group of the line, or closes it if it is open. */
		void toggle(final int row){
			final Row line = rows.get(row);
			if(!opened.remove(line.group().kind()))
				opened.add(line.group().kind());
			rebuild();
		}

		/** @return	The groups that are shown (with the filter applied), also the closed ones. */
		List<Group> groups(){
			return groups;
		}

		/** @return	The kind of the group of the line. */
		String kindAt(final int row){
			return rows.get(row).group().kind();
		}

		boolean isHeader(final int row){
			return (row >= 0 && row < rows.size() && rows.get(row).isHeader());
		}

		/** @return	Whether the line is the one of a group that is closed. */
		boolean isCollapsed(final int row){
			return (isHeader(row) && rows.get(row).collapsed());
		}

		/** @return	The problem of the line; {@code null} if it is the line of a group or there is no such line. */
		FLEFValidator.ValidationError errorAt(final int row){
			return (row >= 0 && row < rows.size()? rows.get(row).error(): null);
		}

		/** The labels of the records, by identifier; emptied when the rows are rebuilt. */
		private final Map<String, String> labels = new HashMap<>();

		private void rebuild(){
			final List<FLEFValidator.ValidationError> shown = errors.stream()
				.filter(filter::accepts)
				.toList();
			groups = groupsOf(shown, model);
			labels.clear();
			rows.clear();
			for(int index = 0; index < groups.size(); index ++){
				final Group group = groups.get(index);
				final boolean isClosed = !opened.contains(group.kind());
				rows.add(new Row(group, index, null, isClosed));
				if(!isClosed)
					for(final FLEFValidator.ValidationError error : group.errors())
						rows.add(new Row(group, index, error, false));
			}
			fireTableDataChanged();
		}

		/** The record by what it is called (a person by name), not only by its identifier. */
		private String recordLabel(final String id){
			//(the sorter and the renderer ask again and again: one description per record until the next rebuild)
			return labels.computeIfAbsent(id, key -> {
				final FLEFRecord record = model.getRecordById(key);
				return (record != null? RecordDisplay.describe(record, model): key);
			});
		}

		@Override
		public int getRowCount(){
			return rows.size();
		}

		@Override
		public int getColumnCount(){
			return COLUMNS.length + 1;
		}

		@Override
		public String getColumnName(final int column){
			return (column < COLUMNS.length? COLUMNS[column]: StringUtils.EMPTY);
		}

		@Override
		public Class<?> getColumnClass(final int column){
			return (column == GROUP_COLUMN? Integer.class: String.class);
		}

		@Override
		public Object getValueAt(final int rowIndex, final int columnIndex){
			final Row row = rows.get(rowIndex);
			if(columnIndex == GROUP_COLUMN)
				return row.groupIndex() * 2 + (row.isHeader()? 0: 1);
			if(row.isHeader())
				return switch(columnIndex){
					case 0 -> I18N.t(row.group().hasErrors()? "text.validate.error": "text.validate.warning");
					case 1 -> row.group().label() + " (" + row.group().errors().size() + ")";
					default -> StringUtils.EMPTY;
				};

			final FLEFValidator.ValidationError e = row.error();
			return switch(columnIndex){
				case 0 -> I18N.t(e.severity() == FLEFValidator.Severity.WARNING? "text.validate.warning": "text.validate.error");
				case 1 -> e.message();
				case 2 -> (e.hasRecord()? recordLabel(e.recordId()): "\u2014");
				default -> null;
			};
		}

	}


	/**
	 * Sorts the problems inside each group: the line of a group stays where it is, above the problems of the group, whatever the
	 * column and the direction that are chosen. The groups are kept in order by a column of the model that is not shown, that is always
	 * the first to sort by.
	 */
	private static final class GroupedRowSorter extends CyclingRowSorter<ErrorTableModel>{

		GroupedRowSorter(final ErrorTableModel model){
			super(model);
		}


		@Override
		public void setSortKeys(final List<? extends SortKey> keys){
			if(keys == null || keys.isEmpty()){
				super.setSortKeys(keys);
				return;
			}

			final List<SortKey> all = new ArrayList<>(keys.size() + 1);
			all.add(new SortKey(ErrorTableModel.GROUP_COLUMN, SortOrder.ASCENDING));
			all.addAll(keys);
			super.setSortKeys(all);
		}

		/** @return	The keys the user chose (without the one of the groups). */
		@Override
		public List<? extends SortKey> getSortKeys(){
			return super.getSortKeys().stream()
				.filter(key -> key.getColumn() != ErrorTableModel.GROUP_COLUMN)
				.toList();
		}

	}


	private final class ErrorRenderer extends DefaultTableCellRenderer{



		@Override
		public Component getTableCellRendererComponent(final JTable table, final Object value,
			final boolean isSelected, final boolean hasFocus, final int row, final int column){
			super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

			if(value != null)
				setToolTipText(value.toString());

			final int modelRow = table.convertRowIndexToModel(row);
			final boolean header = tableModel.isHeader(modelRow);
			setFont(table.getFont().deriveFont(header? Font.BOLD: Font.PLAIN));
			//the arrow of a group tells whether it is closed or open
			setIcon(header && column == 1? SymbolIcon.of(tableModel.isCollapsed(modelRow)? Symbol.SMALL_RIGHT: Symbol.SMALL_DOWN): null);
			setIconTextGap(4);
			if(isSelected){
				setForeground(table.getSelectionForeground());
				setBackground(table.getSelectionBackground());
			}
			else{
				setBackground(header? ThemeColors.header(): table.getBackground());
				if(column == 0)
					setForeground(I18N.t("text.validate.warning").equals(value)? ThemeColors.warning(): ThemeColors.error());
				else if(column == 2 && value != null && !"\u2014".equals(value)){
					//a link is underlined as well as coloured
					setForeground(ThemeColors.link());
					setFont(ThemeColors.underlined(getFont()));
				}
				else
					setForeground(table.getForeground());
			}
			return this;
		}

	}

}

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
package io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals;

import io.github.mtrevisan.familylegacy.consanguinity.RelativesList;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.RowTableModel;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.BackgroundTask;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;


/**
 * The blood relatives of an individual as a sortable table: the term, the most recent common ancestor, the generations to it, the civil
 * and canonical degrees, the number of common ancestors and the coefficient of relationship. The generations up to the common ancestor
 * can be changed. A double-click, or "Show", shows the relative in the views; "Mark all" puts every row among the marked people (see the
 * People list), from where a tag, a report or an export can take them.
 * <p>
 * It only reads the model: nothing is changed (the marks live for the session).
 */
final class RelativesDialog extends JDialog{

	private static final int MAX_GENERATIONS = 10;

	private final FLEFModel model;
	private final String individualId;
	private final Consumer<String> show;
	private final JTable table;
	private final JSpinner generations = new JSpinner(new SpinnerNumberModel(RelativesList.DEFAULT_GENERATIONS, 1, MAX_GENERATIONS, 1));
	private final JLabel summary = new JLabel(StringUtils.SPACE);
	private final JButton showButton = new JButton(I18N.t("relatives.show"));
	private final JButton markAll = new JButton(I18N.t("relatives.mark_all"));
	private final JButton copy;

	private List<RelativesList.Row> rows = List.of();
	private RowTableModel tableModel;


	/**
	 * @param owner	The main window.
	 * @param model	The model.
	 * @param individualId	The individual whose relatives are listed.
	 * @param show	Shows an individual, by id, in the views.
	 */
	RelativesDialog(final Window owner, final FLEFModel model, final String individualId, final Consumer<String> show){
		super(owner, I18N.tf("relatives.title", describe(model, individualId)), ModalityType.APPLICATION_MODAL);

		ToolDialogs.installEscapeToClose(this);

		this.model = model;
		this.individualId = individualId;
		this.show = show;

		tableModel = new RowTableModel(columns(), List.of());
		table = ToolDialogs.createTable(tableModel, this::showModelRow);
		table.getSelectionModel()
			.addListSelectionListener(e -> showButton.setEnabled(table.getSelectedRow() >= 0));
		showButton.setEnabled(false);
		showButton.addActionListener(e -> {
			if(table.getSelectedRow() >= 0)
				showModelRow(table.convertRowIndexToModel(table.getSelectedRow()));
		});
		markAll.setToolTipText(I18N.t("relatives.mark_all.tooltip"));
		markAll.addActionListener(e -> markAll());
		copy = ToolDialogs.createCopyButton(() -> tableModel.toText(), table);

		generations.setToolTipText(I18N.t("relatives.generations.tooltip"));
		generations.addChangeListener(e -> fill());

		final JPanel north = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 6));
		final JLabel generationsLabel = new JLabel(I18N.t("relatives.generations"));
		generationsLabel.setLabelFor(generations);
		north.add(generationsLabel);
		north.add(generations);
		north.add(summary);

		final JScrollPane scroll = new JScrollPane(table);
		scroll.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
		scroll.setPreferredSize(new Dimension(980, 340));

		setLayout(new BorderLayout(8, 8));
		add(north, BorderLayout.NORTH);
		add(scroll, BorderLayout.CENTER);
		add(ToolDialogs.createFooter(I18N.t("relatives.note"), showButton, markAll, copy), BorderLayout.SOUTH);

		fill();

		pack();
		setLocationRelativeTo(owner);
	}


	private static String[] columns(){
		return new String[]{I18N.t("relatives.column.name"), I18N.t("relatives.column.term"), I18N.t("relatives.column.ancestor"),
			I18N.t("relatives.column.generations"), I18N.t("relatives.column.civil"), I18N.t("relatives.column.canonical"),
			I18N.t("relatives.column.common"), I18N.t("relatives.column.coefficient")};
	}

	/** Computes the relatives again for the generations in the spinner, keeping the sort order of the table. */
	private void fill(){
		final int limit = (Integer)generations.getValue();
		//(up to ten generations of a big tree: the window stays alive meanwhile)
		final RelativesList.Result result = BackgroundTask.compute(this, () -> RelativesList.of(model, individualId, limit));
		rows = result.rows();

		final List<Object[]> values = new ArrayList<>(rows.size());
		for(final RelativesList.Row row : rows)
			values.add(new Object[]{row.name(), row.term(), row.ancestor(), row.generationsFromIndividual() + " + " + row.generationsFromRelative(),
				row.civilDegree(), row.canonicalDegree(), row.commonAncestors(), ConsanguinityLoopsDialog.percent(row.coefficient())});
		tableModel = new RowTableModel(columns(), values);
		RowTableModel.replaceModel(table, tableModel);
		ToolDialogs.sortColumnAsNumber(table, 3);
		ToolDialogs.sortColumnAsNumber(table, 7);
		final int[] widths = {220, 190, 200, 90, 70, 80, 90, 100};
		for(int column = 0; column < widths.length; column ++)
			table.getColumnModel()
				.getColumn(column)
				.setPreferredWidth(widths[column]);

		final String text = (rows.isEmpty()
			? I18N.t("relatives.none")
			: I18N.tf("relatives.summary", rows.size()));
		summary.setText(result.truncated()? text + StringUtils.SPACE + I18N.tf("relatives.truncated", RelativesList.MAX_ROWS): text);
		markAll.setEnabled(!rows.isEmpty());
	}

	private void markAll(){
		final List<String> ids = rows.stream()
			.map(RelativesList.Row::id)
			.toList();
		model.marks()
			.add(ids);
		MessageDialogs.show(this, I18N.tf("relatives.marked", ids.size()), getTitle(), JOptionPane.INFORMATION_MESSAGE);
	}

	/** @param row	The row in the model, as given by the double-click. */
	private void showModelRow(final int row){
		show.accept(rows.get(row).id());
		dispose();
	}

	private static String describe(final FLEFModel model, final String id){
		final FLEFRecord record = model.getRecordById(id);
		return (record != null? RecordDisplay.describe(record, model): id);
	}

}

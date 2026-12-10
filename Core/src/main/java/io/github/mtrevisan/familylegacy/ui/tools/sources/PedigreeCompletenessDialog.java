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
import io.github.mtrevisan.familylegacy.reports.PedigreeCompleteness;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.RowTableModel;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.RecordSelectionDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.HintTextField;
import io.github.mtrevisan.familylegacy.ui.helpers.PickMenu;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


/**
 * The pedigree completeness matrix of an individual: how much of the ancestry is known and how well it is proven, one row for each
 * generation (see {@link PedigreeCompleteness}), and below it what is left to do (the missing parents, the ancestors with no citation,
 * the ones in conflict), the nearest generation first.
 * <p>
 * The individual is picked with the right button of the mouse on its field. A double-click on a position of the matrix, or on a row of
 * the list, opens the person (for a missing parent, the child, to add the parent); the figures are read again afterwards. Nothing here
 * changes the file by itself.
 */
final class PedigreeCompletenessDialog extends JDialog{

	private final FLEFModel model;

	private final HintTextField personField = new HintTextField(StringUtils.EMPTY, 28);
	private final JSpinner generationsSpinner = new JSpinner(new SpinnerNumberModel(PedigreeCompleteness.DEFAULT_GENERATIONS, 1,
		PedigreeCompleteness.MAX_GENERATIONS, 1));
	private final JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 2));
	private final JLabel summary = new JLabel(StringUtils.SPACE);
	private final JLabel levels = new JLabel(StringUtils.SPACE);
	private final PedigreeMatrixPanel matrix;
	private final JTable workTable;
	private final JScrollPane workScroll;

	/** The records and the positions of the rows of the list, in the order of the model of the table. */
	private final List<FLEFRecord> workRecords = new ArrayList<>();
	private final List<Integer> workNumbers = new ArrayList<>();

	private String rootId;
	private PedigreeCompleteness pedigree;
	/** Whether the selection of the matrix is being set from the one of the list, or the other way round. */
	private boolean syncing;


	/**
	 * @param owner	The parent window; may be {@code null}.
	 * @param model	The model.
	 * @param individualId	The individual to start from, {@code null} for none.
	 */
	PedigreeCompletenessDialog(final Window owner, final FLEFModel model, final String individualId){
		super(owner, I18N.t("dialog.pedigree_completeness.title"), ModalityType.APPLICATION_MODAL);

		ToolDialogs.installEscapeToClose(this);

		this.model = model;
		final FLEFRecord start = (individualId != null? model.getRecordById(individualId): null);
		rootId = (IndividualHandler.isOfType(start)? individualId: null);

		matrix = new PedigreeMatrixPanel(this::describe, this::open, this::selectRowOf);
		workTable = ToolDialogs.createTable(new RowTableModel(workColumns(), List.of()), this::openRow);
		workTable.getSelectionModel()
			.addListSelectionListener(e -> {
				if(!e.getValueIsAdjusting() && !syncing)
					selectCellOfRow();
			});
		workScroll = new JScrollPane(workTable);

		final JPanel matrixPanel = new JPanel(new BorderLayout(0, 2));
		matrixPanel.add(createHeader(), BorderLayout.NORTH);
		matrixPanel.add(new JScrollPane(matrix), BorderLayout.CENTER);

		workScroll.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.pedigree_completeness.work")));
		final JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, matrixPanel, workScroll);
		split.setResizeWeight(0.7);
		split.setBorder(null);

		setLayout(new BorderLayout(6, 6));
		add(createTop(), BorderLayout.NORTH);
		add(split, BorderLayout.CENTER);
		setPreferredSize(new Dimension(1040, 760));

		generationsSpinner.addChangeListener(e -> reload());
		reload();

		pack();
		setLocationRelativeTo(owner);
	}


	private JPanel createTop(){
		final JPanel top = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 4));
		top.add(GUIHelper.labelFor(I18N.l("dialog.pedigree_completeness.individual"), personField));
		personField.setEditable(false);
		personField.setToolTipText(I18N.t("tooltip.pick.individual"));
		//the individual is picked with the right button of the mouse (or a double-click), as every reference
		PickMenu.install(personField, () -> {
			final FLEFRecord chosen = chooseIndividual();
			if(chosen != null){
				rootId = chosen.getId();
				reload();
			}
		}, null);
		top.add(personField);

		top.add(GUIHelper.labelFor(I18N.l("dialog.pedigree_completeness.generations"), generationsSpinner));
		generationsSpinner.setToolTipText(I18N.t("dialog.pedigree_completeness.generations.tooltip"));
		top.add(generationsSpinner);
		return top;
	}

	private JPanel createHeader(){
		final JPanel texts = new JPanel(new BorderLayout());
		texts.add(summary, BorderLayout.NORTH);
		texts.add(levels, BorderLayout.CENTER);

		final JPanel header = new JPanel(new BorderLayout(0, 2));
		header.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
		header.add(texts, BorderLayout.NORTH);
		header.add(legend, BorderLayout.CENTER);
		return header;
	}

	private static String[] workColumns(){
		return new String[]{I18N.t("column.position"), I18N.t("column.generation"), I18N.t("column.individual"), I18N.t("column.status")};
	}

	@SuppressWarnings("unchecked")
	private FLEFRecord chooseIndividual(){
		final FLEFRecord[] chosen = new FLEFRecord[1];
		final RecordSelectionDialog dialog = RecordSelectionDialog.create(this, model, (record, handler) -> chosen[0] = record,
			IndividualHandler.class);
		dialog.setVisible(true);
		return chosen[0];
	}


	private String describe(final FLEFRecord record){
		return RecordDisplay.describe(record, model);
	}

	/** Reads the model again and draws the matrix and the list, keeping the selected position. */
	private void reload(){
		final int selected = matrix.selectedNumber();

		personField.setText(rootId != null? describe(model.getRecordById(rootId)): StringUtils.EMPTY);
		fillLegend();

		pedigree = (rootId != null? PedigreeCompleteness.analyze(model, rootId, (Integer)generationsSpinner.getValue()): null);
		matrix.setPedigree(pedigree);
		workRecords.clear();
		workNumbers.clear();
		if(pedigree == null){
			summary.setForeground(ThemeColors.text());
			summary.setText(I18N.t(rootId == null? "text.pedigree_completeness.hint": "text.pedigree_completeness.not_found"));
			levels.setText(StringUtils.SPACE);
			RowTableModel.replaceModel(workTable, new RowTableModel(workColumns(), List.of()));
			return;
		}

		final List<PedigreeCompleteness.Cell> work = pedigree.worklist();
		final List<Object[]> rows = new ArrayList<>(work.size());
		for(final PedigreeCompleteness.Cell cell : work){
			final int generation = 31 - Integer.numberOfLeadingZeros(cell.number());
			rows.add(new Object[]{cell.number(), generation, (cell.isKnown()? describe(cell.person()): matrix.missingText(cell)),
				PedigreeMatrixPanel.levelLabel(cell.level())});
			workRecords.add(cell.isKnown()? cell.person(): cell.child());
			workNumbers.add(cell.number());
		}
		RowTableModel.replaceModel(workTable, new RowTableModel(workColumns(), rows));
		workTable.getColumnModel().getColumn(0).setPreferredWidth(70);
		workTable.getColumnModel().getColumn(1).setPreferredWidth(80);
		workTable.getColumnModel().getColumn(2).setPreferredWidth(560);
		workTable.getColumnModel().getColumn(3).setPreferredWidth(140);

		summary.setForeground(work.isEmpty()? ThemeColors.ok(): ThemeColors.text());
		summary.setText(summaryText());
		levels.setText(levelsText());

		if(selected > 0 && pedigree.cell(selected) != null && pedigree.cell(selected).level() != PedigreeCompleteness.Level.NONE){
			matrix.select(selected);
			selectRowOf(selected);
		}
	}

	String summaryText(){
		final int depth = pedigree.generations().size() - 1;
		final int positions = (1 << (depth + 1)) - 2;
		//the individual is not an ancestor
		final int known = pedigree.knownPositions() - 1;
		final StringBuilder text = new StringBuilder(I18N.tf("text.pedigree_completeness.summary", known, positions,
			pedigree.distinctPersons() - 1));
		if(pedigree.repeatedPositions() > 0)
			text.append(StringUtils.SPACE)
				.append(I18N.tf("text.pedigree_completeness.summary.collapse", pedigree.repeatedPositions()));
		if(pedigree.worklist().isEmpty())
			text.append(StringUtils.SPACE)
				.append(I18N.t("text.pedigree_completeness.complete"));
		return text.toString();
	}

	String levelsText(){
		return I18N.tf("text.pedigree_completeness.summary.levels", pedigree.count(PedigreeCompleteness.Level.SOLID),
			pedigree.count(PedigreeCompleteness.Level.CITED), pedigree.count(PedigreeCompleteness.Level.UNDOCUMENTED),
			pedigree.count(PedigreeCompleteness.Level.CONFLICT), pedigree.count(PedigreeCompleteness.Level.MISSING));
	}

	private void fillLegend(){
		legend.removeAll();
		for(final PedigreeCompleteness.Level level : PedigreeCompleteness.Level.values()){
			if(level == PedigreeCompleteness.Level.NONE)
				continue;

			final JLabel swatch = new JLabel(PedigreeMatrixPanel.sign(level) + StringUtils.SPACE + PedigreeMatrixPanel.levelLabel(level));
			swatch.setOpaque(true);
			swatch.setBackground(PedigreeMatrixPanel.fill(level));
			swatch.setForeground(ThemeColors.text());
			swatch.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ThemeColors.border()),
				BorderFactory.createEmptyBorder(1, 6, 1, 6)));
			swatch.setToolTipText(GUIHelper.tooltipHtml(I18N.t("text.pedigree_completeness.level." + level.name().toLowerCase(Locale.ROOT)
				+ ".tooltip")));
			legend.add(swatch);
		}
		legend.revalidate();
		legend.repaint();
	}


	/* ======================================================================
	 *                          Matrix and list
	 * ====================================================================== */

	/** Selects the row of the list that has the position, none if the position has nothing to do. */
	private void selectRowOf(final int number){
		syncing = true;
		try{
			final int index = workNumbers.indexOf(number);
			final int row = (index >= 0? workTable.convertRowIndexToView(index): -1);
			if(row < 0)
				workTable.clearSelection();
			else{
				workTable.setRowSelectionInterval(row, row);
				workTable.scrollRectToVisible(workTable.getCellRect(row, 0, true));
			}
		}
		finally{
			syncing = false;
		}
	}

	private void selectCellOfRow(){
		final int row = workTable.getSelectedRow();
		if(row >= 0)
			matrix.select(workNumbers.get(workTable.convertRowIndexToModel(row)));
	}

	/** Opens the person at the position, or the child of a missing parent. */
	private void open(final int number){
		final PedigreeCompleteness.Cell cell = (pedigree != null? pedigree.cell(number): null);
		if(cell == null)
			return;

		edit(cell.isKnown()? cell.person(): cell.child());
	}

	private void openRow(final int row){
		if(row >= 0 && row < workRecords.size())
			edit(workRecords.get(row));
	}

	private void edit(final FLEFRecord record){
		if(record == null)
			return;

		ToolDialogs.openRecordEditor(this, model, record);

		reload();
	}


	/* ======================================================================
	 *                          For the tests
	 * ====================================================================== */

	PedigreeMatrixPanel matrix(){
		return matrix;
	}

	JTable workTable(){
		return workTable;
	}

	PedigreeCompleteness pedigree(){
		return pedigree;
	}

	String summaryLabelText(){
		return summary.getText();
	}

}

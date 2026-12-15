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
package io.github.mtrevisan.familylegacy.ui.tools.maintenance;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.merger.FileJoin;
import io.github.mtrevisan.familylegacy.io.merger.UnconnectedTrees;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.quality.DuplicateFinderService;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.SortableTable;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.tools.maintenance.merge.RecordMergeWorkflow;
import io.github.mtrevisan.familylegacy.ui.helpers.BackgroundTask;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;


/**
 * The trees of the file: the biggest is normally the family, the others are islands of people connected to nobody else. For an island,
 * the people that may be the same as people of the other trees are looked for (a link between two trees is almost always a duplicate),
 * and each pair can be compared side by side and united.
 */
final class UnconnectedTreesDialog extends JDialog{

	private final ToolContext context;
	private final FLEFModel model;
	private final List<UnconnectedTrees.Tree> trees;

	private final JTable treesTable;
	private final DefaultTableModel pairsModel;
	private final JTable pairsTable;
	private final JLabel status = new JLabel(" ");
	private final JButton show = new JButton(I18N.t("dialog.trees.show"));
	private final JButton look = new JButton(I18N.t("dialog.trees.look"));
	private final JButton compare = new JButton(I18N.t("dialog.trees.compare"));
	/** The pairs listed: the person of the selected tree, then the one of another tree. */
	private final List<String[]> pairs = new ArrayList<>();


	UnconnectedTreesDialog(final ToolContext context){
		super(context.owner(), I18N.t("dialog.trees.title"), ModalityType.APPLICATION_MODAL);

		this.context = context;
		model = context.model();
		trees = BackgroundTask.compute(getOwner(), () -> UnconnectedTrees.of(model));

		final DefaultTableModel treesModel = readOnly(I18N.t("dialog.trees.column.tree"), I18N.t("dialog.trees.column.id"),
			I18N.t("dialog.trees.column.people"));
		for(final UnconnectedTrees.Tree tree : trees)
			treesModel.addRow(new Object[]{FileJoin.nameOf(model.getRecordById(tree.rootId())), tree.rootId(), tree.size()});
		treesTable = new SortableTable(treesModel);
		treesTable.setAutoCreateRowSorter(false);
		treesTable.getSelectionModel()
			.addListSelectionListener(e -> {
				show.setEnabled(selectedTree() != null);
				look.setEnabled(selectedTree() != null);
			});

		pairsModel = readOnly(I18N.t("dialog.trees.column.score"), I18N.t("dialog.trees.column.in_tree"),
			I18N.t("dialog.trees.column.in_other"), I18N.t("dialog.trees.column.matched"));
		pairsTable = new SortableTable(pairsModel);
		pairsTable.getSelectionModel()
			.addListSelectionListener(e -> compare.setEnabled(pairsTable.getSelectedRow() >= 0));

		final JScrollPane treesScroll = new JScrollPane(treesTable);
		treesScroll.setBorder(BorderFactory.createTitledBorder(I18N.tf("dialog.trees.summary", trees.size())));
		treesScroll.setPreferredSize(new Dimension(700, 200));
		final JScrollPane pairsScroll = new JScrollPane(pairsTable);
		pairsScroll.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.trees.pairs")));
		pairsScroll.setPreferredSize(new Dimension(700, 200));

		show.setEnabled(false);
		look.setEnabled(false);
		compare.setEnabled(false);
		show.addActionListener(e -> showSelected());
		look.addActionListener(e -> lookForDuplicates());
		compare.addActionListener(e -> compareSelected());

		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		buttons.add(status);
		buttons.add(show);
		buttons.add(look);
		buttons.add(compare);

		final JPanel center = new JPanel(new BorderLayout(4, 4));
		center.add(treesScroll, BorderLayout.NORTH);
		center.add(pairsScroll, BorderLayout.CENTER);
		center.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
		setLayout(new BorderLayout(4, 4));
		add(center, BorderLayout.CENTER);
		add(buttons, BorderLayout.SOUTH);
		if(!trees.isEmpty())
			treesTable.setRowSelectionInterval(0, 0);

		ToolDialogs.installEscapeToClose(this);
		pack();
		setLocationRelativeTo(context.owner());
	}


	private SwingWorker<List<DuplicateFinderService.Candidate>, Void> searchWorker;

	private UnconnectedTrees.Tree selectedTree(){
		final int row = treesTable.getSelectedRow();
		return (row >= 0? trees.get(treesTable.convertRowIndexToModel(row)): null);
	}

	private void showSelected(){
		final UnconnectedTrees.Tree tree = selectedTree();
		if(tree == null)
			return;

		dispose();
		context.loadRoot(tree.rootId());
	}

	/** Looks, in the background, for the pairs made of a person of the selected tree and one of another tree. */
	private void lookForDuplicates(){
		final UnconnectedTrees.Tree tree = selectedTree();
		if(tree == null)
			return;

		final Set<String> inTree = new HashSet<>(tree.people());
		//(a copy that nobody changes, taken on this thread: the search runs on another one)
		final FLEFModel snapshot = (context.readOnlyModel() != null? context.readOnlyModel(): model);
		look.setEnabled(false);
		status.setText(I18N.t("dialog.trees.searching"));
		if(searchWorker != null)
			searchWorker.cancel(true);
		final SwingWorker<List<DuplicateFinderService.Candidate>, Void> worker = new SwingWorker<>(){
			@Override
			protected List<DuplicateFinderService.Candidate> doInBackground(){
				final DuplicateFinderService.Options options = new DuplicateFinderService.Options();
				//(the pairs inside a tree are of no use here, and a link between two trees may be a different sex by a mistake)
				options.requireSameSex = false;
				options.maxResults = 5_000;
				return DuplicateFinderService.find(snapshot, options);
			}

			@Override
			protected void done(){
				//the dialog was closed (or the search asked again) while it was running: nobody is waiting for this result
				if(isCancelled() || !isDisplayable())
					return;

				try{
					fill(get(), inTree);
				}
				catch(final InterruptedException ie){
					Thread.currentThread()
						.interrupt();
				}
				catch(final ExecutionException ee){
					status.setText(ee.getCause() != null? ee.getCause().getMessage(): ee.getMessage());
				}
				look.setEnabled(selectedTree() != null);
			}
		};
		searchWorker = worker;
		worker.execute();
	}

	/** The search of the duplicates is stopped with the dialog (it can take long on a big file). */
	@Override
	public void dispose(){
		if(searchWorker != null)
			searchWorker.cancel(true);
		super.dispose();
	}

	private void fill(final List<DuplicateFinderService.Candidate> candidates, final Set<String> inTree){
		pairsModel.setRowCount(0);
		pairs.clear();
		for(final DuplicateFinderService.Candidate candidate : candidates){
			final boolean leftIn = inTree.contains(candidate.left().id());
			if(leftIn == inTree.contains(candidate.right().id()))
				continue;

			final DuplicateFinderService.Profile mine = (leftIn? candidate.left(): candidate.right());
			final DuplicateFinderService.Profile other = (leftIn? candidate.right(): candidate.left());
			pairs.add(new String[]{mine.id(), other.id()});
			pairsModel.addRow(new Object[]{candidate.score(), mine.displayName() + " [" + mine.id() + "]",
				other.displayName() + " [" + other.id() + "]", String.join("; ", candidate.matches()
				.stream()
				.map(DuplicateFinderService.FeatureMatch::feature)
				.toList())});
		}
		status.setText(pairs.isEmpty()? I18N.t("dialog.trees.none"): I18N.tf("dialog.trees.found", pairs.size()));
	}

	private void compareSelected(){
		final int row = pairsTable.getSelectedRow();
		if(row < 0)
			return;

		final String[] pair = pairs.get(pairsTable.convertRowIndexToModel(row));
		//(the record of the island goes into the one of the main tree)
		final FLEFRecord source = model.getRecordById(pair[0]);
		final FLEFRecord target = model.getRecordById(pair[1]);
		if(source == null || target == null || !RecordMergeWorkflow.canMerge(source, target))
			return;

		if(RecordMergeWorkflow.merge(this, model, source, target)){
			context.modelChanged();
			dispose();
		}
	}

	private static DefaultTableModel readOnly(final String... columns){
		return new DefaultTableModel(columns, 0){
			@Override
			public boolean isCellEditable(final int row, final int column){
				return false;
			}

			@Override
			public Class<?> getColumnClass(final int column){
				return (getRowCount() > 0 && getValueAt(0, column) != null? getValueAt(0, column).getClass(): Object.class);
			}
		};
	}

}

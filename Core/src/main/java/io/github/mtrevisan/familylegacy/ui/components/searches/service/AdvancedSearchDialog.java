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
package io.github.mtrevisan.familylegacy.ui.components.searches.service;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.query.QueryEdit;
import io.github.mtrevisan.familylegacy.search.query.QueryEvaluator;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import io.github.mtrevisan.familylegacy.search.query.SavedSearchStore;
import io.github.mtrevisan.familylegacy.search.query.SavedSearchStore.SavedSearch;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.RecordTypeHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;


/**
 * The advanced search of the individuals: the conditions are built as a tree (all of these / at least one of these, not, and conditions on
 * names, sex, tags, dates, places, what an individual has or lacks, attributes, and on the parents, spouses and children), the individuals
 * that hold them are listed, and the search can be saved under a name to be used again (a saved search is a dynamic group: it is computed
 * when it is opened, so it follows the data).
 * <p>
 * Nothing is changed by the dialog: it finds records. A double click opens the editor of the record, and <b>Show</b> shows the individual in
 * the views. ESC closes it.
 */
public final class AdvancedSearchDialog extends JDialog{

	/** The text of an empty saved search entry: the search in the dialog is not one of the saved. */
	private static final String UNSAVED = StringUtils.EMPTY;


	private final FLEFModel model;
	private final SavedSearchStore store;
	private final Consumer<FLEFRecord> show;

	private QueryNode query = QueryEdit.empty();

	private final DefaultTreeModel treeModel = new DefaultTreeModel(new DefaultMutableTreeNode());
	final JTree tree = new JTree(treeModel);
	final DefaultListModel<FLEFRecord> resultsModel = new DefaultListModel<>();
	final JList<FLEFRecord> results = new JList<>(resultsModel);
	private final JLabel status = new JLabel(StringUtils.SPACE);
	final JComboBox<String> savedCombo = new JComboBox<>();
	private boolean loadingSaved;

	final JButton addCondition = new JButton(I18N.t("query.button.add_condition"));
	final JButton addGroup = new JButton(I18N.t("query.button.add_group"));
	final JButton edit = new JButton(I18N.t("query.button.edit"));
	final JButton negate = new JButton(I18N.t("query.button.not"));
	final JButton toggle = new JButton(I18N.t("query.button.and_or"));
	final JButton remove = new JButton(I18N.t("query.button.remove"));
	final JButton save = new JButton(I18N.t("query.button.save"));
	final JButton delete = new JButton(I18N.t("query.button.delete"));
	final JButton search = new JButton(I18N.t("query.button.search"));
	final JButton showButton = new JButton(I18N.t("query.button.show"));


	/**
	 * @param owner	The window the dialog is shown over.
	 * @param model	The model to search in.
	 * @param documentPath	The path of the file, where the saved searches are kept next to it ({@code null} if it was never saved: they are
	 * 	kept until the application is closed).
	 * @param show	Shows an individual in the views (called with the one the user chose, after the dialog is closed).
	 */
	public AdvancedSearchDialog(final Window owner, final FLEFModel model, final String documentPath, final Consumer<FLEFRecord> show){
		this(owner, model, SavedSearchStore.forDocument(documentPath), show);
	}

	AdvancedSearchDialog(final Window owner, final FLEFModel model, final SavedSearchStore store, final Consumer<FLEFRecord> show){
		super(owner, I18N.t("query.title"), ModalityType.APPLICATION_MODAL);

		this.model = model;
		this.store = store;
		this.show = show;

		initComponents();
		refreshSaved(null);
		refreshTree(List.of());
		updateButtons();

		pack();
		setLocationRelativeTo(owner);
	}


	private void initComponents(){
		GUIHelper.installEscapeToClose(this);

		tree.setRootVisible(true);
		tree.setShowsRootHandles(true);
		tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
		tree.setCellRenderer(new DefaultTreeCellRenderer(){
			@Override
			public Component getTreeCellRendererComponent(final JTree tree, final Object value, final boolean selected, final boolean expanded,
					final boolean leaf, final int row, final boolean hasFocus){
				final QueryNode node = (value instanceof DefaultMutableTreeNode treeNode && treeNode.getUserObject() instanceof Place(
					List<Integer> path
				)
					? QueryEdit.at(query, path): null);
				return super.getTreeCellRendererComponent(tree, (node != null? QueryLabels.describe(node): StringUtils.EMPTY), selected,
					expanded, leaf, row, hasFocus);
			}
		});
		tree.addTreeSelectionListener(e -> updateButtons());
		tree.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(e.getClickCount() == 2)
					editSelected();
			}
		});
		tree.registerKeyboardAction(e -> editSelected(), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), JComponent.WHEN_FOCUSED);
		tree.registerKeyboardAction(e -> removeSelected(), GUIHelper.DELETE_STROKE, JComponent.WHEN_FOCUSED);

		results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		results.setCellRenderer((list, value, index, selected, focus) -> {
			final JLabel label = new JLabel(RecordDisplay.describe(value, model));
			label.setOpaque(true);
			label.setBackground(selected? list.getSelectionBackground(): list.getBackground());
			label.setForeground(selected? list.getSelectionForeground(): list.getForeground());
			return label;
		});
		results.addListSelectionListener(e -> updateButtons());
		results.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(e.getClickCount() == 2)
					openSelectedResult();
			}
		});
		results.registerKeyboardAction(e -> openSelectedResult(), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), JComponent.WHEN_FOCUSED);

		addCondition.addActionListener(e -> addCondition());
		addGroup.addActionListener(e -> addGroup());
		edit.addActionListener(e -> editSelected());
		negate.addActionListener(e -> negateSelected());
		toggle.addActionListener(e -> toggleSelected());
		remove.addActionListener(e -> removeSelected());
		save.addActionListener(e -> saveCurrent());
		delete.addActionListener(e -> deleteCurrent());
		search.addActionListener(e -> runSearch());
		showButton.addActionListener(e -> showSelected());
		negate.setToolTipText(I18N.t("query.button.not.tooltip"));
		toggle.setToolTipText(I18N.t("query.button.and_or.tooltip"));
		getRootPane().setDefaultButton(search);

		savedCombo.addActionListener(e -> {
			if(!loadingSaved)
				loadSaved();
		});

		final JScrollPane treePane = new JScrollPane(tree);
		final JScrollPane resultsPane = new JScrollPane(results);
		treePane.setPreferredSize(new Dimension(380, 300));
		resultsPane.setPreferredSize(new Dimension(320, 300));

		final JPanel left = new JPanel(new MigLayout("insets 0,fill,wrap 1", "[grow,fill]", "[]5[grow,fill]5[]"));
		left.add(GUIHelper.labelFor(I18N.l("query.conditions"), tree));
		left.add(treePane);
		final JPanel treeButtons = new JPanel(new MigLayout("insets 0", "[][][]", "[]"));
		treeButtons.add(addCondition);
		treeButtons.add(addGroup);
		treeButtons.add(edit);
		treeButtons.add(negate);
		treeButtons.add(toggle);
		treeButtons.add(remove);
		left.add(treeButtons);

		final JPanel right = new JPanel(new MigLayout("insets 0,fill,wrap 1", "[grow,fill]", "[]5[grow,fill]5[]"));
		right.add(GUIHelper.labelFor(I18N.l("query.results"), results));
		right.add(resultsPane);
		final JPanel resultButtons = new JPanel(new MigLayout("insets 0", "[grow][][]", "[]"));
		resultButtons.add(status, "growx");
		resultButtons.add(showButton);
		resultButtons.add(search);
		right.add(resultButtons);

		final JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
		split.setResizeWeight(0.5);

		final JPanel saved = new JPanel(new MigLayout("insets 0", "[][grow,fill,200::][][]", "[]"));
		saved.add(GUIHelper.labelFor(I18N.l("query.saved"), savedCombo));
		saved.add(savedCombo);
		saved.add(save);
		saved.add(delete);

		setLayout(new MigLayout("insets " + GUIHelper.DIALOG_MARGIN + ",fill,wrap 1", "[grow,fill]", "[]10[grow,fill]"));
		add(saved);
		add(split);
	}


	/** A place in the query: what a node of the tree stands for (the query itself is rebuilt at every change, the places stay valid). */
	private record Place(List<Integer> path){}


	/** @return	The place the user has selected in the tree, {@code null} if nothing. */
	private List<Integer> selectedPath(){
		final TreePath selection = tree.getSelectionPath();
		return (selection != null && ((DefaultMutableTreeNode)selection.getLastPathComponent()).getUserObject() instanceof Place(
			List<Integer> path
		)
			? path
			: null);
	}

	/** Builds the tree again from the query, with the place selected that was (or the nearest that exists). */
	private void refreshTree(final List<Integer> select){
		final DefaultMutableTreeNode root = new DefaultMutableTreeNode(new Place(List.of()));
		build(root, query, List.of());
		treeModel.setRoot(root);

		for(int row = 0; row < tree.getRowCount(); row ++)
			tree.expandRow(row);

		List<Integer> target = (select != null? select: List.of());
		while(QueryEdit.at(query, target) == null)
			target = target.subList(0, target.size() - 1);
		selectPath(target);
	}

	private void build(final DefaultMutableTreeNode parent, final QueryNode node, final List<Integer> path){
		final List<QueryNode> children = QueryEdit.children(node);
		for(int i = 0; i < children.size(); i ++){
			final List<Integer> childPath = new ArrayList<>(path);
			childPath.add(i);
			final DefaultMutableTreeNode child = new DefaultMutableTreeNode(new Place(childPath));
			parent.add(child);
			build(child, children.get(i), childPath);
		}
	}

	private void selectPath(final List<Integer> path){
		DefaultMutableTreeNode node = (DefaultMutableTreeNode)treeModel.getRoot();
		for(final int position : path)
			node = (DefaultMutableTreeNode)node.getChildAt(position);
		tree.setSelectionPath(new TreePath(node.getPath()));
	}


	private void updateButtons(){
		final List<Integer> selected = selectedPath();
		final QueryNode node = (selected != null? QueryEdit.at(query, selected): null);
		final boolean isRoot = (selected != null && selected.isEmpty());
		edit.setEnabled(node != null && (ConditionDialog.Kind.of(node) != null));
		negate.setEnabled(node != null && !isRoot || node instanceof QueryNode.Not);
		toggle.setEnabled(node instanceof QueryNode.Group);
		remove.setEnabled(node != null && (!isRoot || !QueryEdit.children(node).isEmpty()));
		showButton.setEnabled(results.getSelectedValue() != null);
		delete.setEnabled(savedCombo.getSelectedIndex() > 0);
	}


	private void addCondition(){
		final QueryNode condition = ConditionDialog.showAndGet(this, model, null);
		if(condition == null)
			return;

		final List<Integer> group = QueryEdit.groupFor(query, selectedPath());
		query = QueryEdit.add(query, group, condition);
		final List<Integer> added = new ArrayList<>(group);
		added.add(QueryEdit.children(QueryEdit.at(query, group)).size() - 1);
		changed(added);
	}

	private void addGroup(){
		final List<Integer> group = QueryEdit.groupFor(query, selectedPath());
		query = QueryEdit.add(query, group, new QueryNode.Group(QueryNode.Operator.OR, List.of()));
		final List<Integer> added = new ArrayList<>(group);
		added.add(QueryEdit.children(QueryEdit.at(query, group)).size() - 1);
		changed(added);
	}

	private void editSelected(){
		final List<Integer> selected = selectedPath();
		final QueryNode node = (selected != null? QueryEdit.at(query, selected): null);
		if(node == null || ConditionDialog.Kind.of(node) == null)
			return;

		final QueryNode edited = ConditionDialog.showAndGet(this, model, node);
		if(edited == null)
			return;

		//(a condition on the relatives keeps what the relative must hold, whatever kind it is turned into)
		final QueryNode replacement = (node instanceof QueryNode.Relative old && edited instanceof QueryNode.Relative changed
			? new QueryNode.Relative(changed.relation(), old.item())
			: edited);
		query = QueryEdit.replace(query, selected, replacement);
		changed(selected);
	}

	private void negateSelected(){
		final List<Integer> selected = selectedPath();
		if(selected == null)
			return;

		//(a negation is put on, or taken off: the selection stays where it was)
		query = QueryEdit.negate(query, selected);
		changed(selected);
	}

	private void toggleSelected(){
		final List<Integer> selected = selectedPath();
		if(selected == null)
			return;

		query = QueryEdit.toggleOperator(query, selected);
		changed(selected);
	}

	private void removeSelected(){
		final List<Integer> selected = selectedPath();
		if(selected == null || !remove.isEnabled())
			return;

		query = QueryEdit.remove(query, selected);
		changed(selected);
	}

	/** The query was changed by the user: the tree shows it, and the saved search is no longer the one in the dialog. */
	private void changed(final List<Integer> select){
		refreshTree(select);
		updateButtons();
	}


	private void runSearch(){
		setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		try{
			final List<FLEFRecord> found = QueryEvaluator.evaluate(model, query);
			resultsModel.clear();
			found.forEach(resultsModel::addElement);
			status.setText(I18N.tf("query.found", found.size()));
			if(!found.isEmpty())
				results.setSelectedIndex(0);
		}
		finally{
			setCursor(Cursor.getDefaultCursor());
		}
		updateButtons();
	}

	private void openSelectedResult(){
		final FLEFRecord record = results.getSelectedValue();
		final RecordTypeHandler<?> handler = (record != null? HandlerRegistry.getHandler(record.getTag()): null);
		if(handler == null)
			return;

		handler.createEditDialog(this, model, record)
			.setVisible(true);
		results.repaint();
	}

	void showSelected(){
		final FLEFRecord record = results.getSelectedValue();
		if(record == null)
			return;

		dispose();
		show.accept(record);
	}


	/** Lists the saved searches in the combo, with the one that is given selected (none: the search in the dialog is not a saved one). */
	private void refreshSaved(final String select){
		loadingSaved = true;
		try{
			final DefaultComboBoxModel<String> names = new DefaultComboBoxModel<>();
			names.addElement(UNSAVED);
			for(final SavedSearch search : store.list())
				names.addElement(search.name());
			savedCombo.setModel(names);
			savedCombo.setSelectedItem(select != null? select: UNSAVED);
			savedCombo.setEnabled(names.getSize() > 1);
		}
		finally{
			loadingSaved = false;
		}
		updateButtons();
	}

	private void loadSaved(){
		final SavedSearch search = store.get((String)savedCombo.getSelectedItem());
		if(search != null)
			load(search.query());
		updateButtons();
	}

	/** Puts a search in the dialog and runs it (what choosing a saved search does). */
	void load(final QueryNode loaded){
		query = loaded;
		refreshTree(List.of());
		runSearch();
	}

	private void saveCurrent(){
		final String current = (String)savedCombo.getSelectedItem();
		final String answer = MessageDialogs.input(this, I18N.t("query.save.prompt"), I18N.t("query.save.title"), current);
		if(answer == null)
			return;

		final SavedSearch search;
		try{
			search = new SavedSearch(answer, query);
		}
		catch(final IllegalArgumentException e){
			MessageDialogs.show(this, I18N.tf("query.save.invalid", SavedSearchStore.MAX_NAME_LENGTH), I18N.t("query.save.title"),
				JOptionPane.WARNING_MESSAGE);
			return;
		}
		final SavedSearch existing = store.get(search.name());
		if(existing != null && !existing.query().equals(query)
				&& MessageDialogs.confirm(this, I18N.tf("query.save.replace", existing.name()), I18N.t("query.save.title"),
				JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
			return;

		if(!store.save(search))
			MessageDialogs.show(this, I18N.t("query.save.failed"), I18N.t("query.save.title"), JOptionPane.WARNING_MESSAGE);
		refreshSaved(search.name());
	}

	private void deleteCurrent(){
		final String name = (String)savedCombo.getSelectedItem();
		if(StringUtils.isEmpty(name))
			return;

		if(MessageDialogs.confirm(this, I18N.tf("query.delete.confirm", name), I18N.t("query.delete.title"),
				JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION){
			store.delete(name);
			refreshSaved(null);
		}
	}


	/**
	 * Puts a search in the dialog and runs it (the answer of a quick view).
	 *
	 * @param loaded	The search.
	 */
	public void preload(final QueryNode loaded){
		load(loaded);
	}

	/** @return	The search the dialog holds now. */
	QueryNode query(){
		return query;
	}

	/** @return	The individuals listed now. */
	List<FLEFRecord> found(){
		return Collections.list(resultsModel.elements());
	}

}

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
package io.github.mtrevisan.familylegacy.ui.tools;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.research.RecordTreeNode;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.lists.PrivacyBadge;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.components.searches.SearchBox;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.function.Predicate;


/**
 * A board that shows a family of records as a tree, with the details of the selected record on the right: the common part of the
 * context board and of the research board.
 * <p>
 * Double-clicking a node (or pressing <em>Edit</em>) opens the usual record editor, and the tree is rebuilt after a save, keeping the
 * selection. The filter field keeps only the branches whose text matches.
 * <p>
 * The subclass must call {@link #init()} as the last statement of its constructor.
 *
 * @param <K>	The kind of the nodes.
 * @param <N>	The type of the nodes.
 */
public abstract class RecordBoardDialog<K extends Enum<K>, N extends RecordTreeNode<K, N>> extends JDialog{

	protected final ToolContext context;
	private final JTree tree = new JTree(new DefaultTreeModel(new DefaultMutableTreeNode()));
	private final JButton editButton = new JButton(I18N.t("button.edit"));
	private final JButton deleteButton = new JButton(I18N.t("button.delete"));
	private final JButton expandButton = new JButton(I18N.t("button.expand_all"));
	private final JButton collapseButton = new JButton(I18N.t("button.collapse_all"));
	private final JTextArea details = new JTextArea();
	protected final SearchBox searchBox = new SearchBox(24, false);
	private final JLabel statusLabel = new JLabel(StringUtils.SPACE);

	private final String treeBorderKey;
	private final Dimension size;


	protected RecordBoardDialog(final ToolContext context, final String title, final String treeBorderKey, final Dimension size){
		super(context.owner(), title, ModalityType.APPLICATION_MODAL);

		this.context = context;
		this.treeBorderKey = treeBorderKey;
		this.size = size;
	}


	/** Builds the dialog and shows the records; to be called at the end of the constructor of the subclass. */
	protected final void init(){
		setLayout(new BorderLayout(6, 6));
		add(createToolbar(), BorderLayout.NORTH);
		add(createContent(), BorderLayout.CENTER);
		add(GUIHelper.createStatusFooter(statusLabel), BorderLayout.SOUTH);

		setPreferredSize(size);

		ToolDialogs.installEscapeToClose(this);

		pack();
		setLocationRelativeTo(context.owner());

		reload();
	}


	/** @return	The roots of the tree (all the records, before the filter is applied). */
	protected abstract List<N> buildForest(FLEFModel model);

	/** Adds the items of the <em>New</em> menu. */
	protected abstract void fillNewMenu(JPopupMenu menu);

	/** Called each time the <em>New</em> menu is about to be shown (to enable the items that depend on the selection). */
	protected void beforeNewMenuShown(){}

	/** @return	The editor of the record of the given kind: a new one if the record is {@code null}; {@code null} for the synthetic nodes. */
	protected abstract RecordDialog createEditor(K kind, FLEFRecord record);

	/** @return	The text of the details area for the node ({@code null} when nothing is selected). */
	protected abstract String describe(N node);

	/** @return	The text of the status bar, given the nodes that are shown. */
	protected abstract String statusText(List<N> shownRoots);

	/** @return	The text of the confirmation to delete the record of the node. */
	protected abstract String deleteMessage(N node);


	private JPanel createToolbar(){
		final JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 6));
		toolbar.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));

		toolbar.add(GUIHelper.labelFor(I18N.l("label.filter"), searchBox));
		toolbar.add(searchBox);
		searchBox.onChange(this::reload);

		final JButton newButton = new JButton(I18N.t("button.new"));
		final JPopupMenu newMenu = new JPopupMenu();
		fillNewMenu(newMenu);
		newButton.addActionListener(e -> {
			beforeNewMenuShown();
			newMenu.show(newButton, 0, newButton.getHeight());
		});
		toolbar.add(newButton);

		editButton.addActionListener(e -> openEditor(selectedNode()));
		toolbar.add(editButton);

		deleteButton.addActionListener(e -> deleteSelected());
		toolbar.add(deleteButton);

		expandButton.addActionListener(e -> expandAll());
		toolbar.add(expandButton);

		collapseButton.addActionListener(e -> collapseAll());
		toolbar.add(collapseButton);

		return toolbar;
	}

	/** @return	An item of the <em>New</em> menu that opens an empty editor for the kind. */
	protected final JMenuItem newItem(final String text, final K kind){
		final JMenuItem item = new JMenuItem(text);
		item.addActionListener(e -> openEditor(kind, null));
		return item;
	}

	private JSplitPane createContent(){
		tree.setRootVisible(false);
		tree.setShowsRootHandles(true);
		tree.getSelectionModel()
			.setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
		tree.setCellRenderer(new NodeRenderer(context.model()));
		tree.addTreeSelectionListener(e -> showDetails(selectedNode()));
		tree.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e))
					openEditor(selectedNode());
			}
		});

		details.setEditable(false);
		details.setLineWrap(true);
		details.setWrapStyleWord(true);
		details.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

		final JScrollPane treeScroll = new JScrollPane(tree);
		treeScroll.setBorder(BorderFactory.createTitledBorder(I18N.t(treeBorderKey)));
		final JScrollPane detailScroll = new JScrollPane(details);
		detailScroll.setBorder(BorderFactory.createTitledBorder(I18N.t("border.details")));

		final JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treeScroll, detailScroll);
		split.setResizeWeight(0.65);
		return split;
	}


	/**
	 * Rebuilds the tree from the model, applying the filter and keeping the selected record selected when it is still
	 * visible.
	 */
	protected final void reload(){
		final N selected = selectedNode();
		final String selectedId = (selected != null && selected.record() != null? selected.record().getId(): null);

		final Predicate<String> matcher = searchBox.predicate();

		final DefaultMutableTreeNode root = new DefaultMutableTreeNode();
		final List<N> shown = new ArrayList<>();
		for(final N node : buildForest(context.model())){
			final N filtered = (searchBox.isBlank()? node: node.filter(matcher));
			if(filtered == null)
				continue;

			root.add(toTreeNode(filtered));
			shown.add(filtered);
		}
		tree.setModel(new DefaultTreeModel(root));
		//the buttons act on an item of the tree: without items there is nothing to act on
		final boolean any = (root.getChildCount() > 0);
		editButton.setEnabled(any);
		deleteButton.setEnabled(any);
		expandButton.setEnabled(any);
		collapseButton.setEnabled(any);
		expandAll();
		if(selectedId != null)
			select(root, selectedId);

		statusLabel.setText(statusText(shown));
		showDetails(selectedNode());
	}

	private static DefaultMutableTreeNode toTreeNode(final RecordTreeNode<?, ?> node){
		final DefaultMutableTreeNode treeNode = new DefaultMutableTreeNode(node);
		for(final RecordTreeNode<?, ?> child : node.children())
			treeNode.add(toTreeNode(child));
		return treeNode;
	}

	private void select(final DefaultMutableTreeNode root, final String recordId){
		final Enumeration<?> nodes = root.preorderEnumeration();
		while(nodes.hasMoreElements()){
			final DefaultMutableTreeNode treeNode = (DefaultMutableTreeNode)nodes.nextElement();
			if(treeNode.getUserObject() instanceof RecordTreeNode<?, ?> node
					&& node.record() != null && recordId.equals(node.record().getId())){
				final TreePath path = new TreePath(treeNode.getPath());
				tree.setSelectionPath(path);
				tree.scrollPathToVisible(path);
				return;
			}
		}
	}

	private void expandAll(){
		for(int row = 0; row < tree.getRowCount(); row ++)
			tree.expandRow(row);
	}

	private void collapseAll(){
		for(int row = tree.getRowCount() - 1; row >= 0; row --)
			tree.collapseRow(row);
	}

	/** @return	Whether the tree has no row. */
	protected final boolean isTreeEmpty(){
		return (tree.getRowCount() == 0);
	}

	@SuppressWarnings("unchecked")
	protected final N selectedNode(){
		final TreePath path = tree.getSelectionPath();
		if(path != null && path.getLastPathComponent() instanceof DefaultMutableTreeNode treeNode
				&& treeNode.getUserObject() instanceof RecordTreeNode<?, ?> node)
			return (N)node;
		return null;
	}

	/** @return	The record of the selected node, or of its nearest ancestor that satisfies the condition; {@code null} if none does. */
	@SuppressWarnings("unchecked")
	protected final FLEFRecord selectedRecordOrAncestor(final Predicate<N> condition){
		final TreePath path = tree.getSelectionPath();
		if(path == null)
			return null;

		for(int i = path.getPathCount() - 1; i >= 0; i --)
			if(path.getPathComponent(i) instanceof DefaultMutableTreeNode treeNode
					&& treeNode.getUserObject() instanceof RecordTreeNode<?, ?> node && condition.test((N)node))
				return node.record();
		return null;
	}


	private void openEditor(final N node){
		if(node != null && node.record() != null)
			openEditor(node.kind(), node.record());
	}

	private void openEditor(final K kind, final FLEFRecord record){
		show(createEditor(kind, record));
	}

	private void deleteSelected(){
		final N node = selectedNode();
		if(node == null || node.record() == null)
			return;

		final int confirm = MessageDialogs.confirm(this, deleteMessage(node), I18N.t("confirmation.delete.record.title"),
			JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
		if(confirm != JOptionPane.YES_OPTION)
			return;

		context.model().removeRecord(node.record().getId());

		reload();
	}

	/** Shows the editor and rebuilds the tree if the record was saved. */
	protected final void show(final RecordDialog dialog){
		if(dialog == null)
			return;

		dialog.setVisible(true);

		if(dialog.isSaved())
			reload();
	}

	private void showDetails(final N node){
		details.setText(describe(node));
		details.setCaretPosition(0);
	}


	private static final class NodeRenderer extends DefaultTreeCellRenderer{

		private final FLEFModel model;


		NodeRenderer(final FLEFModel model){
			this.model = model;
		}


		@Override
		public Component getTreeCellRendererComponent(final JTree tree, final Object value, final boolean selected,
				final boolean expanded, final boolean leaf, final int row, final boolean hasFocus){
			super.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);

			if(value instanceof DefaultMutableTreeNode treeNode && treeNode.getUserObject() instanceof RecordTreeNode<?, ?> node){
				setText(node.label());
				//a padlock signals a restricted or confidential record
				setIcon(PrivacyBadge.of(PrivacyService.resolver(model)
					.describe(node.record())));
			}
			return this;
		}

	}

}

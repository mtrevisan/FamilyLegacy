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
package io.github.mtrevisan.familylegacy.ui.components.lists;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.bindings.BindingsHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.undo.UndoController;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.ListSelectionModel;
import javax.swing.border.TitledBorder;
import javax.swing.event.ListDataEvent;
import javax.swing.event.ListDataListener;
import javax.swing.undo.AbstractUndoableEdit;
import java.awt.Component;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;


/**
 * Abstract base panel managing lists of items of type {@code T}.
 * <p>
 * This panel provides a standardized UI pattern for list management:
 * <ul>
 *   <li>A {@link JList} backed by a {@link DefaultListModel}</li>
 *   <li>Keyboard shortcuts for reordering items ({@code CTRL + UP} / {@code CTRL + DOWN})</li>
 *   <li>Hooks for subclass management via {@link #showCreateNewDialog()}, {@link #showAddDialog()}, and {@link #showEditDialog(Object)}</li>
 * </ul>
 * Standard actions (such as context menus, double-click to edit, or {@code INSERT}/{@code DELETE} keybindings)
 * are typically attached in subclass implementations (e.g., via {@code GUIHelper.installBehavior}).
 *
 * @param <T>	The type of elements managed in this list.
 */
public abstract class AbstractListPanel<T> extends JPanel{

	protected final Window parent;
	private final String title;

	protected final FLEFModel model;

	protected JList<T> list;
	protected final DefaultListModel<T> listModel = new DefaultListModel<>();


	/**
	 * Constructs an {@code AbstractListPanel} with a title.
	 *
	 * @param parent	The parent dialog.
	 * @param title	The border title, or {@code null} for no border.
	 * @param model	The FLEF model.
	 */
	protected AbstractListPanel(final Window parent, final String title, final FLEFModel model){
		this.parent = parent;
		this.title = title;

		this.model = model;
	}

	/**
	 * Constructs an AbstractListPanel without a border.
	 *
	 * @param parent	The parent dialog.
	 * @param model	The FLEF model.
	 */
	protected AbstractListPanel(final Window parent, final FLEFModel model){
		this(parent, null, model);
	}


	protected void initComponents(){
		setLayout(new MigLayout("fillx,wrap 1", "[grow]"));
		if(title != null)
			setBorder(new TitledBorder(title));

		list = BindingsHelper.createList(listModel);
		list.setVisibleRowCount(getListVisibleRowCount());
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new ItemCellRenderer());

		add(GUIHelper.createScrollPane(list), "growx");

		GUIHelper.setupReorderingShortcuts(list, listModel);
		GUIHelper.setupDragAndDrop(list, listModel);
	}

	protected int getListVisibleRowCount(){
		return 5;
	}


	/**
	 * Adds a new item. Called by the "Add" action.
	 * Delegates to {@link #showCreateNewDialog()} and adds the result.
	 */
	public final void createNewItem(){
		final T newItem = showCreateNewDialog();
		if(newItem != null)
			addElement(newItem);
	}

	/**
	 * Adds a new item from a list. Called by the "Add" action.
	 * Delegates to {@link #showAddDialog()} and adds the result.
	 */
	public final void addItem(){
		final T newItem = showAddDialog();
		if(newItem != null)
			addElement(newItem);
	}

	/**
	 * Adds a single item directly (without showing a dialog).
	 *
	 * @param item	The item to add.
	 */
	public final void addItemDirectly(final T item){
		if(item != null)
			addElement(item);
	}

	/**
	 * Edits the currently selected item. Called by the "Edit" action.
	 * Delegates to {@link #showEditDialog(Object)} and updates the result.
	 */
	public final void editItem(){
		final int idx = list.getSelectedIndex();
		if(idx == -1)
			return;

		final T current = listModel.get(idx);
		final T updated = showEditDialog(current);
		if(updated != null){
			// find the new index (if changed)
			final int newIdx = listModel.indexOf(updated);
			if(newIdx >= 0)
				listModel.set(newIdx, updated);
			else
				// add as last item if not found
				listModel.addElement(updated);
		}
		else{
			// The item has been removed; we remove it from the list
			listModel.removeElement(current);

			list.clearSelection();
		}
	}

	/**
	 * Removes the currently selected item after confirmation.
	 * Called by the "Remove" action.
	 */
	public final void removeItem(){
		final int idx = list.getSelectedIndex();
		if(idx == -1)
			return;

		final int confirm = MessageDialogs.confirm(parent,
			I18N.tf("confirmation.remove.message", getDisplayText(listModel.get(idx))),
			I18N.t("confirmation.remove.title"),
			JOptionPane.YES_NO_OPTION);
		if(confirm == JOptionPane.YES_OPTION)
			listModel.remove(idx);
	}


	/**
	 * Returns the display string for an item.
	 *
	 * @param item	The item.
	 * @return	The display string.
	 */
	protected abstract String getDisplayText(T item);

	/**
	 * Shows a dialog to create a new item.
	 *
	 * @return	The new item, or {@code null} if canceled.
	 */
	protected abstract T showCreateNewDialog();

	/**
	 * Shows a dialog to add an existing item (e.g., from a selection list).
	 *
	 * @return	The item to add, or {@code null} if canceled.
	 */
	protected abstract T showAddDialog();

	/**
	 * Shows a dialog to edit an existing item.
	 *
	 * @param record	The item to edit.
	 * @return	The updated item, or {@code null} if canceled.
	 */
	protected abstract T showEditDialog(T record);



	/**
	 * Clears all items from the list.
	 */
	public final void clear(){
		listModel.clear();
	}

	public JList<T> getList(){
		return list;
	}

	/**
	 * Selects the first item that matches, shows it and gives the focus to the list.
	 *
	 * @param matcher	What tells the item.
	 * @return	Whether an item matched.
	 */
	public final boolean selectAndFocus(final Predicate<? super T> matcher){
		for(int i = 0, size = listModel.size(); i < size; i ++)
			if(matcher.test(listModel.get(i))){
				list.setSelectedIndex(i);
				list.ensureIndexIsVisible(i);
				list.requestFocusInWindow();

				return true;
			}
		return false;
	}

	public T getSelectedItem(){
		final int idx = list.getSelectedIndex();
		return (idx != -1? listModel.get(idx): null);

	}

	/**
	 * Returns the number of items in the list.
	 *
	 * @return	The item count.
	 */
	public final int getItemCount(){
		return listModel.size();
	}

	/**
	 * Returns whether the list is empty.
	 *
	 * @return	Whether it is empty.
	 */
	public final boolean isEmpty(){
		return listModel.isEmpty();
	}

	/**
	 * Returns the list of items.
	 *
	 * @return	The items.
	 */
	public final List<T> getItems(){
		final int size = listModel.getSize();
		final List<T> items = new ArrayList<>();
		for(int i = 0; i < size; i ++)
			items.add(listModel.elementAt(i));
		return items;
	}

	/**
	 * Replaces all items with the given list.
	 *
	 * @param newItems	The new items.
	 */
	public final void setItems(final List<T> newItems){
		clear();

		if(newItems != null && !newItems.isEmpty())
			listModel.addAll(newItems);
	}

	/**
	 * Checks if the list contains any items.
	 *
	 * @return	Whether there is at least one item.
	 */
	public boolean hasData(){
		return !isEmpty();
	}

	/**
	 * Makes undoable what changes the items of the list (an item added, removed, moved), so that it counts as a change of the tab that
	 * holds the list.
	 *
	 * @param controller	Where the changes are recorded.
	 */
	public final void registerUndo(final UndoController controller){
		final List<List<T>> last = new ArrayList<>(List.of(getItems()));
		final boolean[] restoring = {false};

		final Consumer<List<T>> restore = items -> {
			restoring[0] = true;
			try{
				listModel.clear();
				listModel.addAll(items);
			}
			finally{
				restoring[0] = false;
				last.set(0, items);
			}
		};

		listModel.addListDataListener(new ListDataListener(){
			@Override
			public void intervalAdded(final ListDataEvent e){
				changed();
			}

			@Override
			public void intervalRemoved(final ListDataEvent e){
				changed();
			}

			@Override
			public void contentsChanged(final ListDataEvent e){
				changed();
			}

			private void changed(){
				if(restoring[0])
					return;

				final List<T> before = last.getFirst();
				final List<T> after = getItems();
				last.set(0, after);
				if(before.equals(after))
					return;

				controller.addEdit(new AbstractUndoableEdit(){
					@Override
					public void undo(){
						super.undo();

						restore.accept(before);
					}

					@Override
					public void redo(){
						super.redo();

						restore.accept(after);
					}
				}, AbstractListPanel.this);
			}
		});
	}

	private void addElement(final T newItem){
		if(!listModel.contains(newItem))
			listModel.addElement(newItem);
	}


	/**
	 * Saves list elements into a target FLEFRecord path when {@code T} is {@code FLEFRecord}.
	 */
	public final void save(final FLEFRecord record, final String path){
		clearRecord(record, path);

		if(listModel.isEmpty())
			return;

		final List<T> items = getItems();
		if(StringUtils.isEmpty(path)){
			for(final T item : items)
				record.addChild((FLEFRecord)item);

			return;
		}

		final int lastDotIndex = path.lastIndexOf('.');
		final String parentPath = (lastDotIndex >= 0? path.substring(0, lastDotIndex): null);
		final String lastChildTag = (lastDotIndex >= 0? path.substring(lastDotIndex + 1): path);

		final FLEFRecord parent = FLEFRecordHelper.getOrCreateTargetNode(record, parentPath);
		for(final T item : items)
			parent.addChildWithTag(lastChildTag, (FLEFRecord)item);
	}

	/**
	 * Clears all tags from the record before saving.
	 *
	 * @param record the FLEF record to clean
	 * @param path   the specific path to remove
	 */
	void clearRecord(final FLEFRecord record, final String path){
		if(StringUtils.isNotEmpty(path))
			FLEFRecordHelper.removeChildren(record, path);
	}


	private class ItemCellRenderer extends DefaultListCellRenderer{
		@Override
		public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
				final boolean isSelected, final boolean cellHasFocus){
			final JLabel label = (JLabel)super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
			label.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));

			if(value != null){
				@SuppressWarnings("unchecked")
				final T item = (T)value;
				label.setText(getRichDisplayText(item));
				label.setIcon(getItemIcon(item));
			}
			else{
				label.setText(GUIHelper.EMPTY_TEXT);
				label.setIcon(null);
			}

			return label;
		}
	}

	/**
	 * Returns the icon for the list item. By default, no icon is shown.
	 * Subclasses can override this to display status icons (e.g., conclusions).
	 */
	protected Icon getItemIcon(final T item){
		return null;
	}

	/**
	 * Returns the display string for an item.
	 * Subclasses can override this to return HTML (e.g., for badges or strikethrough).
	 *
	 * @param item	The item.
	 * @return	The display string.
	 */
	protected String getRichDisplayText(final T item){
		return getDisplayText(item);
	}

}

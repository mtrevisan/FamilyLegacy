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
package io.github.mtrevisan.familylegacy.ui.components.projections.actions;

import javax.swing.JTable;
import javax.swing.RowSorter;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


/**
 * A table whose automatically created sorter is a {@link CyclingRowSorter}: the header click cycles through "not sorted",
 * "ascending" and "descending", and the text is collated with the language of the interface.
 * <p>
 * Use {@code setAutoCreateRowSorter(true)} as usual; a sorter that is set explicitly should be a {@link CyclingRowSorter} too.
 */
public class SortableTable extends JTable{

	/** The columns that keep their width when the table is resized (the user can still drag them). */
	private final Set<TableColumn> keptColumns = new HashSet<>();


	public SortableTable(){
		super();
	}

	public SortableTable(final TableModel model){
		super(model);
	}


	/**
	 * Makes the column keep its width when the table is resized or another column is dragged (the small numbers, that do not need more
	 * room); the user can still resize it by dragging its own border.
	 *
	 * @param column	The column.
	 */
	public void keepWidth(final TableColumn column){
		keptColumns.add(column);
	}

	@Override
	public void doLayout(){
		//the layout that follows the drag of a border is the user's choice: leave it alone
		if(keptColumns.isEmpty() || (tableHeader != null && tableHeader.getResizingColumn() != null)){
			super.doLayout();
			return;
		}

		final List<TableColumn> locked = new ArrayList<>(keptColumns.size());
		final List<int[]> limits = new ArrayList<>(keptColumns.size());
		for(final TableColumn column : keptColumns)
			if(column.getResizable()){
				locked.add(column);
				limits.add(new int[]{column.getMinWidth(), column.getMaxWidth()});
				column.setMinWidth(column.getWidth());
				column.setMaxWidth(column.getWidth());
			}
		try{
			super.doLayout();
		}
		finally{
			for(int i = 0; i < locked.size(); i ++){
				locked.get(i).setMinWidth(limits.get(i)[0]);
				locked.get(i).setMaxWidth(limits.get(i)[1]);
			}
		}
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public void setRowSorter(final RowSorter<? extends TableModel> sorter){
		if(sorter != null && sorter.getClass() == TableRowSorter.class)
			super.setRowSorter(new CyclingRowSorter(sorter.getModel()));
		else
			super.setRowSorter(sorter);
	}

}

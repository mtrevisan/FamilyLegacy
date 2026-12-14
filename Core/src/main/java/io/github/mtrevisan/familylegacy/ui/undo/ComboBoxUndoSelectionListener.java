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
package io.github.mtrevisan.familylegacy.ui.undo;

import javax.swing.ComboBoxModel;
import javax.swing.JComboBox;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Objects;


public class ComboBoxUndoSelectionListener implements ActionListener{

	private final JComboBox<?> comboBox;
	private final UndoController undoController;
	private Object lastValidValue;
	private boolean isExecuting;


	public ComboBoxUndoSelectionListener(final JComboBox<?> comboBox, final UndoController undoController){
		this.comboBox = comboBox;
		this.undoController = undoController;
		this.lastValidValue = comboBox.getSelectedItem();
	}


	@Override
	public void actionPerformed(final ActionEvent e){
		if(isExecuting){
			return;
		}

		final Object currentValue = comboBox.getSelectedItem();

		//no selection while the combo is being filled again is not a change; choosing the empty element of an optional combo (a null
		//element of its model) is, and it can be undone
		if(currentValue == null && !hasEmptyElement()){
			return;
		}

		//choosing a value in a combo that had none is a change too (undoing it empties the combo)
		if(!Objects.equals(lastValidValue, currentValue)){
			final Object oldVal = lastValidValue;
			final Object newVal = currentValue;

			undoController.addEdit(new DirectComboEdit(this, oldVal, newVal), comboBox);
			this.lastValidValue = currentValue;
		}
	}

	/** @return	Whether the model of the combo has a null element, the empty choice of an optional combo. */
	private boolean hasEmptyElement(){
		final ComboBoxModel<?> model = comboBox.getModel();
		for(int i = 0, size = model.getSize(); i < size; i ++)
			if(model.getElementAt(i) == null)
				return true;
		return false;
	}

	public void applyUndoRedo(final Object targetValue){
		this.isExecuting = true;
		try{
			this.lastValidValue = targetValue;
			this.comboBox.setSelectedItem(targetValue);
		}
		finally{
			this.isExecuting = false;
		}
	}

}

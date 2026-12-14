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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;


/** Choosing the empty element of an optional combo is a change that can be undone. */
class ComboBoxUndoSelectionListenerTest{

	private static JComboBox<String> optionalCombo(){
		final DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
		model.addElement(null);
		model.addElement("a");
		model.addElement("b");
		final JComboBox<String> combo = new JComboBox<>(model);
		combo.setSelectedItem("a");
		return combo;
	}

	@Test
	void clearingAnOptionalComboIsUndoable(){
		final JComboBox<String> combo = optionalCombo();
		final UndoController undo = new UndoController();
		combo.addActionListener(new ComboBoxUndoSelectionListener(combo, undo));

		combo.setSelectedIndex(0);

		Assertions.assertNull(combo.getSelectedItem());
		Assertions.assertTrue(undo.canUndo());
		undo.undo();
		Assertions.assertEquals("a", combo.getSelectedItem());
	}

	@Test
	void anEmptiedModelIsNotAChange(){
		final JComboBox<String> combo = optionalCombo();
		final UndoController undo = new UndoController();
		combo.addActionListener(new ComboBoxUndoSelectionListener(combo, undo));

		combo.removeAllItems();

		Assertions.assertFalse(undo.canUndo());
	}

}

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
package io.github.mtrevisan.familylegacy.ui.dialogs;

import io.github.mtrevisan.familylegacy.ui.components.lists.AbstractListPanel;
import io.github.mtrevisan.familylegacy.ui.undo.UndoController;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.text.PlainDocument;
import javax.swing.undo.AbstractUndoableEdit;
import java.awt.Component;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


class ChangedSourcesTest{

	@Test
	void trackedPerSourceAndFollowsUndoRedo(){
		final UndoController controller = new UndoController();
		final int[] notified = {0};
		controller.setChangeListener(() -> notified[0] ++);
		final JPanel a = new JPanel();
		final JPanel b = new JPanel();

		assertTrue(controller.changedSources().isEmpty());

		controller.addEdit(new AbstractUndoableEdit(), a);
		controller.addEdit(new AbstractUndoableEdit(), b);
		assertEquals(Set.<Component>of(a, b), controller.changedSources());

		controller.undo();
		assertEquals(Set.<Component>of(a), controller.changedSources());

		controller.redo();
		assertEquals(Set.<Component>of(a, b), controller.changedSources());

		controller.discardAllEdits();
		assertTrue(controller.changedSources().isEmpty());
		assertEquals(5, notified[0]);
	}

	@Test
	void editsWithoutSourceAreNotAttributed(){
		final UndoController controller = new UndoController();
		controller.addEdit(new AbstractUndoableEdit());

		assertTrue(controller.canUndo());
		assertTrue(controller.changedSources().isEmpty());
	}

	@Test
	void typingIsFullyUndone() throws Exception{
		final UndoController controller = new UndoController();
		final JPanel field = new JPanel();
		final PlainDocument document = new PlainDocument();
		document.addUndoableEditListener(e -> controller.addEdit(e.getEdit(), field));

		document.insertString(0, "a", null);
		document.insertString(1, "b", null);
		assertEquals(Set.<Component>of(field), controller.changedSources());

		while(controller.canUndo())
			controller.undo();
		assertEquals("", document.getText(0, document.getLength()));
		assertTrue(controller.changedSources().isEmpty());
	}

	@Test
	void listChangesAreTrackedAndUndone(){
		final AbstractListPanel<String> panel = new AbstractListPanel<>(null, null){
			@Override
			protected String getDisplayText(final String item){
				return item;
			}

			@Override
			protected String showCreateNewDialog(){
				return null;
			}

			@Override
			protected String showAddDialog(){
				return null;
			}

			@Override
			protected String showEditDialog(final String record){
				return null;
			}
		};
		final UndoController controller = new UndoController();
		panel.setItems(List.of("a"));
		panel.registerUndo(controller);
		assertTrue(controller.changedSources().isEmpty());

		panel.addItemDirectly("b");
		assertEquals(Set.<Component>of(panel), controller.changedSources());
		assertEquals(List.of("a", "b"), panel.getItems());

		controller.undo();
		assertEquals(List.of("a"), panel.getItems());
		assertTrue(controller.changedSources().isEmpty());

		controller.redo();
		assertEquals(List.of("a", "b"), panel.getItems());
	}

}

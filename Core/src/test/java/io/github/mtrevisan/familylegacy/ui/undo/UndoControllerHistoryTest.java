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

import javax.swing.JPanel;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotUndoException;


/** A tab stays marked as changed even when its edits are older than the history, and a broken edit does not lose the others. */
class UndoControllerHistoryTest{

	@Test
	void oldEditsKeepTheirSourceChanged(){
		final UndoController controller = new UndoController();
		final JPanel first = new JPanel();
		final JPanel second = new JPanel();
		controller.addEdit(new AbstractUndoableEdit(), first);
		for(int i = 0; i < 2_000; i ++)
			controller.addEdit(new AbstractUndoableEdit(){
				@Override
				public boolean addEdit(final javax.swing.undo.UndoableEdit anEdit){
					return false;
				}
			}, second);

		Assertions.assertTrue(controller.changedSources().contains(first));
		Assertions.assertTrue(controller.changedSources().contains(second));

		controller.discardAllEdits();

		Assertions.assertTrue(controller.changedSources().isEmpty());
	}

	@Test
	void brokenEditIsSkippedAndTheHistoryKept(){
		final UndoController controller = new UndoController();
		final int[] undone = {0};
		controller.addEdit(new AbstractUndoableEdit(){
			@Override
			public void undo(){
				super.undo();
				undone[0] ++;
			}

			@Override
			public boolean addEdit(final javax.swing.undo.UndoableEdit anEdit){
				return false;
			}
		});
		controller.addEdit(new AbstractUndoableEdit(){
			@Override
			public void undo(){
				throw new CannotUndoException();
			}

			@Override
			public boolean addEdit(final javax.swing.undo.UndoableEdit anEdit){
				return false;
			}
		});

		controller.undo();
		controller.undo();

		Assertions.assertEquals(1, undone[0]);
	}

	/** An edit that cannot be undone is counted as undone: the stack and what it says (can undo, can redo) agree, and nothing is thrown. */
	@Test
	void brokenEditLeavesTheStackConsistent(){
		final UndoController controller = new UndoController();
		controller.addEdit(new AbstractUndoableEdit(){
			@Override
			public void undo(){
				throw new CannotUndoException();
			}

			@Override
			public boolean addEdit(final javax.swing.undo.UndoableEdit anEdit){
				return false;
			}
		});

		Assertions.assertTrue(controller.canUndo());

		controller.undo();

		Assertions.assertFalse(controller.canUndo());
		Assertions.assertTrue(controller.canRedo());
		Assertions.assertDoesNotThrow(controller::redo);
		Assertions.assertTrue(controller.canUndo());
		Assertions.assertFalse(controller.canRedo());
	}

}

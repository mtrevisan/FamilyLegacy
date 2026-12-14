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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.handlers.NoteHandler;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.lang.reflect.Method;


/** What the list shows while its editor is open: the items added or removed are not in the record until it is saved. */
class EntityListPanelReloadTest{

	private static FLEFRecord note(final String text){
		return FLEFRecord.createChildWithTag(NoteReader.TAG_NOTE)
			.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, text));
	}

	@Test
	void anItemAddedAndNotSavedYetSurvivesTheRefreshAfterAnEdit() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The panels need a display");
		final FLEFModel model = new FLEFModel();
		final FLEFRecord individual = FLEFRecord.createMainRecord("I1", IndividualReader.TYPE)
			.addChild(note("first"));
		model.addRecord(individual);

		final int[] sizes = new int[2];
		SwingUtilities.invokeAndWait(() -> {
			try{
				final EntityListPanel notes = EntityListPanel.createForStructure(NoteReader.TAG_NOTE, null, "Notes", model, NoteHandler.class);
				notes.load(individual);
				notes.addItemDirectly(note("second"));
				sizes[0] = notes.getItems().size();

				//what the list does after an item was edited in its own dialog
				final Method refresh = EntityListPanel.class.getDeclaredMethod("refreshAfterEdit");
				refresh.setAccessible(true);
				refresh.invoke(notes);
				sizes[1] = notes.getItems().size();
			}
			catch(final Exception e){
				throw new RuntimeException(e);
			}
		});

		Assertions.assertEquals(2, sizes[0]);
		Assertions.assertEquals(2, sizes[1], "the item that is not saved yet is still in the list");
	}

}

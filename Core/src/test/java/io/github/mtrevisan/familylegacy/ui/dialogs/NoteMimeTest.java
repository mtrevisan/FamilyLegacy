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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.dialogs.structures.NoteStructureDialog;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;


/** The media type of a note: a note written here is Markdown, and it is written as a media type (not as a code), also for the files made before. */
class NoteMimeTest{

	private static void collect(final Container container, final List<BoundComboBox<?>> found){
		for(final Component component : container.getComponents()){
			if(component instanceof BoundComboBox<?> combo)
				found.add(combo);
			if(component instanceof Container child)
				collect(child, found);
		}
	}

	/** @return	what the MIME type combo of a dialog for the note shows ({@code null} for a new note). */
	private static String shownMime(final FLEFRecord note) throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = DialogsEscapeTest.convert();
		final String[] shown = new String[1];
		SwingUtilities.invokeAndWait(() -> {
			final NoteStructureDialog dialog = (note == null? NoteStructureDialog.createNew(null, model):
				NoteStructureDialog.createEdit(null, model, note));
			try{
				final List<BoundComboBox<?>> combos = new ArrayList<>();
				collect(dialog, combos);
				shown[0] = combos.stream()
					.filter(combo -> NoteReader.TAG_MIME.equals(combo.getPath()))
					.findFirst()
					.orElseThrow()
					.getText();
			}
			finally{
				dialog.dispose();
			}
		});
		return shown[0];
	}

	private static FLEFRecord note(final String mime){
		final FLEFRecord note = FLEFRecord.createEmpty()
			.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, "text"));
		if(mime != null)
			note.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_MIME, mime));
		return note;
	}


	@Test
	void aNewNoteIsMarkdown() throws Exception{
		Assertions.assertEquals("text/markdown", shownMime(null));
	}

	@Test
	void aNoteKeepsItsMediaType() throws Exception{
		Assertions.assertEquals("text/html", shownMime(note("text/html")));
		Assertions.assertEquals("text/markdown", shownMime(note("text/markdown")));
	}

	@Test
	void aNoteMadeBeforeWithTheCodeOpensWithTheMediaType() throws Exception{
		Assertions.assertEquals("text/markdown", shownMime(note("text_markdown")));
		Assertions.assertEquals("text/plain", shownMime(note("text_plain")));
		Assertions.assertEquals("text/html", shownMime(note("text_html")));
	}

	@Test
	void aNoteWithNoMediaTypeIsPlainText() throws Exception{
		//(the default of the protocol: the combo says it, and it does not make the note Markdown for the reports)
		Assertions.assertEquals("text/plain", shownMime(note(null)));
	}

	@Test
	void aMediaTypeThatIsNotOneOfTheThreeIsTheOneItMeans() throws Exception{
		Assertions.assertEquals("text/plain", shownMime(note("text/rtf")));
		Assertions.assertEquals("text/html", shownMime(note("application/xhtml+xml")));
		Assertions.assertEquals("text/markdown", shownMime(note("text/x-markdown")));
	}

	@Test
	void theComboHasTheThreeMediaTypesAndNoEmptyChoice() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = DialogsEscapeTest.convert();
		final List<String> items = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> {
			final NoteStructureDialog dialog = NoteStructureDialog.createNew(null, model);
			try{
				final List<BoundComboBox<?>> combos = new ArrayList<>();
				collect(dialog, combos);
				final BoundComboBox<?> combo = combos.stream()
					.filter(candidate -> NoteReader.TAG_MIME.equals(candidate.getPath()))
					.findFirst()
					.orElseThrow();
				for(int i = 0; i < combo.getItemCount(); i ++)
					items.add(String.valueOf(combo.getItemAt(i)));
				Assertions.assertFalse(combo.isEditable());
			}
			finally{
				dialog.dispose();
			}
		});
		Assertions.assertEquals(List.of("text/plain", "text/markdown", "text/html"), items);
	}

}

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
package io.github.mtrevisan.familylegacy.ui.components.projections.dossier;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;


/** A simple row of the dossier is edited beside the view: a click opens its editor, Enter saves, Esc discards. */
class DossierInlineEditTest{

	private static FLEFRecord person(){
		return FLEFRecord.createMainRecord("I1", IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", "Carla"))))
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NOTE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, "Lived in Padua"))
				.addChild(FLEFRecord.createChildWithTag(NoteReader.TAG_AUDIT)))
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_AUDIT));
	}

	private static <T extends Component> void collect(final Component component, final Class<T> type, final List<T> found){
		if(type.isInstance(component))
			found.add(type.cast(component));
		if(component instanceof Container container)
			for(final Component child : container.getComponents())
				collect(child, type, found);
	}

	private static JLabel labelWith(final Container panel, final String text){
		final List<JLabel> labels = new ArrayList<>();
		collect(panel, JLabel.class, labels);
		return labels.stream()
			.filter(label -> label.getText() != null && label.getText().contains(text) && label.getCursor().getType() == java.awt.Cursor.HAND_CURSOR)
			.findFirst()
			.orElseThrow(() -> new AssertionError("no label with " + text));
	}

	private static void click(final Component component){
		component.dispatchEvent(new MouseEvent(component, MouseEvent.MOUSE_CLICKED, 0, 0, 1, 1, 1, false, MouseEvent.BUTTON1));
	}

	private static InlineRowEditor editorOf(final Container panel){
		final List<InlineRowEditor> editors = new ArrayList<>();
		collect(panel, InlineRowEditor.class, editors);
		return editors.isEmpty()? null: editors.getFirst();
	}


	@Test
	void aClickOnANamePartEditsItHereAndEnterSavesIt() throws Exception{
		final FLEFModel model = new FLEFModel();
		model.addRecord(person());

		final boolean[] edited = {false};
		SwingUtilities.invokeAndWait(() -> {
			final IndividualDossierPanel panel = new IndividualDossierPanel(model);
			panel.setOnRecordEdited(() -> edited[0] = true);
			panel.setIndividual("I1");

			click(labelWith(panel, "Carla"));
			final InlineRowEditor editor = editorOf(panel);
			Assertions.assertNotNull(editor);
			final List<JTextField> fields = new ArrayList<>();
			collect(editor, JTextField.class, fields);
			Assertions.assertEquals("Carla", fields.getFirst().getText());

			fields.getFirst().setText("Carlotta");
			fields.getFirst().postActionEvent();

			Assertions.assertTrue(edited[0]);
			Assertions.assertNull(editorOf(panel));
			Assertions.assertEquals("Carlotta", FLEFRecordHelper.getChildValue(model.getRecordById("I1"), "name.part.value"));
			Assertions.assertNotNull(labelWith(panel, "Carlotta"));
		});
	}

	@Test
	void escapeDiscardsWhatWasTypedAndPutsTheRowBack() throws Exception{
		final FLEFModel model = new FLEFModel();
		model.addRecord(person());

		SwingUtilities.invokeAndWait(() -> {
			final IndividualDossierPanel panel = new IndividualDossierPanel(model);
			panel.setIndividual("I1");

			click(labelWith(panel, "Carla"));
			final InlineRowEditor editor = editorOf(panel);
			final List<JTextField> fields = new ArrayList<>();
			collect(editor, JTextField.class, fields);
			fields.getFirst().setText("Carlotta");
			editor.getActionMap().get("inline-cancel").actionPerformed(new ActionEvent(editor, ActionEvent.ACTION_PERFORMED, "cancel"));

			Assertions.assertNull(editorOf(panel));
			Assertions.assertEquals("Carla", FLEFRecordHelper.getChildValue(model.getRecordById("I1"), "name.part.value"));
			Assertions.assertNotNull(labelWith(panel, "Carla"));
		});
	}

	@Test
	void theTextOfANoteIsEditedHere() throws Exception{
		final FLEFModel model = new FLEFModel();
		model.addRecord(person());

		SwingUtilities.invokeAndWait(() -> {
			final IndividualDossierPanel panel = new IndividualDossierPanel(model);
			panel.setIndividual("I1");

			click(labelWith(panel, "Lived in Padua"));
			final InlineRowEditor editor = editorOf(panel);
			Assertions.assertNotNull(editor);
			final List<JTextArea> areas = new ArrayList<>();
			collect(editor, JTextArea.class, areas);
			areas.getFirst().setText("Lived in Venice");
			editor.getActionMap();
			areas.getFirst().getActionMap().get("inline-accept").actionPerformed(new ActionEvent(areas.getFirst(), ActionEvent.ACTION_PERFORMED, "accept"));

			Assertions.assertEquals("Lived in Venice", FLEFRecordHelper.getChildValue(model.getRecordById("I1"), "note.text"));
		});
	}

}

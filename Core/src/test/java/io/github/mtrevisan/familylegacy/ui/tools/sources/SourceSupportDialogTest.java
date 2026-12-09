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
package io.github.mtrevisan.familylegacy.ui.tools.sources;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;


/** The source support window: the two lists say what the graph says, the status filter narrows them and a selection shows the other side. */
class SourceSupportDialogTest{

	private static FLEFModel model(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("I1", IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, "S1"))));
		model.addRecord(FLEFRecord.createMainRecord("I2", IndividualReader.TYPE));
		model.addRecord(FLEFRecord.createMainRecord("S1", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_TITLE, "Parish register")));
		model.addRecord(FLEFRecord.createMainRecord("S2", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_TITLE, "Forgotten diary")));
		return model;
	}


	@Test
	void theListsShowTheGraphAndTheFilterAndTheSelectionWork() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		SwingUtilities.invokeAndWait(() -> {
			final SourceSupportDialog dialog = new SourceSupportDialog(null, model());
			Assertions.assertEquals(2, dialog.sourcesTable().getRowCount());
			Assertions.assertEquals(2, dialog.subjectsTable().getRowCount());

			//selecting a source lists what it documents
			Assertions.assertEquals(0, dialog.sourceLinksTable().getRowCount());
			dialog.sourcesTable().setRowSelectionInterval(0, 0);
			Assertions.assertEquals(1, dialog.sourceLinksTable().getRowCount());

			//selecting an individual lists its sources
			dialog.subjectFilter().setSelectedItem("UNSUPPORTED");
			Assertions.assertEquals(1, dialog.subjectsTable().getRowCount());
			Assertions.assertTrue(dialog.subjectsTable().getValueAt(0, 0).toString().contains("I2"));
			dialog.subjectFilter().setSelectedItem("all");
			dialog.subjectsTable().setRowSelectionInterval(0, 0);
			Assertions.assertEquals(1, dialog.subjectLinksTable().getRowCount());

			//only the isolated source
			dialog.sourceFilter().setSelectedItem("ISOLATED");
			Assertions.assertEquals(1, dialog.sourcesTable().getRowCount());
			dialog.dispose();
		});
	}

	@Test
	void itOpensOnAFileWithoutCitations() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		SwingUtilities.invokeAndWait(() -> {
			final SourceSupportDialog dialog = new SourceSupportDialog(null, new FLEFModel());
			Assertions.assertEquals(0, dialog.sourcesTable().getRowCount());
			dialog.dispose();
		});
	}

}

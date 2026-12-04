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
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.SourceRecordDialog;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JList;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;


/** The editor of a source lists its extracts (and only its own ones): they are not to be looked for elsewhere. */
class SourceExtractsListTest{

	private static void lists(final Container container, final List<JList<?>> out){
		for(final Component component : container.getComponents()){
			if(component instanceof JList<?> list)
				out.add(list);
			if(component instanceof Container child)
				lists(child, out);
		}
	}


	@Test
	void theEditorOfASourceListsTheExtractsOfThatSource(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("S1", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Parish register"))));
		model.addRecord(FLEFRecord.createMainRecord("S2", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Land survey"))));
		model.addRecord(FLEFRecord.createMainRecord("X1", ExtractReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, "S1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, "baptised on Sunday")));
		model.addRecord(FLEFRecord.createMainRecord("X2", ExtractReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, "S2"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, "two hectares")));

		final SourceRecordDialog dialog = SourceRecordDialog.createEdit(null, model, model.getRecordById("S1"));
		final List<JList<?>> lists = new ArrayList<>();
		lists(dialog.getContentPane(), lists);

		final List<String> shown = new ArrayList<>();
		for(final JList<?> list : lists)
			for(int i = 0; i < list.getModel().getSize(); i ++)
				if(list.getModel().getElementAt(i) instanceof FLEFRecord record && ExtractReader.TYPE.equalsIgnoreCase(record.getTag()))
					shown.add(record.getId());
		dialog.dispose();

		Assertions.assertEquals(List.of("X1"), shown);
	}

}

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

import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMNode;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMParser;
import io.github.mtrevisan.familylegacy.importer.gedcom.converters.GEDCOMToFLEFConverter;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.AuditReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.IndividualRecordDialog;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JTabbedPane;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;


/**
 * A nested editor closed with OK, with nothing changed, leaves no red dot on the tab of the list it was opened from (and no trace in the
 * record: the editor rewrites the audit of the record it saves).
 */
class NestedEditNoChangeTest{

	private static final String GEDCOM = """
		0 HEAD
		1 CHAR UTF-8
		0 @I1@ INDI
		1 NAME Anna /Rossi/
		1 SEX F
		""";


	private static JTabbedPane tabsOf(final Container container){
		for(final Component component : container.getComponents()){
			if(component instanceof JTabbedPane tabs)
				return tabs;
			if(component instanceof Container child){
				final JTabbedPane found = tabsOf(child);
				if(found != null)
					return found;
			}
		}
		return null;
	}

	private static boolean hasRedDot(final JTabbedPane tabs){
		for(int i = 0; i < tabs.getTabCount(); i ++)
			if(tabs.getIconAt(i) != null)
				return true;
		return false;
	}

	private static FLEFRecord copy(final FLEFRecord record){
		final FLEFRecord copy = FLEFRecord.createEmpty();
		record.deepCopyTo(copy);
		return copy;
	}


	@Test
	void anEditorSavedWithNothingChangedLeavesNoRedDot() throws IOException{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = new GEDCOMToFLEFConverter().convert(new GEDCOMParser().parse(new StringReader(GEDCOM)));
		final FLEFRecord individual = model.getRecordsByType(IndividualReader.TYPE).getFirst();
		final IndividualRecordDialog dialog = IndividualRecordDialog.createEdit(null, model, individual);
		final JTabbedPane tabs = tabsOf(dialog.getContentPane());
		final FLEFRecord name = FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NAME).getFirst();

		final FLEFRecord before = copy(name);
		//(what the editor does when it saves: the audit is written again)
		name.addChild(FLEFRecord.createChildWithTag(AuditReader.TAG_AUDIT)
			.addChild(FLEFRecord.createChildWithTag(AuditReader.TAG_CREATION)
				.addChild(FLEFRecord.createChildWithTagAndValue(AuditReader.TAG_DATE, "2026-12-04T10:00:00Z"))));
		dialog.addNestedEdit(name, before, copy(name), () -> {});

		Assertions.assertFalse(hasRedDot(tabs), "nothing was changed");
		Assertions.assertEquals(before, name, "the record is as it was");
		dialog.dispose();
	}

	@Test
	void anEditorSavedWithAChangeMarksTheTab() throws IOException{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = new GEDCOMToFLEFConverter().convert(new GEDCOMParser().parse(new StringReader(GEDCOM)));
		final FLEFRecord individual = model.getRecordsByType(IndividualReader.TYPE).getFirst();
		final IndividualRecordDialog dialog = IndividualRecordDialog.createEdit(null, model, individual);
		final JTabbedPane tabs = tabsOf(dialog.getContentPane());
		final FLEFRecord name = FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NAME).getFirst();

		final FLEFRecord before = copy(name);
		name.addChild(FLEFRecord.createChildWithTagAndValue("note", "something new"));
		dialog.addNestedEdit(name, before, copy(name), () -> {});

		Assertions.assertTrue(hasRedDot(tabs));
		dialog.dispose();
	}

}

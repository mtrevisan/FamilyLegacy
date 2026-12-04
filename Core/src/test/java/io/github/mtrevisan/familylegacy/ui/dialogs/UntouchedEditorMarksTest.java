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
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.quickentry.DateStructureBuilder;
import io.github.mtrevisan.familylegacy.quickentry.LifeFactUpdater;
import io.github.mtrevisan.familylegacy.quickentry.QuickEntryService;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.EventRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.IndividualRecordDialog;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Dialog;
import java.awt.GraphicsEnvironment;


/** An editor that was opened and not touched shows no red dot on its tabs (the date is written in its field a moment after the load). */
class UntouchedEditorMarksTest{

	@Test
	void openingAnEventLeavesTheTabsUnmarked() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = new FLEFModel();
		final QuickEntryService.Created created = QuickEntryService.createIndividual(model, "Giovanni Rossi", SexType.MALE,
			new QuickEntryService.LifeFact(DateStructureBuilder.fromShorthand("31 JAN 1633", null), QuickEntryService.PlaceRef.named("Padova")),
			QuickEntryService.LifeFact.NONE);
		final FLEFRecord event = LifeFactUpdater.principalEvents(model, created.individualId(), EventReader.ENUM_TYPE_BIRTH).getFirst();

		final IndividualRecordDialog owner = IndividualRecordDialog.createEdit(null, model, model.getRecordById(created.individualId()));
		final EventRecordDialog dialog = EventRecordDialog.createEdit(owner, model, event);
		dialog.setModalityType(Dialog.ModalityType.MODELESS);
		dialog.setVisible(true);
		try{
			//the texts of the structure fields are written after a timer: wait for it, and for the timer that marks the tabs
			Thread.sleep(1000);
			SwingUtilities.invokeAndWait(() -> {});

			for(int i = 0, count = dialog.tabbedPane.getTabCount(); i < count; i ++)
				Assertions.assertNull(dialog.tabbedPane.getIconAt(i), "tab " + i + " is marked");
		}
		finally{
			dialog.dispose();
			owner.dispose();
		}
	}

}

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
package io.github.mtrevisan.familylegacy.ui.components.quickentry;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.quickentry.DateStructureBuilder;
import io.github.mtrevisan.familylegacy.quickentry.LifeFactUpdater;
import io.github.mtrevisan.familylegacy.quickentry.QuickEntryService;
import io.github.mtrevisan.familylegacy.quickentry.SourceQuickEntry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;


/** One citation on several records: the source and the locator once, the records ticked. */
class CiteOnSeveralDialogTest{

	private FLEFModel model;
	private FLEFRecord birth;
	private FLEFRecord death;
	private String sourceId;
	private CiteOnSeveralDialog dialog;
	private List<String> reported;


	@BeforeEach
	void setUp(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		model = new FLEFModel();
		final QuickEntryService.Created created = QuickEntryService.createIndividual(model, "Giovanni Rossi", SexType.MALE,
			new QuickEntryService.LifeFact(DateStructureBuilder.fromShorthand("1850", null), QuickEntryService.PlaceRef.NONE),
			new QuickEntryService.LifeFact(DateStructureBuilder.fromShorthand("1920", null), QuickEntryService.PlaceRef.NONE));
		birth = LifeFactUpdater.principalEvents(model, created.individualId(), EventReader.ENUM_TYPE_BIRTH).getFirst();
		death = LifeFactUpdater.principalEvents(model, created.individualId(), EventReader.ENUM_TYPE_DEATH).getFirst();
		sourceId = SourceQuickEntry.createSource(model, "Parish register", null).sourceId();

		dialog = new CiteOnSeveralDialog(null, model, List.of(new CiteOnSeveralDialog.Candidate(birth, "Birth"),
			new CiteOnSeveralDialog.Candidate(death, "Death")), Set.of(birth));
		reported = new ArrayList<>();
		dialog.setReporter((parent, message) -> reported.add(message));
	}


	private static List<FLEFRecord> citationsOf(final FLEFRecord record){
		return FLEFRecordHelper.findChildren(record, SourceCitationReader.TAG_SOURCE);
	}


	@Test
	void onlyTheTickedRecordsGetTheCitation(){
		dialog.setSourceText("Parish register");
		dialog.setAsker((parent, message, title, options) -> 0);
		dialog.setLocatorText(" f. 12 ");

		dialog.onOk();

		Assertions.assertEquals(1, citationsOf(birth).size());
		Assertions.assertEquals(sourceId, FLEFRecordHelper.getChildValue(citationsOf(birth).getFirst(), SourceCitationReader.TAG_SOURCE));
		Assertions.assertEquals("f. 12", FLEFRecordHelper.getChildValue(citationsOf(birth).getFirst(), SourceCitationReader.TAG_LOCATOR));
		Assertions.assertTrue(citationsOf(death).isEmpty());
		Assertions.assertEquals(1, dialog.applied().changed().size());
	}

	@Test
	void everyRecordTickedGetsIt(){
		dialog.setTicked(1, true);
		dialog.setSourceText("Parish register");
		dialog.setAsker((parent, message, title, options) -> 0);

		dialog.onOk();

		Assertions.assertEquals(1, citationsOf(birth).size());
		Assertions.assertEquals(1, citationsOf(death).size());
	}

	@Test
	void aNewTitleMakesTheSource(){
		dialog.setSourceText("Another register");

		dialog.onOk();

		final int sources = model.getRecordsByType("SOURCE").size();
		Assertions.assertEquals(2, sources);
		Assertions.assertEquals(1, citationsOf(birth).size());
	}

	@Test
	void withoutASourceOrARecordTheUserIsToldAndNothingIsDone(){
		dialog.onOk();
		dialog.setSourceText("Parish register");
		dialog.setTicked(0, false);
		dialog.onOk();

		Assertions.assertEquals(2, reported.size());
		Assertions.assertNull(dialog.applied());
		Assertions.assertTrue(citationsOf(birth).isEmpty());
	}

	@Test
	void ifTheUserDoesNotDecideWhichSourceNothingIsDone(){
		dialog.setSourceText("Parish register");
		dialog.setAsker((parent, message, title, options) -> -1);

		dialog.onOk();

		Assertions.assertNull(dialog.applied());
		Assertions.assertTrue(citationsOf(birth).isEmpty());
	}

}

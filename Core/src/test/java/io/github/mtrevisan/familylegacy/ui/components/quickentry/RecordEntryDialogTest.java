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
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.quickentry.FamilyQuickEntry;
import io.github.mtrevisan.familylegacy.quickentry.FullNameParser;
import io.github.mtrevisan.familylegacy.quickentry.IndividualLookup;
import io.github.mtrevisan.familylegacy.quickentry.RecordEntry;
import io.github.mtrevisan.familylegacy.quickentry.RecordTemplate;
import io.github.mtrevisan.familylegacy.quickentry.RecordTemplates;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;


/** The form of a record of a register: what is typed is handed to the committer, and the series goes on with the next record. */
class RecordEntryDialogTest{

	private FLEFModel model;
	private List<String> reported;
	private List<RecordEntry.Input> inputs;
	private RecordTemplate birth;


	@BeforeEach
	void setUp(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		model = new FLEFModel();
		reported = new ArrayList<>();
		inputs = new ArrayList<>();
		birth = RecordTemplates.builtIn().getFirst();
	}


	/** A form whose committer writes the record, as the tool does. */
	private RecordEntryDialog open(){
		final RecordEntryDialog dialog = new RecordEntryDialog(null, model, input -> {
			inputs.add(input);
			final RecordEntry.Created created = RecordEntry.create(model, input);
			return (created != null? new RecordEntryDialog.Entered(created.sourceId(), "done", created.people()): null);
		}, RecordTemplates.builtIn());
		dialog.kindCombo().setSelectedItem(birth);
		dialog.setReporter((parent, message) -> reported.add(message));
		dialog.setAsker((parent, message, title, options) -> 0);
		dialog.setSeries(false);
		return dialog;
	}


	@Test
	void aBirthTypedIsWrittenWithItsSourceAndItsPeople(){
		final RecordEntryDialog dialog = open();
		dialog.eventRow().type("12 March 1841", "Padova");
		dialog.typeSource("Civil register of Padova, births", "Page: 45, Entry: 12", "Giovanni, son of Pietro");
		final RecordPersonRow child = dialog.rowsOf("child").getFirst();
		child.setFullName("Giovanni Rossi");
		child.fatherRow().setFullName("Pietro Rossi");
		child.fatherRow().setOccupation("farmer");
		child.fatherRow().setAge("30");
		dialog.rowsOf("informant").getFirst().setFullName("Luigi Verdi");

		dialog.onOk();

		Assertions.assertTrue(reported.isEmpty(), reported.toString());
		Assertions.assertEquals(1, inputs.size());
		final RecordEntry.Input input = inputs.getFirst();
		Assertions.assertEquals("birth", input.template().eventType());
		Assertions.assertEquals("Page: 45, Entry: 12", input.locator());
		Assertions.assertEquals("Civil register of Padova, births", input.source().newName());
		Assertions.assertEquals(2, input.participants().size());
		Assertions.assertEquals("principal", input.participants().get(0).role());
		Assertions.assertEquals("informant", input.participants().get(1).role());
		//the age of the father counts from the year of the record
		final RecordEntry.PersonEntry father = input.participants().getFirst().father();
		Assertions.assertEquals("farmer", father.occupation());
		Assertions.assertNotNull(father.person().birth().date());
		Assertions.assertNull(input.participants().getFirst().mother());

		Assertions.assertEquals(1, model.getRecordsByType(SourceReader.TYPE).size());
		Assertions.assertEquals(3, model.getRecordsByType(IndividualReader.TYPE).size());
		//the age of the father is his birth, about thirty years earlier, besides the birth of the child
		Assertions.assertEquals(2, model.getRecordsByType(EventReader.TYPE).size());
		Assertions.assertTrue(model.getRecordsByType(EventReader.TYPE).stream()
			.anyMatch(event -> "birth".equals(FLEFRecordHelper.getChildValue(event, EventReader.TAG_TYPE))));
	}

	@Test
	void theFormTellsHowAFullNameIsSplit(){
		final RecordEntryDialog dialog = open();
		final RecordPersonRow child = dialog.rowsOf("child").getFirst();
		Assertions.assertNull(child.namePreviewText());

		child.setFullName("Giovanni Rossi");
		Assertions.assertNotNull(child.namePreviewText());
		Assertions.assertTrue(child.namePreviewText().contains("Rossi"));

		child.setFullName("");
		Assertions.assertNull(child.namePreviewText());
	}

	@Test
	void aLocatorWithoutASourceIsNotWritten(){
		final RecordEntryDialog dialog = open();
		dialog.typeSource("", "Entry: 1", "");
		dialog.rowsOf("child").getFirst().setFullName("Anna Rossi");

		dialog.onOk();

		Assertions.assertEquals(1, reported.size());
		Assertions.assertTrue(inputs.isEmpty());
		Assertions.assertEquals(0, model.getRecordCount());
	}

	@Test
	void anEmptyFormIsToldNotWritten(){
		final RecordEntryDialog dialog = open();

		dialog.onOk();

		Assertions.assertEquals(1, reported.size());
		Assertions.assertEquals(0, model.getRecordCount());
	}

	@Test
	void theSeriesGoesOnWithTheSameSourceAndTheLocatorOneStepOn(){
		final RecordEntryDialog dialog = open();
		dialog.setSeries(true);
		dialog.eventRow().type("12 March 1841", "Padova");
		dialog.typeSource("Register", "Entry: 12", "first");
		dialog.rowsOf("child").getFirst().setFullName("Giovanni Rossi");

		dialog.onOk();

		Assertions.assertEquals("Entry: 13", dialog.locatorText());
		Assertions.assertEquals("Register", dialog.sourceText());
		Assertions.assertEquals("", dialog.transcriptText());
		Assertions.assertEquals("done", dialog.statusText());
		//the people are empty again
		Assertions.assertTrue(dialog.rowsOf("child").getFirst().isEmpty());

		//the second record cites the source of the first, it does not make another
		dialog.eventRow().type("14 March 1841", "Padova");
		dialog.rowsOf("child").getFirst().setFullName("Anna Verdi");
		dialog.onOk();

		Assertions.assertEquals(2, inputs.size());
		Assertions.assertNotNull(inputs.get(1).source().existingId());
		Assertions.assertEquals("Entry: 13", inputs.get(1).locator());
		Assertions.assertEquals(1, model.getRecordsByType(SourceReader.TYPE).size());
		Assertions.assertEquals("Entry: 14", dialog.locatorText());
	}

	private String idOf(final String name){
		final List<FLEFRecord> found = IndividualLookup.find(model, FullNameParser.parse(name), 5);
		Assertions.assertEquals(1, found.size());
		return found.getFirst().getId();
	}

	@Test
	void aPersonOfTheSeriesIsRememberedAndNotAskedAgain(){
		final RecordEntryDialog dialog = open();
		final List<List<String>> asked = new ArrayList<>();
		dialog.setAsker((parent, message, title, options) -> {
			asked.add(options);
			return 0;
		});
		dialog.setSeries(true);
		dialog.eventRow().type("1841", "");
		dialog.rowsOf("child").getFirst().setFullName("Giovanni Rossi");
		dialog.rowsOf("child").getFirst().fatherRow().setFullName("Pietro Rossi");
		dialog.onOk();
		Assertions.assertTrue(asked.isEmpty());
		final String father = idOf("Pietro Rossi");

		//the next record of the series names the same father: it is the same man, nobody asks
		dialog.eventRow().type("1843", "");
		final RecordPersonRow child = dialog.rowsOf("child").getFirst();
		child.setFullName("Carlo Rossi");
		child.fatherRow().setFullName("pietro ROSSI");
		dialog.onOk();

		Assertions.assertTrue(asked.isEmpty());
		Assertions.assertTrue(child.fatherRow().isRemembered());
		Assertions.assertEquals(father, inputs.get(1).participants().getFirst().father().person().existingId());
		Assertions.assertEquals(3, model.getRecordsByType(IndividualReader.TYPE).size());
	}

	@Test
	void aNoAnswerIsRememberedToo(){
		FamilyQuickEntry.create(model, new FamilyQuickEntry.Input(
			new FamilyQuickEntry.Person(null, FullNameParser.parse("Pietro Rossi"), SexType.MALE, null), null, null, null, null, List.of()));
		final RecordEntryDialog dialog = open();
		final List<List<String>> asked = new ArrayList<>();
		dialog.setAsker((parent, message, title, options) -> {
			asked.add(options);
			//not the one of the file: a new person
			return options.size() - 1;
		});
		dialog.setSeries(true);
		dialog.eventRow().type("1841", "");
		dialog.rowsOf("child").getFirst().setFullName("Giovanni Rossi");
		dialog.rowsOf("child").getFirst().fatherRow().setFullName("Pietro Rossi");
		dialog.onOk();
		Assertions.assertEquals(1, asked.size());
		Assertions.assertEquals(3, model.getRecordsByType(IndividualReader.TYPE).size());

		//the second record has the man that was just created, and the file has two Pietro Rossi: the series knows which
		dialog.eventRow().type("1843", "");
		final RecordPersonRow child = dialog.rowsOf("child").getFirst();
		child.setFullName("Carlo Rossi");
		child.fatherRow().setFullName("Pietro Rossi");
		dialog.onOk();

		Assertions.assertEquals(1, asked.size());
		Assertions.assertNotNull(inputs.get(1).participants().getFirst().father().person().existingId());
		Assertions.assertEquals(4, model.getRecordsByType(IndividualReader.TYPE).size());
	}

	@Test
	void theUserCanForgetThePeopleMet(){
		final RecordEntryDialog dialog = open();
		final List<List<String>> asked = new ArrayList<>();
		dialog.setAsker((parent, message, title, options) -> {
			asked.add(options);
			return 0;
		});
		dialog.setSeries(true);
		dialog.eventRow().type("1841", "");
		dialog.rowsOf("child").getFirst().setFullName("Giovanni Rossi");
		dialog.rowsOf("child").getFirst().fatherRow().setFullName("Pietro Rossi");
		dialog.onOk();

		dialog.forgetPeople();
		dialog.eventRow().type("1843", "");
		dialog.rowsOf("child").getFirst().setFullName("Carlo Rossi");
		dialog.rowsOf("child").getFirst().fatherRow().setFullName("Pietro Rossi");
		dialog.onOk();

		//without the memory the file is asked, as always
		Assertions.assertEquals(1, asked.size());
	}

	@Test
	void aHouseholdStartsWithTheHeadKeepsTheDateAndRelatesEveryone(){
		final RecordEntryDialog dialog = open();
		dialog.kindCombo().setSelectedItem(RecordTemplates.builtIn().getLast());
		dialog.setSeries(true);
		dialog.eventRow().type("2 April 1851", "Padova");
		dialog.typeSource("Census of 1851", "Folio: 3", "");
		final List<RecordPersonRow> members = dialog.rowsOf("member");
		Assertions.assertEquals("Head", members.getFirst().relation());
		members.get(0).setFullName("Pietro Rossi");
		members.get(1).setFullName("Maria Bianchi");
		members.get(1).setRelation("wife");
		members.get(2).setFullName("Luigi Rossi");
		members.get(2).setRelation("son");
		members.get(2).setAge("8");

		dialog.onOk();

		Assertions.assertTrue(reported.isEmpty(), reported.toString());
		final RecordEntry.Input input = inputs.getFirst();
		Assertions.assertEquals("census", input.template().eventType());
		Assertions.assertEquals(3, input.participants().size());
		Assertions.assertEquals("wife", input.participants().get(1).relation());
		Assertions.assertEquals(3, model.getRecordsByType(IndividualReader.TYPE).size());
		//the next household is of the same census: the day stays, the locator moves, the head is there again
		Assertions.assertEquals("Folio: 4", dialog.locatorText());
		Assertions.assertFalse(dialog.eventRow().dateText().isBlank());
		Assertions.assertEquals("Head", dialog.rowsOf("member").getFirst().relation());
		Assertions.assertTrue(dialog.rowsOf("member").getFirst().isEmpty());
	}

	@Test
	void aPersonOfTheFileThatTheUserSaysIsTheSameIsLinkedNotCreatedAgain(){
		final FamilyQuickEntry.Created father = FamilyQuickEntry.create(model, new FamilyQuickEntry.Input(
			new FamilyQuickEntry.Person(null, FullNameParser.parse("Pietro Rossi"), SexType.MALE, null), null, null, null, null, List.of()));
		final RecordEntryDialog dialog = open();
		final List<List<String>> asked = new ArrayList<>();
		dialog.setAsker((parent, message, title, options) -> {
			asked.add(options);
			//the first option is the person of the file
			return 0;
		});
		dialog.eventRow().type("1841", "");
		final RecordPersonRow child = dialog.rowsOf("child").getFirst();
		child.setFullName("Giovanni Rossi");
		child.fatherRow().setFullName("pietro  ROSSI");

		dialog.onOk();

		Assertions.assertEquals(1, asked.size());
		Assertions.assertEquals(2, asked.getFirst().size());
		Assertions.assertEquals(father.firstId(), inputs.getFirst().participants().getFirst().father().person().existingId());
		Assertions.assertEquals(2, model.getRecordsByType(IndividualReader.TYPE).size());

		//the user says it is somebody else: a new person is created
		final RecordEntryDialog other = open();
		other.setAsker((parent, message, title, options) -> options.size() - 1);
		other.eventRow().type("1842", "");
		other.rowsOf("child").getFirst().setFullName("Carlo Rossi");
		other.rowsOf("child").getFirst().fatherRow().setFullName("Pietro Rossi");
		other.onOk();

		Assertions.assertNull(inputs.get(1).participants().getFirst().father().person().existingId());
		Assertions.assertEquals(4, model.getRecordsByType(IndividualReader.TYPE).size());
	}

}

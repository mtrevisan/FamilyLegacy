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
package io.github.mtrevisan.familylegacy.dossier;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.quickentry.LifeFactUpdater;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


/** What of a dossier row is edited beside the view: which rows, what the change does, and that it can be undone. */
class InlineEditsTest{

	private FLEFModel model;
	private FLEFRecord individual;
	private FLEFRecord name;
	private FLEFRecord givenPart;
	private FLEFRecord note;
	private FLEFRecord sex;
	private FLEFRecord event;


	@BeforeEach
	void setUp(){
		model = new FLEFModel();

		givenPart = FLEFRecord.createChildWithTag(NameReader.TAG_PART)
			.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_PART_TYPE, "given"))
			.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_PART_VALUE, "Maria"));
		name = FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
			.addChild(givenPart)
			.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
				.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_PART_TYPE, "family"))
				.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_PART_VALUE, "Rossi")));
		note = FLEFRecord.createChildWithTag(NoteReader.TAG_NOTE)
			.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, "Born at home"))
			.addChild(FLEFRecord.createChildWithTag(NoteReader.TAG_AUDIT));
		individual = FLEFRecord.createMainRecord("I1", IndividualReader.TYPE)
			.addChild(name)
			.addChild(note)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_AUDIT));
		model.addRecord(individual);

		sex = FLEFRecord.createMainRecord("IA1", IndividualAttributeReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_INDIVIDUAL, "I1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_TYPE, IndividualAttributeReader.ENUM_TYPE_SEX))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_VALUE, "female"));
		model.addRecord(sex);

		event = FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, EventReader.ENUM_TYPE_BIRTH));
		model.addRecord(event);
		model.addRecord(FLEFRecord.createMainRecord("EP1", EventParticipationReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, "E1"))
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, "I1"))));
	}


	@Test
	void theRowsThatAreEditedInPlaceAreTheSimpleOnes(){
		final IndividualDossier dossier = new IndividualDossierService(model).build("I1");

		final DossierEntry namePart = dossier.entriesOf(DossierSectionType.IDENTITY).stream()
			.filter(entry -> "Maria".equals(entry.value()))
			.findFirst()
			.orElseThrow();
		Assertions.assertEquals(InlineEdits.Kind.NAME_PART, InlineEdits.kindOf(namePart));
		Assertions.assertSame(givenPart, namePart.part());

		final DossierEntry header = dossier.entriesOf(DossierSectionType.IDENTITY).stream()
			.filter(DossierEntry::isNameHeader)
			.findFirst()
			.orElseThrow();
		Assertions.assertEquals(InlineEdits.Kind.NONE, InlineEdits.kindOf(header));

		Assertions.assertTrue(dossier.entriesOf(DossierSectionType.ATTRIBUTES).stream()
			.anyMatch(entry -> InlineEdits.kindOf(entry) == InlineEdits.Kind.SEX));
		Assertions.assertTrue(dossier.entriesOf(DossierSectionType.EVENTS).stream()
			.anyMatch(entry -> InlineEdits.kindOf(entry) == InlineEdits.Kind.EVENT));
		Assertions.assertTrue(dossier.entriesOf(DossierSectionType.NOTES).stream()
			.anyMatch(entry -> InlineEdits.kindOf(entry) == InlineEdits.Kind.NOTE));
	}

	@Test
	void aNameWithASourceIsNotEditedInPlace(){
		name.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_SOURCE));

		Assertions.assertFalse(InlineEdits.isNamePartEditable(name, givenPart));
		Assertions.assertThrows(IllegalStateException.class, () -> InlineEdits.setNamePart(model, individual, givenPart, "Anna"));
		Assertions.assertEquals("Maria", FLEFRecordHelper.getChildValue(givenPart, NameReader.TAG_PART_VALUE));
	}

	@Test
	void severalSourcesAreNotAnAmbiguity(){
		name.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_SOURCE));
		name.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_SOURCE));
		givenPart.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART_VARIANT));
		givenPart.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART_VARIANT));

		Assertions.assertFalse(InlineEdits.isNamePartEditable(name, givenPart));
		Assertions.assertDoesNotThrow(() -> new IndividualDossierService(model).build("I1"));
	}

	@Test
	void aPartWithVariantsIsNotEditedInPlace(){
		givenPart.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART_VARIANT));

		Assertions.assertFalse(InlineEdits.isNamePartEditable(name, givenPart));
	}

	@Test
	void theValueOfANamePartIsReplacedAndTheChangeUndone(){
		final LifeFactUpdater.Applied applied = InlineEdits.setNamePart(model, individual, givenPart, "  Anna  Maria ");

		final FLEFRecord changed = FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NAME).getFirst();
		Assertions.assertEquals("Anna Maria", FLEFRecordHelper.getChildValue(changed, "part[0].value"));
		Assertions.assertNotNull(FLEFRecordHelper.findChild(FLEFRecordHelper.findChild(individual, IndividualReader.TAG_AUDIT), "update"));

		applied.undo().run();

		final FLEFRecord restored = FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NAME).getFirst();
		Assertions.assertEquals("Maria", FLEFRecordHelper.getChildValue(restored, "part[0].value"));
		Assertions.assertNull(FLEFRecordHelper.findChild(FLEFRecordHelper.findChild(individual, IndividualReader.TAG_AUDIT), "update"));
	}

	@Test
	void aBlankOrUnchangedNameValueChangesNothing(){
		Assertions.assertSame(LifeFactUpdater.Applied.NOTHING, InlineEdits.setNamePart(model, individual, givenPart, "   "));
		Assertions.assertSame(LifeFactUpdater.Applied.NOTHING, InlineEdits.setNamePart(model, individual, givenPart, " Maria "));
	}

	@Test
	void theTextOfANoteIsReplacedAndTheChangeUndone(){
		final LifeFactUpdater.Applied applied = InlineEdits.setNoteText(model, note, "Born at home\nin the cellar");

		Assertions.assertEquals("Born at home\nin the cellar", NoteReader.extractText(note));
		Assertions.assertNotNull(FLEFRecordHelper.findChild(FLEFRecordHelper.findChild(note, NoteReader.TAG_AUDIT), "update"));

		applied.undo().run();

		Assertions.assertEquals("Born at home", NoteReader.extractText(note));
	}

	@Test
	void aNoteWithATranslationOrInHtmlIsNotEditedInPlace(){
		Assertions.assertTrue(InlineEdits.isNoteEditable(note));

		note.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_MIME, "text/html"));
		Assertions.assertFalse(InlineEdits.isNoteEditable(note));
		Assertions.assertThrows(IllegalStateException.class, () -> InlineEdits.setNoteText(model, note, "other"));

		FLEFRecordHelper.removeChildren(note, NoteReader.TAG_MIME);
		note.addChild(FLEFRecord.createChildWithTag(NoteReader.TAG_TRANSLATION));
		Assertions.assertFalse(InlineEdits.isNoteEditable(note));
	}

	@Test
	void aCitedEventIsNotEditedInPlace(){
		event.addChild(FLEFRecord.createChildWithTag(EventReader.TAG_PLACE)
			.addChild(FLEFRecord.createChildWithTag("source")));
		event.addChild(FLEFRecord.createChildWithTag(EventReader.TAG_DATE)
			.addChild(FLEFRecord.createChildWithTag("source")));

		Assertions.assertEquals(InlineEdits.Kind.NONE, InlineEdits.kindOf(DossierEntry.of("Birth", "", event)));
	}

}

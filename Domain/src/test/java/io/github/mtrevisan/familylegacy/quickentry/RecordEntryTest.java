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
package io.github.mtrevisan.familylegacy.quickentry;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;


class RecordEntryTest{

	private FLEFModel model;
	private RecordTemplate birth;
	private RecordTemplate marriage;


	@BeforeEach
	void setUp(){
		model = new FLEFModel();
		birth = template("birth");
		marriage = template("marriage");
	}


	private static RecordTemplate template(final String id){
		return RecordTemplates.builtIn().stream()
			.filter(template -> template.id().equals(id))
			.findFirst()
			.orElseThrow();
	}

	private static RecordEntry.PersonEntry person(final String name, final SexType sex, final String occupation){
		return new RecordEntry.PersonEntry(new FamilyQuickEntry.Person(null, FullNameParser.parse(name), sex, null), occupation);
	}

	private static QuickEntryService.LifeFact fact(final String date, final String place){
		return new QuickEntryService.LifeFact(DateStructureBuilder.fromShorthand(date, null), QuickEntryService.PlaceRef.named(place));
	}

	private RecordEntry.Input birthInput(final RecordRef source, final String locator, final String transcript, final String mediaId,
			final RecordEntry.Participant... participants){
		return new RecordEntry.Input(birth, fact("12 March 1841", "Padova"), source, RecordRef.named("Archivio"), locator, transcript,
			mediaId, "7", List.of(participants));
	}

	private List<FLEFRecord> eventsOfType(final String type){
		final List<FLEFRecord> found = new ArrayList<>();
		for(final FLEFRecord event : model.getRecordsByType(EventReader.TYPE))
			if(type.equals(FLEFRecordHelper.getChildValue(event, EventReader.TAG_TYPE)))
				found.add(event);
		return found;
	}

	private String roleOf(final String eventId, final String individualId){
		for(final FLEFRecord participation : model.getRecordsByType(EventParticipationReader.TYPE))
			if(eventId.equals(FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_EVENT))
					&& individualId.equals(EventParticipationReader.extractParticipantRef(participation,
						EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL)))
				return FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE);
		return null;
	}


	@Test
	void aBirthIsTheEventTheCitationTheExtractThePeopleAndTheirRoles(){
		final RecordEntry.Created created = RecordEntry.create(model, birthInput(RecordRef.named("Civil register of Padova, births"),
			"Page: 45, Entry: 12", "Giovanni, son of Pietro Rossi, born yesterday", null,
			new RecordEntry.Participant("principal", person("Giovanni Rossi", SexType.MALE, null),
				person("Pietro Rossi", SexType.MALE, "farmer"), person("Maria Bianchi", SexType.FEMALE, null)),
			new RecordEntry.Participant("informant", person("Luigi Verdi", SexType.MALE, null)),
			new RecordEntry.Participant("midwife", person("Anna Neri", SexType.MALE, null))));

		//the source with its repository, the event, the place, the extract, 5 people and 3 participations
		Assertions.assertEquals(1, model.getRecordsByType(SourceReader.TYPE).size());
		Assertions.assertEquals(5, model.getRecordsByType(IndividualReader.TYPE).size());
		final FLEFRecord event = eventsOfType("birth").getFirst();
		Assertions.assertEquals(created.eventId(), event.getId());
		Assertions.assertEquals(3, model.getRecordsByType(EventParticipationReader.TYPE).size());
		Assertions.assertEquals("principal", roleOf(event.getId(), created.firstId()));
		Assertions.assertEquals(created.recordIds().size(), model.getRecordCount());

		//the event is cited with the locator and the extract, that is the verbatim text of the source
		final FLEFRecord citation = FLEFRecordHelper.findChild(event, EventReader.TAG_SOURCE);
		Assertions.assertEquals(created.sourceId(), FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_SOURCE));
		Assertions.assertEquals("Page: 45, Entry: 12", FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_LOCATOR));
		Assertions.assertEquals("supports", FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_STANCE));
		final FLEFRecord extract = model.getRecordById(FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_EXTRACT));
		Assertions.assertEquals(ExtractReader.ENUM_TYPE_VERBATIM, ExtractReader.extractType(extract));
		Assertions.assertEquals("Giovanni, son of Pietro Rossi, born yesterday", ExtractReader.extractText(extract));
		Assertions.assertEquals(created.sourceId(), ExtractReader.extractSource(extract));

		//the farmer father has the occupation; the parents are relationships, not participations
		Assertions.assertEquals(1, model.getRecordsByType(IndividualAttributeReader.TYPE).stream()
			.filter(attribute -> IndividualAttributeReader.ENUM_TYPE_OCCUPATION.equals(FLEFRecordHelper.getChildValue(attribute,
				IndividualAttributeReader.TAG_TYPE)))
			.count());
		Assertions.assertEquals(2, created.relationships().size());
		Assertions.assertEquals(RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, created.relationships().getFirst().type());
		Assertions.assertEquals(created.firstId(), created.relationships().getFirst().subjectId());

		//the relationships of the creation carry the citation too
		final List<String> ids = RecordEntry.addRelationships(model, created);
		Assertions.assertEquals(2, ids.size());
		for(final String id : ids){
			final FLEFRecord relationship = model.getRecordById(id);
			final FLEFRecord relationshipCitation = FLEFRecordHelper.findChild(relationship, RelationshipReader.TAG_SOURCE);
			Assertions.assertEquals(created.sourceId(), FLEFRecordHelper.getChildValue(relationshipCitation, SourceCitationReader.TAG_SOURCE));
			Assertions.assertEquals(extract.getId(), FLEFRecordHelper.getChildValue(relationshipCitation, SourceCitationReader.TAG_EXTRACT));
		}
	}

	@Test
	void aMarriageLinksTheTwoSpousesAndAddsTheirParents(){
		final RecordEntry.Created created = RecordEntry.create(model, new RecordEntry.Input(marriage, fact("1 May 1870", "Treviso"),
			RecordRef.NONE, RecordRef.NONE, null, null, null, null, List.of(
				new RecordEntry.Participant("principal", person("Antonio Rossi", SexType.MALE, "mason"),
					person("Pietro Rossi", SexType.MALE, null), null),
				new RecordEntry.Participant("principal", person("Teresa Neri", SexType.FEMALE, null), null,
					person("Anna Neri", SexType.FEMALE, null)),
				new RecordEntry.Participant("witness", person("Paolo Gialli", SexType.MALE, null)))));

		Assertions.assertNull(created.sourceId());
		Assertions.assertNull(created.citation());
		Assertions.assertEquals(5, model.getRecordsByType(IndividualReader.TYPE).size());
		Assertions.assertEquals(3, model.getRecordsByType(EventParticipationReader.TYPE).size());
		final FLEFRecord event = eventsOfType("marriage").getFirst();
		Assertions.assertNull(FLEFRecordHelper.findChild(event, EventReader.TAG_SOURCE));
		//the groom is the first, the union is spouse between the two principals, the parents come before it
		Assertions.assertEquals(created.firstId(), created.relationships().getLast().subjectId());
		Assertions.assertEquals("spouse", created.relationships().getLast().type());
		Assertions.assertEquals(3, created.relationships().size());
		Assertions.assertEquals("witness", roleOf(event.getId(), model.getRecordsByType(IndividualReader.TYPE).stream()
			.filter(individual -> "Paolo Gialli".equals(IndividualReader.extractPrimaryFullname(individual)))
			.findFirst().orElseThrow().getId()));
	}

	@Test
	void aScanThatIsNotInTheSourceYetIsAddedToIt(){
		final FLEFRecord media = FLEFRecord.createMainRecord(MediaReader.TYPE, MediaReader.ID_PREFIX, model);
		model.addRecord(media);
		final FLEFRecord source = FLEFRecord.createMainRecord(SourceReader.TYPE, SourceReader.ID_PREFIX, model)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_TITLE_VALUE, "Register")));
		model.addRecord(source);

		final RecordEntry.Created created = RecordEntry.create(model, birthInput(RecordRef.existing(source.getId()), "Entry: 1", null,
			media.getId(), new RecordEntry.Participant("principal", person("Anna Rossi", SexType.FEMALE, null))));

		Assertions.assertEquals(source.getId(), created.sourceId());
		Assertions.assertEquals(1, FLEFRecordHelper.findChildren(source, SourceReader.TAG_MEDIA).size());
		final FLEFRecord extract = model.getRecordsByType(ExtractReader.TYPE).getFirst();
		Assertions.assertEquals(media.getId(), FLEFRecordHelper.getChildValue(extract, ExtractReader.TAG_MEDIA_PART_MEDIA));
		Assertions.assertEquals("7", FLEFRecordHelper.getChildValue(extract, FLEFRecordHelper.composePath(ExtractReader.TAG_MEDIA_PART, ExtractReader.TAG_PAGE)));
		Assertions.assertNull(ExtractReader.extractText(extract));

		//the second record of the series does not add the scan again, and does not make another source
		RecordEntry.create(model, birthInput(RecordRef.existing(source.getId()), "Entry: 2", null, media.getId(),
			new RecordEntry.Participant("principal", person("Carlo Rossi", SexType.MALE, null))));
		Assertions.assertEquals(1, FLEFRecordHelper.findChildren(source, SourceReader.TAG_MEDIA).size());
		Assertions.assertEquals(1, model.getRecordsByType(SourceReader.TYPE).size());
	}

	@Test
	void aPersonOfTheFileIsLinkedNotCreatedAgain(){
		final FamilyQuickEntry.Created father = FamilyQuickEntry.create(model, new FamilyQuickEntry.Input(
			new FamilyQuickEntry.Person(null, FullNameParser.parse("Pietro Rossi"), SexType.MALE, null), null, null, null, null, List.of()));

		final RecordEntry.Created created = RecordEntry.create(model, birthInput(RecordRef.NONE, null, null, null,
			new RecordEntry.Participant("principal", person("Giovanni Rossi", SexType.MALE, null),
				new RecordEntry.PersonEntry(FamilyQuickEntry.Person.existing(father.firstId())), null)));

		Assertions.assertEquals(2, model.getRecordsByType(IndividualReader.TYPE).size());
		Assertions.assertEquals(father.firstId(), created.relationships().getFirst().targetId());
	}

	@Test
	void nothingIsAddedIfAPlaceOrASourceIsNotInTheFile(){
		final int before = model.getRecordCount();
		Assertions.assertThrows(IllegalArgumentException.class, () -> RecordEntry.create(model, birthInput(RecordRef.existing("S99"),
			null, null, null, new RecordEntry.Participant("principal", person("Anna Rossi", SexType.FEMALE, null)))));
		Assertions.assertThrows(IllegalArgumentException.class, () -> RecordEntry.create(model, birthInput(RecordRef.NONE, "Entry: 1",
			null, null, new RecordEntry.Participant("principal", person("Anna Rossi", SexType.FEMALE, null)))));
		Assertions.assertThrows(IllegalArgumentException.class, () -> RecordEntry.create(model, birthInput(RecordRef.named("Register"),
			null, null, "M99", new RecordEntry.Participant("principal", person("Anna Rossi", SexType.FEMALE, null)))));
		Assertions.assertEquals(before, model.getRecordCount());
	}

	private static RecordEntry.Participant member(final String name, final String relation){
		return new RecordEntry.Participant("principal", person(name, SexType.UNKNOWN, null), null, null, relation);
	}

	private RecordEntry.Input censusInput(final RecordRef source, final RecordEntry.Participant... participants){
		return new RecordEntry.Input(template("census"), fact("2 April 1851", "Padova"), source, RecordRef.NONE, "Folio: 3", null, null,
			null, List.of(participants));
	}

	private static boolean has(final RecordEntry.Created created, final String subject, final String target, final String type){
		return created.relationships().stream()
			.anyMatch(relationship -> relationship.subjectId().equals(subject) && relationship.targetId().equals(target)
				&& relationship.type().equals(type));
	}

	@Test
	void aHouseholdLinksItsFamilyToTheHeadAndKeepsTheWordsOfTheDocument(){
		final RecordEntry.Created created = RecordEntry.create(model, censusInput(RecordRef.named("Census of 1851"),
			member("Pietro Rossi", "Head"), member("Maria Bianchi", "wife"), member("Luigi Rossi", "Son"), member("Anna Neri", "servant"),
			member("Giuseppe Rossi", "father")));

		//one census event, with every person of the household as a participation
		final List<FLEFRecord> events = eventsOfType("census");
		Assertions.assertEquals(1, events.size());
		Assertions.assertEquals(5, created.people().size());
		for(final RecordEntry.People person : created.people())
			Assertions.assertEquals("principal", roleOf(created.eventId(), person.personId()));
		final String head = created.people().get(0).personId();
		final String wife = created.people().get(1).personId();
		final String son = created.people().get(2).personId();
		final String servant = created.people().get(3).personId();
		final String father = created.people().get(4).personId();

		//the spouse, the child and the parent of the head are linked, the servant is not
		Assertions.assertEquals(3, created.relationships().size());
		Assertions.assertTrue(has(created, head, wife, "spouse"));
		Assertions.assertTrue(has(created, son, head, "child"));
		Assertions.assertTrue(has(created, head, father, "child"));
		Assertions.assertTrue(created.relationships().stream()
			.noneMatch(relationship -> relationship.subjectId().equals(servant) || relationship.targetId().equals(servant)));

		//the words of the document are kept in a note of the participation
		String note = null;
		for(final FLEFRecord participation : model.getRecordsByType(EventParticipationReader.TYPE))
			if(servant.equals(EventParticipationReader.extractParticipantRef(participation, EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL)))
				note = FLEFRecordHelper.getChildValue(participation, FLEFRecordHelper.composePath(EventParticipationReader.TAG_NOTE, "text"));
		Assertions.assertNotNull(note);
		Assertions.assertTrue(note.contains("servant"));
	}

	@Test
	void aHouseholdWithoutAHeadHasNoRelationships(){
		final RecordEntry.Created created = RecordEntry.create(model, censusInput(RecordRef.named("Census of 1851"),
			member("Maria Bianchi", "wife"), member("Luigi Rossi", "son")));

		Assertions.assertTrue(created.relationships().isEmpty());
		Assertions.assertEquals(2, created.people().size());
	}

	@Test
	void theRelationshipsThatTheFileHasAlreadyAreNotWrittenAgain(){
		final RecordEntry.Created first = RecordEntry.create(model, censusInput(RecordRef.named("Census of 1851"),
			member("Pietro Rossi", "Head"), member("Maria Bianchi", "wife"), member("Luigi Rossi", "son")));
		RecordEntry.addRelationships(model, first);
		Assertions.assertEquals(2, first.relationships().size());

		//the same family ten years later: the same people (chosen from the file), and a new child
		final RecordEntry.Participant head = new RecordEntry.Participant("principal",
			new RecordEntry.PersonEntry(FamilyQuickEntry.Person.existing(first.people().get(0).personId())), null, null, "Head");
		final RecordEntry.Participant wife = new RecordEntry.Participant("principal",
			new RecordEntry.PersonEntry(FamilyQuickEntry.Person.existing(first.people().get(1).personId())), null, null, "Wife");
		final RecordEntry.Participant son = new RecordEntry.Participant("principal",
			new RecordEntry.PersonEntry(FamilyQuickEntry.Person.existing(first.people().get(2).personId())), null, null, "Son");
		final RecordEntry.Created second = RecordEntry.create(model, censusInput(RecordRef.named("Census of 1861"), head, wife, son,
			member("Teresa Rossi", "daughter")));

		Assertions.assertEquals(1, second.relationships().size());
		Assertions.assertTrue(has(second, second.people().get(3).personId(), first.people().get(0).personId(), "child"));
	}

	@Test
	void thePeopleThatWereWrittenAreReturnedWithTheirParents(){
		final RecordEntry.Created created = RecordEntry.create(model, birthInput(RecordRef.NONE, null, null, null,
			new RecordEntry.Participant("principal", person("Giovanni Rossi", SexType.MALE, null), person("Pietro Rossi", SexType.MALE, null),
				null)));

		Assertions.assertEquals(1, created.people().size());
		Assertions.assertNotNull(created.people().getFirst().fatherId());
		Assertions.assertNull(created.people().getFirst().motherId());
		Assertions.assertEquals(created.firstId(), created.people().getFirst().personId());
	}

	@Test
	void anEmptyFormWritesNothing(){
		Assertions.assertNull(RecordEntry.create(model, new RecordEntry.Input(birth, null, null, null, null, null, null, null, List.of())));
		Assertions.assertEquals(0, model.getRecordCount());
	}

	@Test
	void theIndividualsOfTheFileAreFoundByTheWholeName(){
		RecordEntry.create(model, birthInput(RecordRef.NONE, null, null, null,
			new RecordEntry.Participant("principal", person("Giovanni Rossi", SexType.MALE, null))));

		Assertions.assertEquals(1, IndividualLookup.find(model, FullNameParser.parse("giovanni  ROSSI"), 5).size());
		Assertions.assertTrue(IndividualLookup.find(model, FullNameParser.parse("Giovanni"), 5).isEmpty());
		Assertions.assertTrue(IndividualLookup.find(model, ParsedName.EMPTY, 5).isEmpty());
	}

}

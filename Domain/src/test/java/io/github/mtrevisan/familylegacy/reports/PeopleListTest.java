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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import io.github.mtrevisan.familylegacy.StaticStateExtension;

import java.util.List;
import java.util.Set;


/** The rows of the people list and its filters. */
@ExtendWith(StaticStateExtension.class)
class PeopleListTest{

	private FLEFModel model;


	/**
	 * Giovanni Masutti (I1) was born in 1850 in Borgo, died in 1920, son of Antonio Masutti (I2), and his birth is cited; Maria Rossi (I3) has
	 * no data at all; Antonio (I2) was born in 1820 and has a witness role in the birth of I3 that must not count.
	 */
	@BeforeEach
	void buildModel(){
		EventSummary.invalidate();
		model = new FLEFModel();
		model.addRecord(person("I1", "Giovanni", "Masutti"));
		model.addRecord(person("I2", "Antonio", "Masutti"));
		model.addRecord(person("I3", "Maria", "Rossi"));
		model.addRecord(FLEFRecord.createMainRecord("P1", PlaceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Borgo"))));

		final FLEFRecord birth = event(model, "E1", EventReader.ENUM_TYPE_BIRTH, "1850-03-01", "P1");
		birth.addChild(FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, "S1")));
		participation("EP1", "E1", "I1", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		event(model, "E2", EventReader.ENUM_TYPE_DEATH, "1920-01-01", null);
		participation("EP2", "E2", "I1", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		event(model, "E3", EventReader.ENUM_TYPE_BIRTH, "1820-05-05", null);
		participation("EP3", "E3", "I2", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		//a witness of a birth is not born in it
		participation("EP4", "E3", "I3", EventParticipationReader.ENUM_ROLE_WITNESS);

		model.addRecord(FLEFRecord.createMainRecord("R1", RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, "I1")))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, "I2")))
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD)));
	}

	private static FLEFRecord person(final String id, final String given, final String family){
		return FLEFRecord.createMainRecord(id, IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", given)))
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_FAMILY))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", family))));
	}

	private static FLEFRecord event(final FLEFModel model, final String id, final String type, final String date, final String placeId){
		final FLEFRecord event = FLEFRecord.createMainRecord(id, EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, type))
			.addChild(FLEFRecord.createChildWithTag("date")
				.addChild(FLEFRecord.createChildWithTag("value")
					.addChild(FLEFRecord.createChildWithTag("point")
						.addChild(FLEFRecord.createChildWithTag("value")
							.addChild(FLEFRecord.createChildWithTagAndValue("full_date", date)))
						.addChild(FLEFRecord.createChildWithTagAndValue("calendar", "gregorian")))));
		if(placeId != null)
			event.addChild(FLEFRecord.createChildWithTag(EventReader.TAG_PLACE)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_PLACE, placeId)));
		model.addRecord(event);
		return event;
	}

	private void participation(final String id, final String eventId, final String personId, final String role){
		model.addRecord(FLEFRecord.createMainRecord(id, EventParticipationReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, personId)))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, eventId))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_ROLE, role)));
	}

	private PeopleList.Row row(final String id){
		return PeopleList.of(model).rows().stream()
			.filter(row -> id.equals(row.individual().getId()))
			.findFirst()
			.orElseThrow();
	}

	private static List<String> ids(final List<PeopleList.Row> rows){
		return rows.stream()
			.map(row -> row.individual().getId())
			.toList();
	}


	@Test
	void everyIndividualIsARow(){
		Assertions.assertEquals(List.of("I1", "I2", "I3"), ids(PeopleList.of(model).rows()));
	}

	@Test
	void theNicknamesOfTheNameAreFlaggedToBeShownInItalic(){
		final FLEFRecord name = model.getRecordById("I3").getChildren().getFirst();
		name.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
			.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_NICKNAME))
			.addChild(FLEFRecord.createChildWithTagAndValue("value", "Mia")));
		name.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
			.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_FAMILY_NICKNAME))
			.addChild(FLEFRecord.createChildWithTagAndValue("value", "Rosso")));

		final PeopleList.Row maria = row("I3");

		Assertions.assertEquals("Maria Rossi Mia Rosso", maria.name());
		Assertions.assertEquals(List.of(false, false, true, true), maria.nameSegments().stream().map(PeopleList.NameSegment::nickname).toList());
		Assertions.assertTrue(row("I1").nameSegments().stream().noneMatch(PeopleList.NameSegment::nickname));
	}

	@Test
	void theTextFilterLooksInEveryNameOfTheIndividual(){
		final FLEFRecord first = model.getRecordById("I3");
		first.getChildren().getFirst().addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
			.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_NICKNAME))
			.addChild(FLEFRecord.createChildWithTagAndValue("value", "Mia")));
		first.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
			.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
				.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Marietta"))));

		final PeopleList list = PeopleList.of(model);

		Assertions.assertEquals(List.of("I3"), ids(list.filter("marietta", Set.of(), null)), "another name of the person");
		Assertions.assertEquals(List.of("I3"), ids(list.filter("mia", Set.of(), null)), "a nickname");
		Assertions.assertEquals(List.of("I3"), ids(list.filter("rossi", Set.of(), null)));
		Assertions.assertEquals(List.of("I3"), ids(list.filter("marieta", java.util.EnumSet.of(io.github.mtrevisan.familylegacy.search.SearchMode.FUZZY), Set.of(), null)),
			"a typo is found with the fuzzy option");
		Assertions.assertEquals(List.of(), ids(list.filter("mar", java.util.EnumSet.of(io.github.mtrevisan.familylegacy.search.SearchMode.WHOLE_WORD), Set.of(), null)),
			"a part of a word is not a whole word");
		Assertions.assertEquals(List.of(), ids(list.filter("mia bianchi", java.util.EnumSet.of(io.github.mtrevisan.familylegacy.search.SearchMode.ALL_TERMS), Set.of(), null)),
			"all the words must be there");
	}

	@Test
	void rowFacts(){
		final PeopleList.Row giovanni = row("I1");
		Assertions.assertEquals("Giovanni Masutti", giovanni.name());
		Assertions.assertFalse(giovanni.birthDate().isEmpty());
		Assertions.assertTrue(giovanni.birthDate().contains("1850"));
		Assertions.assertEquals("Borgo", giovanni.birthPlace());
		Assertions.assertTrue(giovanni.deathDate().contains("1920"));
		Assertions.assertTrue(giovanni.hasParents());
		Assertions.assertEquals(1, giovanni.citations());
		Assertions.assertTrue(giovanni.documented());
		Assertions.assertTrue(giovanni.birthKey() < giovanni.deathKey());
		Assertions.assertTrue(row("I2").birthKey() < giovanni.birthKey());
	}

	@Test
	void unknownThingsAreEmptyAndSortLast(){
		final PeopleList.Row maria = row("I3");
		//the witness of a birth is not born in it
		Assertions.assertEquals("", maria.birthDate());
		Assertions.assertEquals(Long.MAX_VALUE, maria.birthKey());
		Assertions.assertEquals("", maria.deathDate());
		Assertions.assertFalse(maria.hasParents());
		Assertions.assertFalse(maria.documented());
		Assertions.assertEquals(0, maria.citations());
	}

	@Test
	void textFilterLooksAtNameDatesAndPlace(){
		final PeopleList list = PeopleList.of(model);

		Assertions.assertEquals(List.of("I1", "I2"), ids(list.filter("masutti", Set.of(), null)));
		Assertions.assertEquals(List.of("I1"), ids(list.filter("giov 1850", Set.of(), null)));
		Assertions.assertEquals(List.of("I1"), ids(list.filter("BORGO", Set.of(), null)));
		Assertions.assertEquals(List.of("I1", "I2", "I3"), ids(list.filter("  ", Set.of(), null)));
		Assertions.assertEquals(List.of(), ids(list.filter("nobody", Set.of(), null)));
	}

	@Test
	void quickFiltersAreCombined(){
		final PeopleList list = PeopleList.of(model);

		Assertions.assertEquals(List.of("I3"), ids(list.filter(null, Set.of(PeopleList.QuickFilter.NO_BIRTH_DATE), null)));
		Assertions.assertEquals(List.of("I2", "I3"), ids(list.filter(null, Set.of(PeopleList.QuickFilter.NO_PARENTS), null)));
		Assertions.assertEquals(List.of("I2", "I3"), ids(list.filter(null, Set.of(PeopleList.QuickFilter.NO_SOURCE), null)));
		Assertions.assertEquals(List.of("I3"),
			ids(list.filter(null, Set.of(PeopleList.QuickFilter.NO_PARENTS, PeopleList.QuickFilter.NO_BIRTH_DATE), null)));
		Assertions.assertEquals(List.of("I2"), ids(list.filter("antonio", Set.of(PeopleList.QuickFilter.NO_SOURCE), null)));
	}

	@Test
	void tagFilter(){
		model.tags().add("I1", "Emigrants");
		model.tags().add("I3", "emigrants");
		model.tags().add("I3", "Brides");
		final PeopleList list = PeopleList.of(model);

		Assertions.assertEquals(List.of("brides", "emigrants"), list.tags().stream().map(String::toLowerCase).toList());
		Assertions.assertEquals(List.of("I1", "I3"), ids(list.filter(null, Set.of(), "EMIGRANTS")));
		Assertions.assertEquals(List.of("I3"), ids(list.filter(null, Set.of(PeopleList.QuickFilter.NO_PARENTS), "brides")));
		Assertions.assertEquals(List.of("I1"), ids(list.filter("giovanni", Set.of(), "emigrants")));
		Assertions.assertEquals(List.of(), ids(list.filter(null, Set.of(), "none")));
	}

}

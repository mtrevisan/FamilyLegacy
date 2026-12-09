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
package io.github.mtrevisan.familylegacy.io.merger;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.FLEFValidator;
import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarParser;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.ModelHistory;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;


/** Adding a file to the open one: what is the same is united, what is new is added, and the user is told whether the trees join. */
class FileJoinTest{

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);
	private static final String TAG = "Imported on 2026-12-09";

	private static final String HEADER = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		""";

	private static FLEFGrammar grammar;


	@BeforeAll
	static void loadGrammar() throws IOException{
		try(final InputStream is = FileJoinTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			grammar = FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	/** Mario (born in 1900, with a son Luigi) is in both files; the other one adds Mario's other son Pietro, and a family of its own. */
	private static FLEFModel open(){
		return parse(person("I1", "Mario", "Rossi", "male") + birth("E1", "EP1", "I1", "15 JUN 1900", "P1") + place("P1", "Treviso")
			+ person("I2", "Luigi", "Rossi", "male") + child("R1", "I2", "I1"));
	}

	private static FLEFModel incoming(){
		return parse(person("I1", "Mario", "Rossi", "male") + birth("E1", "EP1", "I1", "15 JUN 1900", "P1") + place("P1", "Treviso")
			+ person("I7", "Pietro", "Rossi", "male") + child("R1", "I7", "I1")
			+ person("I8", "Carlo", "Neri", "male") + person("I9", "Dina", "Neri", "female") + child("R2", "I9", "I8"));
	}


	@Test
	void theSamePersonIsUnitedAndTheOthersAreAddedWithoutChangingTheIdsOfTheOpenFile(){
		final FLEFModel open = open();
		final FileJoin.Preview preview = FileJoin.preview(grammar, open, incoming(), FileJoin.Mode.UNITE_CERTAIN, CLOCK);

		Assertions.assertEquals(1, preview.united().get(IndividualReader.TYPE.toLowerCase()));
		Assertions.assertEquals(3, preview.newPeople().size());
		Assertions.assertEquals(4, preview.incomingPeople());

		final FileJoin.Applied applied = FileJoin.apply(open, preview, TAG);

		Assertions.assertEquals(5, open.getRecordsByType(IndividualReader.TYPE).size());
		//the ids and the content of the open file are the same (Mario was united, not duplicated)
		Assertions.assertEquals("Luigi Rossi", FileJoin.nameOf(open.getRecordById("I2")));
		Assertions.assertEquals("Mario Rossi", FileJoin.nameOf(open.getRecordById("I1")));
		Assertions.assertEquals(1, open.getRecordsByType(EventReader.TYPE).size());
		Assertions.assertTrue(applied.recordsAdded() > 0);
		Assertions.assertEquals(3, applied.tagged());
		for(final String id : preview.newPeople())
			Assertions.assertTrue(open.tags().has(id, TAG), id);
		//the people that were already there are not tagged
		Assertions.assertFalse(open.tags().has("I1", TAG));
		Assertions.assertFalse(open.tags().has("I2", TAG));
		Assertions.assertTrue(new FLEFValidator(grammar).validateSchema(open).isEmpty());
	}

	@Test
	void itTellsHowTheTwoTreesJoin(){
		final FileJoin.Preview preview = FileJoin.preview(grammar, open(), incoming(), FileJoin.Mode.UNITE_CERTAIN, CLOCK);

		final FileJoin.Connectivity connectivity = preview.connectivity();
		//Mario is where the trees meet, and Pietro hangs from him
		Assertions.assertEquals(1, connectivity.unitedPeople());
		Assertions.assertEquals(2, connectivity.attachedPeople());
		//the family of Carlo shares nobody: it is a branch of its own, told by its oldest person
		Assertions.assertEquals(1, connectivity.separate().size());
		Assertions.assertEquals(2, connectivity.separate().getFirst().size());
		Assertions.assertEquals("Carlo Neri", connectivity.separate().getFirst().name());
		Assertions.assertFalse(connectivity.joins());
	}

	@Test
	void withoutAnyoneInCommonNothingJoins(){
		final FLEFModel open = parse(person("I1", "Anna", "Verdi", "female"));
		final FileJoin.Preview preview = FileJoin.preview(grammar, open, parse(person("I1", "Carlo", "Neri", "male")),
			FileJoin.Mode.UNITE_CERTAIN, CLOCK);

		Assertions.assertEquals(0, preview.connectivity().unitedPeople());
		Assertions.assertEquals(0, preview.connectivity().attachedPeople());
		Assertions.assertEquals(1, preview.connectivity().separate().size());
		//the id of the other file was taken: the person is added under a new one
		Assertions.assertEquals(1, preview.newPeople().size());
		Assertions.assertNotEquals("I1", preview.newPeople().getFirst());
	}

	@Test
	void proposingOnlyUnitesNothingAndKeepsTheMatchForTheResearcher(){
		final FLEFModel open = open();
		final FileJoin.Preview preview = FileJoin.preview(grammar, open, incoming(), FileJoin.Mode.PROPOSE_ONLY, CLOCK);

		Assertions.assertTrue(preview.united().isEmpty());
		Assertions.assertFalse(preview.probable().isEmpty());
		final FileJoin.Probable pair = preview.probable().stream()
			.filter(probable -> IndividualReader.TYPE.equalsIgnoreCase(probable.kind()))
			.findFirst()
			.orElseThrow();
		Assertions.assertEquals("I1", pair.openId());
		Assertions.assertNotEquals("I1", pair.incomingId());

		FileJoin.apply(open, preview, TAG);
		//both Marios are in the file, with a hypothesis that says they may be the same person
		Assertions.assertEquals(6, open.getRecordsByType(IndividualReader.TYPE).size());
		Assertions.assertNotNull(open.getRecordById(pair.hypothesisId()));
	}

	@Test
	void theOpenFileIsNotTouchedByThePreview(){
		final FLEFModel open = open();
		final List<FLEFRecord> before = open.getRecords().stream()
			.map(FieldMerger::copy)
			.toList();

		FileJoin.preview(grammar, open, incoming(), FileJoin.Mode.UNITE_CERTAIN, CLOCK);

		Assertions.assertEquals(before, open.getRecords());
	}

	@Test
	void theTagsOfTheRecordsThatChangeAreKept(){
		final FLEFModel open = open();
		open.tags().set("I1", List.of("family tree"));

		final FileJoin.Preview preview = FileJoin.preview(grammar, open, incoming(), FileJoin.Mode.UNITE_CERTAIN, CLOCK);
		FileJoin.apply(open, preview, TAG);

		//Mario gained a child, a record that changed: his tag is still there
		Assertions.assertTrue(open.tags().has("I1", "family tree"));
	}

	@Test
	void aBranchThatJoinsNobodyCanBeLeftOutWithEverythingThatBelongsToIt(){
		final FLEFModel open = open();
		final FLEFModel other = parse(person("I8", "Carlo", "Neri", "male") + birth("E5", "EP5", "I8", "1 JAN 1870", "P5") + place("P5", "Udine")
			+ person("I9", "Dina", "Neri", "female") + child("R2", "I9", "I8"));
		final FileJoin.Preview preview = FileJoin.preview(grammar, open, other, FileJoin.Mode.UNITE_CERTAIN, CLOCK);
		final String root = preview.connectivity().separate().getFirst().representativeId();
		final int before = open.getRecordCount();

		FileJoin.apply(grammar, open, preview, TAG, new FileJoin.Selection(Set.of(root), Set.of()));

		//nothing of the branch is there: the people, the relationship, the birth, and the place only that birth used
		Assertions.assertEquals(before, open.getRecordCount());
		Assertions.assertEquals(2, open.getRecordsByType(IndividualReader.TYPE).size());
		Assertions.assertEquals(1, open.getRecordsByType("place").size());
	}

	@Test
	void aProbablePairChosenInThePreviewIsUnitedInTheSameStep(){
		final FLEFModel open = open();
		final FileJoin.Preview preview = FileJoin.preview(grammar, open, incoming(), FileJoin.Mode.PROPOSE_ONLY, CLOCK);
		final FileJoin.Probable mario = preview.probable().stream()
			.filter(probable -> IndividualReader.TYPE.equalsIgnoreCase(probable.kind()))
			.findFirst()
			.orElseThrow();

		FileJoin.apply(grammar, open, preview, TAG, new FileJoin.Selection(Set.of(), Set.of(mario.hypothesisId())));

		//Mario is one person (the hypothesis is gone with the union), and the others were added
		Assertions.assertEquals(5, open.getRecordsByType(IndividualReader.TYPE).size());
		Assertions.assertNull(open.getRecordById(mario.incomingId()));
		Assertions.assertNull(open.getRecordById(mario.hypothesisId()));
	}

	@Test
	void undoTakesTheTagsOfTheNewPeopleAndRedoGivesThemBack(){
		final FLEFModel open = open();
		final ModelHistory history = new ModelHistory(open);
		final FileJoin.Preview preview = FileJoin.preview(grammar, open, incoming(), FileJoin.Mode.UNITE_CERTAIN, CLOCK);
		FileJoin.apply(open, preview, TAG);
		history.checkpoint(ModelHistory.Origin.DIALOG);
		final String added = preview.newPeople().getFirst();
		Assertions.assertTrue(open.tags().has(added, TAG));

		Assertions.assertTrue(history.undo());
		Assertions.assertFalse(open.tags().has(added, TAG));

		Assertions.assertTrue(history.redo());
		Assertions.assertTrue(open.tags().has(added, TAG));
	}

	@Test
	void theWholeJoinIsOneStepOfTheHistory(){
		final FLEFModel open = open();
		final ModelHistory history = new ModelHistory(open);
		final int before = open.getRecordCount();

		FileJoin.apply(open, FileJoin.preview(grammar, open, incoming(), FileJoin.Mode.UNITE_CERTAIN, CLOCK), TAG);
		history.checkpoint(ModelHistory.Origin.DIALOG);

		Assertions.assertTrue(open.getRecordCount() > before);
		Assertions.assertTrue(history.undo());
		Assertions.assertEquals(before, open.getRecordCount());
		Assertions.assertFalse(history.canUndo());
	}


	private static FLEFModel parse(final String records){
		return new FLEFParser().parse(HEADER + records);
	}

	private static String person(final String id, final String given, final String family, final String sex){
		return "individual " + id + " {\n"
			+ "\tname {\n"
			+ "\t\tpart {\n\t\t\ttype given\n\t\t\tvalue " + given + "\n\t\t}\n"
			+ "\t\tpart {\n\t\t\ttype family\n\t\t\tvalue " + family + "\n\t\t}\n"
			+ "\t}\n"
			+ "\tsex " + sex + StringUtils.LF
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n";
	}

	private static String birth(final String eventId, final String participationId, final String individualId, final String date,
			final String placeId){
		return "event " + eventId + " {\n"
			+ "\ttype " + EventReader.ENUM_TYPE_BIRTH + StringUtils.LF
			+ "\tdate.value.point {\n\t\tvalue.full_date " + date + "\n\t\tcalendar gregorian\n\t}\n"
			+ "\tplace.place " + placeId + StringUtils.LF
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n"
			+ "event_participation " + participationId + " {\n"
			+ "\tparticipant.individual " + individualId + StringUtils.LF
			+ "\tevent " + eventId + StringUtils.LF
			+ "\trole principal\n"
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n";
	}

	private static String child(final String id, final String childId, final String parentId){
		return "relationship " + id + " {\n"
			+ "\tsubject.individual " + childId + StringUtils.LF
			+ "\ttarget.individual " + parentId + StringUtils.LF
			+ "\ttype biological_child\n"
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n";
	}

	private static String place(final String id, final String name){
		return "place " + id + " {\n"
			+ "\tname.value " + name + StringUtils.LF
			+ "\ttype city\n"
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n";
	}

}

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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EvidenceQualifiersReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The pedigree by Ahnentafel position: who is where, how well each one is proven, what is missing and what is met twice. */
class PedigreeCompletenessTest{

	private static FLEFRecord individual(final String id){
		return FLEFRecord.createMainRecord(id, IndividualReader.TYPE);
	}

	private static FLEFRecord citation(final String stance){
		return FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, "S1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_STANCE, stance));
	}

	/** A supporting citation of an original source with primary information: it weighs three. */
	private static FLEFRecord goodCitation(){
		return citation(SourceCitationReader.STANCE_SUPPORTS)
			.addChild(FLEFRecord.createChildWithTag(SourceCitationReader.TAG_EVIDENCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(EvidenceQualifiersReader.TAG_SOURCE_TYPE,
					EvidenceQualifiersReader.ENUM_SOURCE_TYPE_ORIGINAL))
				.addChild(FLEFRecord.createChildWithTagAndValue(EvidenceQualifiersReader.TAG_INFORMATION_TYPE,
					EvidenceQualifiersReader.INFORMATION_TYPE_PRIMARY)));
	}

	private static FLEFRecord childOf(final String id, final String child, final String parent){
		return FLEFRecord.createMainRecord(id, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, child)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, parent)))
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD));
	}

	private static FLEFRecord sex(final String id, final String individual, final String value){
		return FLEFRecord.createMainRecord(id, IndividualAttributeReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_INDIVIDUAL, individual))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_TYPE, IndividualAttributeReader.ENUM_TYPE_SEX))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_VALUE, value));
	}

	/** A birth of the individual, cited as given. */
	private static void birth(final FLEFModel model, final String eventId, final String individual, final FLEFRecord... citations){
		final FLEFRecord event = FLEFRecord.createMainRecord(eventId, EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, EventReader.ENUM_TYPE_BIRTH));
		for(final FLEFRecord citation : citations)
			event.addChild(citation);
		model.addRecord(event);
		model.addRecord(FLEFRecord.createMainRecord("P" + eventId, EventParticipationReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, individual)))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, eventId)));
	}

	/**
	 * <pre>
	 * R (good citation) --+-- F (a plain citation) --+-- FF (two births that weigh the same)
	 *                     |                          +-- (the mother of F is not in the file)
	 *                     +-- M (nothing cited)      (the parents of M are not in the file)
	 * </pre>
	 * The mother is recorded before the father, and the sex tells which is which.
	 */
	private static FLEFModel model(){
		final FLEFModel model = new FLEFModel();
		for(final String id : new String[]{"R", "F", "M", "FF"})
			model.addRecord(individual(id));
		model.getRecordById("R").addChild(goodCitation());
		model.getRecordById("F").addChild(citation(SourceCitationReader.STANCE_SUPPORTS));
		model.addRecord(sex("A1", "F", "male"));
		model.addRecord(sex("A2", "M", "female"));
		//the mother is first in the file
		model.addRecord(childOf("C1", "R", "M"));
		model.addRecord(childOf("C2", "R", "F"));
		model.addRecord(childOf("C3", "F", "FF"));
		//two births of FF that cite the same weight: nobody settles which one is right
		birth(model, "E1", "FF", citation(SourceCitationReader.STANCE_SUPPORTS));
		birth(model, "E2", "FF", citation(SourceCitationReader.STANCE_SUPPORTS));
		return model;
	}

	private static List<String> persons(final PedigreeCompleteness pedigree){
		return pedigree.generations().stream()
			.flatMap(generation -> generation.cells().stream())
			.map(cell -> cell.person() != null? cell.person().getId(): "-")
			.toList();
	}


	@Test
	void thePositionsAreTheAhnentafelNumbersAndTheSexTellsFatherFromMother(){
		final PedigreeCompleteness pedigree = PedigreeCompleteness.analyze(model(), "R", 2);

		Assertions.assertEquals(3, pedigree.generations().size());
		Assertions.assertEquals(List.of(1, 2, 4), pedigree.generations().stream()
			.map(PedigreeCompleteness.Generation::positions)
			.toList());
		//R is 1, the father F is 2 although the mother is the first parent in the file, then FF is the father of 2
		Assertions.assertEquals(List.of("R", "F", "M", "FF", "-", "-", "-"), persons(pedigree));
		Assertions.assertEquals("F", pedigree.cell(2).person().getId());
		Assertions.assertTrue(pedigree.cell(2).isFatherSide());
		Assertions.assertFalse(pedigree.cell(3).isFatherSide());
		Assertions.assertEquals("FF", pedigree.cell(4).person().getId());
		Assertions.assertEquals("F", pedigree.cell(4).child().getId());
		Assertions.assertNull(pedigree.cell(8));
		Assertions.assertNull(pedigree.cell(0));
	}

	@Test
	void eachPositionIsGradedByItsEvidence(){
		final PedigreeCompleteness pedigree = PedigreeCompleteness.analyze(model(), "R", 2);

		//a citation of an original source with primary information is good evidence
		Assertions.assertEquals(PedigreeCompleteness.Level.SOLID, pedigree.cell(1).level());
		Assertions.assertEquals(3, pedigree.cell(1).weight());
		//a plain citation is only a citation
		Assertions.assertEquals(PedigreeCompleteness.Level.CITED, pedigree.cell(2).level());
		Assertions.assertEquals(1, pedigree.cell(2).weight());
		//the mother is in the file, but nothing cites a source for her
		Assertions.assertEquals(PedigreeCompleteness.Level.UNDOCUMENTED, pedigree.cell(3).level());
		//two births that weigh the same and no conclusion: a conflict, whatever the citations weigh
		Assertions.assertEquals(PedigreeCompleteness.Level.CONFLICT, pedigree.cell(4).level());
	}

	@Test
	void aParentOfAKnownPersonIsMissingButNothingIsExpectedBeyondAMissingOne(){
		final PedigreeCompleteness pedigree = PedigreeCompleteness.analyze(model(), "R", 3);

		//the mother of F (5) and the parents of M (6, 7) are what to look for
		Assertions.assertEquals(PedigreeCompleteness.Level.MISSING, pedigree.cell(5).level());
		Assertions.assertEquals(PedigreeCompleteness.Level.MISSING, pedigree.cell(6).level());
		Assertions.assertEquals(PedigreeCompleteness.Level.MISSING, pedigree.cell(7).level());
		Assertions.assertEquals("M", pedigree.cell(6).child().getId());
		//the parents of the missing mother of F are nobody's business yet; neither are the parents of FF's parents
		Assertions.assertEquals(PedigreeCompleteness.Level.NONE, pedigree.cell(10).level());
		Assertions.assertEquals(PedigreeCompleteness.Level.NONE, pedigree.cell(11).level());
		//FF has no known parent
		Assertions.assertEquals(PedigreeCompleteness.Level.MISSING, pedigree.cell(8).level());
		Assertions.assertEquals(PedigreeCompleteness.Level.MISSING, pedigree.cell(9).level());

		Assertions.assertEquals(4, pedigree.knownPositions());
		Assertions.assertEquals(5, pedigree.count(PedigreeCompleteness.Level.MISSING));
		//the nearest generation first: M (undocumented), then the missing parents of F and M, ...
		final List<Integer> work = pedigree.worklist().stream()
			.map(PedigreeCompleteness.Cell::number)
			.toList();
		Assertions.assertEquals(List.of(3, 4, 5, 6, 7, 8, 9), work);
	}

	@Test
	void theGenerationsKnowHowMuchTheyHave(){
		final PedigreeCompleteness pedigree = PedigreeCompleteness.analyze(model(), "R", 2);

		final PedigreeCompleteness.Generation parents = pedigree.generations().get(1);
		Assertions.assertEquals(2, parents.positions());
		Assertions.assertEquals(2, parents.known());
		Assertions.assertEquals(100., parents.knownPercentage(), 1e-9);
		final PedigreeCompleteness.Generation grandparents = pedigree.generations().get(2);
		Assertions.assertEquals(4, grandparents.positions());
		Assertions.assertEquals(1, grandparents.known());
		Assertions.assertEquals(25., grandparents.knownPercentage(), 1e-9);
	}

	@Test
	void aPersonWhoIsAnAncestorTwiceFillsBothPositionsAndTheSecondOneSaysWhereTheFirstIs(){
		final FLEFModel model = new FLEFModel();
		//F and M, the parents of R, are half-siblings: they share the father G
		for(final String id : new String[]{"R", "F", "M", "G"})
			model.addRecord(individual(id));
		model.addRecord(sex("A1", "F", "male"));
		model.addRecord(sex("A2", "M", "female"));
		model.addRecord(childOf("C1", "R", "F"));
		model.addRecord(childOf("C2", "R", "M"));
		model.addRecord(childOf("C3", "F", "G"));
		model.addRecord(childOf("C4", "M", "G"));

		final PedigreeCompleteness pedigree = PedigreeCompleteness.analyze(model, "R", 2);

		Assertions.assertEquals(List.of("R", "F", "M", "G", "-", "G", "-"), persons(pedigree));
		Assertions.assertEquals(0, pedigree.cell(4).repeatOf());
		Assertions.assertEquals(4, pedigree.cell(6).repeatOf());
		Assertions.assertTrue(pedigree.cell(6).isRepeated());
		Assertions.assertEquals(1, pedigree.repeatedPositions());
		Assertions.assertEquals(5, pedigree.knownPositions());
		Assertions.assertEquals(4, pedigree.distinctPersons());
	}

	@Test
	void theGenerationsAreKeptInRangeAndAnUnknownRootHasNoPedigree(){
		final FLEFModel model = model();

		Assertions.assertEquals(2, PedigreeCompleteness.analyze(model, "R", 0).generations().size());
		Assertions.assertEquals(PedigreeCompleteness.MAX_GENERATIONS + 1,
			PedigreeCompleteness.analyze(model, "R", 100).generations().size());
		Assertions.assertEquals(1 << PedigreeCompleteness.MAX_GENERATIONS,
			PedigreeCompleteness.analyze(model, "R", 100).generations().getLast().positions());
		Assertions.assertNull(PedigreeCompleteness.analyze(model, "missing", 3));
		Assertions.assertNull(PedigreeCompleteness.analyze(model, null, 3));
		//an event is not a person
		Assertions.assertNull(PedigreeCompleteness.analyze(model, "E1", 3));
	}

	@Test
	void aLoneRootHasMissingParentsOnly(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(individual("R"));

		final PedigreeCompleteness pedigree = PedigreeCompleteness.analyze(model, "R", 3);

		Assertions.assertEquals(1, pedigree.knownPositions());
		Assertions.assertEquals(PedigreeCompleteness.Level.UNDOCUMENTED, pedigree.cell(1).level());
		Assertions.assertEquals(PedigreeCompleteness.Level.MISSING, pedigree.cell(2).level());
		Assertions.assertEquals(PedigreeCompleteness.Level.MISSING, pedigree.cell(3).level());
		Assertions.assertEquals(PedigreeCompleteness.Level.NONE, pedigree.cell(4).level());
		Assertions.assertEquals(PedigreeCompleteness.Level.NONE, pedigree.cell(15).level());
	}

}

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
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;


class CitationBatchTest{

	private FLEFModel model;
	private String sourceId;
	private FLEFRecord birth;
	private FLEFRecord death;


	@BeforeEach
	void setUp(){
		model = new FLEFModel();
		final QuickEntryService.Created created = QuickEntryService.createIndividual(model, "Giovanni Rossi", SexType.MALE,
			new QuickEntryService.LifeFact(DateStructureBuilder.fromShorthand("1850", null), QuickEntryService.PlaceRef.NONE),
			new QuickEntryService.LifeFact(DateStructureBuilder.fromShorthand("1920", null), QuickEntryService.PlaceRef.NONE));
		birth = LifeFactUpdater.principalEvents(model, created.individualId(), EventReader.ENUM_TYPE_BIRTH).getFirst();
		death = LifeFactUpdater.principalEvents(model, created.individualId(), EventReader.ENUM_TYPE_DEATH).getFirst();
		sourceId = SourceQuickEntry.createSource(model, "Register", null).sourceId();
	}


	private static List<FLEFRecord> citationsOf(final FLEFRecord record){
		return FLEFRecordHelper.findChildren(record, SourceCitationReader.TAG_SOURCE);
	}


	@Test
	void theCitationIsCopiedOnEveryRecord(){
		final CitationBatch.Applied applied = CitationBatch.cite(CitationBatch.citation(sourceId, "f. 12", List.of()), List.of(birth, death));

		Assertions.assertEquals(2, applied.changed().size());
		for(final FLEFRecord event : List.of(birth, death)){
			Assertions.assertEquals(1, citationsOf(event).size());
			final FLEFRecord citation = citationsOf(event).getFirst();
			Assertions.assertEquals(sourceId, FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_SOURCE));
			Assertions.assertEquals("f. 12", FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_LOCATOR));
			Assertions.assertEquals(SourceCitationReader.STANCE_SUPPORTS, FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_STANCE));
		}
		//the copies are independent
		Assertions.assertNotSame(citationsOf(birth).getFirst(), citationsOf(death).getFirst());
	}

	@Test
	void aRecordThatHasTheCitationIsLeftAsItIs(){
		CitationBatch.cite(CitationBatch.citation(sourceId, "f. 12", List.of()), List.of(birth));

		final CitationBatch.Applied again = CitationBatch.cite(CitationBatch.citation(sourceId, "f. 12", List.of()), List.of(birth, death));

		Assertions.assertEquals(List.of(death), again.changed());
		Assertions.assertEquals(List.of(birth), again.skipped());
		Assertions.assertEquals(1, citationsOf(birth).size());
	}

	@Test
	void anotherLocatorIsAnotherCitation(){
		CitationBatch.cite(CitationBatch.citation(sourceId, "f. 12", List.of()), List.of(birth));
		CitationBatch.cite(CitationBatch.citation(sourceId, "f. 13", List.of()), List.of(birth));

		Assertions.assertEquals(2, citationsOf(birth).size());
	}

	@Test
	void theCitationsComeBeforeTheAudit(){
		CitationBatch.cite(CitationBatch.citation(sourceId, null, List.of()), List.of(birth));

		final List<String> tags = birth.getChildren().stream()
			.map(FLEFRecord::getTag)
			.toList();
		Assertions.assertTrue(tags.indexOf("source") < tags.indexOf("audit"), tags.toString());
	}

	@Test
	void undoGivesTheRecordsBack(){
		final int before = birth.getChildren().size();

		final CitationBatch.Applied applied = CitationBatch.cite(CitationBatch.citation(sourceId, "f. 12", List.of()), List.of(birth, death));
		applied.undo().run();

		Assertions.assertTrue(citationsOf(birth).isEmpty());
		Assertions.assertTrue(citationsOf(death).isEmpty());
		Assertions.assertEquals(before, birth.getChildren().size());
	}

	@Test
	void aRecordThatCannotBeCitedStopsEverything(){
		final FLEFRecord source = model.getRecordById(sourceId);

		Assertions.assertThrows(IllegalArgumentException.class, () -> CitationBatch.cite(CitationBatch.citation(sourceId, null, List.of()),
			List.of(birth, source)));
		Assertions.assertTrue(citationsOf(birth).isEmpty());
	}

}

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
package io.github.mtrevisan.familylegacy.search;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;


/** The matches say where they are: a few words around them, and the note, extract or source the text belongs to. */
class SearchSpotsTest{

	private static final String LONG_TEXT = "The baptism was recorded by the parish priest of Asolo on a rainy day, in the presence of "
		+ "the godfather, a carpenter named Zuanne Gallinaro, who signed with a cross.";

	private FLEFModel model;
	private FLEFRecord event;


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("S1", SourceReader.TYPE));
		model.addRecord(FLEFRecord.createMainRecord("X1", ExtractReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, "S1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, LONG_TEXT)));

		event = FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(NoteReader.TAG_NOTE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TITLE, "Remark"))
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, "The witness could not read")))
			.addChild(FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, "S1"))
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_LOCATOR, "Folio 12"))
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_EXTRACT, "X1")));
		model.addRecord(event);
	}


	@Test
	void thePartsAreTheSameTextAsTheJoinedExtract(){
		final List<AttachedTextExtractor.Part> parts = AttachedTextExtractor.parts(event, model);

		Assertions.assertEquals(String.join("\n", parts.stream().map(AttachedTextExtractor.Part::text).toList()),
			AttachedTextExtractor.extract(event, model));
		Assertions.assertEquals(List.of(AttachedTextExtractor.Kind.NOTE, AttachedTextExtractor.Kind.CITATION, AttachedTextExtractor.Kind.EXTRACT),
			parts.stream().map(AttachedTextExtractor.Part::kind).toList());
	}

	@Test
	void eachPartKnowsWhereItComesFrom(){
		final List<AttachedTextExtractor.Part> parts = AttachedTextExtractor.parts(event, model);

		Assertions.assertNull(parts.get(0).originId());
		Assertions.assertEquals("Remark", parts.get(0).caption());
		Assertions.assertEquals("S1", parts.get(1).originId(), "the locator belongs to the cited source");
		Assertions.assertEquals("X1", parts.get(2).originId());
	}

	@Test
	void aLongTextGivesASnippetAroundTheMatch(){
		final SearchMatcher.Analysis analysis = SearchMatcher.analyse(SearchQuery.parse("gallinaro"),
			List.of(new SearchMatcher.Segment(SearchField.NOTES_AND_CITATIONS, LONG_TEXT, "X1", "X1")), Set.of());

		final SearchMatcher.Spot spot = analysis.spots(0).getFirst();
		Assertions.assertEquals("X1", spot.originId());
		Assertions.assertTrue(spot.snippet().contains("Zuanne Gallinaro"), spot.snippet());
		Assertions.assertTrue(spot.snippet().startsWith("…"), "the text goes on before: " + spot.snippet());
		Assertions.assertTrue(spot.snippet().length() < LONG_TEXT.length());
	}

	@Test
	void aShortTextNeedsNoSnippet(){
		final SearchMatcher.Analysis analysis = SearchMatcher.analyse(SearchQuery.parse("rossi"),
			List.of(new SearchMatcher.Segment(SearchField.DISPLAY_TEXT, "Mario Rossi")), Set.of());

		Assertions.assertNull(analysis.spots(0).getFirst().snippet());
	}

	@Test
	void theSameWordInTwoRecordsIsTwoSpots(){
		final SearchMatcher.Analysis analysis = SearchMatcher.analyse(SearchQuery.parse("gallinaro"),
			List.of(new SearchMatcher.Segment(SearchField.NOTES_AND_CITATIONS, LONG_TEXT, "X1", "X1"),
				new SearchMatcher.Segment(SearchField.NOTES_AND_CITATIONS, LONG_TEXT, "X2", "X2")), Set.of());

		Assertions.assertEquals(List.of("X1", "X2"), analysis.spots(0).stream().map(SearchMatcher.Spot::originId).toList());
		Assertions.assertEquals(1, analysis.evidence(0).size(), "the evidence is unchanged");
	}

}

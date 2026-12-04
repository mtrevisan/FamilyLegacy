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
package io.github.mtrevisan.familylegacy.ui.components.searches.service;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;


/** A result tells where the text was found: the field, the context, and the other record (an extract) when the text is not in the record. */
class SearchWhereFoundTest{

	private static final String LONG_TEXT = "The baptism was recorded by the parish priest of Asolo on a rainy day, in the presence of "
		+ "the godfather, a carpenter named Zuanne Gallinaro, who signed with a cross.";

	private FLEFModel model;


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("S1", SourceReader.TYPE));
		model.addRecord(FLEFRecord.createMainRecord("X1", ExtractReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, "S1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, LONG_TEXT)));
		model.addRecord(FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(NoteReader.TAG_NOTE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TITLE, "Remark"))
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, "The witness could not read")))
			.addChild(FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, "S1"))
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_EXTRACT, "X1"))));
	}


	private List<SearchService.SearchHit> search(final String query){
		return new SearchService(model).searchExplained(
			new SearchCriteria(EventReader.TYPE, query, Set.of(SearchMode.NOTES_AND_CITATIONS)), null);
	}


	@Test
	void textInAnExtractPointsToTheExtractAndShowsTheContext(){
		final List<SearchService.SearchHit> hits = search("gallinaro");

		Assertions.assertEquals(1, hits.size());
		Assertions.assertEquals("E1", hits.getFirst().record().getId());
		Assertions.assertEquals("X1", hits.getFirst().foundIn());
		Assertions.assertTrue(hits.getFirst().explanation().contains("Zuanne Gallinaro"), hits.getFirst().explanation());
		Assertions.assertTrue(hits.getFirst().explanation().contains("X1"), hits.getFirst().explanation());
	}

	@Test
	void textInANoteWrittenInTheRecordPointsToNothingElse(){
		final List<SearchService.SearchHit> hits = search("witness");

		Assertions.assertEquals(1, hits.size());
		Assertions.assertNull(hits.getFirst().foundIn());
		Assertions.assertTrue(hits.getFirst().explanation().contains("Remark"), hits.getFirst().explanation());
	}

}

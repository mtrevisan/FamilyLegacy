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
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;


/** A record that points to a place (an event, a source) is found by the names of that place and of every place that contains it. */
class RecordsFoundThroughContainingPlacesTest{

	private FLEFModel model;


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		//Borgo is part of Treviso, that is part of Veneto (administrative) and of the Diocese (ecclesiastical, the second chain)
		model.addRecord(place("P1", "Borgo"));
		model.addRecord(place("P2", "Treviso"));
		model.addRecord(place("P3", "Veneto"));
		model.addRecord(place("P4", "Diocese of Ceneda"));
		model.addRecord(place("P5", "Elsewhere"));
		model.addRecord(relationship("PR1", "P1", "P2"));
		model.addRecord(relationship("PR2", "P2", "P3"));
		model.addRecord(relationship("PR3", "P2", "P4"));

		model.addRecord(withPlace(FLEFRecord.createMainRecord("E1", EventReader.TYPE), "P1"));
		model.addRecord(withPlace(FLEFRecord.createMainRecord("E2", EventReader.TYPE), "P5"));
		model.addRecord(withPlace(FLEFRecord.createMainRecord("S1", SourceReader.TYPE), "P2"));
		model.addRecord(FLEFRecord.createMainRecord("S2", SourceReader.TYPE));
	}


	@Test
	void eventFoundByTheNameOfAContainer(){
		Assertions.assertEquals(List.of("E1"), ids(EventReader.TYPE, "Veneto"));
		Assertions.assertEquals(List.of("E1"), ids(EventReader.TYPE, "Treviso"));
	}

	@Test
	void eventFoundThroughEveryChainNotOnlyTheFirst(){
		Assertions.assertEquals(List.of("E1"), ids(EventReader.TYPE, "Ceneda"));
	}

	@Test
	void eventNotFoundByAnUnrelatedPlace(){
		Assertions.assertEquals(List.of("E2"), ids(EventReader.TYPE, "Elsewhere"));
		Assertions.assertTrue(ids(EventReader.TYPE, "Borgo").contains("E1"));
		Assertions.assertFalse(ids(EventReader.TYPE, "Borgo").contains("E2"));
	}

	@Test
	void sourceFoundThroughItsPlaceAndRecordsWithoutAPlaceAreNotFound(){
		Assertions.assertEquals(List.of("S1"), ids(SourceReader.TYPE, "Veneto"));
	}

	@Test
	void aNegatedTermLeavesOutTheRecordsThroughTheirPlaces(){
		//both the source (Treviso) and the event (Borgo, in Treviso) are in Veneto; the minus drops the ones that are in Borgo
		Assertions.assertEquals(List.of("S1"), ids(SourceReader.TYPE, "Veneto -Borgo"));
		Assertions.assertTrue(ids(EventReader.TYPE, "Veneto -Borgo").isEmpty());
		Assertions.assertEquals(List.of("E1"), ids(EventReader.TYPE, "Veneto -Elsewhere"));
	}

	@Test
	void allTermsRequiresEveryWord(){
		final SearchCriteria any = new SearchCriteria(EventReader.TYPE, "Borgo Elsewhere", Set.of(SearchMode.WHOLE_WORD));
		final SearchCriteria all = new SearchCriteria(EventReader.TYPE, "Borgo Elsewhere", Set.of(SearchMode.WHOLE_WORD, SearchMode.ALL_TERMS));

		Assertions.assertEquals(2, new SearchService(model).search(any).size());
		Assertions.assertTrue(new SearchService(model).search(all).isEmpty());
	}

	@Test
	void containerIsNotFoundByWhatItContains(){
		Assertions.assertFalse(ids(SourceReader.TYPE, "Borgo").contains("S1"));
	}


	private List<String> ids(final String type, final String query){
		return new SearchService(model)
			.search(new SearchCriteria(type, query, Set.of(SearchMode.WHOLE_WORD)))
			.stream()
			.map(FLEFRecord::getId)
			.toList();
	}

	private static FLEFRecord withPlace(final FLEFRecord record, final String placeId){
		return record.addChild(FLEFRecord.createChildWithTag(EventReader.TAG_PLACE)
			.addChild(FLEFRecord.createChildWithTagAndValue(PlaceCitationReader.TAG_PLACE, placeId)));
	}

	private static FLEFRecord place(final String id, final String name){
		return FLEFRecord.createMainRecord(id, PlaceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag("name")
				.addChild(FLEFRecord.createChildWithTagAndValue("value", name)));
	}

	private static FLEFRecord relationship(final String id, final String subject, final String target){
		return FLEFRecord.createMainRecord(id, PlaceRelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag("subject")
				.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_PLACE, subject)))
			.addChild(FLEFRecord.createChildWithTag("target")
				.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_PLACE, target)));
	}

}

package io.github.mtrevisan.familylegacy.ui.components.searches.service;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import io.github.mtrevisan.familylegacy.ui.handlers.ExtractHandler;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;


/** The extracts can be searched on their own: by the whole text (not only the shortened one of the list), the remarks and the source. */
class ExtractSearchTest{

	private static final String LONG_TEXT = "The baptism was recorded by the parish priest of Asolo on a rainy day, in the presence of "
		+ "the godfather, a carpenter named Zuanne Gallinaro, who signed with a cross.";

	private FLEFModel model;


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("S1", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Parish register of Asolo"))));
		model.addRecord(FLEFRecord.createMainRecord("S2", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Land survey"))));
		model.addRecord(FLEFRecord.createMainRecord("X1", ExtractReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, "S1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TYPE, ExtractReader.ENUM_TYPE_VERBATIM))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_LOCALE, "la"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, LONG_TEXT))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_REMARK, "ink faded in the margin")));
		model.addRecord(FLEFRecord.createMainRecord("X2", ExtractReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, "S2"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TYPE, ExtractReader.ENUM_TYPE_SUMMARIZED))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, "A field of two hectares")));
	}


	private List<String> ids(final String query, final String filterKey, final String filterValue){
		SearchCriteria criteria = new SearchCriteria(ExtractReader.TYPE, query, Set.of(SearchMode.FUZZY));
		if(filterKey != null)
			criteria = criteria.withFilter(filterKey, filterValue);
		return new SearchService(model).search(criteria).stream()
			.map(FLEFRecord::getId)
			.toList();
	}


	@Test
	void theTypeIsSearchable(){
		Assertions.assertTrue(SearchService.searchableHandlers().contains(ExtractHandler.class));
	}

	@Test
	void foundByAWordPastTheShortenedTextOfTheList(){
		//"Gallinaro" is beyond the first 100 characters shown in the list
		Assertions.assertEquals(List.of("X1"), ids("gallinaro", null, null));
	}

	@Test
	void foundByTheRemarksAndByTheTitleOfTheSource(){
		Assertions.assertEquals(List.of("X1"), ids("margin", null, null));
		Assertions.assertEquals(List.of("X2"), ids("survey", null, null));
	}

	@Test
	void filteredBySourceTypeAndLocale(){
		Assertions.assertEquals(List.of("X1"), ids("", ExtractReader.TAG_SOURCE, "register"));
		Assertions.assertEquals(List.of("X2"), ids("", ExtractReader.TAG_TYPE, ExtractReader.ENUM_TYPE_SUMMARIZED));
		Assertions.assertEquals(List.of("X1"), ids("", ExtractReader.TAG_LOCALE, "la"));
	}

	@Test
	void theListShowsTheSource(){
		final String shown = new SearchService(model).getDisplayText(model.getRecordById("X1"));

		Assertions.assertTrue(shown.contains("[la]"), shown);
		Assertions.assertTrue(shown.contains("Parish register of Asolo"), shown);
		Assertions.assertTrue(shown.length() < LONG_TEXT.length() + 80, shown);
	}

}

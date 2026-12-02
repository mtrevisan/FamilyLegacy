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
package io.github.mtrevisan.familylegacy.search.query;

import io.github.mtrevisan.familylegacy.golden.GoldenProject;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.ProjectMeta;
import io.github.mtrevisan.familylegacy.search.query.SavedSearchStore.SavedSearch;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;


/** The saved searches live next to the file, and a saved search is a group whose members are computed when they are asked. */
class SavedSearchStoreTest{

	private static final QueryNode BORN_BEFORE_1800 = new QueryNode.EventDate("birth", null, 1799, QueryNode.DateMatch.WITHIN);
	private static final QueryNode NO_BIRTH_SOURCE = new QueryNode.Not(new QueryNode.Has(QueryNode.Fact.BIRTH_SOURCE));


	@TempDir
	Path folder;


	private String document(){
		return folder.resolve("family.flef")
			.toString();
	}


	@Test
	void aSearchSavedIsThereWhenTheFileIsOpenedAgain(){
		final SavedSearchStore store = new SavedSearchStore(document());
		Assertions.assertTrue(store.list().isEmpty());

		Assertions.assertTrue(store.save(new SavedSearch("Born before 1800", BORN_BEFORE_1800)));
		Assertions.assertTrue(store.save(new SavedSearch("Without birth source", NO_BIRTH_SOURCE)));

		final SavedSearchStore again = new SavedSearchStore(document());
		Assertions.assertEquals(List.of("Born before 1800", "Without birth source"), again.list().stream().map(SavedSearch::name).toList());
		Assertions.assertEquals(BORN_BEFORE_1800, again.get("Born before 1800").query());
		Assertions.assertEquals(NO_BIRTH_SOURCE, again.get("Without birth source").query());
		Assertions.assertTrue(Files.exists(ProjectMeta.file(document(), "searches.properties")), "next to the file, in its .meta folder");
	}

	@Test
	void theSameNameWithAnotherCaseIsTheSameSearch(){
		final SavedSearchStore store = new SavedSearchStore(document());
		store.save(new SavedSearch("Born before 1800", BORN_BEFORE_1800));

		store.save(new SavedSearch("  born  BEFORE 1800 ", NO_BIRTH_SOURCE));

		Assertions.assertEquals(1, store.list().size());
		Assertions.assertEquals("born BEFORE 1800", store.list().getFirst().name());
		Assertions.assertEquals(NO_BIRTH_SOURCE, store.get("BORN BEFORE 1800").query());
		Assertions.assertEquals(1, new SavedSearchStore(document()).list().size());
	}

	@Test
	void aSearchDeletedIsGoneFromTheFileToo(){
		final SavedSearchStore store = new SavedSearchStore(document());
		store.save(new SavedSearch("One", BORN_BEFORE_1800));
		store.save(new SavedSearch("Two", NO_BIRTH_SOURCE));

		Assertions.assertTrue(store.delete("one"));
		Assertions.assertFalse(store.delete("one"));
		Assertions.assertFalse(store.delete(null));

		Assertions.assertEquals(List.of("Two"), new SavedSearchStore(document()).list().stream().map(SavedSearch::name).toList());
	}

	@Test
	void aSearchThatCannotBeReadIsLeftAloneAndTheOthersAreKept() throws IOException{
		final Path file = ProjectMeta.file(document(), "searches.properties");
		Files.createDirectories(file.getParent());
		final Properties props = new Properties();
		props.setProperty("From the future", "{\"type\":\"hologram\"}");
		props.setProperty("Fine", QueryJson.toJson(BORN_BEFORE_1800));
		ProjectMeta.write(file, props, "test");

		final SavedSearchStore store = new SavedSearchStore(document());
		Assertions.assertEquals(List.of("Fine"), store.list().stream().map(SavedSearch::name).toList());
		store.save(new SavedSearch("New", NO_BIRTH_SOURCE));

		final Properties written = ProjectMeta.read(file);
		Assertions.assertEquals("{\"type\":\"hologram\"}", written.getProperty("From the future"), "what could not be read is written back as it was");
		Assertions.assertEquals(3, written.size());
	}

	@Test
	void aFileThatWasNeverSavedKeepsTheSearchesInMemory(){
		final SavedSearchStore store = new SavedSearchStore(null);

		Assertions.assertTrue(store.save(new SavedSearch("Mine", BORN_BEFORE_1800)));
		Assertions.assertEquals(1, store.list().size());
		Assertions.assertEquals(0, new SavedSearchStore(null).list().size());
	}

	@Test
	void aBrokenFileReadsAsEmptyAndDoesNotStopTheOpening() throws IOException{
		final Path file = ProjectMeta.file(document(), "searches.properties");
		Files.createDirectories(file.getParent());
		Files.write(file, new byte[]{'\\', 'u', 'x', 'x', 'x', 'x'});

		Assertions.assertTrue(new SavedSearchStore(document()).list().isEmpty());
	}

	@Test
	void theMembersOfAGroupAreTheIndividualsThatHoldTheQueryNow(){
		final FLEFModel model = GoldenProject.model();
		final SavedSearchStore store = new SavedSearchStore(null);
		store.save(new SavedSearch("Early", BORN_BEFORE_1800));

		Assertions.assertEquals(List.of("I1", "I2", "I3", "I4"), store.members(model, "early").stream().map(FLEFRecord::getId).toList());

		//a new individual born in 1700 joins the group without anybody touching it
		model.addRecord(FLEFRecord.createMainRecord("E50", "EVENT")
			.addChild(FLEFRecord.createChildWithTagAndValue("type", "birth"))
			.addChild(FLEFRecord.createChildWithTag("date")
				.addChild(FLEFRecord.createChildWithTag("value")
					.addChild(FLEFRecord.createChildWithTag("point")
						.addChild(FLEFRecord.createChildWithTag("value")
							.addChild(FLEFRecord.createChildWithTagAndValue("full_date", "1700-01-01")))))));
		model.addRecord(FLEFRecord.createMainRecord("I10", "INDIVIDUAL"));
		model.addRecord(FLEFRecord.createMainRecord("EP50", "EVENT_PARTICIPATION")
			.addChild(FLEFRecord.createChildWithTagAndValue("event", "E50"))
			.addChild(FLEFRecord.createChildWithTag("participant")
				.addChild(FLEFRecord.createChildWithTagAndValue("individual", "I10")))
			.addChild(FLEFRecord.createChildWithTagAndValue("role", "principal")));

		Assertions.assertEquals(List.of("I1", "I2", "I3", "I4", "I10"), store.members(model, "Early").stream().map(FLEFRecord::getId).toList());
		Assertions.assertEquals(List.of(), store.members(model, "no such group"));
	}

	@Test
	void theSearchesOfAFileNeverSavedSurviveTheDialogAndFollowTheFileWhenItIsSaved(){
		SavedSearchStore.forDocument(null).save(new SavedSearch("Mine", BORN_BEFORE_1800));

		//another dialog, another moment: the same file with no name still has it
		Assertions.assertEquals(1, SavedSearchStore.forDocument(null).list().size());

		//the file is saved: the search is written next to it, and the memory is empty again
		final SavedSearchStore saved = SavedSearchStore.forDocument(document());
		Assertions.assertEquals(BORN_BEFORE_1800, saved.get("mine").query());
		Assertions.assertEquals(1, new SavedSearchStore(document()).list().size());
		Assertions.assertTrue(SavedSearchStore.forDocument(null).list().isEmpty());
	}

	@Test
	void theNameOfASearchHasToBeReasonable(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> new SavedSearch("  ", BORN_BEFORE_1800));
		Assertions.assertThrows(IllegalArgumentException.class, () -> new SavedSearch("x".repeat(SavedSearchStore.MAX_NAME_LENGTH + 1), BORN_BEFORE_1800));
		Assertions.assertThrows(IllegalArgumentException.class, () -> new SavedSearch("Name", null));
		Assertions.assertEquals("x".repeat(SavedSearchStore.MAX_NAME_LENGTH), new SavedSearch("x".repeat(SavedSearchStore.MAX_NAME_LENGTH), BORN_BEFORE_1800).name());
	}

}

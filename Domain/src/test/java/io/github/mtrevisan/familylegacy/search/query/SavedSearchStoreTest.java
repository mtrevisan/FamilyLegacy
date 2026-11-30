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

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


/** The saved searches, kept next to the file, and the groups they define. */
class SavedSearchStoreTest{

	private static final String FLEF = """
		individual I1 {
			name.part {
				type given
				value Anna
			}
		}
		individual_attribute A1 {
			individual I1
			type sex
			value female
		}
		event E1 {
			type birth
			date.value.point.value.full_date 1750-03-02
		}
		event_participation EP1 {
			event E1
			participant.individual I1
			role principal
		}
		individual I2 {
			name.part {
				type given
				value Bruno
			}
		}
		event E2 {
			type birth
			date.value.point.value.full_date 1850-03-02
		}
		event_participation EP2 {
			event E2
			participant.individual I2
			role principal
		}
		""";

	@TempDir
	Path directory;


	private String document() throws IOException{
		final Path file = directory.resolve("tree.flef");
		Files.writeString(file, "", StandardCharsets.UTF_8);
		return file.toString();
	}


	@Test
	void theSearchesAreKeptNextToTheFileInTheOrderTheyWereSaved() throws IOException{
		final String document = document();
		final List<SavedSearch> searches = List.of(
			new SavedSearch("Before 1800", new QueryCondition.EventMatches("birth", null, 1799, null)),
			new SavedSearch("Women à la carte", QueryGroup.all(new QueryCondition.SexIs(SexType.FEMALE),
				new QueryCondition.Has(QueryCondition.Fact.BIRTH_SOURCE))));

		Assertions.assertTrue(SavedSearchStore.save(document, searches));

		Assertions.assertEquals(searches, SavedSearchStore.load(document));
		Assertions.assertTrue(Files.exists(SavedSearchStore.file(document)));
	}

	@Test
	void aNameIsUniqueInAFileWithoutRegardToTheCase() throws IOException{
		final String document = document();
		final QueryNode query = new QueryCondition.NameContains("a");

		SavedSearchStore.save(document, List.of(new SavedSearch("Mine", query), new SavedSearch("MINE", query)));

		Assertions.assertEquals(1, SavedSearchStore.load(document).size());
	}

	@Test
	void aSearchThatCannotBeReadIsSkippedAndTheOthersAreKept() throws IOException{
		final String document = document();
		SavedSearchStore.save(document, List.of(new SavedSearch("Good", new QueryCondition.NameContains("a"))));
		final Path file = SavedSearchStore.file(document);
		Files.writeString(file, Files.readString(file, StandardCharsets.ISO_8859_1) + "search.1.name=Bad\nsearch.1.query={\"kind\":\"colour\"}\n",
			StandardCharsets.ISO_8859_1);

		Assertions.assertEquals(List.of("Good"), SavedSearchStore.load(document).stream()
			.map(SavedSearch::name)
			.toList());
	}

	@Test
	void nothingIsWrittenForAFileThatHasNoPathOrNothingToKeep() throws IOException{
		Assertions.assertFalse(SavedSearchStore.save(null, List.of(new SavedSearch("x", new QueryCondition.NameContains("a")))));
		Assertions.assertEquals(List.of(), SavedSearchStore.load(null));

		final String document = document();
		Assertions.assertFalse(SavedSearchStore.save(document, List.of()));
		Assertions.assertFalse(Files.exists(SavedSearchStore.file(document)));
	}

	@Test
	void aSavedGroupFollowsTheData(){
		final FLEFModel model = new FLEFParser().parse(FLEF);
		final SavedSearch before1800 = new SavedSearch("Before 1800", new QueryCondition.EventMatches("birth", null, 1799, null));

		Assertions.assertEquals(List.of("I1"), before1800.members(model));

		//an earlier birth of the second one is written: the group has a new member without anybody touching it
		for(final FLEFRecord record : new FLEFParser().parse("""
			event E3 {
				type birth
				date.value.point.value.full_date 1790-01-01
			}
			event_participation EP3 {
				event E3
				participant.individual I2
				role principal
			}
			""").getRecords())
			model.addRecord(record);
		Assertions.assertEquals(List.of("I1", "I2"), before1800.members(model));
	}

}

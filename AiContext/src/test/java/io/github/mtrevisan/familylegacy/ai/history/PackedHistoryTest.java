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
package io.github.mtrevisan.familylegacy.ai.history;

import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


/** The engine of the data packs: it knows no area, packs cannot collide, and a pack that is badly made is refused. */
class PackedHistoryTest{

	private static HistoryPack alpha(){
		return HistoryPack.fromResources("/history/alpha/", PackedHistoryTest.class);
	}

	private static HistoryPack beta(){
		return HistoryPack.fromResources("/history/beta/", PackedHistoryTest.class);
	}

	private static List<String> ids(final List<HistoricalFact> facts){
		return facts.stream()
			.map(HistoricalFact::id)
			.toList();
	}


	@Test
	void theEntriesOfAPackCarryItsIdSoThatTwoPacksWithTheSameIdentifiersDoNotCollide(){
		final PackedHistory history = new PackedHistory(List.of(alpha(), beta()));

		Assertions.assertEquals(List.of("alpha.J1"), ids(history.jurisdictions("Alphaville", 1600)));
		Assertions.assertEquals(List.of("beta.J1"), ids(history.jurisdictions("Betatown", 1700)));
		Assertions.assertEquals("hist:alpha.J1", history.jurisdictions("Alphaville", 1600).getFirst().address());
		Assertions.assertEquals("Kingdom of Alpha", history.find("alpha.J1").orElseThrow().title());
		Assertions.assertEquals("Duchy of Beta", history.find("beta.J1").orElseThrow().title());
		Assertions.assertEquals("source", history.find("beta.S1").orElseThrow().kind());
		//an identifier without the pack, or of a pack that is not there, is nothing
		Assertions.assertTrue(history.find("J1").isEmpty());
		Assertions.assertTrue(history.find("gamma.J1").isEmpty());
		Assertions.assertTrue(history.find(null).isEmpty());
		Assertions.assertTrue(history.knows("alpha.A1"));
	}

	@Test
	void thePacksAnswerTogetherAndATimeAndAPlaceThatNoPackCoversHaveNoAnswer(){
		final PackedHistory history = new PackedHistory(List.of(alpha(), beta()));

		Assertions.assertEquals(List.of("alpha.J1", "beta.J1"), ids(history.jurisdictions("Alphaville and Betatown", 1650)));
		Assertions.assertEquals(List.of("alpha.E1", "beta.E1"), ids(history.events(null, 1000, 2000)));
		Assertions.assertEquals(List.of("alpha.E1"), ids(history.events("Alphaville", 1000, 2000)));
		Assertions.assertEquals(List.of("alpha.A1"), ids(history.archives("Alphaville", 1550, 1560)));
		//no pack for the place, or the years are outside the packs: nothing, and nothing is invented
		Assertions.assertEquals(List.of(), history.jurisdictions("Gammaland", 1650));
		Assertions.assertEquals(List.of(), history.jurisdictions("Alphaville", 1400));
		Assertions.assertEquals(List.of(), new PackedHistory(List.of()).jurisdictions("Alphaville", 1600));
	}

	@Test
	void theDescriptionSaysWhichPacksAreThere(){
		Assertions.assertEquals("Alpha (test pack), version 0.1; Beta (test pack), version 0.1",
			new PackedHistory(List.of(alpha(), beta())).description());
		Assertions.assertEquals("no historical data", new PackedHistory(List.of()).description());
	}

	@Test
	void aPlaceIsRecognisedByWholeWordsWithoutRegardToCapitalsAndAccents(){
		final PackedHistory history = new PackedHistory(List.of(alpha()));

		Assertions.assertFalse(history.jurisdictions("Quartiere X, ALPHAVILLE, Region", 1600).isEmpty());
		Assertions.assertTrue(history.jurisdictions("Alphavillest", 1600).isEmpty());
		Assertions.assertTrue(history.jurisdictions("", 1600).isEmpty());
		Assertions.assertTrue(history.jurisdictions(null, 1600).isEmpty());
	}

	@Test
	void theEngineFindsTheInstalledPacksInTheClassPath(){
		//the test resources list two packs in history/packs.txt, as the jar of a pack does
		Assertions.assertEquals(2, new PackedHistory().size());
		Assertions.assertTrue(new PackedHistory().knows("beta.E1"));
	}

	@Test
	void aPackCanBeAFolderOfFilesThatAResearcherWrote(@TempDir final Path directory) throws IOException{
		for(final String file : List.of("dataset.json", "sources.json", "jurisdictions.json", "events.json", "archives.json"))
			Files.writeString(directory.resolve(file), new String(PackedHistoryTest.class.getResourceAsStream("/history/alpha/" + file).readAllBytes(),
				StandardCharsets.UTF_8), StandardCharsets.UTF_8);

		final HistoryPack pack = HistoryPack.fromDirectory(directory);

		Assertions.assertEquals("alpha", pack.id());
		Assertions.assertEquals(List.of("alpha.J1"), ids(pack.jurisdictions("Alphaville", 1600)));
	}

	@Test
	void aPackThatIsBadlyMadeIsRefusedWithWhy(@TempDir final Path directory) throws IOException{
		for(final String file : List.of("dataset.json", "sources.json", "jurisdictions.json", "events.json", "archives.json"))
			Files.writeString(directory.resolve(file), new String(PackedHistoryTest.class.getResourceAsStream("/history/alpha/" + file).readAllBytes(),
				StandardCharsets.UTF_8), StandardCharsets.UTF_8);
		final Path jurisdictions = directory.resolve("jurisdictions.json");

		//an entry that cites a source that is not there
		Files.writeString(jurisdictions, Files.readString(jurisdictions).replace("\"S1\"", "\"S9\""), StandardCharsets.UTF_8);
		final IllegalStateException unknown = Assertions.assertThrows(IllegalStateException.class, () -> HistoryPack.fromDirectory(directory));
		Assertions.assertTrue(unknown.getMessage().contains("S9"), unknown.getMessage());

		//an entry without a source
		Files.writeString(jurisdictions, Files.readString(jurisdictions).replace("[\"S9\"]", "[]"), StandardCharsets.UTF_8);
		final IllegalStateException none = Assertions.assertThrows(IllegalStateException.class, () -> HistoryPack.fromDirectory(directory));
		Assertions.assertTrue(none.getMessage().contains("no source"), none.getMessage());

		//a file that is missing
		Files.delete(directory.resolve("events.json"));
		Assertions.assertThrows(IllegalStateException.class, () -> HistoryPack.fromDirectory(directory));
	}

}

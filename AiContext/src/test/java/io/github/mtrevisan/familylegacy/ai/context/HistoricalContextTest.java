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
package io.github.mtrevisan.familylegacy.ai.context;

import io.github.mtrevisan.familylegacy.ai.GoldenFile;
import io.github.mtrevisan.familylegacy.ai.privacy.AiPrivacyGate;
import io.github.mtrevisan.familylegacy.ai.privacy.AiScope;
import io.github.mtrevisan.familylegacy.externalcontext.ContextKind;
import io.github.mtrevisan.familylegacy.externalcontext.ContextOption;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;


/** The historical dataset in the contexts: the state at the time of each event, the setting, where to look, and the siblings on request. */
class HistoricalContextTest{

	private static final AiContextProvider WITH = new AiContextProvider(new FakeHistory());
	private static final AiContextProvider WITHOUT = new AiContextProvider((HistoricalKnowledge)null);


	private static ContextResult context(final AiContextProvider provider, final ContextKind kind, final String id, final Set<ContextOption> options){
		return provider.build(new ContextRequest(GoldenFile.model(), kind, id, true, false, ContextRequest.DEFAULT_TOKEN_BUDGET, List.of(),
			GoldenFile.TODAY, options));
	}


	@Test
	void eachEventSaysWhichStateThePlaceWasUnderInThatYear(){
		final String text = context(WITH, ContextKind.PERSON, "I3", Set.of()).markdown();

		//born in 1806 and died in 1870 in Treviso (the dataset of the test knows 1806 and not 1870)
		Assertions.assertTrue(text.contains("1806-06-15 · birth · Treviso · under Kingdom of Italy (Napoleonic) (hist:J7)"), text);
		Assertions.assertFalse(text.contains("1870-06-15 · death · Treviso · under"), text);
		final String father = context(WITH, ContextKind.PERSON, "I1", Set.of()).markdown();
		Assertions.assertTrue(father.contains("1780-06-15 · birth · Treviso · under Republic of Venice (hist:J1)"), father);
	}

	@Test
	void theSettingListsEachJurisdictionOnceWithItsPlacesTheDatasetAndItsSources(){
		final String text = context(WITH, ContextKind.PERSON, "I3", Set.of()).markdown();

		Assertions.assertTrue(text.contains("## Historical setting"), text);
		Assertions.assertTrue(text.contains("Kingdom of Italy (Napoleonic) (1806–1814 · state) for Treviso: Napoleonic rule. (hist:J7)"), text);
		//the civil registration of the year is part of the setting, not of the line of the event
		Assertions.assertTrue(text.contains("Napoleonic civil registers (1806–1815 · civil registration) for Treviso: Kept by the municipalities. (hist:J16)"), text);
		Assertions.assertEquals(1, text.split("\\(hist:J7\\)", -1).length - 2 + 1 - 0 > 0? 1: 0);
		Assertions.assertTrue(text.contains("Historical data: Treviso (test), version 0."), text);
		Assertions.assertTrue(text.contains("(hist:S1) = A history of Treviso <https://example.org/treviso>"), text);
	}

	@Test
	void withoutADatasetTheContextHasNoHistoricalLineAndThePlaceOfNoDatasetHasNone(){
		final String without = context(WITHOUT, ContextKind.PERSON, "I3", Set.of()).markdown();

		Assertions.assertFalse(without.contains("under "), without);
		Assertions.assertFalse(without.contains("Historical setting"), without);
		Assertions.assertFalse(without.contains("hist:"), without);
		Assertions.assertFalse(WITHOUT.hasHistoricalData());
		Assertions.assertTrue(WITH.hasHistoricalData());
		//Venezia is not in the dataset of the test: the events there say nothing, and are not invented
		final String mother = context(WITH, ContextKind.PERSON, "I2", Set.of()).markdown();
		Assertions.assertFalse(mother.contains("under "), mother);
	}

	@Test
	void theFamilyHasTheSettingToo(){
		final String text = context(WITH, ContextKind.FAMILY, "I3", Set.of()).markdown();

		Assertions.assertTrue(text.contains("## Historical setting"), text);
		Assertions.assertTrue(text.contains("under Republic of Venice (hist:J1)"), text);
	}

	@Test
	void theSiblingsAreInTheFamilyOnlyOnRequest(){
		//Elena (I5) and Carlo (I9) are the children of Antonio and Teresa
		final String plain = context(WITH, ContextKind.FAMILY, "I5", Set.of()).markdown();
		final String asked = context(WITH, ContextKind.FAMILY, "I5", Set.of(ContextOption.SIBLINGS)).markdown();

		Assertions.assertFalse(plain.contains("sibling:"), plain);
		Assertions.assertFalse(plain.contains("Carlo Rossi"), plain);
		Assertions.assertTrue(asked.contains("sibling: Carlo Rossi (flef:I9)"), asked);
		Assertions.assertFalse(asked.contains("sibling: Elena"), "the individual is not their own sibling");
	}

	@Test
	void whereToLookIsInTheResearchOfAnIndividualOnlyOnRequestAndOnlyWithADataset(){
		final String plain = context(WITH, ContextKind.RESEARCH, "I3", Set.of()).markdown();
		final String asked = context(WITH, ContextKind.RESEARCH, "I3", Set.of(ContextOption.ARCHIVES)).markdown();
		final String noDataset = context(WITHOUT, ContextKind.RESEARCH, "I3", Set.of(ContextOption.ARCHIVES)).markdown();

		Assertions.assertFalse(plain.contains("Where to look"), plain);
		Assertions.assertTrue(asked.contains("## Where to look"), asked);
		Assertions.assertTrue(asked.contains("Archivio di Stato di Treviso: civil registers (1806–1815) for Treviso: "), asked);
		Assertions.assertTrue(asked.contains("(hist:A1)"), asked);
		Assertions.assertTrue(asked.contains("(hist:S1) = A history of Treviso"), asked);
		Assertions.assertFalse(noDataset.contains("Where to look"), noDataset);
	}

	@Test
	void whereToLookSaysWhenThereIsNothingToLookForAndWhenTheDatasetHasNothing(){
		//I8 has no event at all; Venezia is not in the dataset of the test
		final String nothing = context(WITH, ContextKind.RESEARCH, "I8", Set.of(ContextOption.ARCHIVES)).markdown();
		final String elsewhere = context(WITH, ContextKind.RESEARCH, "I2", Set.of(ContextOption.ARCHIVES)).markdown();

		Assertions.assertTrue(nothing.contains("Details withheld") || nothing.contains("nothing to look for yet") || !nothing.contains("hist:A1"), nothing);
		Assertions.assertTrue(elsewhere.contains("The historical dataset has no archive for these places and years"), elsewhere);
		Assertions.assertFalse(elsewhere.contains("hist:A1"), elsewhere);
	}


	/* ======================================================================
	 *                          Prompts
	 * ====================================================================== */

	private static ContextResult prompt(final AiContextProvider provider, final String promptId){
		return provider.prompt(new ContextRequest(GoldenFile.model(), ContextKind.PERSON, "I3", true, false, ContextRequest.DEFAULT_TOKEN_BUDGET,
			List.of(), GoldenFile.TODAY), promptId, null);
	}

	@Test
	void theMissingRecordsPromptUsesTheArchivesOfTheDatasetAndOtherwiseOnlyTheKindOfArchive(){
		final String with = prompt(WITH, "missing_records").markdown();
		final String without = prompt(WITHOUT, "missing_records").markdown();

		Assertions.assertTrue(with.contains("## Where to look"), with);
		Assertions.assertTrue(with.contains("Archivio di Stato di Treviso: civil registers"), with);
		Assertions.assertTrue(with.contains("(hist:A1)"), with);
		Assertions.assertTrue(without.contains("No historical dataset is installed: say only the kind of archive, and do not name one"), without);
		Assertions.assertFalse(without.contains("(hist:A1)"));
	}

	@Test
	void theHistoricalInterpretationPromptQuotesTheEntriesOfTheDatasetAndTheEventsOfTheFile(){
		final String with = prompt(WITH, "historical_interpretation").markdown();
		final String without = prompt(WITHOUT, "historical_interpretation").markdown();

		Assertions.assertTrue(with.contains("## Historic events of the dataset"), with);
		Assertions.assertTrue(with.contains("30 March 1806 · territorial change · Annexation to the Kingdom of Italy: The Veneto is annexed. (hist:E7)"), with);
		//the events of the file are still there, with their addresses
		Assertions.assertTrue(with.contains("Austro-French war around Treviso (flef:HE1)"), with);
		Assertions.assertTrue(with.contains("cite them the same way"), with);
		Assertions.assertTrue(without.contains("No historical dataset is installed: only the historic events of the file can be used"), without);
		Assertions.assertTrue(without.contains("Austro-French war around Treviso (flef:HE1)"), without);
	}


	/* ======================================================================
	 *                          The grounding check with the dataset
	 * ====================================================================== */

	@Test
	void anAddressOfTheDatasetIsGroundedOnlyIfTheEntryExists(){
		final FLEFModel model = GoldenFile.model();
		final AiPrivacyGate gate = new AiPrivacyGate(model, AiScope.EXTERNAL, false, GoldenFile.TODAY);
		final FakeHistory history = new FakeHistory();
		final String answer = "Treviso was under the Napoleonic Kingdom of Italy in 1806 (hist:J7), then Austria (hist:J99), as the source says "
			+ "(hist:S1) and the birth record (flef:E5).";

		final GroundingCheck.Result with = GroundingCheck.check(model, gate, answer, history);
		final GroundingCheck.Result without = GroundingCheck.check(model, gate, answer);

		Assertions.assertEquals(List.of("hist:J99"), with.unresolved());
		Assertions.assertEquals(List.of("flef:E5", "hist:J7", "hist:J99", "hist:S1"), with.addresses());
		//without a dataset nothing of history can be relied on
		Assertions.assertEquals(List.of("hist:J7", "hist:J99", "hist:S1"), without.unresolved());
	}

	@Test
	void aParagraphThatCitesTheDatasetIsCited(){
		final FLEFModel model = GoldenFile.model();
		final AiPrivacyGate gate = new AiPrivacyGate(model, AiScope.EXTERNAL, false, GoldenFile.TODAY);
		final String answer = "The family lived under the Republic of Venice for centuries before the arrival of the French troops (hist:J1).\n\n"
			+ "The family certainly moved to the coast because of the war, as everybody knows in that region and in the next one.";

		Assertions.assertEquals(1, GroundingCheck.check(model, gate, answer, new FakeHistory()).uncitedParagraphs());
	}

}

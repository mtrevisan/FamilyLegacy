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
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ContextKind;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;


/** The context for an AI: what is in it, what is not, that it is deterministic, and that it keeps to the budget. */
class AiContextProviderTest{

	private static final AiContextProvider PROVIDER = new AiContextProvider();
	private static final List<ContextFinding> FINDINGS = List.of(
		new ContextFinding("gap.unsourced_vital_event", "information", "The birth has no source", "Nothing says where it comes from",
			List.of("I3", "E5")),
		new ContextFinding("chronology.child_before_parent", "warning", "A child before a parent", "Check the dates", List.of("I5", "I3")),
		new ContextFinding("gap.no_death_probable_relatives", "information", "No death for Paolo Verdi", "He may have died", List.of("I6")));


	private static ContextResult build(final FLEFModel model, final ContextKind kind, final String id, final boolean external,
			final boolean freeText, final int budget){
		return PROVIDER.build(new ContextRequest(model, kind, id, external, freeText, budget, FINDINGS, GoldenFile.TODAY));
	}

	private static ContextResult build(final ContextKind kind, final String id, final boolean external){
		return build(GoldenFile.model(), kind, id, external, false, ContextRequest.DEFAULT_TOKEN_BUDGET);
	}


	@Test
	void aPersonIsDescribedByDataRelativesTimelineSourcesAndEvidence(){
		final ContextResult result = build(ContextKind.PERSON, "I1", true);

		Assertions.assertTrue(result.isAvailable());
		final String text = result.markdown();
		Assertions.assertTrue(text.startsWith("# Person: Giovanni Rossi (flef:I1)"), text);
		for(final String expected : List.of("Sex: male", "Lived: 1780–1840", "Spouse: Maria Bianchi (flef:I2)",
				"Child: Antonio Rossi (flef:I3)", "## Timeline", "birth", "Treviso", "Parish register of Treviso (flef:S1)",
				"military_rank: capitano", "## Evidence", "supported and uncontested", "(flef:E1)")){
			Assertions.assertTrue(text.contains(expected), expected + " is missing in:\n" + text);
		}
		//the national identification number is confidential: never
		Assertions.assertFalse(text.contains("XYZ123"), text);
		Assertions.assertFalse(text.contains("national_id"), text);
	}

	@Test
	void theTimelineIsInChronologicalOrderAndNamesTheOthersWhoTookPart(){
		final String text = build(ContextKind.PERSON, "I1", true).markdown();

		final int birth = text.indexOf("1780-06-15");
		final int marriage = text.indexOf("1805-06-15");
		final int death = text.indexOf("1840-06-15");
		Assertions.assertTrue(birth >= 0 && birth < marriage && marriage < death, text);
		Assertions.assertTrue(text.contains("with Maria Bianchi (flef:I2) as principal"), text);
	}

	@Test
	void outsideAnIndividualWhoMayBeLivingIsOnlyAnIdentifier(){
		final ContextResult result = build(ContextKind.PERSON, "I6", true);

		Assertions.assertTrue(result.isAvailable());
		Assertions.assertTrue(result.markdown().contains("Living (flef:I6)"), result.markdown());
		Assertions.assertTrue(result.markdown().contains("Details withheld"), result.markdown());
		for(final String secret : List.of("Paolo", "Verdi", "1930")){
			Assertions.assertFalse(result.markdown().contains(secret), secret + " in:\n" + result.markdown());
			Assertions.assertFalse(result.json().contains(secret), secret + " in the JSON");
		}
	}

	@Test
	void onTheMachineTheSameIndividualIsDescribed(){
		final String text = build(ContextKind.PERSON, "I6", false).markdown();

		Assertions.assertTrue(text.contains("Paolo Verdi"), text);
		Assertions.assertTrue(text.contains("1930"), text);
	}

	@Test
	void theRelativesThatMayBeLivingAreMaskedAndTheOnesThatMustNotBeGivenAreLeftOut(){
		final String text = build(ContextKind.PERSON, "I7", false).markdown();
		final String outside = build(ContextKind.PERSON, "I3", true).markdown();

		Assertions.assertTrue(text.contains("Parent: Paolo Verdi (flef:I6)"), text);
		//Luigia (I4) declared that she must not be given, her brother does not say so: she is simply not there
		Assertions.assertTrue(outside.contains("Parent: Giovanni Rossi (flef:I1)"), outside);
		Assertions.assertFalse(outside.contains("Luigia"), outside);
	}

	@Test
	void aRecordThatMayNotBeGivenOrThatIsNotThereHasNoContext(){
		final ContextResult restricted = build(ContextKind.PERSON, "I4", true);
		final ContextResult missing = build(ContextKind.PERSON, "I99", true);

		Assertions.assertFalse(restricted.isAvailable());
		Assertions.assertTrue(restricted.problem().contains("may not be given"), restricted.problem());
		Assertions.assertEquals("", restricted.markdown());
		Assertions.assertFalse(missing.isAvailable());
		Assertions.assertTrue(missing.problem().contains("There is no individual"), missing.problem());
		//and on the machine she is described
		Assertions.assertTrue(build(ContextKind.PERSON, "I4", false).isAvailable());
	}

	@Test
	void theFreeTextIsGivenOnlyIfTheUserAllowedIt(){
		final FLEFModel model = GoldenFile.model();

		final ContextResult without = build(model, ContextKind.PERSON, "I3", true, false, ContextRequest.DEFAULT_TOKEN_BUDGET);
		final ContextResult with = build(model, ContextKind.PERSON, "I3", true, true, ContextRequest.DEFAULT_TOKEN_BUDGET);

		Assertions.assertFalse(without.markdown().contains("farmer"), without.markdown());
		Assertions.assertTrue(without.omitted().stream().anyMatch(note -> note.contains("free texts")), without.omitted().toString());
		Assertions.assertTrue(with.markdown().contains("Worked as a farmer"), with.markdown());
	}

	@Test
	void theFindingsAboutTheRecordsAreGivenUnlessTheyAreAboutSomebodyWhoMustBeMasked(){
		final String text = build(ContextKind.PERSON, "I3", true).markdown();
		final String living = build(ContextKind.PERSON, "I6", true).markdown();

		Assertions.assertTrue(text.contains("The birth has no source"), text);
		Assertions.assertTrue(text.contains("A child before a parent"), text);
		//a finding about the living is not given outside: its text has the name in it
		Assertions.assertFalse(living.contains("No death for Paolo Verdi"), living);
		Assertions.assertTrue(build(ContextKind.PERSON, "I6", false).markdown().contains("No death for Paolo Verdi"));
	}

	@Test
	void theResearchOfAPersonListsTheOpenQuestionsTheTasksAndTheArchives(){
		final String text = build(ContextKind.RESEARCH, "I3", true).markdown();

		Assertions.assertTrue(text.contains("# Research about Antonio Rossi (flef:I3)"), text);
		Assertions.assertTrue(text.contains("## Open questions"), text);
		//the title of a question is free text: not given outside unless allowed
		Assertions.assertTrue(text.contains("(text withheld) (flef:RQ1)"), text);
		Assertions.assertTrue(text.contains("high priority"), text);
		Assertions.assertTrue(text.contains("due 2027-01-31"), text);
		Assertions.assertTrue(text.contains("## Gaps of the proof"), text);
		//the archives are the ones of the sources the individual cites: Antonio cites none, his father does
		Assertions.assertFalse(text.contains("Archivio di Stato"), text);
		Assertions.assertTrue(build(ContextKind.RESEARCH, "I1", true).markdown().contains("Archivio di Stato di Treviso (flef:REP1)"));

		final ContextResult allowed = build(GoldenFile.model(), ContextKind.RESEARCH, "I3", true, true, ContextRequest.DEFAULT_TOKEN_BUDGET);
		Assertions.assertTrue(allowed.markdown().contains("Where was Antonio baptised (flef:RQ1)"), allowed.markdown());
		Assertions.assertTrue(allowed.markdown().contains("Search the baptism register"), allowed.markdown());
	}

	@Test
	void theResearchOfTheWholeFileDoesNotNameTheLivingEither(){
		final ContextResult result = build(GoldenFile.model(), ContextKind.RESEARCH, null, true, true, ContextRequest.DEFAULT_TOKEN_BUDGET);

		Assertions.assertTrue(result.isAvailable());
		Assertions.assertTrue(result.markdown().startsWith("# Research of the file"), result.markdown());
		Assertions.assertTrue(result.markdown().contains("Where was Antonio baptised"), result.markdown());
		Assertions.assertFalse(result.markdown().contains("Paolo"), result.markdown());
		Assertions.assertFalse(result.markdown().contains("No death for"), result.markdown());
	}

	@Test
	void theFamilyHasMembersChronologyMovementsCoverageAndWhatIsMissing(){
		final String text = build(ContextKind.FAMILY, "I3", true).markdown();

		Assertions.assertTrue(text.startsWith("# Family of Antonio Rossi (flef:I3)"), text);
		for(final String expected : List.of("parent: Giovanni Rossi (flef:I1)", "parent: Maria Bianchi (flef:I2)",
				"spouse: Teresa Gallo (flef:I10)", "child: Elena Rossi (flef:I5)", "child: Carlo Rossi (flef:I9)",
				"## Chronology", "## Movements", "Padova", "## Source coverage", "Vital events with a source:", "birth NOT cited",
				"## Conflicts")){
			Assertions.assertTrue(text.contains(expected), expected + " is missing in:\n" + text);
		}
		//the chronology starts with the oldest event of the members
		Assertions.assertTrue(text.indexOf("1780") < text.indexOf("1915"), text);
		Assertions.assertTrue(text.contains("A child before a parent"), text);
	}

	@Test
	void theSameFileAndTheSameRequestGiveTheSameContext(){
		for(final ContextKind kind : ContextKind.values()){
			final ContextResult first = build(kind, "I3", true);
			final ContextResult second = build(kind, "I3", true);

			Assertions.assertEquals(first, second, kind.toString());
		}
	}

	@Test
	void theContextKeepsToTheBudgetByLeavingOutWholeSectionsAndSaysWhich(){
		final ContextResult full = build(GoldenFile.model(), ContextKind.PERSON, "I3", false, true, ContextRequest.DEFAULT_TOKEN_BUDGET);
		final ContextResult small = build(GoldenFile.model(), ContextKind.PERSON, "I3", false, true, 250);

		Assertions.assertTrue(full.omitted().isEmpty(), full.omitted().toString());
		Assertions.assertTrue(small.estimatedTokens() < full.estimatedTokens());
		Assertions.assertTrue(small.estimatedTokens() <= 250, "" + small.estimatedTokens());
		Assertions.assertTrue(small.markdown().contains("## Identity"), small.markdown());
		Assertions.assertTrue(small.markdown().contains("## What is not in this context"), small.markdown());
		Assertions.assertTrue(small.omitted().stream().anyMatch(note -> note.contains("to fit in the budget")), small.omitted().toString());
		//the first thing to go is the least important: the media and the notes, before the family and the timeline
		Assertions.assertFalse(small.markdown().contains("## Notes and stories"), small.markdown());
		Assertions.assertTrue(small.markdown().contains("## Family"), small.markdown());
	}

	@Test
	void theJsonHasTheSameSectionsAndTheAddressesTheyName(){
		final ContextResult result = build(ContextKind.PERSON, "I1", true);

		final Map<String, Object> json = MiniJson.parseObject(result.json());
		Assertions.assertEquals("person", json.get("kind"));
		Assertions.assertEquals("flef:I1", json.get("subject"));
		final List<?> sections = (List<?>)json.get("sections");
		Assertions.assertTrue(sections.size() >= 5);
		boolean found = false;
		for(final Object section : sections)
			for(final Object address : (List<?>)((Map<?, ?>)section).get("addresses"))
				found |= ("flef:E1".equals(address) && RecordAddress.parse((String)address).isPresent());
		Assertions.assertTrue(found, result.json());
	}

	@Test
	void everyAddressInTheContextIsOfARecordOfTheFileThatMayBeNamed(){
		final FLEFModel model = GoldenFile.model();
		for(final ContextKind kind : ContextKind.values()){
			final ContextResult result = build(model, kind, "I3", true, true, ContextRequest.DEFAULT_TOKEN_BUDGET);

			for(final RecordAddress address : RecordAddress.findAll(result.markdown())){
				Assertions.assertTrue(address.exists(model), address + " is not a record of the file (" + kind + ")");
				Assertions.assertNotEquals("I4", address.id());
				Assertions.assertNotEquals("I6", address.id());
			}
		}
	}

}

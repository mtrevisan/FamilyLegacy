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
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.externalcontext.PromptInfo;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;


/** The genealogy prompts: what they ask, what they carry, that they are grounded, and that the privacy of the context is the same. */
class GenealogyPromptsTest{

	private static final AiContextProvider PROVIDER = new AiContextProvider();


	private static ContextResult prompt(final String promptId, final String individualId, final boolean external, final boolean freeText,
			final String focus){
		return PROVIDER.prompt(new ContextRequest(GoldenFile.model(), (individualId != null? ContextKind.PERSON: ContextKind.RESEARCH), individualId, external, freeText,
			ContextRequest.DEFAULT_TOKEN_BUDGET, List.of(), GoldenFile.TODAY), promptId, focus);
	}


	@Test
	void thePromptsAreSixAndEachDeclaresTheContextItNeedsAndItsBudget(){
		final List<PromptInfo> prompts = PROVIDER.prompts();

		Assertions.assertEquals(List.of("missing_records", "conflict_analysis", "migration_analysis", "evidence_review", "research_planning",
			"historical_interpretation"), prompts.stream()
				.map(PromptInfo::id)
				.toList());
		for(final PromptInfo info : prompts){
			Assertions.assertFalse(info.title().isBlank());
			Assertions.assertFalse(info.description().isBlank());
			Assertions.assertTrue(info.tokenBudget() >= 6000, info.id());
		}
		Assertions.assertEquals(ContextKind.FAMILY, prompts.get(2).kind());
		Assertions.assertEquals(ContextKind.RESEARCH, prompts.get(4).kind());
		Assertions.assertFalse(prompts.get(4).needsIndividual());
		Assertions.assertTrue(prompts.get(0).needsIndividual());
	}

	@Test
	@SuppressWarnings("unchecked")
	void everyGoldenPromptHasWhatItMustHaveAndNothingItMustNot(){
		final List<String> failures = new ArrayList<>();
		for(final Object item : (List<Object>)MiniJson.parse(GoldenFile.resource("/golden/prompts.json"))){
			final Map<String, Object> entry = (Map<String, Object>)item;
			final String id = (String)entry.get("id");
			final ContextResult result = prompt((String)entry.get("prompt"), id, true, false, null);
			final String label = entry.get("prompt") + " for " + id;

			if(!result.isAvailable()){
				failures.add(label + ": no prompt: " + result.problem());
				continue;
			}
			for(final Object text : (List<Object>)entry.get("mustContain"))
				if(!result.markdown().contains((String)text))
					failures.add(label + ": missing '" + text + "'");
			for(final Object text : (List<Object>)entry.get("mustNotContain"))
				if(result.markdown().contains((String)text))
					failures.add(label + ": must not contain '" + text + "'");
			//nothing about the living or the confidential, in any prompt
			for(final String secret : List.of("Paolo", "Verdi", "XYZ123", "Luigia"))
				if(result.markdown().contains(secret))
					failures.add(label + ": leaks '" + secret + "'");
		}
		Assertions.assertEquals(List.of(), failures);
	}

	@Test
	void everyPromptCarriesTheRulesOfGroundingAndStaysInItsBudget(){
		for(final PromptInfo info : PROVIDER.prompts()){
			final ContextResult result = prompt(info.id(), (info.needsIndividual()? "I3": null), true, false, null);

			Assertions.assertTrue(result.isAvailable(), info.id() + ": " + result.problem());
			Assertions.assertTrue(result.markdown().contains("## How to answer"), info.id());
			Assertions.assertTrue(result.markdown().contains("Name every record you rely on by its address"), info.id());
			Assertions.assertTrue(result.markdown().contains("FACT"), info.id());
			Assertions.assertTrue(result.markdown().contains("check_answer"), info.id());
			Assertions.assertTrue(result.markdown().contains("## What to give back"), info.id());
			//the rules and the task take a thousand tokens or so, on top of the budget of the context
			Assertions.assertTrue(result.estimatedTokens() <= info.tokenBudget() + 1500, info.id() + ": " + result.estimatedTokens());
			Assertions.assertEquals(info.id(), MiniJson.parseObject(result.json()).get("prompt"));
		}
	}

	@Test
	void theBudgetOfTheRequestCutsTheContextNotTheRules(){
		final ContextResult small = PROVIDER.prompt(new ContextRequest(GoldenFile.model(), ContextKind.PERSON, "I3", true, false, 500, List.of(),
			GoldenFile.TODAY), "evidence_review", null);

		Assertions.assertTrue(small.markdown().contains("## How to answer"));
		Assertions.assertTrue(small.markdown().contains("What is not in this context"), small.markdown());
		Assertions.assertFalse(small.omitted().isEmpty());
	}

	@Test
	void whatTheResearcherWantsToKnowIsInThePromptOnlyWhenGiven(){
		final ContextResult focused = prompt("missing_records", "I3", true, false, "  the baptism of Antonio  ");
		final ContextResult plain = prompt("missing_records", "I3", true, false, "   ");

		Assertions.assertTrue(focused.markdown().contains("## What the researcher wants to know in particular\n\nthe baptism of Antonio"),
			focused.markdown());
		Assertions.assertFalse(plain.markdown().contains("in particular"));
	}

	@Test
	void aPromptThatCannotBeMadeSaysWhy(){
		Assertions.assertTrue(prompt("nothing", "I3", true, false, null).problem().contains("use one of"));
		Assertions.assertTrue(prompt("missing_records", null, true, false, null).problem().contains("give its address"));
		//Luigia asked not to be given; and there is no I99
		Assertions.assertTrue(prompt("missing_records", "I4", true, false, null).problem().contains("may not be given"));
		Assertions.assertTrue(prompt("missing_records", "I99", true, false, null).problem().contains("There is no individual"));
		Assertions.assertTrue(prompt("missing_records", "I4", false, false, null).isAvailable());
	}

	@Test
	void aPromptAboutSomebodyWhoMayBeLivingIsNotMadeOutOfTheirData(){
		final ContextResult outside = prompt("missing_records", "I6", true, false, null);
		final ContextResult here = prompt("missing_records", "I6", false, false, null);

		Assertions.assertTrue(outside.markdown().contains("Living (flef:I6)"));
		Assertions.assertTrue(outside.markdown().contains("Details withheld"));
		Assertions.assertFalse(outside.markdown().contains("Paolo"));
		Assertions.assertTrue(here.markdown().contains("Paolo Verdi"));
	}

	@Test
	void theSamePromptTwiceIsTheSameText(){
		for(final PromptInfo info : PROVIDER.prompts())
			Assertions.assertEquals(prompt(info.id(), (info.needsIndividual()? "I3": null), true, false, null),
				prompt(info.id(), (info.needsIndividual()? "I3": null), true, false, null), info.id());
	}


	/* ======================================================================
	 *                          The grounding check
	 * ====================================================================== */

	@Test
	void anAnswerThatCitesRealRecordsPassesAndAnInventedOrWithheldOneDoesNot(){
		final FLEFModel model = GoldenFile.model();
		final AiPrivacyGate gate = new AiPrivacyGate(model, AiScope.EXTERNAL, false, GoldenFile.TODAY);

		final GroundingCheck.Result good = GroundingCheck.check(model, gate, "FACT: Antonio was born in 1806 (flef:E5), son of [Giovanni](flef:I1).");
		final GroundingCheck.Result bad = GroundingCheck.check(model, gate, "He was born in flef:E5, died in flef:E99, and his sister flef:I4 "
			+ "was born in flef:E10, near flef:I1.");

		Assertions.assertTrue(good.passed());
		Assertions.assertEquals(List.of("flef:E5", "flef:I1"), good.addresses());
		Assertions.assertFalse(bad.passed());
		//E99 does not exist, I4 asked not to be given, E10 is the birth of somebody who may be living: not told apart
		Assertions.assertEquals(List.of("flef:E99", "flef:I4", "flef:E10"), bad.unresolved());
	}

	@Test
	void theParagraphsThatSaySomethingAndCiteNothingAreCounted(){
		final FLEFModel model = GoldenFile.model();
		final AiPrivacyGate gate = new AiPrivacyGate(model, AiScope.EXTERNAL, false, GoldenFile.TODAY);
		final String answer = "# Findings\n\nThe family certainly moved to the coast because of the war, as everybody knows in that region.\n\n"
			+ "Antonio was baptised at the parish church, as shown by the register (flef:S1) that the family used.\n\n- short item";

		final GroundingCheck.Result result = GroundingCheck.check(model, gate, answer);

		Assertions.assertEquals(1, result.uncitedParagraphs());
		Assertions.assertTrue(result.uncitedExamples().getFirst().startsWith("The family certainly moved"));
		//it does not fail the check: it says that the answer should be looked at
		Assertions.assertTrue(result.passed());
		Assertions.assertEquals(0, GroundingCheck.check(model, gate, "").uncitedParagraphs());
		Assertions.assertTrue(GroundingCheck.check(model, gate, null).addresses().isEmpty());
	}

}

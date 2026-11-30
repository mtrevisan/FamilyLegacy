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
package io.github.mtrevisan.familylegacy.ai;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.search.query.QueryCondition;
import io.github.mtrevisan.familylegacy.search.query.QueryEvaluator;
import io.github.mtrevisan.familylegacy.search.query.QueryGroup;
import io.github.mtrevisan.familylegacy.search.query.QueryJson;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;


/** The questions with a known answer on the golden file: the structured search must find exactly the expected records. */
class GoldenQuestionsTest{

	@Test
	void everyGoldenQuestionHasItsKnownAnswer(){
		final FLEFModel model = GoldenFile.model();
		final List<?> questions = (List<?>)MiniJson.parse(GoldenFile.resource("/golden/questions.json"));
		Assertions.assertTrue(questions.size() >= 10);

		final List<String> failures = new ArrayList<>();
		for(final Object item : questions){
			final Map<?, ?> entry = (Map<?, ?>)item;
			@SuppressWarnings("unchecked")
			final QueryNode query = QueryJson.fromMap((Map<String, Object>)entry.get("query"));
			final List<String> actual = QueryEvaluator.evaluate(model, query);
			@SuppressWarnings("unchecked")
			final List<String> expected = (List<String>)entry.get("expected");
			//the order of the answer is the one of the file: compare as sets
			if(actual.size() != expected.size() || !actual.containsAll(expected))
				failures.add(entry.get("question") + ": expected " + expected + ", found " + actual);
		}
		Assertions.assertEquals(List.of(), failures);
	}

	@Test
	void theTagsAreNotInTheFileAndTheSearchStillSeesThem(){
		final FLEFModel model = GoldenFile.model();
		model.tags().set("I3", List.of("Brick Wall"));
		model.tags().set("I8", List.of("brick wall", "To Verify"));

		Assertions.assertEquals(List.of("I3", "I8"),
			QueryEvaluator.evaluate(model, new QueryCondition.HasTags(List.of("Brick Wall"))));
		Assertions.assertEquals(List.of("I8"),
			QueryEvaluator.evaluate(model, new QueryCondition.HasTags(List.of("Brick Wall", "to verify"))));
	}

	@Test
	void aGroupWithNoConditionHoldsForEverybodyAndOrAndNotAreAsExpected(){
		final QueryEvaluator evaluator = new QueryEvaluator(GoldenFile.model());
		final QueryNode male = new QueryCondition.SexIs(SexType.MALE);
		final QueryNode bornInTreviso = new QueryCondition.EventMatches("birth", null, null, "treviso");

		Assertions.assertEquals(10, evaluator.evaluate(QueryGroup.all()).size());
		Assertions.assertEquals(List.of("I1", "I3", "I6", "I9"), evaluator.evaluate(QueryGroup.all(male, bornInTreviso)));
		Assertions.assertEquals(List.of("I1", "I3", "I5", "I6", "I7", "I9"), evaluator.evaluate(bornInTreviso));
		Assertions.assertEquals(List.of("I2", "I4", "I5", "I7", "I10"), evaluator.evaluate(QueryGroup.not(male)));
		Assertions.assertEquals(List.of("I1", "I2", "I3", "I4", "I5", "I6", "I7", "I9"),
			evaluator.evaluate(QueryGroup.any(bornInTreviso, new QueryCondition.EventMatches("birth", null, null, "venezia"))));
	}

	@Test
	void aMistakeInTheJsonOfASearchIsToldInWords(){
		final IllegalArgumentException unknown = Assertions.assertThrows(IllegalArgumentException.class,
			() -> QueryJson.fromJson("{\"kind\":\"colour\"}"));
		Assertions.assertTrue(unknown.getMessage().contains("colour"), unknown.getMessage());

		final IllegalArgumentException fact = Assertions.assertThrows(IllegalArgumentException.class,
			() -> QueryJson.fromJson("{\"kind\":\"has\",\"fact\":\"hair\"}"));
		Assertions.assertTrue(fact.getMessage().contains("birth_source"), fact.getMessage());

		Assertions.assertThrows(IllegalArgumentException.class, () -> QueryJson.fromJson("{\"kind\":\"event\",\"from\":1900,\"to\":1800}"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> QueryJson.fromJson("not json"));
	}

	@Test
	void aSearchSurvivesTheRoundTripThroughJson(){
		final QueryNode query = QueryGroup.all(
			new QueryCondition.EventMatches("birth", 1700, 1799, "Treviso"),
			QueryGroup.not(new QueryCondition.Has(QueryCondition.Fact.DEATH)),
			new QueryCondition.Related(QueryCondition.Relation.PARENT, new QueryCondition.NameContains("rossi")),
			new QueryCondition.AttributeMatches("occupation", "soldier"),
			new QueryCondition.HasTags(List.of("a", "b")));

		Assertions.assertEquals(query, QueryJson.fromJson(QueryJson.toJson(query)));
	}

}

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

import io.github.mtrevisan.familylegacy.dossier.StoryMentions;
import io.github.mtrevisan.familylegacy.golden.GoldenProject;
import io.github.mtrevisan.familylegacy.individual.IndividualIndex;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordAddress;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.util.List;
import java.util.stream.Stream;


/** The structured search gives the answers somebody wrote by hand for the fixed project of the tests. */
class GoldenQuestionsTest{

	private static List<String> ids(final List<FLEFRecord> records){
		return records.stream()
			.map(FLEFRecord::getId)
			.toList();
	}


	@Test
	void theProjectHasTheQuestionsAndTheIndividualsThatTheyAreAbout(){
		final FLEFModel model = GoldenProject.model();

		Assertions.assertEquals(9, IndividualIndex.of(model).all().size());
		Assertions.assertTrue(GoldenProject.questions().size() >= 15);
		Assertions.assertEquals(GoldenProject.questions().size(),
			GoldenProject.questions().stream().map(GoldenProject.Question::id).distinct().count(), "every question has its own name");
	}

	@TestFactory
	Stream<DynamicTest> everyQuestionHasItsKnownAnswer(){
		final FLEFModel model = GoldenProject.model();

		return GoldenProject.questions().stream()
			.map(question -> DynamicTest.dynamicTest(question.id() + ": " + question.question(),
				() -> Assertions.assertEquals(question.answer(), ids(QueryEvaluator.evaluate(model, question.query())))));
	}

	@Test
	void aQuestionKeptAsTextGivesTheSameAnswerAsBefore(){
		final FLEFModel model = GoldenProject.model();

		for(final GoldenProject.Question question : GoldenProject.questions()){
			final QueryNode again = QueryJson.fromJson(QueryJson.toJson(question.query()));

			Assertions.assertEquals(question.query(), again, question.id());
			Assertions.assertEquals(question.answer(), ids(QueryEvaluator.evaluate(model, again)), question.id());
		}
	}

	@Test
	void theWitnessOfAMarriageDidNotMarry(){
		final IndividualIndex.Entry witness = IndividualIndex.of(GoldenProject.model()).get("I9");

		Assertions.assertTrue(witness.eventsOf("marriage").isEmpty());
		Assertions.assertEquals(1, IndividualIndex.of(GoldenProject.model()).get("I3").eventsOf("marriage").size());
	}

	@Test
	void theRecordsOfTheProjectAreFoundByTheirAddress(){
		final FLEFModel model = GoldenProject.model();

		Assertions.assertEquals("I3", RecordAddress.resolve(model, "flef:I3").getId());
		Assertions.assertEquals("E5", RecordAddress.resolve(model, "[he died](flef:E5)").getId());
		Assertions.assertEquals("P1", RecordAddress.resolve(model, "p1").getId());
		Assertions.assertNull(RecordAddress.resolve(model, "I10"));
	}

	@Test
	void theStoryOfAntonioSpeaksOfHisFatherAndOfHisWife(){
		final FLEFModel model = GoldenProject.model();

		Assertions.assertEquals(List.of("I3"), StoryMentions.of(model, "I1").stream().map(mention -> mention.owner().getId()).toList());
		Assertions.assertEquals(List.of("I3"), StoryMentions.of(model, "I4").stream().map(mention -> mention.owner().getId()).toList());
		Assertions.assertTrue(StoryMentions.of(model, "I2").isEmpty());
	}

}

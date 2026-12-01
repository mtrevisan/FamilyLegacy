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
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The questions that the golden file does not ask: privacy, the dates that are open, the groups, and the changes of the file. */
class QueryEvaluatorTest{

	private static final String AUDIT = "\taudit.creation.date 2020-01-01T00:00:00Z\n";
	private static final String HEADER = "header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion 0.2.0\n\t}\n\tdate 2026-01-01T00:00:00Z\n}\n";


	@AfterEach
	void restoreThePolicy(){
		PrivacyService.setPolicy(PrivacyPolicy.SHOW_ALL);
	}


	private static String person(final String id, final String name, final String extra){
		return "individual " + id + " {\n\tname {\n\t\tpart {\n\t\t\ttype given\n\t\t\tvalue " + name + "\n\t\t}\n\t}\n\tsex male\n" + extra + AUDIT + "}\n";
	}

	private static String birth(final String id, final String individual, final String dateLines){
		return "event " + id + "B {\n\ttype birth\n" + dateLines + "}\n"
			+ "event_participation " + id + "P {\n\tevent " + id + "B\n\tparticipant.individual " + individual + "\n\trole principal\n}\n";
	}

	private static String child(final String id, final String child, final String parent){
		return "relationship " + id + " {\n\tsubject.individual " + child + "\n\ttarget.individual " + parent + "\n\ttype biological_child\n" + AUDIT + "}\n";
	}

	private static List<String> ids(final List<FLEFRecord> records){
		return records.stream()
			.map(FLEFRecord::getId)
			.toList();
	}


	@Test
	void anIndividualThatThePolicyHidesIsNotInTheAnswerNorACountedRelative(){
		final FLEFModel model = new FLEFParser().parse(HEADER
			+ person("I1", "Open", "") + person("I2", "Secret", "\tprivacy.level confidential\n") + person("I3", "Child", "")
			+ child("R1", "I3", "I2"));
		final QueryNode hasParent = new QueryNode.Has(QueryNode.Fact.PARENT);

		Assertions.assertEquals(List.of("I3"), ids(QueryEvaluator.evaluate(model, hasParent)));
		Assertions.assertEquals(List.of("I1", "I2", "I3"), ids(QueryEvaluator.evaluate(model, new QueryNode.Group(QueryNode.Operator.AND, List.of()))));

		PrivacyService.setPolicy(PrivacyPolicy.HIDE_CONFIDENTIAL);

		Assertions.assertEquals(List.of(), ids(QueryEvaluator.evaluate(model, hasParent)), "the parent is hidden, so it is not a parent that is there");
		Assertions.assertEquals(List.of("I1", "I3"), ids(QueryEvaluator.evaluate(model, new QueryNode.Group(QueryNode.Operator.AND, List.of()))));
		Assertions.assertEquals(List.of(), ids(QueryEvaluator.evaluate(model, new QueryNode.Name("secret"))), "its name cannot be found");
		Assertions.assertEquals(List.of(), ids(QueryEvaluator.evaluate(model,
			new QueryNode.Relative(QueryNode.Relation.PARENT, new QueryNode.Name("secret")))), "nor through the ones that have it as a parent");
		Assertions.assertFalse(QueryEvaluator.matches(model, new QueryNode.Name("secret"), model.getRecordById("I2")));
	}

	@Test
	void aDateThatIsOpenIsNotWithinAClosedRangeButMayOverlapIt(){
		final String bornBefore1850 = "\tdate.value.bounded.not_after.value.full_date 1849-12-31\n";
		final String bornAfter1900 = "\tdate.value.bounded.not_before.value.full_date 1900-01-01\n";
		final FLEFModel model = new FLEFParser().parse(HEADER
			+ person("I1", "Early", "") + birth("E1", "I1", bornBefore1850)
			+ person("I2", "Late", "") + birth("E2", "I2", bornAfter1900)
			+ person("I3", "Exact", "") + birth("E3", "I3", "\tdate.value.point.value.full_date 1820-06-01\n")
			+ person("I4", "Undated", "") + birth("E4", "I4", ""));

		final QueryNode before1850 = new QueryNode.EventDate("birth", null, 1849, QueryNode.DateMatch.WITHIN);
		Assertions.assertEquals(List.of("I1", "I3"), ids(QueryEvaluator.evaluate(model, before1850)));
		Assertions.assertEquals(List.of("I2"), ids(QueryEvaluator.evaluate(model,
			new QueryNode.EventDate("birth", 1900, null, QueryNode.DateMatch.WITHIN))));
		//an open start may reach back into any range that ends late enough, but is not inside a range that starts at a year
		Assertions.assertEquals(List.of("I3"), ids(QueryEvaluator.evaluate(model, new QueryNode.EventDate("birth", 1800, 1849, QueryNode.DateMatch.WITHIN))));
		Assertions.assertEquals(List.of("I1", "I3"), ids(QueryEvaluator.evaluate(model, new QueryNode.EventDate("birth", 1800, 1849, QueryNode.DateMatch.OVERLAPS))));
		Assertions.assertEquals(List.of("I2"), ids(QueryEvaluator.evaluate(model, new QueryNode.EventDate("birth", 2000, 2010, QueryNode.DateMatch.OVERLAPS))),
			"an open end reaches any later year");
		Assertions.assertEquals(List.of("I4"), ids(QueryEvaluator.evaluate(model,
			new QueryNode.Group(QueryNode.Operator.AND, List.of(new QueryNode.Has(QueryNode.Fact.BIRTH),
				new QueryNode.Not(new QueryNode.Has(QueryNode.Fact.BIRTH_DATE)))))), "a birth with no date");
	}

	@Test
	void theAnswerFollowsTheChangesOfTheFile(){
		final FLEFModel model = GoldenProject.model();
		final QueryNode oneMoreTag = new QueryNode.Tag("brick wall");
		Assertions.assertEquals(List.of(), ids(QueryEvaluator.evaluate(model, oneMoreTag)));

		model.tags()
			.add("I2", "Brick Wall");
		Assertions.assertEquals(List.of("I2"), ids(QueryEvaluator.evaluate(model, oneMoreTag)));

		model.addRecord(FLEFRecord.createMainRecord("I10", "INDIVIDUAL"));
		Assertions.assertEquals(10, ids(QueryEvaluator.evaluate(model, new QueryNode.Group(QueryNode.Operator.OR, List.of()))).size());
		Assertions.assertEquals(List.of("I10"), ids(QueryEvaluator.evaluate(model, new QueryNode.Not(new QueryNode.Has(QueryNode.Fact.NAME)))));
	}

	@Test
	void aGroupThatAsksNothingIsHeldByEveryone(){
		final FLEFModel model = GoldenProject.model();

		Assertions.assertEquals(9, QueryEvaluator.evaluate(model, new QueryNode.Group(QueryNode.Operator.AND, List.of())).size());
		Assertions.assertEquals(9, QueryEvaluator.evaluate(model, new QueryNode.Group(QueryNode.Operator.OR, List.of())).size());
	}

	@Test
	void anIndividualThatIsNotInTheFileHoldsNothing(){
		final FLEFModel model = GoldenProject.model();

		Assertions.assertFalse(QueryEvaluator.matches(model, new QueryNode.Group(QueryNode.Operator.AND, List.of()), null));
		Assertions.assertFalse(QueryEvaluator.matches(model, new QueryNode.Group(QueryNode.Operator.AND, List.of()), FLEFRecord.createMainRecord("I99", "INDIVIDUAL")));
		Assertions.assertTrue(QueryEvaluator.matches(model, new QueryNode.Name("giovanni"), model.getRecordById("I1")));
	}

	@Test
	void theDifferentKindsOfRelativeAreTold(){
		final FLEFModel model = GoldenProject.model();

		//I5 has the father Antonio (I3) and the mother Lucia (I4)
		Assertions.assertEquals(List.of("I5", "I6"), ids(QueryEvaluator.evaluate(model, new QueryNode.Relative(QueryNode.Relation.FATHER, new QueryNode.Name("antonio")))));
		Assertions.assertEquals(List.of(), ids(QueryEvaluator.evaluate(model, new QueryNode.Relative(QueryNode.Relation.MOTHER, new QueryNode.Name("antonio")))));
		Assertions.assertEquals(List.of("I5", "I6"), ids(QueryEvaluator.evaluate(model, new QueryNode.Relative(QueryNode.Relation.MOTHER, new QueryNode.Name("lucia")))));
		//the child of a child: the grandparents of I5 are Giovanni and Maria, through I3
		Assertions.assertEquals(List.of("I1", "I2"), ids(QueryEvaluator.evaluate(model, new QueryNode.Relative(QueryNode.Relation.CHILD,
			new QueryNode.Relative(QueryNode.Relation.CHILD, new QueryNode.Name("francesco"))))));
	}

}

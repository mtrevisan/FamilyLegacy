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
package io.github.mtrevisan.familylegacy.ui.components.searches.service;

import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;


/** Every part of a search definition has its words, and the words say what the condition asks. */
class QueryLabelsTest{

	@Test
	void everyFactRelationAndMatchHasItsText(){
		for(final QueryNode.Fact fact : QueryNode.Fact.values())
			assertTranslated(QueryLabels.fact(fact), fact);
		for(final QueryNode.Relation relation : QueryNode.Relation.values())
			assertTranslated(QueryLabels.relation(relation), relation);
		for(final QueryNode.DateMatch match : QueryNode.DateMatch.values())
			assertTranslated(QueryLabels.match(match), match);
		for(final SexType sex : SexType.values())
			assertTranslated(QueryLabels.sex(sex), sex);
		for(final ConditionDialog.Kind kind : ConditionDialog.Kind.values())
			assertTranslated(kind.label(), kind);
	}

	private static void assertTranslated(final String text, final Object what){
		Assertions.assertFalse(text.isBlank(), what.toString());
		Assertions.assertFalse(text.startsWith("query.") || text.startsWith("enum."), what + " has no text: " + text);
	}

	@Test
	void everyKindOfNodeIsDescribed(){
		final List<QueryNode> nodes = List.of(
			new QueryNode.Group(QueryNode.Operator.AND, List.of()),
			new QueryNode.Group(QueryNode.Operator.OR, List.of(new QueryNode.Name("x"))),
			new QueryNode.Not(new QueryNode.Name("x")),
			new QueryNode.Name("rossi"),
			new QueryNode.Sex(SexType.MALE),
			new QueryNode.Tag("to verify"),
			new QueryNode.EventDate("birth", 1700, 1799, QueryNode.DateMatch.WITHIN),
			new QueryNode.EventPlace("death", "treviso"),
			new QueryNode.Has(QueryNode.Fact.BIRTH_SOURCE),
			new QueryNode.Attribute("occupation", null),
			new QueryNode.Attribute("occupation", "soldier"),
			new QueryNode.Cites("S1"),
			new QueryNode.Relative(QueryNode.Relation.PARTNER, new QueryNode.Name("x")));

		for(final QueryNode node : nodes)
			assertTranslated(QueryLabels.describe(node), node);
	}

	@Test
	void theYearsAreWrittenWithoutASeparatorOfThousands(){
		final String text = QueryLabels.describe(new QueryNode.EventDate("birth", 1750, 1799, QueryNode.DateMatch.OVERLAPS));

		Assertions.assertTrue(text.contains("1750") && text.contains("1799"), text);
		Assertions.assertTrue(text.toLowerCase(Locale.ROOT).contains("birth"), text);
		Assertions.assertNotEquals(text, QueryLabels.describe(new QueryNode.EventDate("birth", 1750, 1799, QueryNode.DateMatch.WITHIN)),
			"a date that may fall in the years is told apart");
	}

	@Test
	void anOpenRangeIsToldFromWhichSide(){
		final String from = QueryLabels.describe(new QueryNode.EventDate(null, 1800, null, QueryNode.DateMatch.WITHIN));
		final String to = QueryLabels.describe(new QueryNode.EventDate(null, null, 1800, QueryNode.DateMatch.WITHIN));

		Assertions.assertTrue(from.contains("later") && !from.contains("earlier"), from);
		Assertions.assertTrue(to.contains("earlier") && !to.contains("later"), to);
	}

}

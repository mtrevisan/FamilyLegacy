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

import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The changes made to a query while it is built give a new query, and leave the old one as it was. */
class QueryEditTest{

	private static final QueryNode NAME = new QueryNode.Name("rossi");
	private static final QueryNode MALE = new QueryNode.Sex(SexType.MALE);
	private static final QueryNode TAG = new QueryNode.Tag("brick wall");


	private static QueryNode group(final QueryNode.Operator operator, final QueryNode... items){
		return new QueryNode.Group(operator, List.of(items));
	}

	/** ALL of: [name, ANY of: [male, not tag], relative partner: ALL of: [tag]] */
	private static QueryNode sample(){
		return group(QueryNode.Operator.AND, NAME,
			group(QueryNode.Operator.OR, MALE, new QueryNode.Not(TAG)),
			new QueryNode.Relative(QueryNode.Relation.PARTNER, group(QueryNode.Operator.AND, TAG)));
	}


	@Test
	void aPlaceIsFoundByTheStepsDown(){
		final QueryNode root = sample();

		Assertions.assertSame(root, QueryEdit.at(root, List.of()));
		Assertions.assertEquals(NAME, QueryEdit.at(root, List.of(0)));
		Assertions.assertEquals(MALE, QueryEdit.at(root, List.of(1, 0)));
		Assertions.assertEquals(TAG, QueryEdit.at(root, List.of(1, 1, 0)), "the condition a negation is about is its child");
		Assertions.assertEquals(TAG, QueryEdit.at(root, List.of(2, 0, 0)));
		Assertions.assertNull(QueryEdit.at(root, List.of(3)));
		Assertions.assertNull(QueryEdit.at(root, List.of(0, 0)));
		Assertions.assertNull(QueryEdit.at(root, List.of(-1)));
	}

	@Test
	void aNodeIsReplacedWhereverItIs(){
		final QueryNode other = new QueryNode.Has(QueryNode.Fact.NAME);

		final QueryNode changed = QueryEdit.replace(sample(), List.of(1, 1, 0), other);

		Assertions.assertEquals(new QueryNode.Not(other), QueryEdit.at(changed, List.of(1, 1)));
		Assertions.assertEquals(TAG, QueryEdit.at(sample(), List.of(1, 1, 0)), "the query that was changed is not");
		Assertions.assertEquals(other, QueryEdit.replace(sample(), List.of(), other));
		Assertions.assertThrows(IllegalArgumentException.class, () -> QueryEdit.replace(sample(), List.of(9), other));
	}

	@Test
	void aConditionIsAddedToTheGroupItIsAskedFor(){
		final QueryNode added = new QueryNode.Has(QueryNode.Fact.BIRTH);

		//with a group selected: in it; with a condition selected: in the group it is in; with a negation or a relative: in the group they are about
		Assertions.assertEquals(List.of(1), QueryEdit.groupFor(sample(), List.of(1)));
		Assertions.assertEquals(List.of(1), QueryEdit.groupFor(sample(), List.of(1, 0)));
		Assertions.assertEquals(List.of(), QueryEdit.groupFor(sample(), List.of(0)));
		Assertions.assertEquals(List.of(2, 0), QueryEdit.groupFor(sample(), List.of(2)));
		Assertions.assertEquals(List.of(), QueryEdit.groupFor(sample(), null));
		Assertions.assertEquals(List.of(), QueryEdit.groupFor(sample(), List.of(7)));

		final QueryNode inRelative = QueryEdit.add(sample(), QueryEdit.groupFor(sample(), List.of(2)), added);
		Assertions.assertEquals(group(QueryNode.Operator.AND, TAG, added), QueryEdit.at(inRelative, List.of(2, 0)));
		Assertions.assertEquals(4, QueryEdit.children(QueryEdit.add(sample(), List.of(), added)).size());
	}

	@Test
	void aConditionAddedToASingleConditionMakesAGroupOfBoth(){
		final QueryNode result = QueryEdit.add(NAME, QueryEdit.groupFor(NAME, List.of()), MALE);

		Assertions.assertEquals(group(QueryNode.Operator.AND, NAME, MALE), result);
		Assertions.assertEquals(group(QueryNode.Operator.AND, MALE), QueryEdit.add(QueryEdit.empty(), List.of(), MALE));
	}

	@Test
	void aNodeTakenAwayTakesWithItWhatCannotBeWithoutIt(){
		//an item of a group: only it goes
		Assertions.assertEquals(group(QueryNode.Operator.OR, new QueryNode.Not(TAG)), QueryEdit.at(QueryEdit.remove(sample(), List.of(1, 0)), List.of(1)));
		//the condition a negation is about: the negation goes with it
		Assertions.assertEquals(group(QueryNode.Operator.OR, MALE), QueryEdit.at(QueryEdit.remove(sample(), List.of(1, 1, 0)), List.of(1)));
		//the group a relative is about: the relative goes with it
		Assertions.assertEquals(2, QueryEdit.children(QueryEdit.remove(sample(), List.of(2, 0))).size());
		//the root: nothing is asked
		Assertions.assertEquals(QueryEdit.empty(), QueryEdit.remove(sample(), List.of()));
		Assertions.assertThrows(IllegalArgumentException.class, () -> QueryEdit.remove(sample(), List.of(5)));
	}

	@Test
	void aGroupJoinsItsItemsTheOtherWay(){
		final QueryNode toggled = QueryEdit.toggleOperator(sample(), List.of(1));

		Assertions.assertEquals(group(QueryNode.Operator.AND, MALE, new QueryNode.Not(TAG)), QueryEdit.at(toggled, List.of(1)));
		Assertions.assertEquals(sample(), QueryEdit.toggleOperator(toggled, List.of(1)));
		Assertions.assertSame(toggled, QueryEdit.toggleOperator(toggled, List.of(0)), "a condition is not a group: nothing changes");
	}

	@Test
	void aNodeIsNegatedAndNegatedAgain(){
		final QueryNode negated = QueryEdit.negate(sample(), List.of(0));

		Assertions.assertEquals(new QueryNode.Not(NAME), QueryEdit.at(negated, List.of(0)));
		Assertions.assertEquals(sample(), QueryEdit.negate(negated, List.of(0)));
		Assertions.assertEquals(TAG, QueryEdit.at(QueryEdit.negate(sample(), List.of(1, 1)), List.of(1, 1)), "a negation is taken off");
	}

}

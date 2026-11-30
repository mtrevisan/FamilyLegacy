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

import java.util.List;


/**
 * Nodes joined by AND (all must hold) or OR (at least one must hold), the result possibly negated. A group with no node holds for every
 * individual: no condition is no restriction (so that a group being edited does not empty the list).
 *
 * @param operator	How the nodes are joined.
 * @param negated	Whether the result is reversed (NOT).
 * @param children	The nodes.
 */
public record QueryGroup(Operator operator, boolean negated, List<QueryNode> children) implements QueryNode{

	/** How the nodes of a group are joined. */
	public enum Operator{

		AND,
		OR

	}


	public QueryGroup{
		if(operator == null)
			throw new IllegalArgumentException("A group needs an operator");

		children = List.copyOf(children);
	}


	/** @return	A group that holds when all the nodes hold. */
	public static QueryGroup all(final QueryNode... nodes){
		return new QueryGroup(Operator.AND, false, List.of(nodes));
	}

	/** @return	A group that holds when at least one of the nodes holds. */
	public static QueryGroup any(final QueryNode... nodes){
		return new QueryGroup(Operator.OR, false, List.of(nodes));
	}

	/** @return	A group that holds when the node does not. */
	public static QueryGroup not(final QueryNode node){
		return new QueryGroup(Operator.AND, true, List.of(node));
	}

}

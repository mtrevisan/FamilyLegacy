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

import java.util.ArrayList;
import java.util.List;


/**
 * The changes that a person makes to a {@link QueryNode} while building it (add a condition, take one away, turn AND into OR, negate), as
 * functions that give a new query and leave the old one alone, so that what is shown, the undo of a dialog and the tests all work on plain
 * values.
 * <p>
 * A place in the query is a <b>path</b>: the positions to follow from the root, one for each step down ({@code [1, 0]} is the first
 * child of the second child of the root). The children of a group are its items; {@link QueryNode.Not} and {@link QueryNode.Relative} have
 * one child, the condition they are about. The empty path is the root.
 */
public final class QueryEdit{

	private QueryEdit(){}


	/** @return	The query that asks nothing: a group of conditions that all must hold, with none in it. */
	public static QueryNode empty(){
		return new QueryNode.Group(QueryNode.Operator.AND, List.of());
	}

	/** @return	The nodes directly under a node, in order (none for a condition that is not made of others). */
	public static List<QueryNode> children(final QueryNode node){
		return switch(node){
			case QueryNode.Group group -> group.items();
			case QueryNode.Not not -> List.of(not.item());
			case QueryNode.Relative relative -> List.of(relative.item());
			default -> List.of();
		};
	}

	/** @return	The node at the place, {@code null} if there is nothing there. */
	public static QueryNode at(final QueryNode root, final List<Integer> path){
		QueryNode node = root;
		for(final int position : path){
			final List<QueryNode> children = children(node);
			if(position < 0 || position >= children.size())
				return null;

			node = children.get(position);
		}
		return node;
	}

	/**
	 * @param root	The query.
	 * @param path	A place in it.
	 * @param node	What to put there.
	 * @return	The query with the node at the place instead of what was there.
	 * @throws IllegalArgumentException	If there is nothing at the place.
	 */
	public static QueryNode replace(final QueryNode root, final List<Integer> path, final QueryNode node){
		if(path.isEmpty())
			return node;

		final int position = path.getFirst();
		final List<QueryNode> children = children(root);
		if(position < 0 || position >= children.size())
			throw new IllegalArgumentException("No such place in the query: " + path);

		final QueryNode child = replace(children.get(position), path.subList(1, path.size()), node);
		return switch(root){
			case QueryNode.Group group -> {
				final List<QueryNode> items = new ArrayList<>(group.items());
				items.set(position, child);
				yield new QueryNode.Group(group.operator(), items);
			}
			case QueryNode.Not ignored -> new QueryNode.Not(child);
			case QueryNode.Relative relative -> new QueryNode.Relative(relative.relation(), child);
			default -> throw new IllegalArgumentException("No such place in the query: " + path);
		};
	}

	/**
	 * Takes a node away. What is left of a node that cannot be without it goes too: a negation or a condition on the relatives needs the
	 * condition it is about, so taking that one away takes them away. Taking away the root leaves a query that asks nothing.
	 *
	 * @return	The query without the node at the place.
	 * @throws IllegalArgumentException	If there is nothing at the place.
	 */
	public static QueryNode remove(final QueryNode root, final List<Integer> path){
		if(at(root, path) == null)
			throw new IllegalArgumentException("No such place in the query: " + path);
		if(path.isEmpty())
			return empty();

		final List<Integer> parentPath = path.subList(0, path.size() - 1);
		final QueryNode parent = at(root, parentPath);
		if(parent instanceof QueryNode.Group(QueryNode.Operator operator, List<QueryNode> items1)){
			final List<QueryNode> items = new ArrayList<>(items1);
			items.remove(path.getLast().intValue());
			return replace(root, parentPath, new QueryNode.Group(operator, items));
		}
		return remove(root, parentPath);
	}

	/**
	 * @param root	The query.
	 * @param selected	The place the person has selected, {@code null} if nothing.
	 * @return	The group that a new condition goes in when it is added with that place selected: the selected group; the group a negation or
	 * 	a condition on the relatives is about; or the group the selected condition is in. If the query is a single condition, the
	 * 	answer is the empty path anyway ({@link #add} makes a group of it).
	 */
	public static List<Integer> groupFor(final QueryNode root, final List<Integer> selected){
		List<Integer> path = (selected != null && at(root, selected) != null? selected: List.of());
		while(true){
			final QueryNode node = at(root, path);
			if(node instanceof QueryNode.Group)
				return path;
			if((node instanceof QueryNode.Not || node instanceof QueryNode.Relative) && children(node).getFirst() instanceof QueryNode.Group){
				final List<Integer> inside = new ArrayList<>(path);
				inside.add(0);
				return inside;
			}
			if(path.isEmpty())
				return path;

			path = path.subList(0, path.size() - 1);
		}
	}

	/**
	 * Adds a node at the end of a group.
	 *
	 * @param root	The query.
	 * @param groupPath	The place of the group (see {@link #groupFor}).
	 * @param node	The node to add.
	 * @return	The query with the node added; if the place is not a group (the query is a single condition), the node is added next to it,
	 * 	in a new group that all of them must hold.
	 */
	public static QueryNode add(final QueryNode root, final List<Integer> groupPath, final QueryNode node){
		final QueryNode target = at(root, groupPath);
		if(target instanceof QueryNode.Group(QueryNode.Operator operator, List<QueryNode> items1)){
			final List<QueryNode> items = new ArrayList<>(items1);
			items.add(node);
			return replace(root, groupPath, new QueryNode.Group(operator, items));
		}
		if(target == null)
			throw new IllegalArgumentException("No such place in the query: " + groupPath);

		return replace(root, groupPath, new QueryNode.Group(QueryNode.Operator.AND, List.of(target, node)));
	}

	/**
	 * @return	The query with the group at the place joining its items the other way (AND becomes OR and the other way round); the query
	 * 	as it is if there is no group there.
	 */
	public static QueryNode toggleOperator(final QueryNode root, final List<Integer> path){
		if(!(at(root, path) instanceof QueryNode.Group(QueryNode.Operator operator, List<QueryNode> items)))
			return root;

		return replace(root, path, new QueryNode.Group(operator == QueryNode.Operator.AND? QueryNode.Operator.OR: QueryNode.Operator.AND,
			items));
	}

	/** @return	The query with the node at the place negated, or no longer negated if it was. */
	public static QueryNode negate(final QueryNode root, final List<Integer> path){
		final QueryNode node = at(root, path);
		if(node == null)
			throw new IllegalArgumentException("No such place in the query: " + path);

		return replace(root, path, (node instanceof QueryNode.Not(QueryNode item) ? item : new QueryNode.Not(node)));
	}

}

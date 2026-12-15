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
package io.github.mtrevisan.familylegacy.quality;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * The trees of the file: the individuals that are linked, by parents, children and spouses, however far, are one tree. Made once for
 * the search, to tell two individuals of trees that are not connected from two of the same tree, and how far apart these are.
 * <p>
 * An individual with no relative at all is a tree of one: it tells nothing about the other, so it is neither in a different tree nor
 * in the same one as anyone.
 */
final class Connectivity{

	/** How far up the parents are followed to tell that one individual descends from another. */
	private static final int MAX_ANCESTRY_DEPTH = 15;
	/** The most individuals that the search of the distance visits: more is a hub of a huge tree, and the answer is "too far". */
	private static final int MAX_VISITED = 5_000;

	private final Map<String, String> parents = new HashMap<>();
	private final Map<String, Integer> sizes = new HashMap<>();
	/** The ancestors of the individuals asked for so far (see {@link #descends}). */
	private final Map<String, Set<String>> ancestors = new HashMap<>();


	static Connectivity of(final Map<String, DuplicateFinderService.Profile> profiles){
		final Connectivity connectivity = new Connectivity();
		for(final DuplicateFinderService.Profile profile : profiles.values()){
			connectivity.add(profile.id());
			for(final String relative : profile.parentIds())
				connectivity.union(profile.id(), relative);
			for(final String relative : profile.childIds())
				connectivity.union(profile.id(), relative);
			for(final String relative : profile.spouseIds())
				connectivity.union(profile.id(), relative);
		}
		return connectivity;
	}

	private void add(final String id){
		if(parents.putIfAbsent(id, id) == null)
			sizes.put(id, 1);
	}

	private String root(final String id){
		String root = id;
		while(!parents.get(root).equals(root))
			root = parents.get(root);
		//the ids on the way point straight to the root, so that the next search is short
		String node = id;
		while(!node.equals(root)){
			final String next = parents.get(node);
			parents.put(node, root);
			node = next;
		}
		return root;
	}

	private void union(final String a, final String b){
		add(a);
		add(b);
		final String rootA = root(a);
		final String rootB = root(b);
		if(rootA.equals(rootB))
			return;

		//the smaller tree joins the larger
		final int sizeA = sizes.get(rootA);
		final int sizeB = sizes.get(rootB);
		final String larger = (sizeA >= sizeB? rootA: rootB);
		final String smaller = (larger.equals(rootA)? rootB: rootA);
		parents.put(smaller, larger);
		sizes.put(larger, sizeA + sizeB);
	}

	private boolean hasRelatives(final String id){
		return (parents.containsKey(id) && sizes.get(root(id)) > 1);
	}

	/** @return	Whether both have relatives, and they are not in the same tree. */
	boolean inDifferentTrees(final String a, final String b){
		return (hasRelatives(a) && hasRelatives(b) && !root(a).equals(root(b)));
	}

	/** @return	Whether both have relatives, and they are in the same tree. */
	boolean inSameTree(final String a, final String b){
		return (hasRelatives(a) && hasRelatives(b) && root(a).equals(root(b)));
	}

	/**
	 * The fewest steps, by a parent, a child or a spouse, from one to the other.
	 *
	 * @return	The steps, or 0 if there are more than {@code maxSteps} (or no path through the visible individuals).
	 */
	int distance(final Map<String, DuplicateFinderService.Profile> profiles, final String from, final String to, final int maxSteps){
		Set<String> frontier = Set.of(from);
		final Set<String> seen = new HashSet<>(frontier);
		for(int steps = 1; steps <= maxSteps && !frontier.isEmpty(); steps ++){
			final Set<String> next = new HashSet<>();
			for(final String id : frontier){
				//a big neighbourhood (a hub in a huge tree) is not explored to the end: the pair is too far to say
				if(seen.size() > MAX_VISITED)
					return 0;

				final DuplicateFinderService.Profile profile = profiles.get(id);
				if(profile == null)
					continue;

				if(visit(profile.parentIds(), to, seen, next) || visit(profile.childIds(), to, seen, next)
						|| visit(profile.spouseIds(), to, seen, next))
					return steps;
			}
			frontier = next;
		}
		return 0;
	}

	/** @return	Whether {@code to} is one of the relatives; the others not seen yet are added to the next frontier. */
	private static boolean visit(final Set<String> relatives, final String to, final Set<String> seen, final Set<String> next){
		for(final String relative : relatives){
			if(relative.equals(to))
				return true;
			if(seen.add(relative))
				next.add(relative);
		}
		return false;
	}

	/**
	 * @return	Whether the ancestor is one of the ancestors of the descendant (the parents, their parents, ...). The ancestors of each
	 * 	individual are walked once, and kept for the next questions about the same individual.
	 */
	boolean descends(final Map<String, DuplicateFinderService.Profile> profiles, final DuplicateFinderService.Profile descendant, final String ancestorId){
		return ancestorsOf(profiles, descendant).contains(ancestorId);
	}

	private Set<String> ancestorsOf(final Map<String, DuplicateFinderService.Profile> profiles, final DuplicateFinderService.Profile descendant){
		final Set<String> cached = ancestors.get(descendant.id());
		if(cached != null)
			return cached;

		Set<String> frontier = descendant.parentIds();
		final Set<String> found = new HashSet<>();
		final Set<String> seen = new HashSet<>();
		for(int depth = 0; depth < MAX_ANCESTRY_DEPTH && !frontier.isEmpty(); depth ++){
			found.addAll(frontier);

			final Set<String> next = new HashSet<>();
			for(final String id : frontier){
				if(!seen.add(id))
					continue;

				final DuplicateFinderService.Profile parent = profiles.get(id);
				if(parent != null)
					next.addAll(parent.parentIds());
			}
			frontier = next;
		}
		ancestors.put(descendant.id(), found);
		return found;
	}

}

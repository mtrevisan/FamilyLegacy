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
package io.github.mtrevisan.familylegacy.consanguinity;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * All the blood relatives of an individual up to a number of generations from the common ancestor: the ancestors, the descendants and
 * the collaterals (siblings, uncles, cousins of any degree and removal), each with the term, the most recent common ancestor, the
 * degrees and the number of common ancestors. The engine is the one of the kinship dialog ({@link KinshipCalculator}, blood links only).
 */
public final class RelativesList{

	/** The most rows kept: a deep search in a big file would otherwise list half of it. */
	public static final int MAX_ROWS = 5_000;
	public static final int DEFAULT_GENERATIONS = 4;


	/**
	 * @param id	The relative.
	 * @param name	Its name.
	 * @param term	What the relative is of the individual ("uncle", "first cousin once removed"...).
	 * @param ancestorId	The most recent common ancestor.
	 * @param ancestor	Its name.
	 * @param generationsFromIndividual	The generations from the individual up to the common ancestor.
	 * @param generationsFromRelative	The generations from the relative up to the common ancestor.
	 * @param civilDegree	The civil (Roman) degree.
	 * @param canonicalDegree	The canonical degree.
	 * @param commonAncestors	How many of the nearest common ancestors they have (2 for a full sibling or cousin, 1 for a half one).
	 * @param coefficient	The coefficient of relationship of Wright (1 = same person, 0.5 = parent, 0.25 = uncle...).
	 */
	public record Row(String id, String name, String term, String ancestorId, String ancestor, int generationsFromIndividual,
			int generationsFromRelative, int civilDegree, int canonicalDegree, int commonAncestors, double coefficient){}

	/**
	 * @param individualId	The individual whose relatives these are.
	 * @param rows	The relatives, the nearest first.
	 * @param truncated	Whether there were more than {@link #MAX_ROWS}.
	 */
	public record Result(String individualId, List<Row> rows, boolean truncated){}


	private RelativesList(){}


	/**
	 * @param model	The model.
	 * @param individualId	The individual.
	 * @param maxGenerations	The most generations from the individual, and from the relative, to the common ancestor (1 = parents and
	 * 	siblings only; 2 = also grandparents, uncles, first cousins; and so on).
	 * @return	The blood relatives, sorted by civil degree, then canonical degree, then name.
	 */
	public static Result of(final FLEFModel model, final String individualId, final int maxGenerations){
		final AncestryGraph graph = AncestryGraph.of(model);

		//the ancestors up to the limit, with their distance (the nearest path counts)
		final Map<String, Integer> ancestors = new HashMap<>();
		final Deque<String> queue = new ArrayDeque<>();
		ancestors.put(individualId, 0);
		queue.add(individualId);
		while(!queue.isEmpty()){
			final String id = queue.poll();
			final int distance = ancestors.get(id);
			if(distance == maxGenerations)
				continue;

			for(final String parent : graph.parentsOf(id))
				if(ancestors.putIfAbsent(parent, distance + 1) == null)
					queue.add(parent);
		}

		//everybody that descends from one of them, up to the limit
		final Set<String> relatives = collectDescendants(graph, ancestors.keySet(), maxGenerations);
		relatives.remove(individualId);

		//(decided: the kinship of every relative is worked out, and only then the first MAX_ROWS are kept, so that the cut is exact: ordering by the
		//generations first would give a different cut when the pedigree collapses)
		final KinshipCalculator calculator = KinshipCalculator.forModel(model);
		final List<Row> rows = new ArrayList<>(relatives.size());
		for(final String id : relatives){
			final KinshipResult result = calculator.calculate(individualId, id);
			if(!result.isRelated())
				continue;

			final KinshipResult.CommonAncestorInfo mrca = result.mrca();
			rows.add(new Row(id, result.displayB(), calculator.shortTerm(id, individualId), mrca.id(), mrca.display(),
				mrca.distanceFromA(), mrca.distanceFromB(), result.civilDegree(), result.canonicalDegree(),
				nearestCommonAncestors(result), result.relationshipCoefficient()));
		}
		rows.sort(Comparator.comparingInt(Row::civilDegree)
			.thenComparingInt(Row::canonicalDegree)
			.thenComparing(Row::name));

		final boolean truncated = (rows.size() > MAX_ROWS);
		return new Result(individualId, (truncated? List.copyOf(rows.subList(0, MAX_ROWS)): List.copyOf(rows)), truncated);
	}

	/** @return	How many common ancestors are as near as the most recent one (the ancestors of those are common too, but do not tell more). */
	private static int nearestCommonAncestors(final KinshipResult result){
		final int nearest = result.totalSteps();
		return (int)result.allCommonAncestors()
			.stream()
			.filter(ancestor -> ancestor.distanceFromA() + ancestor.distanceFromB() == nearest)
			.count();
	}

	/**
	 * @return	Everybody that is at most {@code maxGenerations} generations below one of the ancestors (themselves included). It is one walk
	 * 	that starts from all of them: a person is as deep as the nearest ancestor makes it, and is in the result if that is not more than the
	 * 	limit, which is the same as being in the walk of any one ancestor, without walking the descendants that two ancestors share once for
	 * 	each of them.
	 */
	private static Set<String> collectDescendants(final AncestryGraph graph, final Collection<String> ancestors, final int maxGenerations){
		final Set<String> collected = new LinkedHashSet<>();
		final Deque<String> ids = new ArrayDeque<>();
		final Deque<Integer> depths = new ArrayDeque<>();
		//the first visit (breadth first) is the shallowest: a person met again through another path is not expanded again
		final Set<String> visited = new HashSet<>(ancestors);
		for(final String ancestor : ancestors){
			ids.add(ancestor);
			depths.add(0);
		}
		while(!ids.isEmpty()){
			final String id = ids.poll();
			final int depth = depths.poll();
			collected.add(id);
			if(depth == maxGenerations)
				continue;

			for(final String child : graph.childrenOf(id))
				if(visited.add(child)){
					ids.add(child);
					depths.add(depth + 1);
				}
		}
		return collected;
	}

}

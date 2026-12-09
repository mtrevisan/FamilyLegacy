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
package io.github.mtrevisan.familylegacy.io.merger;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * The trees of a file: the groups of people connected to each other by a relationship (kinship, partnership, any link between two
 * people), and to nobody else. A file that is one family has one tree; the others are the islands left by an incomplete import, or the
 * branch of a cousin that was never linked.
 */
public final class UnconnectedTrees{

	/**
	 * @param rootId	The person to tell the tree by: the first one that has no known parents in it, the first one if all have.
	 * @param people	The ids of the people, in the order of the file.
	 */
	public record Tree(String rootId, List<String> people){

		public Tree{
			people = List.copyOf(people);
		}


		public int size(){
			return people.size();
		}

	}


	private UnconnectedTrees(){}


	/** @return	The trees of the file, the biggest first (the ones of the same size in the order of the file). */
	public static List<Tree> of(final FLEFModel model){
		final Map<String, String> parent = new HashMap<>();
		final Set<String> people = new HashSet<>();
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE)){
			people.add(individual.getId());
			parent.put(individual.getId(), individual.getId());
		}
		final Set<String> hasParents = new HashSet<>();
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			final String subject = relationship.extractReferencedId(RelationshipReader.TAG_SUBJECT, IndividualReader.TYPE);
			final String target = relationship.extractReferencedId(RelationshipReader.TAG_TARGET, IndividualReader.TYPE);
			if(subject == null || target == null || !people.contains(subject) || !people.contains(target))
				continue;

			union(parent, subject, target);
			if(RelationshipReader.isTypeChild(RelationshipReader.extractType(relationship)))
				hasParents.add(subject);
		}

		final Map<String, List<String>> components = new LinkedHashMap<>();
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE))
			components.computeIfAbsent(find(parent, individual.getId()), k -> new ArrayList<>())
				.add(individual.getId());

		final List<Tree> trees = new ArrayList<>(components.size());
		for(final List<String> component : components.values()){
			String root = component.getFirst();
			for(final String id : component)
				if(!hasParents.contains(id)){
					root = id;
					break;
				}
			trees.add(new Tree(root, component));
		}
		//(a stable sort: the ones of the same size stay in the order of the file)
		trees.sort((a, b) -> Integer.compare(b.size(), a.size()));
		return trees;
	}

	private static String find(final Map<String, String> parent, final String id){
		String root = id;
		while(!parent.get(root).equals(root))
			root = parent.get(root);
		String current = id;
		while(!current.equals(root)){
			final String next = parent.get(current);
			parent.put(current, root);
			current = next;
		}
		return root;
	}

	private static void union(final Map<String, String> parent, final String a, final String b){
		final String rootA = find(parent, a);
		final String rootB = find(parent, b);
		if(!rootA.equals(rootB))
			parent.put(rootB, rootA);
	}

}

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
package io.github.mtrevisan.familylegacy.reports.index;

import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.RecordLookup;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;


/**
 * Encapsulates rank, priority, parent relationship evaluation logic,
 * ancestor tree traversal, and indirect relation resolution.
 */
public final class KinshipResolver{

	public enum IndirectKind{
		SPOUSE,
		ASSOCIATE
	}

	public record IndirectRelation(FLEFRecord individual, FLEFRecord via, IndirectKind kind){
	}

	private final PedigreeIndex pedigreeIndex;
	private final RelationshipIndex relationshipIndex;
	private final RecordLookup model;

	public KinshipResolver(final PedigreeIndex pedigreeIndex, final RelationshipIndex relationshipIndex, final RecordLookup model){
		this.pedigreeIndex = pedigreeIndex;
		this.relationshipIndex = relationshipIndex;
		this.model = model;
	}

	public String relationshipTypeFrom(final FLEFRecord parent, final FLEFRecord child){
		for(final PedigreeIndex.ParentEdge edge : pedigreeIndex.parentEdgesOf(child)){
			if(edge.parent().getId().equals(parent.getId())){
				return edge.relationshipType();
			}
		}
		return RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD;
	}

	public FLEFRecord otherParentOf(final FLEFRecord child, final FLEFRecord person){
		FLEFRecord fallback = null;
		FLEFRecord best = null;
		int bestRank = Integer.MAX_VALUE;

		for(final PedigreeIndex.ParentEdge edge : pedigreeIndex.parentEdgesOf(child)){
			final FLEFRecord candidate = edge.parent();
			if(candidate.getId().equals(person.getId()))
				continue;

			if(fallback == null) fallback = candidate;
			final int rank = rankOf(edge.relationshipType());
			if(rank < bestRank){
				bestRank = rank;
				best = candidate;
			}
		}
		return (best != null? best: fallback);
	}

	public static int rankOf(final String relationshipType){
		if(relationshipType == null)
			return 90;
		return switch(relationshipType.toLowerCase(Locale.ROOT)){
			case RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, RelationshipReader.ENUM_TYPE_CHILD -> 10;
			case RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD -> 20;
			case RelationshipReader.ENUM_TYPE_FOSTER_CHILD -> 30;
			case RelationshipReader.ENUM_TYPE_GUARDED_CHILD -> 40;
			case RelationshipReader.ENUM_TYPE_STEP_CHILD -> 50;
			default -> 60;
		};
	}

	/** @return	The father of the root and all his ancestors (empty if the father cannot be determined, see {@link #parentsBySex}). */
	public List<FLEFRecord> paternalAncestors(final FLEFRecord root){
		final List<FLEFRecord> out = new ArrayList<>();
		final FLEFRecord father = parentsBySex(root).father();
		if(father != null)
			collectAncestors(father, out, rootOnly(root));
		return out;
	}

	/** @return	The mother of the root and all her ancestors (empty if the mother cannot be determined, see {@link #parentsBySex}). */
	public List<FLEFRecord> maternalAncestors(final FLEFRecord root){
		final List<FLEFRecord> out = new ArrayList<>();
		final FLEFRecord mother = parentsBySex(root).mother();
		if(mother != null)
			collectAncestors(mother, out, rootOnly(root));
		return out;
	}

	/** @return	A set of seen ids that holds the root, so a corrupt cyclic file does not list the root among its own ancestors. */
	private static Set<String> rootOnly(final FLEFRecord root){
		final Set<String> seen = new HashSet<>();
		seen.add(root.getId());
		return seen;
	}

	/** @return	The father and the mother, each one {@code null} if it cannot be determined (see {@link ParentSlots}). */
	private ParentSlots parentsBySex(final FLEFRecord root){
		return ParentSlots.of(pedigreeIndex.parentEdgesOf(root), parent -> PreferredSex.of(parent, model));
	}

	/** Depth first, in the order of the parents; no recursion (no depth limit on a long or cyclic lineage), {@code seen} holds the root. */
	private void collectAncestors(final FLEFRecord start, final List<FLEFRecord> out, final Set<String> seen){
		final Deque<FLEFRecord> stack = new ArrayDeque<>();
		stack.push(start);
		while(!stack.isEmpty()){
			final FLEFRecord current = stack.pop();
			if(!seen.add(current.getId()))
				continue;

			out.add(current);
			//(pushed in reverse so the first parent is visited first)
			final List<FLEFRecord> parents = pedigreeIndex.parentsOf(current);
			for(int i = parents.size() - 1; i >= 0; i --)
				stack.push(parents.get(i));
		}
	}

	public List<FLEFRecord> reachable(final FLEFRecord start){
		final List<FLEFRecord> out = new ArrayList<>();
		final Set<String> seen = new HashSet<>();
		final Deque<FLEFRecord> stack = new ArrayDeque<>();
		stack.push(start);
		while(!stack.isEmpty()){
			final FLEFRecord cur = stack.pop();
			if(!seen.add(cur.getId()))
				continue;
			out.add(cur);
			for(final FLEFRecord c : pedigreeIndex.childrenOf(cur)) stack.push(c);
		}
		return out;
	}

	public List<IndirectRelation> indirectRelationsDetailed(final FLEFRecord root){
		final List<FLEFRecord> direct = reachable(root);
		final Set<String> seen = new HashSet<>();
		for(final FLEFRecord r : direct) seen.add(r.getId());
		final List<IndirectRelation> out = new ArrayList<>();
		for(final FLEFRecord r : direct){
			for(final FLEFRecord s : relationshipIndex.spousesOf(r))
				if(seen.add(s.getId())) out.add(new IndirectRelation(s, r, IndirectKind.SPOUSE));
			for(final FLEFRecord a : relationshipIndex.associatesOf(r))
				if(seen.add(a.getId())) out.add(new IndirectRelation(a, r, IndirectKind.ASSOCIATE));
		}
		return out;
	}
}

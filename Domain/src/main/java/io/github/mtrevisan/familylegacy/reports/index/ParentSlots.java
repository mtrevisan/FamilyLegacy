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

import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;


/**
 * Tells the father from the mother of a person: the one rule that the paternal and maternal ancestry and the Ahnentafel (and the
 * positions of the pedigree completeness) share.
 * <ul>
 *   <li>The parents are taken by the closeness of the link (see {@link KinshipResolver#rankOf(String)}: biological before adoptive,
 *   foster, ...), then in the order of the model, never by the order of the relationships in the file.</li>
 *   <li>The father is the male parent, the mother the female one (the best ranked, if there are several of the same sex).</li>
 *   <li>A parent of unknown sex is never guessed, with one exception: if it is the single parent of unknown sex and the other
 *   parent has a known sex, it completes the couple on the side that the other leaves free.</li>
 *   <li>The parents that are left (of unknown sex first, then the surplus ones of the same sex) are {@link #unplaced()}: they say nothing about the
 *   father's or the mother's line; a numbering that needs a position for every known ancestor (the Ahnentafel) puts them, in order,
 *   in the places left free, see {@link #fatherPlace()} and {@link #motherPlace()}.</li>
 * </ul>
 *
 * @param father	The father, {@code null} if it cannot be determined.
 * @param mother	The mother, {@code null} if it cannot be determined.
 * @param unplaced	The other parents, best ranked first.
 */
public record ParentSlots(FLEFRecord father, FLEFRecord mother, List<FLEFRecord> unplaced){

	/**
	 * @param edges	The parent links of a person.
	 * @param sexOf	The preferred sex of a record.
	 * @return	The father, the mother and the parents that are left.
	 */
	public static ParentSlots of(final List<PedigreeIndex.ParentEdge> edges, final Function<FLEFRecord, SexType> sexOf){
		final List<PedigreeIndex.ParentEdge> ranked = new ArrayList<>(edges);
		//(stable: the order of the model breaks the ties)
		ranked.sort((a, b) -> Integer.compare(KinshipResolver.rankOf(a.relationshipType()), KinshipResolver.rankOf(b.relationshipType())));

		FLEFRecord father = null;
		FLEFRecord mother = null;
		final List<FLEFRecord> unknown = new ArrayList<>(2);
		final List<FLEFRecord> surplus = new ArrayList<>(2);
		for(final PedigreeIndex.ParentEdge edge : ranked){
			final FLEFRecord parent = edge.parent();
			final SexType sex = sexOf.apply(parent);
			if(sex == SexType.MALE && father == null)
				father = parent;
			else if(sex == SexType.FEMALE && mother == null)
				mother = parent;
			else if(sex == SexType.MALE || sex == SexType.FEMALE)
				surplus.add(parent);
			else
				unknown.add(parent);
		}
		if(unknown.size() == 1){
			final FLEFRecord single = unknown.getFirst();
			if(father == null && mother != null){
				father = single;
				unknown.clear();
			}
			else if(mother == null && father != null){
				mother = single;
				unknown.clear();
			}
		}
		//(a parent of unknown sex can be of any sex: it comes before a surplus one, that cannot take the place of the other sex)
		final List<FLEFRecord> left = new ArrayList<>(unknown);
		left.addAll(surplus);
		return new ParentSlots(father, mother, List.copyOf(left));
	}

	/** @return	The father, or else the first parent that is left: the place of the father in a numbering. */
	public FLEFRecord fatherPlace(){
		return (father != null? father: (!unplaced.isEmpty()? unplaced.getFirst(): null));
	}

	/** @return	The mother, or else the first parent that is left, not the one that took the father's place: the place of the mother. */
	public FLEFRecord motherPlace(){
		if(mother != null)
			return mother;

		final int skip = (father == null? 1: 0);
		return (unplaced.size() > skip? unplaced.get(skip): null);
	}

}

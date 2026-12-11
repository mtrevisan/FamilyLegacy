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

import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


/**
 * {@link ParentSlots} replaces two rules (the paternal/maternal one of the kinship resolver and the Ahnentafel one of the numbering):
 * for every combination of up to four parents, of known and unknown sex, with the same or a different kind of link, it must give what the
 * two old rules gave (the Ahnentafel one differs only when the links are not all of the same kind: the closest link comes first now).
 */
class ParentSlotsTest{

	private static final SexType[] SEXES = {SexType.MALE, SexType.FEMALE, null};
	private static final String[] TYPES = {RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD};


	@Test
	void identicalToTheOldPaternalAndMaternalRuleForEveryCombination(){
		for(final Combination combination : combinations(false)){
			final FLEFRecord[] old = oldParentsBySex(combination.edges, combination.sexes);

			final ParentSlots slots = ParentSlots.of(combination.edges, combination.sexes::get);

			Assertions.assertSame(old[0], slots.father(), combination.toString());
			Assertions.assertSame(old[1], slots.mother(), combination.toString());
		}
	}

	@Test
	void identicalToTheOldAhnentafelRuleWhenTheLinksAreOfTheSameKind(){
		for(final Combination combination : combinations(true)){
			if(combination.leavesASurplusParentNextToAnUnknownOne())
				//the one difference, see aParentOfUnknownSexComesBeforeASurplusParentOfTheSameSex
				continue;

			final FLEFRecord[] old = oldFatherAndMother(combination.edges, combination.sexes);

			final ParentSlots slots = ParentSlots.of(combination.edges, combination.sexes::get);

			Assertions.assertSame(old[0], slots.fatherPlace(), combination.toString());
			Assertions.assertSame(old[1], slots.motherPlace(), combination.toString());
		}
	}

	/**
	 * The only case in which the Ahnentafel rule differs from the old one, besides the closest link coming first: a surplus parent of the
	 * same sex as the other one, and a single parent of unknown sex. The old numbering put the surplus parent (a second father, that cannot
	 * be a mother) in the free place and the unknown one after it; the paternal and maternal rule already gave the free side to the single
	 * unknown one, and now the numbering does the same.
	 */
	@Test
	void aParentOfUnknownSexComesBeforeASurplusParentOfTheSameSex(){
		final FLEFRecord first = FLEFRecord.createMainRecord("F1", IndividualReader.TYPE);
		final FLEFRecord second = FLEFRecord.createMainRecord("F2", IndividualReader.TYPE);
		final FLEFRecord unknown = FLEFRecord.createMainRecord("U", IndividualReader.TYPE);
		final List<PedigreeIndex.ParentEdge> edges = List.of(
			new PedigreeIndex.ParentEdge(unknown, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD),
			new PedigreeIndex.ParentEdge(first, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD),
			new PedigreeIndex.ParentEdge(second, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD));

		final ParentSlots slots = ParentSlots.of(edges, parent -> (parent == unknown? null: SexType.MALE));

		Assertions.assertSame(first, slots.father());
		Assertions.assertSame(unknown, slots.mother());
		Assertions.assertEquals(List.of(second), slots.unplaced());
	}

	@Test
	void theClosestLinkComesFirstInTheAhnentafelToo(){
		final FLEFRecord adoptive = FLEFRecord.createMainRecord("A", IndividualReader.TYPE);
		final FLEFRecord biological = FLEFRecord.createMainRecord("B", IndividualReader.TYPE);
		final List<PedigreeIndex.ParentEdge> edges = List.of(
			new PedigreeIndex.ParentEdge(adoptive, RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD),
			new PedigreeIndex.ParentEdge(biological, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD));

		final ParentSlots slots = ParentSlots.of(edges, parent -> null);

		Assertions.assertNull(slots.father());
		Assertions.assertNull(slots.mother());
		Assertions.assertSame(biological, slots.fatherPlace());
		Assertions.assertSame(adoptive, slots.motherPlace());
	}


	/** The rule of {@code KinshipResolver.parentsBySex} before {@link ParentSlots}. */
	private static FLEFRecord[] oldParentsBySex(final List<PedigreeIndex.ParentEdge> edges, final Map<FLEFRecord, SexType> sexes){
		FLEFRecord father = null;
		FLEFRecord mother = null;
		int fatherRank = Integer.MAX_VALUE;
		int motherRank = Integer.MAX_VALUE;
		final List<FLEFRecord> unknown = new ArrayList<>(2);
		for(final PedigreeIndex.ParentEdge edge : edges){
			final FLEFRecord parent = edge.parent();
			final SexType sex = sexes.get(parent);
			final int rank = KinshipResolver.rankOf(edge.relationshipType());
			if(sex == SexType.MALE){
				if(rank < fatherRank){
					father = parent;
					fatherRank = rank;
				}
			}
			else if(sex == SexType.FEMALE){
				if(rank < motherRank){
					mother = parent;
					motherRank = rank;
				}
			}
			else
				unknown.add(parent);
		}
		if(unknown.size() == 1){
			if(father == null && mother != null)
				father = unknown.getFirst();
			else if(mother == null && father != null)
				mother = unknown.getFirst();
		}
		return new FLEFRecord[]{father, mother};
	}

	/** The rule of {@code PersonMarks.fatherAndMother} before {@link ParentSlots}. */
	private static FLEFRecord[] oldFatherAndMother(final List<PedigreeIndex.ParentEdge> edges, final Map<FLEFRecord, SexType> sexes){
		final List<FLEFRecord> males = new ArrayList<>(2);
		final List<FLEFRecord> females = new ArrayList<>(2);
		final List<FLEFRecord> others = new ArrayList<>(2);
		for(final PedigreeIndex.ParentEdge edge : edges){
			final SexType sex = sexes.get(edge.parent());
			(sex == SexType.MALE? males: (sex == SexType.FEMALE? females: others)).add(edge.parent());
		}

		final FLEFRecord father = (!males.isEmpty()? males.removeFirst(): null);
		final FLEFRecord mother = (!females.isEmpty()? females.removeFirst(): null);
		final List<FLEFRecord> left = new ArrayList<>(males);
		left.addAll(females);
		left.addAll(others);
		return new FLEFRecord[]{
			(father != null? father: (!left.isEmpty()? left.removeFirst(): null)),
			(mother != null? mother: (!left.isEmpty()? left.removeFirst(): null))};
	}

	/** Every list of 0 to 4 parents, each of a sex (male, female, unknown) and a kind of link (one only if {@code sameKind}). */
	private static List<Combination> combinations(final boolean sameKind){
		final List<Combination> out = new ArrayList<>();
		final int kinds = (sameKind? 1: TYPES.length);
		final int choices = SEXES.length * kinds;
		for(int size = 0; size <= 4; size ++){
			int total = 1;
			for(int i = 0; i < size; i ++)
				total *= choices;
			for(int code = 0; code < total; code ++){
				final List<PedigreeIndex.ParentEdge> edges = new ArrayList<>(size);
				final Map<FLEFRecord, SexType> sexes = new HashMap<>();
				int rest = code;
				for(int i = 0; i < size; i ++){
					final int choice = rest % choices;
					rest /= choices;
					final FLEFRecord parent = FLEFRecord.createMainRecord("P" + i, IndividualReader.TYPE);
					edges.add(new PedigreeIndex.ParentEdge(parent, TYPES[choice / SEXES.length]));
					sexes.put(parent, SEXES[choice % SEXES.length]);
				}
				out.add(new Combination(edges, sexes));
			}
		}
		return out;
	}


	private record Combination(List<PedigreeIndex.ParentEdge> edges, Map<FLEFRecord, SexType> sexes){

		/** @return	Whether a parent of unknown sex and a surplus parent of the same known sex are both left over. */
		boolean leavesASurplusParentNextToAnUnknownOne(){
			int males = 0;
			int females = 0;
			int unknown = 0;
			for(final PedigreeIndex.ParentEdge edge : edges){
				final SexType sex = sexes.get(edge.parent());
				if(sex == SexType.MALE)
					males ++;
				else if(sex == SexType.FEMALE)
					females ++;
				else
					unknown ++;
			}
			return (unknown >= 1 && (males >= 2 || females >= 2));
		}

		@Override
		public String toString(){
			final StringBuilder sb = new StringBuilder();
			for(final PedigreeIndex.ParentEdge edge : edges)
				sb.append(edge.parent().getId()).append(':').append(sexes.get(edge.parent())).append(':').append(edge.relationshipType()).append(' ');
			return sb.toString();
		}

	}

}

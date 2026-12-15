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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


/**
 * The blocking of the duplicate finder: the profiles are put in blocks (by the prefixes and the consonant skeleton of their names, and the
 * sex), and only the profiles of a block are compared, so that the comparisons do not grow with the square of the file.
 */
final class DuplicateBlocking{

	private static final Logger LOGGER = LoggerFactory.getLogger(DuplicateBlocking.class);

	/**
	 * A block of profiles to compare with one another.
	 *
	 * @param members	The profiles of the block.
	 * @param guests	The ones that are in the block only to be compared with the others: two guests are not compared here (a profile with no
	 * 	birth year is a guest of every decade of a split block; two of them are compared once, in the block of the undated).
	 */
	record Block(Set<DuplicateFinderService.Profile> members, Set<DuplicateFinderService.Profile> guests){

		Block(final Set<DuplicateFinderService.Profile> members){
			this(members, Set.of());
		}

	}

	/** The size over which a block of profiles is split by the decade of birth. */
	private static final int MAX_BLOCK_SIZE = 2_000;


	private DuplicateBlocking(){}


	/**
	 * Builds the blocking index. Each profile is placed under one block
	 * for its given-name prefix and one for its family-name prefix,
	 * together with its sex (only if {@code separateBySex}; a profile of unknown sex is put in the blocks of every known sex). Profiles that share neither a given-name
	 * prefix nor a family-name prefix are never compared.
	 * <p>
	 * Blocks are sets, not lists, because a profile can legitimately
	 * produce the same prefix through more than one of its name variants:
	 * for example, {@code Giovanni} and {@code Gianni} both reduce to the
	 * prefix {@code gi}, and the profile would otherwise be added twice to
	 * the same block. The set deduplicates by profile identity, so the
	 * comparison loop never sees the same individual twice in the same
	 * block.
	 */
	static Map<String, Block> build(
		final Collection<DuplicateFinderService.Profile> profiles, final boolean separateBySex){
		final Map<String, Set<DuplicateFinderService.Profile>> blocks = new LinkedHashMap<>();
		//the sexes known in the file: a profile of unknown sex goes in the block of each of them, so it is compared with all of the
		//known ones (the filter in compare() decides) and with the other unknown ones, while the known sexes stay apart
		final Set<String> knownSexes = new LinkedHashSet<>();
		if(separateBySex)
			for(final DuplicateFinderService.Profile p : profiles)
				if(p.sex() != null)
					knownSexes.add(p.sex().toLowerCase(Locale.ROOT));
		for(final DuplicateFinderService.Profile p : profiles){
			//the sex is part of the key only when the pairs of different sex are not wanted: otherwise they would never be compared
			final List<String> sexes = (!separateBySex? List.of(""): (p.sex() != null? List.of(p.sex().toLowerCase(Locale.ROOT))
				: (knownSexes.isEmpty()? List.of("?"): List.copyOf(knownSexes))));
			for(final String sex : sexes)
				addToBlocks(blocks, p, sex);
		}
		return splitLargeBlocks(blocks);
	}

	/** @return	How many pairs the block has to compare (the pairs of two guests are not compared). */
	static long pairsOf(final Block block){
		final long size = block.members().size();
		final long guests = block.guests().size();
		return size * (size - 1) / 2 - guests * (guests - 1) / 2;
	}

	/**
	 * A block that holds too many profiles (a common name prefix on a big file) is split by the decade of birth, so that the pairs to
	 * compare do not grow with the square of the file. A profile is in the decade of its birth and, if it is born in the first two or the
	 * last two years of it, in the neighbour too (a birth in 1899 and one in 1901 must still meet); a profile with no birth year is a guest
	 * of all of the decades of the block (it can be of any of them: it is compared with the ones born in each, but not with the other
	 * undated ones, which have a block of their own: the pairs of undated profiles would be compared once for each decade).
	 */
	private static Map<String, Block> splitLargeBlocks(final Map<String, Set<DuplicateFinderService.Profile>> blocks){
		final Map<String, Block> result = new LinkedHashMap<>(blocks.size() * 2);
		for(final Map.Entry<String, Set<DuplicateFinderService.Profile>> entry : blocks.entrySet()){
			final Set<DuplicateFinderService.Profile> block = entry.getValue();
			if(block.size() <= MAX_BLOCK_SIZE){
				result.put(entry.getKey(), new Block(block));
				continue;
			}

			final Set<Integer> decades = new TreeSet<>();
			for(final DuplicateFinderService.Profile profile : block)
				if(profile.birthYear() != null)
					decades.add(Math.floorDiv(profile.birthYear(), 10));
			if(decades.size() < 2){
				//there is nothing to split by (decided: a block of people nearly all without a birth year stays whole, however big it is; a longer prefix
				//would stop the spellings that differ in the third letter from meeting, and a cap would leave pairs out without the user knowing)
				LOGGER.warn("The block '{}' has {} profiles and no birth years to split it by: {} pairs are compared", entry.getKey(), block.size(),
					(long)block.size() * (block.size() - 1) / 2);
				result.put(entry.getKey(), new Block(block));
				continue;
			}

			final Map<Integer, Set<DuplicateFinderService.Profile>> members = new LinkedHashMap<>();
			final Set<DuplicateFinderService.Profile> undated = new LinkedHashSet<>();
			for(final int decade : decades)
				members.put(decade, new LinkedHashSet<>());
			for(final DuplicateFinderService.Profile profile : block){
				if(profile.birthYear() == null){
					undated.add(profile);
					continue;
				}

				final int decade = Math.floorDiv(profile.birthYear(), 10);
				final int digit = Math.floorMod(profile.birthYear(), 10);
				members.get(decade).add(profile);
				if(digit <= 1 && decades.contains(decade - 1))
					members.get(decade - 1).add(profile);
				if(digit >= 8 && decades.contains(decade + 1))
					members.get(decade + 1).add(profile);
			}
			for(final Map.Entry<Integer, Set<DuplicateFinderService.Profile>> decade : members.entrySet()){
				final Set<DuplicateFinderService.Profile> all = decade.getValue();
				all.addAll(undated);
				result.put(entry.getKey() + "#" + decade.getKey(), new Block(all, undated));
			}
			if(undated.size() > 1)
				result.put(entry.getKey() + "#undated", new Block(undated));
		}
		return result;
	}

	/**
	 * @return	For each individual, the positions (in the order of the blocks, ascending) of the blocks it is in, each as the position times two,
	 * 	plus one if it is there as a guest.
	 */
	static Map<String, int[]> blocksOfEachProfile(final Map<String, Block> blocks){
		final Map<String, int[]> blocksOf = new HashMap<>();
		int index = 0;
		for(final Block block : blocks.values()){
			for(final DuplicateFinderService.Profile profile : block.members()){
				final int entry = (index << 1) | (block.guests().contains(profile)? 1: 0);
				final int[] current = blocksOf.get(profile.id());
				if(current == null)
					blocksOf.put(profile.id(), new int[]{entry});
				else{
					final int[] grown = Arrays.copyOf(current, current.length + 1);
					grown[current.length] = entry;
					blocksOf.put(profile.id(), grown);
				}
			}
			index ++;
		}
		return blocksOf;
	}

	/** @return	The first block that two ascending lists of blocks (see {@link #blocksOfEachProfile}) have in common, where the two are not both guests ({@code -1} if none). */
	static int firstCommonBlock(final int[] first, final int[] second){
		int i = 0;
		int j = 0;
		while(i < first.length && j < second.length){
			final int a = first[i] >> 1;
			final int b = second[j] >> 1;
			if(a == b){
				if(((first[i] & second[j]) & 1) == 0)
					return a;
				i ++;
				j ++;
			}
			else if(a < b)
				i ++;
			else
				j ++;
		}
		return -1;
	}

	private static void addToBlocks(final Map<String, Set<DuplicateFinderService.Profile>> blocks, final DuplicateFinderService.Profile p, final String sex){
		for(final String given : p.givenTokens()){
			final String prefix = (given.length() >= 2? given.substring(0, 2): given);
			blocks.computeIfAbsent("g:" + sex + ":" + prefix, k -> new LinkedHashSet<>())
				.add(p);
		}
		for(final String family : p.familyTokens()){
			final String prefix = (family.length() >= 2? family.substring(0, 2): family);
			blocks.computeIfAbsent("f:" + sex + ":" + prefix, k -> new LinkedHashSet<>())
				.add(p);
		}
		//the spellings that differ in the first letter or in the vowels (Catarina, Katarina) meet by the consonants
		for(final String name : p.givenTokens())
			addSkeletonBlock(blocks, "sg:" + sex + ":", name, p);
		for(final String name : p.familyTokens())
			addSkeletonBlock(blocks, "sf:" + sex + ":", name, p);
	}

	private static void addSkeletonBlock(final Map<String, Set<DuplicateFinderService.Profile>> blocks, final String prefix, final String name,
			final DuplicateFinderService.Profile profile){
		final String skeleton = NameSimilarity.skeleton(name);
		//a skeleton of one or two letters puts together too many names
		if(skeleton.length() >= 3)
			blocks.computeIfAbsent(prefix + skeleton.substring(0, 3), k -> new LinkedHashSet<>())
				.add(profile);
	}

}

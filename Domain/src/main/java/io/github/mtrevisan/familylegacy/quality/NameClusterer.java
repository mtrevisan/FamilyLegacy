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

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Groups surnames or given names that are plausible variants of the
 * same name, using a trigram similarity measure.
 * <p>
 * Each name is decomposed into the set of its overlapping three-character
 * substrings, padded at both ends with two spaces so that prefixes and
 * suffixes contribute their own trigrams. Two names are considered
 * variants when the Dice coefficient of their trigram sets is at least
 * {@value #MIN_SIMILARITY}.
 * <p>
 * The trigram approach is the same technique used by PostgreSQL's
 * {@code pg_trgm} extension and by Lucene's fuzzy matching. It is more
 * tolerant than a prefix-based comparison (it does not require the
 * difference to be in the suffix) and more discriminating than plain
 * Levenshtein (two names with the same edit distance can have very
 * different trigram overlap).
 */
public final class NameClusterer{

	/**
	 * Minimum Dice similarity for two names to be considered variants.
	 * 0.71 is a good balance for Italian names: it merges the common
	 * variations (doubled letters, final vowels, z/s alternation)
	 * without merging names that only share a short prefix.
	 */
	private static final double MIN_SIMILARITY = 0.71;

	/**
	 * Names shorter than this length use a direct comparison instead of
	 * trigrams: with two or three characters there are too few trigrams
	 * to make the measure meaningful.
	 */
	private static final int MIN_LENGTH_FOR_TRIGRAMS = 3;

	/** Maximum edit distance for names shorter than the trigram threshold. */
	private static final int MAX_EDITS_FOR_SHORT_NAMES = 1;


	private NameClusterer(){}


	/**
	 * Clusters the given name counts.
	 *
	 * @param counts a map from name (lowercase) to occurrence count
	 * @return the groups, sorted by descending total count
	 */
	public static List<Statistics.NameGroup> cluster(final Map<String, Integer> counts){
		// Sort by descending frequency, then alphabetically, so the
		// most common spelling becomes the canonical form of its group
		// and the ordering is deterministic.
		final List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
		sorted.sort((a, b) -> {
			final int byCount = Integer.compare(b.getValue(), a.getValue());
			return (byCount != 0? byCount: a.getKey()
				.compareTo(b.getKey()));
		});

		final List<Bucket> buckets = new ArrayList<>();
		//the buckets (of a canonical name of at least three characters) by trigram, and all of them by length
		final Map<String, List<Bucket>> index = new HashMap<>();
		final Map<Integer, List<Bucket>> byLength = new HashMap<>();
		for(final Map.Entry<String, Integer> e : sorted){
			final String name = e.getKey();
			final int count = e.getValue();

			//the trigrams of the name are made once, not at every comparison with a bucket
			final Set<String> nameTrigrams = trigrams(name);
			//only the buckets that can be variants are compared (the first one created that is, as before): the ones that share a trigram
			//with the name, and for the short names the ones of a close length
			final Bucket target = findBucket(name, nameTrigrams, index, byLength);

			if(target == null){
				final Bucket b = new Bucket(name, buckets.size());
				b.variants.add(name);
				b.count = count;
				buckets.add(b);
				byLength.computeIfAbsent(b.canonical.length(), k -> new ArrayList<>())
					.add(b);
				if(b.canonical.length() >= MIN_LENGTH_FOR_TRIGRAMS)
					for(final String trigram : b.trigrams())
						index.computeIfAbsent(trigram, k -> new ArrayList<>())
							.add(b);
			}
			else{
				if(!target.variants.contains(name))
					target.variants.add(name);
				target.count += count;
			}
		}

		buckets.sort((a, b) -> Integer.compare(b.count, a.count));

		final List<Statistics.NameGroup> out = new ArrayList<>(buckets.size());
		for(final Bucket b : buckets)
			out.add(new Statistics.NameGroup(b.canonical, List.copyOf(b.variants), b.count));
		return out;
	}


	/** @return	The first bucket created whose canonical name the name is a variant of, {@code null} if there is none. */
	private static Bucket findBucket(final String name, final Set<String> nameTrigrams, final Map<String, List<Bucket>> index,
			final Map<Integer, List<Bucket>> byLength){
		Bucket target = null;
		if(name.length() < MIN_LENGTH_FOR_TRIGRAMS){
			//an edit distance of one at most: the lengths differ by one at most
			for(int length = Math.max(0, name.length() - 1); length <= name.length() + 1; length ++)
				target = firstVariant(target, name, nameTrigrams, byLength.get(length));
			return target;
		}

		for(final String trigram : nameTrigrams)
			target = firstVariant(target, name, nameTrigrams, index.get(trigram));
		//a bucket of two characters is compared by edit distance with a name of three
		if(name.length() == MIN_LENGTH_FOR_TRIGRAMS)
			target = firstVariant(target, name, nameTrigrams, byLength.get(MIN_LENGTH_FOR_TRIGRAMS - 1));
		return target;
	}

	private static Bucket firstVariant(final Bucket best, final String name, final Set<String> nameTrigrams, final List<Bucket> candidates){
		Bucket target = best;
		if(candidates != null)
			for(final Bucket candidate : candidates)
				if((target == null || candidate.order < target.order) && areVariants(candidate, name, nameTrigrams))
					target = candidate;
		return target;
	}


	/* ======================================================================
	 *                          Variant check
	 * ====================================================================== */

	private static boolean areVariants(final Bucket bucket, final String b, final Set<String> trigramsOfB){
		final String a = bucket.canonical;
		if(StringUtils.isEmpty(a) || StringUtils.isEmpty(b))
			return false;
		if(a.equals(b))
			return true;

		// Short names: trigrams are too coarse, fall back to edit distance.
		if(a.length() < MIN_LENGTH_FOR_TRIGRAMS || b.length() < MIN_LENGTH_FOR_TRIGRAMS)
			return levenshtein(a, b) <= MAX_EDITS_FOR_SHORT_NAMES;

		final Set<String> trigramsOfA = bucket.trigrams();
		//the most that two sets can have in common is the smaller one: if even that is not enough, the pair is not compared
		if(2. * Math.min(trigramsOfA.size(), trigramsOfB.size()) / (trigramsOfA.size() + trigramsOfB.size()) < MIN_SIMILARITY)
			return false;

		return trigramSimilarity(trigramsOfA, trigramsOfB) >= MIN_SIMILARITY;
	}


	/* ======================================================================
	 *                          Trigram similarity
	 * ====================================================================== */

	/**
	 * Returns the set of overlapping three-character substrings of the
	 * given name, with the name padded at both ends by two spaces. The
	 * padding makes the beginning and the end of the name contribute
	 * their own trigrams, so a name that only matches another in the
	 * middle does not score artificially high.
	 */
	private static Set<String> trigrams(final String name){
		final String padded = "  " + name + "  ";
		final Set<String> out = new HashSet<>(padded.length());
		for(int i = 0; i <= padded.length() - 3; i ++)
			out.add(padded.substring(i, i + 3));
		return out;
	}

	/**
	 * Dice coefficient of the two trigram sets: {@code 2 * |A ∩ B| / (|A| + |B|)}.
	 * The result is a value in {@code [0, 1]}, where 1 means the two
	 * names have identical trigram sets.
	 */
	private static double trigramSimilarity(final Set<String> ta, final Set<String> tb){
		if(ta.isEmpty() || tb.isEmpty())
			return 0;

		// Iterate on the smaller set for efficiency.
		final Set<String> smaller = (ta.size() <= tb.size()? ta: tb);
		final Set<String> larger = (ta.size() <= tb.size()? tb: ta);
		int common = 0;
		for(final String t : smaller)
			if(larger.contains(t))
				common ++;

		return 2. * common / (ta.size() + tb.size());
	}


	/* ======================================================================
	 *                          Edit distance (short names)
	 * ====================================================================== */

	private static int levenshtein(final String a, final String b){
		final int n = a.length();
		final int m = b.length();
		final int[] prev = new int[m + 1];
		final int[] curr = new int[m + 1];
		for(int j = 0; j <= m; j ++)
			prev[j] = j;
		for(int i = 1; i <= n; i ++){
			curr[0] = i;
			for(int j = 1; j <= m; j ++){
				final int cost = (a.charAt(i - 1) == b.charAt(j - 1)? 0: 1);
				curr[j] = Math.min(
					Math.min(curr[j - 1] + 1, prev[j] + 1),
					prev[j - 1] + cost);
			}
			System.arraycopy(curr, 0, prev, 0, m + 1);
		}
		return prev[m];
	}


	private static final class Bucket{
		final String canonical;
		/** The position of the bucket in the order of creation. */
		final int order;
		final List<String> variants = new ArrayList<>();
		int count;
		private Set<String> trigrams;

		/** @return	The trigrams of the canonical name, made the first time they are asked. */
		Set<String> trigrams(){
			if(trigrams == null)
				trigrams = NameClusterer.trigrams(canonical);
			return trigrams;
		}

		Bucket(final String canonical, final int order){
			this.canonical = canonical;
			this.order = order;
		}
	}

}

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
package io.github.mtrevisan.familylegacy.tree.chart;

import java.util.Set;


/**
 * What a saved family chart contains, around one person.
 *
 * @param rootId	The person the chart is drawn around.
 * @param ancestors	How many generations of ancestors (0 for none).
 * @param descendants	How many generations of descendants (0 for none).
 * @param collaterals	Which relatives by the side of the ancestors are drawn.
 * @param partners	Whether the partners of the people drawn are (the spouses of the descendants and of the collaterals, other unions).
 * @param inLaws	Whether the parents of those partners are (one generation above them).
 * @param compact	Whether the boxes have the name only (otherwise the name and the dates of the life).
 * @param showIds	Whether the identifier of each person is written after the name.
 * @param showNumbers	Whether the ancestors are numbered (Ahnentafel: 1 the person, 2 the father, 3 the mother, 4 and 5 the father's parents...).
 * @param people	The people the chart is made of, when it is not drawn around a person (the ones with a tag, the marked ones...): then the
 * 	root, the generations and the collaterals are not used, and the rows are who is a parent of whom among them; {@code null} for a chart
 * 	around {@code rootId}.
 */
public record ChartOptions(String rootId, int ancestors, int descendants, Collaterals collaterals, boolean partners, boolean inLaws, boolean compact,
		boolean showIds, boolean showNumbers, Set<String> people){

	/** The chart with the boxes of the usual content. */
	public ChartOptions(final String rootId, final int ancestors, final int descendants, final Collaterals collaterals, final boolean partners,
			final boolean inLaws){
		this(rootId, ancestors, descendants, collaterals, partners, inLaws, false, false, false, null);
	}

	/** The chart around a person. */
	public ChartOptions(final String rootId, final int ancestors, final int descendants, final Collaterals collaterals, final boolean partners,
			final boolean inLaws, final boolean compact, final boolean showIds, final boolean showNumbers){
		this(rootId, ancestors, descendants, collaterals, partners, inLaws, compact, showIds, showNumbers, null);
	}

	/** The chart of a given set of people (no ancestors, descendants nor collaterals are added: the set is what is drawn, with the partners if asked). */
	public static ChartOptions of(final Set<String> people, final boolean partners, final boolean inLaws, final boolean compact,
			final boolean showIds){
		return new ChartOptions(null, 0, 0, Collaterals.NONE, partners, inLaws, compact, showIds, false, Set.copyOf(people));
	}


	/** The number of generations that, for every file, means all of them. */
	public static final int ALL_GENERATIONS = 99;


	/** Which collaterals are drawn. */
	public enum Collaterals{

		/** Only the direct line: the ancestors and the descendants. */
		NONE,
		/** The brothers and sisters of the person and of each ancestor (aunts and uncles, great-aunts...), with no descendants of theirs. */
		SIBLINGS,
		/** The same, with their descendants (cousins, nephews and nieces...) down to the generations of the descendants asked. */
		COUSINS

	}


	public ChartOptions{
		ancestors = Math.clamp(ancestors, 0, ALL_GENERATIONS);
		descendants = Math.clamp(descendants, 0, ALL_GENERATIONS);
		if(collaterals == null)
			collaterals = Collaterals.NONE;
	}

}

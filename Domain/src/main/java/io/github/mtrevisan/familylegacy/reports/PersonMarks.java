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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.reports.index.ParentSlots;
import io.github.mtrevisan.familylegacy.reports.index.RelationIndex;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;


/**
 * What a report adds to a person wherever the person is written: the number the person has in the numbering of the report (Ahnentafel,
 * d'Aboville, Henry), and whether the person is a direct ancestor of the subject (written in bold).
 */
final class PersonMarks{

	static final PersonMarks NONE = new PersonMarks(Map.of(), Set.of());

	private static final BigInteger TWO = BigInteger.TWO;


	private final Map<String, String> numbers;
	private final Set<String> directAncestors;


	private PersonMarks(final Map<String, String> numbers, final Set<String> directAncestors){
		this.numbers = numbers;
		this.directAncestors = directAncestors;
	}


	/**
	 * @param ctx	The context of the report, with the root the report is about.
	 * @param type	The type of the report ({@code null} if it is not chosen).
	 * @return	The marks the options of the report ask for.
	 */
	static PersonMarks of(final ReportContext ctx, final ReportType type){
		final ReportConfig config = ctx.config;
		if(ReportContext.rootKindOf(ctx.root) != ReportContext.RootKind.INDIVIDUAL)
			return NONE;

		final NumberingSystem system = config.numbering().resolve(type);
		final Map<String, String> numbers = switch(system){
			case AHNENTAFEL -> ahnentafel(ctx);
			case D_ABOVILLE, HENRY -> descendants(ctx, system);
			case AUTO, NONE -> Map.of();
		};

		final Set<String> direct = new HashSet<>();
		if(config.boldDirectAncestors())
			for(final FLEFRecord ancestor : ctx.index.ancestorsByGeneration(ctx.root))
				if(!ancestor.equals(ctx.root))
					direct.add(ancestor.getId());
		return (numbers.isEmpty() && direct.isEmpty()? NONE: new PersonMarks(numbers, direct));
	}


	/** @return	The number of the person in the numbering of the report, {@code null} if it has none. */
	String numberOf(final FLEFRecord person){
		return numbers.get(person.getId());
	}

	boolean isDirectAncestor(final FLEFRecord person){
		return directAncestors.contains(person.getId());
	}


	/* ======================================================================
	 *                          Ahnentafel
	 * ====================================================================== */

	/** The subject is 1, the father of n is 2n, the mother is 2n + 1; a person that is an ancestor twice has the lowest number. */
	private static Map<String, String> ahnentafel(final ReportContext ctx){
		final FLEFRecord root = ctx.root;
		final int generations = ctx.config.generations();
		final Map<String, String> out = new HashMap<>();
		final Deque<Ancestor> queue = new ArrayDeque<>();

		out.put(root.getId(), "1");
		queue.add(new Ancestor(root, BigInteger.ONE, 0));
		while(!queue.isEmpty()){
			final Ancestor current = queue.poll();
			if(generations > 0 && current.depth() >= generations)
				continue;

			final FLEFRecord[] parents = fatherAndMother(ctx.index, ctx.model, current.person());
			for(int slot = 0; slot < parents.length; slot ++){
				final FLEFRecord parent = parents[slot];
				if(parent == null || out.containsKey(parent.getId()))
					continue;

				final BigInteger parentNumber = current.number().multiply(TWO).add(BigInteger.valueOf(slot));
				out.put(parent.getId(), parentNumber.toString());
				queue.add(new Ancestor(parent, parentNumber, current.depth() + 1));
			}
		}
		return out;
	}

	/** A person met going up, with its number in the Ahnentafel and its generation from the subject. */
	private record Ancestor(FLEFRecord person, BigInteger number, int depth){}
	/**
	 * @return	The father and the mother of the person by the one rule of {@link ParentSlots}; a parent that it leaves unplaced (of unknown
	 * 	sex, or a surplus one of the same sex) takes the place that is left free, the father's first, because a number needs a position for
	 * 	every known ancestor.
	 * 	The numbers of the Ahnentafel of the reports and the positions of {@link PedigreeCompleteness} come from here, so they agree.
	 */
	static FLEFRecord[] fatherAndMother(final RelationIndex index, final FLEFModel model, final FLEFRecord person){
		final ParentSlots slots = index.parentSlotsOf(person, parent -> PreferredSex.of(parent, model));
		return new FLEFRecord[]{slots.fatherPlace(), slots.motherPlace()};
	}


	/* ======================================================================
	 *                          d'Aboville and Henry
	 * ====================================================================== */

	/**
	 * The subject is 1; its children, eldest first, are 1.1, 1.2... (d'Aboville) or 11, 12... (Henry); a person that descends in two ways
	 * has the number of the first one found.
	 */
	private static Map<String, String> descendants(final ReportContext ctx, final NumberingSystem system){
		final FLEFRecord root = ctx.root;
		final int generations = ctx.config.generations();
		final TreeText text = new TreeText(ctx);
		final Map<String, String> out = new HashMap<>();

		out.put(root.getId(), "1");
		numberChildren(text, system, generations, root, 0, out);
		return out;
	}

	/**
	 * Depth first, as {@code DescendantsSection} draws the tree, so a person that descends in two ways is numbered under the branch it is
	 * drawn under. The position of a child is its place among the siblings, also if the child has a number already (1.1, 1.3).
	 */
	private static void numberChildren(final TreeText text, final NumberingSystem system, final int generations,
			final FLEFRecord parent, final int depth, final Map<String, String> out){
		if(generations > 0 && depth >= generations)
			return;

		final String number = out.get(parent.getId());
		int position = 0;
		for(final FLEFRecord child : text.childrenOf(parent)){
			position ++;
			if(out.containsKey(child.getId()))
				continue;

			out.put(child.getId(), (system == NumberingSystem.HENRY
				? number + henryDigit(position): number + '.' + position));
			numberChildren(text, system, generations, child, depth + 1, out);
		}
	}

	/**
	 * @return	The digit of the child in the Henry system: 1-9, then X for the tenth, A for the eleventh... Z for the 36th, then the
	 * 	position between parentheses, {@code (37)}.
	 */
	private static String henryDigit(final int position){
		if(position < 10)
			return String.valueOf(position);
		if(position == 10)
			return "X";
		if(position > 36)
			return "(" + position + ")";
		return String.valueOf((char)('A' + position - 11));
	}

}

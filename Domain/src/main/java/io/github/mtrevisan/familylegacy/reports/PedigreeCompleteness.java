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
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.reports.index.RelationIndex;
import io.github.mtrevisan.familylegacy.sources.EvidenceTrace;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * How much of the ancestry of a person is known, and how well it is proven: a map of the research gaps.
 * <p>
 * The ancestors are laid out by their Ahnentafel position (the same numbers as the ancestor reports: the person is 1, the father of
 * <i>n</i> is 2<i>n</i>, the mother 2<i>n</i> + 1), one row for each generation. Each position has a {@link Level}:
 * <ul>
 *   <li>{@link Level#SOLID}: a citation that supports a fact of the person (the person, an event, an attribute or a relationship of
 *   theirs) is good evidence: at least {@value #SOLID_WEIGHT} by {@link io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader#citationWeight},
 *   that is two of: original source, primary information, direct evidence;</li>
 *   <li>{@link Level#CITED}: there is a supporting citation, but none is that good (or the evidence has not been assessed);</li>
 *   <li>{@link Level#UNDOCUMENTED}: the person is in the file and nothing cites a source for them;</li>
 *   <li>{@link Level#CONFLICT}: a fact of the person is contradicted, or competes with another that no conclusion settles (see
 *   {@link EvidenceTrace.Verdict}); this wins over the grade of the citations;</li>
 *   <li>{@link Level#MISSING}: the person is not in the file but their child is: this is what to look for;</li>
 *   <li>{@link Level#NONE}: nothing is expected here, as the child at the other end is not known either.</li>
 * </ul>
 * A person who is an ancestor in several ways (pedigree collapse) fills several positions: all of them are shown, the later ones say
 * which position the person was first met at. The privacy policy applies: a hidden person is neither a position nor a citation.
 * The analysis only reads the model.
 *
 * @param root	The person whose ancestry it is.
 * @param generations	The rows: the first has the root, the next its parents, then the grandparents, and so on.
 */
public record PedigreeCompleteness(FLEFRecord root, List<Generation> generations){

	/** How well a position is known and proven. */
	public enum Level{SOLID, CITED, UNDOCUMENTED, CONFLICT, MISSING, NONE}


	/**
	 * One position of the pedigree.
	 *
	 * @param number	The Ahnentafel number of the position (the root is 1).
	 * @param person	The person at the position; {@code null} if there is none.
	 * @param level	How the position stands.
	 * @param child	The person whose parent the position is; {@code null} for the root.
	 * @param repeatOf	The lowest position that the same person holds, 0 if this is the first one (or the position is empty).
	 * @param weight	The weight of the best supporting citation (see {@link io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader#citationWeight});
	 * 	0 if there is none.
	 */
	public record Cell(int number, FLEFRecord person, Level level, FLEFRecord child, int repeatOf, int weight){

		/** @return	Whether the position is the father's (an even number); the root is neither. */
		public boolean isFatherSide(){
			return (number > 1 && number % 2 == 0);
		}

		/** @return	Whether a person is at the position. */
		public boolean isKnown(){
			return (person != null);
		}

		/** @return	Whether the position is the one of a person that is met again somewhere before. */
		public boolean isRepeated(){
			return (repeatOf > 0);
		}

		/** @return	Whether something is to be done for the position: the person is missing, uncited or in conflict. */
		public boolean needsWork(){
			return (level == Level.MISSING || level == Level.UNDOCUMENTED || level == Level.CONFLICT);
		}

	}

	/**
	 * One row of the pedigree.
	 *
	 * @param index	The generation: 0 is the root, 1 its parents, 2 its grandparents...
	 * @param cells	The positions, from the one of the father's side to the one of the mother's side.
	 */
	public record Generation(int index, List<Cell> cells){

		/** @return	How many positions the generation has when it is complete. */
		public int positions(){
			return cells.size();
		}

		/** @return	How many positions have a person. */
		public int known(){
			int count = 0;
			for(final Cell cell : cells)
				if(cell.isKnown())
					count ++;
			return count;
		}

		/** @return	How many positions have a given level. */
		public int count(final Level level){
			int count = 0;
			for(final Cell cell : cells)
				if(cell.level() == level)
					count ++;
			return count;
		}

		/** @return	The share of the positions that have a person, in percent. */
		public double knownPercentage(){
			return 100. * known() / positions();
		}

	}


	/** The most generations that can be asked (the root's is not counted): the last row has 256 positions. */
	public static final int MAX_GENERATIONS = 8;
	public static final int DEFAULT_GENERATIONS = 5;
	/** The weight of a citation (see {@link io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader#citationWeight}) from which it is good evidence. */
	public static final int SOLID_WEIGHT = 3;


	/** @return	The position, or {@code null} if the number is out of the rows. */
	public Cell cell(final int number){
		if(number < 1)
			return null;

		final int row = 31 - Integer.numberOfLeadingZeros(number);
		if(row >= generations.size())
			return null;

		return generations.get(row)
			.cells()
			.get(number - (1 << row));
	}

	/** @return	The positions that need work (missing, undocumented, in conflict), the nearest generation first, then by number. */
	public List<Cell> worklist(){
		final List<Cell> work = new ArrayList<>();
		for(final Generation generation : generations)
			for(final Cell cell : generation.cells())
				if(cell.needsWork())
					work.add(cell);
		return work;
	}

	/** @return	How many positions have a given level, over all the generations. */
	public int count(final Level level){
		int count = 0;
		for(final Generation generation : generations)
			count += generation.count(level);
		return count;
	}

	/** @return	How many positions have a person, the root included. */
	public int knownPositions(){
		int count = 0;
		for(final Generation generation : generations)
			count += generation.known();
		return count;
	}

	/** @return	How many different persons are in the pedigree, the root included. */
	public int distinctPersons(){
		final Set<String> ids = new LinkedHashSet<>();
		for(final Generation generation : generations)
			for(final Cell cell : generation.cells())
				if(cell.isKnown())
					ids.add(cell.person().getId());
		return ids.size();
	}

	/** @return	How many positions are held by a person that holds an earlier one too (pedigree collapse). */
	public int repeatedPositions(){
		int count = 0;
		for(final Generation generation : generations)
			for(final Cell cell : generation.cells())
				if(cell.isRepeated())
					count ++;
		return count;
	}


	/**
	 * Reads the model.
	 *
	 * @param model	The model.
	 * @param rootId	The identifier of the person whose ancestry is analysed.
	 * @param generationCount	How many generations of ancestors (1 is the parents); kept between 1 and {@link #MAX_GENERATIONS}.
	 * @return	The pedigree; {@code null} if there is no such individual or the privacy policy hides it.
	 */
	public static PedigreeCompleteness analyze(final FLEFModel model, final String rootId, final int generationCount){
		final FLEFRecord root = (rootId != null? model.getRecordById(rootId): null);
		if(!IndividualReader.isOfType(root) || PrivacyService.isHidden(model, root))
			return null;

		final int depth = Math.clamp(generationCount, 1, MAX_GENERATIONS);
		final RelationIndex index = RelationIndex.build(model, record -> PrivacyService.isVisible(model, record));

		//the person at each position (by Ahnentafel number, the entry 0 is not used) and the one whose parent the position is
		final FLEFRecord[] people = new FLEFRecord[1 << (depth + 1)];
		final FLEFRecord[] children = new FLEFRecord[people.length];
		people[1] = root;
		for(int number = 1; number < 1 << depth; number ++){
			if(people[number] == null)
				continue;

			final FLEFRecord[] parents = PersonMarks.fatherAndMother(index, model, people[number]);
			for(int slot = 0; slot < parents.length; slot ++){
				people[2 * number + slot] = parents[slot];
				children[2 * number + slot] = people[number];
			}
		}

		final Map<String, Standing> standings = standingsOf(model, people);

		final List<Generation> generations = new ArrayList<>(depth + 1);
		//the lowest position of each person
		final Map<String, Integer> firstPosition = new HashMap<>();
		for(int row = 0; row <= depth; row ++){
			final int first = 1 << row;
			final List<Cell> cells = new ArrayList<>(first);
			for(int number = first; number < 2 * first; number ++){
				final FLEFRecord person = people[number];
				final FLEFRecord child = children[number];
				if(person == null){
					//a parent is looked for only where the child is known: beyond a missing person nothing is expected
					final boolean expected = (child != null);
					cells.add(new Cell(number, null, (expected? Level.MISSING: Level.NONE), child, 0, 0));
					continue;
				}

				final Standing standing = standings.get(person.getId());
				final Integer earlier = firstPosition.putIfAbsent(person.getId(), number);
				cells.add(new Cell(number, person, standing.level(), child, (earlier != null? earlier: 0), standing.weight()));
			}
			generations.add(new Generation(row, List.copyOf(cells)));
		}
		return new PedigreeCompleteness(root, List.copyOf(generations));
	}

	/** How a person stands: the level, and the weight of the best supporting citation. */
	private record Standing(Level level, int weight){}

	private static Map<String, Standing> standingsOf(final FLEFModel model, final FLEFRecord[] people){
		final Set<String> ids = new LinkedHashSet<>();
		for(final FLEFRecord person : people)
			if(person != null)
				ids.add(person.getId());

		final Map<String, List<EvidenceTrace>> traces = EvidenceTrace.ofIndividuals(model, ids);
		final Map<String, Standing> standings = new HashMap<>(traces.size());
		for(final Map.Entry<String, List<EvidenceTrace>> entry : traces.entrySet())
			standings.put(entry.getKey(), standing(entry.getValue()));
		return standings;
	}

	/** The facts of the person (the person, the events, the attributes, the relationships) tell how the person stands. */
	private static Standing standing(final Collection<EvidenceTrace> traces){
		boolean conflict = false;
		int best = 0;
		for(final EvidenceTrace trace : traces){
			for(final EvidenceTrace.Link link : trace.subject().links())
				if(link.supports())
					best = Math.max(best, link.weight());
			conflict |= (trace.verdict() == EvidenceTrace.Verdict.CONTRADICTED || trace.verdict() == EvidenceTrace.Verdict.OPEN);
		}

		final Level level;
		if(conflict)
			level = Level.CONFLICT;
		else if(best >= SOLID_WEIGHT)
			level = Level.SOLID;
		else if(best > 0)
			level = Level.CITED;
		else
			level = Level.UNDOCUMENTED;
		return new Standing(level, best);
	}

}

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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;


/**
 * The sources that the texts of a report cite, in the order they are cited: a note that links to the record of a source
 * ({@code [text](flef:S12)}) cites it. The report is written by one thread, and a scope collects what its texts cite, so that the
 * bibliography of the report can list them, that each source has its number (the one of the order of its first citation) in the texts, and
 * that each entry says which records have the notes that cite it, and where in their texts (an anchor before the paragraph that cites it).
 */
final class CitedSources{

	private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();
	private static final ThreadLocal<Owner> OWNER = new ThreadLocal<>();


	/**
	 * The record whose notes are being written.
	 *
	 * @param id	Its identifier ({@code null} if it has none: a part of a record).
	 * @param label	How the report names it (asked only if a note cites a source).
	 */
	record Owner(String id, Supplier<String> label){}

	/** What a record has of the citations of a source: how the report names it, and the anchors of the places of its texts that cite it. */
	static final class Citing{

		private final String label;
		private final List<String> anchors = new ArrayList<>();


		Citing(final String label){
			this.label = label;
		}


		String label(){
			return label;
		}

		/** @return	The anchors (in the order they were put) of the places of the texts of the record that cite the source. */
		List<String> anchors(){
			return anchors;
		}

	}


	private CitedSources(){}


	/**
	 * Tells that the notes written from now on are the ones of a record.
	 *
	 * @return	The record that was the owner, to give back to {@link #leave(Owner)}.
	 */
	static Owner enter(final String id, final Supplier<String> label){
		final Owner previous = OWNER.get();
		OWNER.set(new Owner(id, label));
		return previous;
	}

	static void leave(final Owner previous){
		if(previous == null)
			OWNER.remove();
		else
			OWNER.set(previous);
	}

	/**
	 * Notes that a text of the report cites a source.
	 *
	 * @return	The number of the source: the first one cited is 1, and the next ones the next numbers; a source cited again has the number it had.
	 * 	0 outside a {@link Scope} (the citations of a text that is not in a report are not numbered).
	 */
	static int cite(final String sourceId){
		final Scope scope = CURRENT.get();
		if(scope == null || sourceId == null)
			return 0;

		Integer index = scope.positions.get(sourceId);
		if(index == null){
			scope.ids.add(sourceId);
			index = scope.ids.size() - 1;
			scope.positions.put(sourceId, index);
		}
		final Owner owner = OWNER.get();
		if(owner != null && owner.id() != null)
			scope.owners.computeIfAbsent(sourceId, id -> new LinkedHashMap<>())
				.computeIfAbsent(owner.id(), id -> new Citing(owner.label().get()));
		return index + 1;
	}

	/** @return	The identifier of the source that has the number in the report, {@code null} if there is none (or outside a {@link Scope}). */
	static String sourceOf(final int number){
		final Scope scope = CURRENT.get();
		return (scope != null && number >= 1 && number <= scope.ids.size()? scope.ids.get(number - 1): null);
	}

	/**
	 * A place of a text, that cites a source, for the entry of the source to link to. The place belongs to the record whose notes are being written.
	 *
	 * @return	The identifier of the anchor to put before the place ({@code C12}: a letter and a number, as the identifier of a record is), or
	 * 	{@code null} if the record is not known (a part of a record), or outside a {@link Scope}.
	 */
	static String anchorFor(final String sourceId){
		final Scope scope = CURRENT.get();
		final Owner owner = OWNER.get();
		if(scope == null || owner == null || owner.id() == null)
			return null;

		final Citing citing = scope.owners.getOrDefault(sourceId, Map.of()).get(owner.id());
		if(citing == null)
			return null;

		scope.anchorCount ++;
		final String anchor = "C" + scope.anchorCount;
		citing.anchors().add(anchor);
		return anchor;
	}


	/** What a report collects while it is written; a report written inside another one (a book) has its own. */
	static final class Scope implements AutoCloseable{

		private final Scope previous = CURRENT.get();
		private final List<String> ids = new ArrayList<>();
		/** The position (from 0) in {@link #ids} of each source cited, to avoid searching the list. */
		private final Map<String, Integer> positions = new HashMap<>();
		/** For each source cited, the records whose notes cite it (by identifier), in the order they were found. */
		private final Map<String, Map<String, Citing>> owners = new LinkedHashMap<>();
		private int anchorCount;


		Scope(){
			CURRENT.set(this);
		}


		/** @return	The identifiers of the sources cited so far, in the order they were cited. */
		List<String> ids(){
			return ids;
		}

		/**
		 * Puts the sources in a new order: the ones given first (the ones of them that are not cited are ignored), then all the others, as
		 * they were (none is dropped).
		 *
		 * @return	The number each source had and the one it has now, for the sources whose number changed.
		 */
		Map<Integer, Integer> reorder(final List<String> first){
			final List<String> before = new ArrayList<>(ids);
			final Set<String> after = new LinkedHashSet<>(before.size() * 2);
			for(final String id : first)
				if(positions.containsKey(id))
					after.add(id);
			after.addAll(before);

			final Map<Integer, Integer> changed = new LinkedHashMap<>();
			final Map<String, Integer> newPositions = new HashMap<>(before.size() * 2);
			int now = 0;
			for(final String id : after){
				newPositions.put(id, now);
				now ++;
			}
			for(int i = 0; i < before.size(); i ++){
				final int number = newPositions.get(before.get(i)) + 1;
				if(number != i + 1)
					changed.put(i + 1, number);
			}
			ids.clear();
			ids.addAll(after);
			positions.clear();
			positions.putAll(newPositions);
			return changed;
		}

		/** @return	The records (by identifier) whose notes cite the source, in the order they were found. */
		Map<String, Citing> ownersOf(final String sourceId){
			return owners.getOrDefault(sourceId, Map.of());
		}

		@Override
		public void close(){
			if(previous == null)
				CURRENT.remove();
			else
				CURRENT.set(previous);
		}

	}

}

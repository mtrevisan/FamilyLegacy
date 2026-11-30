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
package io.github.mtrevisan.familylegacy.ai.context;

import io.github.mtrevisan.familylegacy.ai.privacy.Exposure;
import io.github.mtrevisan.familylegacy.externalcontext.HistorySource;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


/**
 * The lines that come from the historical dataset: the setting of the places of a life (which state, administration, diocese and way of
 * recording civil status they were under, when the events happened), the events of their time, and where to look. Every line cites the
 * entry it comes from ({@code hist:J7}), and the sources of the entries are listed once, so that what is said of history can be checked.
 * <p>
 * Without a dataset there are no lines: the contexts are the same as before, and an absence is never filled.
 * </p>
 */
final class HistoryLines{

	private static final String SEPARATOR = " · ";


	private HistoryLines(){}


	/**
	 * The setting of the places and the years the events of a context were in: each jurisdiction that applied, once, with the places it was
	 * seen for, then the sources of those entries and the dataset.
	 *
	 * @param facts	What was written so far (the setting is collected while the events are written).
	 * @return	The lines, empty if there is no dataset or no place was in it.
	 */
	static List<String> setting(final Facts facts){
		if(facts.history == null || facts.setting.isEmpty())
			return List.of();

		final List<String> lines = new ArrayList<>();
		final Map<String, HistorySource> sources = new LinkedHashMap<>();
		for(final Facts.Setting setting : facts.setting.values()){
			final HistoricalFact fact = setting.fact();
			lines.add(fact.title() + " (" + fact.years() + SEPARATOR + fact.kind().replace('_', ' ') + ") for " + String.join(", ", setting.places())
				+ ": " + fact.detail() + " " + Facts.historyAddr(fact.id()));
			for(final HistorySource source : fact.sources())
				sources.putIfAbsent(source.id(), source);
		}
		lines.addAll(sourceLines(facts.history, sources));
		return lines;
	}

	/** @return	The lines that say where the entries come from: the dataset, and each source with its address. */
	static List<String> sourceLines(final HistoricalKnowledge history, final Map<String, HistorySource> sources){
		final List<String> lines = new ArrayList<>();
		lines.add("Historical data: " + history.description() + ". Every entry above cites its sources:");
		for(final HistorySource source : sources.values())
			lines.add(Facts.historyAddr(source.id()) + " = " + source.citation() + (source.url() != null? " <" + source.url() + ">": ""));
		return lines;
	}

	/**
	 * Where to look for the records of an individual: the archives of the dataset for the places and the years of their events.
	 *
	 * @return	The lines (with a line that says so if the dataset has nothing for these places and years); empty if there is no dataset.
	 */
	static List<String> whereToLook(final Facts facts, final String individualId){
		if(facts.history == null)
			return List.of();

		final Map<String, int[]> years = placesAndYears(facts, individualId);
		final Map<String, Set<String>> placesOfArchive = new LinkedHashMap<>();
		final Map<String, HistoricalFact> archives = new LinkedHashMap<>();
		for(final Map.Entry<String, int[]> entry : years.entrySet())
			for(final HistoricalFact archive : facts.history.archives(entry.getKey(), entry.getValue()[0], entry.getValue()[1])){
				archives.putIfAbsent(archive.id(), archive);
				placesOfArchive.computeIfAbsent(archive.id(), k -> new TreeSet<>())
					.add(entry.getKey());
			}

		final List<String> lines = new ArrayList<>();
		if(years.isEmpty())
			return List.of("The individual has no event with a place and a date: there is nothing to look for yet");

		final Map<String, HistorySource> sources = new LinkedHashMap<>();
		for(final HistoricalFact archive : archives.values()){
			lines.add(archive.title() + " (" + archive.years() + ") for " + String.join("; ", placesOfArchive.get(archive.id())) + ": " + archive.detail()
				+ " " + Facts.historyAddr(archive.id()));
			for(final HistorySource source : archive.sources())
				sources.putIfAbsent(source.id(), source);
		}
		if(archives.isEmpty())
			lines.add("The historical dataset has no archive for these places and years: say only what kind of archive, and do not name one");
		else
			lines.addAll(sourceLines(facts.history, sources));
		return lines;
	}

	/**
	 * The events of the dataset in the years of the life of an individual, for the places of their events (and the ones of the whole area).
	 *
	 * @return	The lines, in chronological order; empty if there is no dataset.
	 */
	static List<String> events(final Facts facts, final String individualId){
		if(facts.history == null)
			return List.of();

		final Map<String, int[]> years = placesAndYears(facts, individualId);
		final Map<String, HistoricalFact> events = new LinkedHashMap<>();
		int first = Integer.MAX_VALUE;
		int last = Integer.MIN_VALUE;
		for(final Map.Entry<String, int[]> entry : years.entrySet()){
			first = Math.min(first, entry.getValue()[0]);
			last = Math.max(last, entry.getValue()[1]);
			for(final HistoricalFact event : facts.history.events(entry.getKey(), entry.getValue()[0], entry.getValue()[1]))
				events.putIfAbsent(event.id(), event);
		}

		final List<String> lines = new ArrayList<>();
		if(events.isEmpty())
			return List.of("The historical dataset has no event for these places and years");

		final Map<String, HistorySource> sources = new LinkedHashMap<>();
		final List<HistoricalFact> ordered = new ArrayList<>(events.values());
		ordered.sort((a, b) -> Integer.compare(a.fromYear() != null? a.fromYear(): 0, b.fromYear() != null? b.fromYear(): 0));
		for(final HistoricalFact event : ordered){
			lines.add((event.when() != null? event.when(): event.years()) + SEPARATOR + event.kind().replace('_', ' ') + SEPARATOR + event.title() + ": "
				+ event.detail() + " " + Facts.historyAddr(event.id()));
			for(final HistorySource source : event.sources())
				sources.putIfAbsent(source.id(), source);
		}
		lines.addAll(sourceLines(facts.history, sources));
		return lines;
	}

	/** The places of the (visible) events of the individual, each with the first and the last year of its events. */
	private static Map<String, int[]> placesAndYears(final Facts facts, final String individualId){
		final Map<String, int[]> years = new LinkedHashMap<>();
		final Set<String> seen = new LinkedHashSet<>();
		for(final FLEFRecord event : facts.index.events(individualId)){
			if(facts.gate.exposure(event) != Exposure.VISIBLE || !seen.add(event.getId()))
				continue;

			final String place = facts.placeOf(event);
			final Integer year = facts.yearOf(event);
			if(StringUtils.isBlank(place) || year == null)
				continue;

			final int[] range = years.computeIfAbsent(place, k -> new int[]{year, year});
			range[0] = Math.min(range[0], year);
			range[1] = Math.max(range[1], year);
		}
		return years;
	}

}

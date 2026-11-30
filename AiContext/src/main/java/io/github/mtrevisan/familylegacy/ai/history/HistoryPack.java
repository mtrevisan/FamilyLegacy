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
package io.github.mtrevisan.familylegacy.ai.history;

import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.externalcontext.HistorySource;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;


/**
 * One historical data pack: a folder of plain JSON files that say, for an area and a period, which states, administrations and dioceses
 * the places were under, how civil status was recorded, which events happened, and where the records are kept. The engine knows nothing of
 * any area: a pack for any part of the world is a folder with the same five files, and anybody can write one.
 * <ul>
 * 	<li>{@code dataset.json}: {@code id}, {@code name}, {@code version}, {@code description}, {@code years}, {@code scope};</li>
 * 	<li>{@code sources.json}: the sources, each with an {@code id}, a {@code citation} and a {@code url};</li>
 * 	<li>{@code jurisdictions.json}, {@code events.json}, {@code archives.json}: the entries, each with an {@code id}, a {@code kind}, a
 * 	{@code title}, a {@code detail}, {@code from} and {@code to} (years; no {@code to}: still in force, or of one year for an event), an
 * 	optional {@code when} (the date as the sources give it), the {@code places} it is about (the names the dataset recognises in the complete
 * 	name of a place) and its {@code sources} (at least one: an entry without a source is not shipped).</li>
 * </ul>
 * The identifiers of the pack are qualified by the id of the pack ({@code veneto.J7}), so that packs cannot collide.
 */
public final class HistoryPack implements HistoricalKnowledge{

	/** Where the files of a pack are read from. */
	@FunctionalInterface
	interface Source{

		/** @return	The text of the file of the pack. */
		String read(String fileName) throws IOException;

	}


	/** How the kinds of jurisdiction are ordered: the broadest first. */
	private static final List<String> KIND_ORDER = List.of("state", "administration", "diocese", "civil_registration");
	private static final List<String> ONGOING_KINDS = List.of("state", "administration", "diocese", "civil_registration", "archive");


	private final String id;
	private final String description;
	private final List<HistoricalFact> jurisdictions;
	private final List<HistoricalFact> events;
	private final List<HistoricalFact> archives;
	private final Map<String, HistoricalFact> byId = new LinkedHashMap<>();


	/**
	 * Reads a pack from the resources of the class path.
	 *
	 * @param folder	The folder of the pack, with the slashes ({@code /history/veneto/}).
	 * @param loader	The class whose loader finds it.
	 */
	public static HistoryPack fromResources(final String folder, final Class<?> loader){
		return new HistoryPack(fileName -> {
			try(final InputStream is = loader.getResourceAsStream(folder + fileName)){
				if(is == null)
					throw new IOException("The data pack lacks " + folder + fileName);
				return new String(is.readAllBytes(), StandardCharsets.UTF_8);
			}
		});
	}

	/** Reads a pack from a folder of files. */
	static HistoryPack fromDirectory(final Path folder){
		return new HistoryPack(fileName -> Files.readString(folder.resolve(fileName), StandardCharsets.UTF_8));
	}


	HistoryPack(final Source source){
		try{
			final Map<String, Object> dataset = MiniJson.parseObject(source.read("dataset.json"));
			id = text(dataset, "id");
			description = text(dataset, "description");

			final Map<String, HistorySource> sources = new LinkedHashMap<>();
			for(final Object item : (List<?>)MiniJson.parse(source.read("sources.json"))){
				final Map<?, ?> map = (Map<?, ?>)item;
				final String sourceId = id + "." + map.get("id");
				final HistorySource historySource = new HistorySource(sourceId, (String)map.get("citation"), (String)map.get("url"));
				sources.put((String)map.get("id"), historySource);
				byId.put(sourceId, new HistoricalFact(sourceId, "source", historySource.citation(), StringUtils.defaultString(historySource.url()),
					null, null, null, List.of(), List.of(historySource)));
			}
			jurisdictions = entries(source.read("jurisdictions.json"), sources);
			events = entries(source.read("events.json"), sources);
			archives = entries(source.read("archives.json"), sources);
		}
		catch(final IOException | RuntimeException e){
			throw new IllegalStateException("A historical data pack cannot be read: " + e.getMessage(), e);
		}
	}

	private static String text(final Map<String, Object> map, final String key){
		if(map.get(key) instanceof String value && !value.isBlank())
			return value;
		throw new IllegalArgumentException("dataset.json lacks '" + key + "'");
	}

	private List<HistoricalFact> entries(final String json, final Map<String, HistorySource> sources){
		final List<HistoricalFact> list = new ArrayList<>();
		for(final Object item : (List<?>)MiniJson.parse(json)){
			final Map<?, ?> map = (Map<?, ?>)item;
			final List<HistorySource> cited = new ArrayList<>();
			for(final Object sourceId : (List<?>)map.get("sources")){
				final HistorySource found = sources.get((String)sourceId);
				if(found == null)
					throw new IllegalArgumentException("The entry " + map.get("id") + " cites the source " + sourceId + " that is not in sources.json");
				cited.add(found);
			}
			if(cited.isEmpty())
				throw new IllegalArgumentException("The entry " + map.get("id") + " has no source: an entry without a source is not accepted");
			final List<String> places = new ArrayList<>();
			for(final Object place : (List<?>)map.get("places"))
				places.add((String)place);
			final HistoricalFact fact = new HistoricalFact(id + "." + map.get("id"), (String)map.get("kind"), (String)map.get("title"),
				(String)map.get("detail"), year(map.get("from")), year(map.get("to")), (String)map.get("when"), places, cited);
			list.add(fact);
			byId.put(fact.id(), fact);
		}
		return List.copyOf(list);
	}

	private static Integer year(final Object value){
		return (value instanceof Number number? Integer.valueOf(number.intValue()): null);
	}


	/** @return	The identifier of the pack ({@code veneto}). */
	public String id(){
		return id;
	}

	@Override
	public String description(){
		return description;
	}

	@Override
	public List<HistoricalFact> jurisdictions(final String place, final int year){
		return jurisdictions.stream()
			.filter(fact -> (fact.fromYear() == null || fact.fromYear() <= year) && (fact.toYear() == null || year <= fact.toYear()))
			.filter(fact -> covers(fact, place))
			.sorted(JURISDICTION_ORDER)
			.toList();
	}

	@Override
	public List<HistoricalFact> events(final String place, final int fromYear, final int toYear){
		return events.stream()
			.filter(fact -> overlaps(fact, fromYear, toYear))
			.filter(fact -> place == null || covers(fact, place))
			.sorted(CHRONOLOGICAL)
			.toList();
	}

	@Override
	public List<HistoricalFact> archives(final String place, final int fromYear, final int toYear){
		return archives.stream()
			.filter(fact -> overlaps(fact, fromYear, toYear))
			.filter(fact -> covers(fact, place))
			.sorted(CHRONOLOGICAL)
			.toList();
	}

	@Override
	public Optional<HistoricalFact> find(final String entryId){
		return Optional.ofNullable(entryId != null? byId.get(entryId.strip()): null);
	}

	/** @return	Every entry of the pack (jurisdictions, events, archives), for the tests of its integrity. */
	public List<HistoricalFact> entries(){
		final List<HistoricalFact> all = new ArrayList<>(jurisdictions);
		all.addAll(events);
		all.addAll(archives);
		return all;
	}

	/** @return	The identifiers of the sources of the pack. */
	public Set<String> sourceIds(){
		return byId.entrySet().stream()
			.filter(entry -> entry.getValue().kind().equals("source"))
			.map(Map.Entry::getKey)
			.collect(Collectors.toSet());
	}


	/** The broadest first, then the oldest. */
	static final Comparator<HistoricalFact> JURISDICTION_ORDER = Comparator.comparingInt((HistoricalFact fact) -> KIND_ORDER.indexOf(fact.kind()))
		.thenComparing(fact -> fact.fromYear() != null? fact.fromYear(): Integer.MIN_VALUE)
		.thenComparing(HistoricalFact::id);

	/** The oldest first. */
	static final Comparator<HistoricalFact> CHRONOLOGICAL = Comparator.comparing((HistoricalFact fact) -> fact.fromYear() != null? fact.fromYear()
		: Integer.MIN_VALUE)
		.thenComparing(HistoricalFact::id);


	/** Whether the years of the entry meet the years asked (an entry without an end holds to the end of time, unless it is an event of one year). */
	private static boolean overlaps(final HistoricalFact fact, final int fromYear, final int toYear){
		final int start = (fact.fromYear() != null? fact.fromYear(): Integer.MIN_VALUE);
		final int end;
		if(fact.toYear() != null)
			end = fact.toYear();
		else if(fact.fromYear() != null && !ONGOING_KINDS.contains(fact.kind()))
			end = fact.fromYear();
		else
			end = Integer.MAX_VALUE;
		return (start <= toYear && end >= fromYear);
	}

	/** Whether one of the names of the entry is in the place, as a whole word, without regard to capitals and accents. */
	private static boolean covers(final HistoricalFact fact, final String place){
		if(StringUtils.isBlank(place))
			return false;

		final String text = normalize(place);
		for(final String name : fact.places())
			if(containsWord(text, normalize(name)))
				return true;
		return false;
	}

	private static String normalize(final String text){
		return StringUtils.stripAccents(text)
			.toLowerCase(Locale.ROOT);
	}

	private static boolean containsWord(final String text, final String word){
		int from = 0;
		while(true){
			final int index = text.indexOf(word, from);
			if(index < 0)
				return false;

			final boolean before = (index == 0 || !Character.isLetterOrDigit(text.charAt(index - 1)));
			final int end = index + word.length();
			final boolean after = (end >= text.length() || !Character.isLetterOrDigit(text.charAt(end)));
			if(before && after)
				return true;
			from = index + 1;
		}
	}

}

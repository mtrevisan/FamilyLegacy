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
package io.github.mtrevisan.familylegacy.sources;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * The sources and the individuals and events they document, as a bipartite graph: on one side the sources, on the other the individuals
 * and the events, an edge for every source that is cited for one of them. It answers which sources support which people, which sources are
 * <em>load-bearing</em> (the only support of some individual or event: if it were doubted, that conclusion would have nothing left) and
 * which are <em>isolated</em> (cited for nobody), and which individuals and events have no supporting source at all.
 * <p>
 * The edges are read as the {@link SourceWorkspace} reads them (a citation on the individual, on an attribute, on a relationship, on an
 * event or on a participation), so the two views agree. It is read from the model and never changes it; the records hidden by the privacy
 * policy are left out.
 *
 * @param sources	The visible sources, with how they are used, by title.
 * @param subjects	The visible individuals and events, with how well they are documented, individuals first.
 * @param links	Every edge of the graph.
 */
public record SourceSupportGraph(List<SourceEntry> sources, List<SubjectEntry> subjects, List<Link> links){

	/** What a source is for the graph. */
	public enum SourceStatus{
		/** No individual or event is documented by it. */
		ISOLATED,
		/** The only supporting source of at least one individual or event. */
		LOAD_BEARING,
		/** Documents some, but none of them depends on it alone. */
		SHARED
	}

	/** How well an individual or an event is documented. */
	public enum SubjectStatus{
		/** No source supports it (none, or only sources that contradict it). */
		UNSUPPORTED,
		/** Exactly one source supports it. */
		SINGLE_SOURCE,
		/** Two or more sources support it. */
		CORROBORATED
	}

	/**
	 * An edge: the source is cited for the individual or the event.
	 *
	 * @param source	The source.
	 * @param subject	The individual or the event.
	 * @param supports	The citations that support.
	 * @param contradicts	The citations that contradict.
	 */
	public record Link(FLEFRecord source, FLEFRecord subject, int supports, int contradicts){}

	/**
	 * @param source	The source.
	 * @param individuals	The individuals it documents.
	 * @param events	The events it documents.
	 * @param soleSupport	How many individuals and events have it as their only supporting source.
	 * @param contradicts	How many individuals and events it is cited against.
	 * @param status	The status.
	 */
	public record SourceEntry(FLEFRecord source, int individuals, int events, int soleSupport, int contradicts, SourceStatus status){}

	/**
	 * @param subject	The individual or the event.
	 * @param supporting	The number of sources that support it.
	 * @param contradicting	The number of sources that contradict it.
	 * @param status	The status.
	 */
	public record SubjectEntry(FLEFRecord subject, int supporting, int contradicting, SubjectStatus status){

		/** @return	Whether it is an event (an individual otherwise). */
		public boolean isEvent(){
			return EventReader.isOfType(subject);
		}

	}


	/**
	 * Builds the graph.
	 *
	 * @param model	The model.
	 * @return	The graph.
	 */
	public static SourceSupportGraph of(final FLEFModel model){
		final Map<String, FLEFRecord> sourcesById = new LinkedHashMap<>();
		for(final FLEFRecord source : SourceHelper.listAllSources(model))
			sourcesById.put(source.getId(), source);

		final Map<String, FLEFRecord> subjectsById = new LinkedHashMap<>();
		for(final FLEFRecord individual : PrivacyService.visible(model, model.getRecordsByType(IndividualReader.TYPE)))
			subjectsById.put(individual.getId(), individual);
		for(final FLEFRecord event : PrivacyService.visible(model, model.getRecordsByType(EventReader.TYPE)))
			subjectsById.put(event.getId(), event);

		final Map<String, List<String>> participantsOfEvent = SourceWorkspace.participantsOfEvents(model);
		//source id -> subject id -> {supporting citations, contradicting citations}
		final Map<String, Map<String, int[]>> edges = new LinkedHashMap<>();
		for(final String type : SourceHelper.allSourceCitingTypes()){
			//the sources that a source is derived from are not citations of it
			if(SourceReader.TYPE.equals(type))
				continue;

			for(final FLEFRecord owner : PrivacyService.visible(model, model.getRecordsByType(type)))
				for(final FLEFRecord citation : owner.getChildren()){
					if(!SourceReader.isOfType(citation))
						continue;

					final String sourceId = SourceHelper.extractReferencedId(citation);
					if(sourceId == null || !sourcesById.containsKey(sourceId))
						continue;

					final String stance = FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_STANCE);
					final int slot = (SourceCitationReader.STANCE_CONTRADICTS.equals(stance)? 1: 0);
					final Map<String, int[]> subjectsOfSource = edges.computeIfAbsent(sourceId, k -> new LinkedHashMap<>());
					for(final FLEFRecord subject : subjectsOf(model, owner, participantsOfEvent))
						if(subjectsById.containsKey(subject.getId()))
							subjectsOfSource.computeIfAbsent(subject.getId(), k -> new int[2])[slot] ++;
				}
		}

		final List<Link> links = new ArrayList<>();
		//subject id -> {supporting sources, contradicting sources}
		final Map<String, int[]> counts = new LinkedHashMap<>();
		for(final Map.Entry<String, Map<String, int[]>> edge : edges.entrySet())
			for(final Map.Entry<String, int[]> subject : edge.getValue().entrySet()){
				links.add(new Link(sourcesById.get(edge.getKey()), subjectsById.get(subject.getKey()), subject.getValue()[0],
					subject.getValue()[1]));
				final int[] count = counts.computeIfAbsent(subject.getKey(), k -> new int[2]);
				if(subject.getValue()[0] > 0)
					count[0] ++;
				if(subject.getValue()[1] > 0)
					count[1] ++;
			}

		final List<SubjectEntry> subjects = new ArrayList<>(subjectsById.size());
		for(final FLEFRecord subject : subjectsById.values()){
			final int[] count = counts.getOrDefault(subject.getId(), new int[2]);
			final SubjectStatus status = (count[0] == 0? SubjectStatus.UNSUPPORTED
				: count[0] == 1? SubjectStatus.SINGLE_SOURCE: SubjectStatus.CORROBORATED);
			subjects.add(new SubjectEntry(subject, count[0], count[1], status));
		}
		//individuals first, the order of the file inside each group (the sort is stable)
		subjects.sort(Comparator.comparing(SubjectEntry::isEvent));

		final List<SourceEntry> sources = new ArrayList<>(sourcesById.size());
		for(final FLEFRecord source : sourcesById.values()){
			int individuals = 0;
			int events = 0;
			int sole = 0;
			int contradicts = 0;
			for(final Map.Entry<String, int[]> subject : edges.getOrDefault(source.getId(), Map.of()).entrySet()){
				if(EventReader.isOfType(subjectsById.get(subject.getKey())))
					events ++;
				else
					individuals ++;
				if(subject.getValue()[0] > 0 && counts.get(subject.getKey())[0] == 1)
					sole ++;
				if(subject.getValue()[1] > 0)
					contradicts ++;
			}
			final SourceStatus status = (individuals + events == 0? SourceStatus.ISOLATED
				: sole > 0? SourceStatus.LOAD_BEARING: SourceStatus.SHARED);
			sources.add(new SourceEntry(source, individuals, events, sole, contradicts, status));
		}
		sources.sort(Comparator.comparing((SourceEntry entry) -> SourceHelper.sourceTitle(entry.source()), String.CASE_INSENSITIVE_ORDER)
			.thenComparing(entry -> entry.source().getId()));

		return new SourceSupportGraph(List.copyOf(sources), List.copyOf(subjects), List.copyOf(links));
	}

	/** The individuals and the events an assertion is about. */
	private static List<FLEFRecord> subjectsOf(final FLEFModel model, final FLEFRecord owner,
			final Map<String, List<String>> participantsOfEvent){
		final Map<String, FLEFRecord> subjects = new LinkedHashMap<>();
		for(final FLEFRecord individual : SourceWorkspace.individualsOf(model, owner, participantsOfEvent))
			subjects.putIfAbsent(individual.getId(), individual);
		FLEFRecord event = null;
		if(EventReader.isOfType(owner))
			event = owner;
		else if(EventParticipationReader.isOfType(owner))
			event = model.getRecordById(FLEFRecordHelper.getChildValue(owner, EventParticipationReader.TAG_EVENT));
		if(EventReader.isOfType(event))
			subjects.putIfAbsent(event.getId(), event);
		return new ArrayList<>(subjects.values());
	}


	/**
	 * @param sourceId	The identifier of the source.
	 * @return	The edges of the source, individuals first.
	 */
	public List<Link> linksOfSource(final String sourceId){
		return links.stream()
			.filter(link -> link.source().getId().equals(sourceId))
			.sorted(Comparator.comparing((Link link) -> EventReader.isOfType(link.subject())))
			.toList();
	}

	/**
	 * @param subjectId	The identifier of the individual or the event.
	 * @return	The edges of the subject, by source title.
	 */
	public List<Link> linksOfSubject(final String subjectId){
		return links.stream()
			.filter(link -> link.subject().getId().equals(subjectId))
			.sorted(Comparator.comparing((Link link) -> SourceHelper.sourceTitle(link.source()), String.CASE_INSENSITIVE_ORDER))
			.toList();
	}

}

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
package io.github.mtrevisan.familylegacy.social;

import io.github.mtrevisan.familylegacy.consanguinity.KinshipCalculator;
import io.github.mtrevisan.familylegacy.consanguinity.KinshipResult;
import io.github.mtrevisan.familylegacy.dossier.DossierFormatting;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


/**
 * Answers "why are these two individuals connected?": what the records say that the two have in common, for any two individuals (not only
 * for the ones of a FAN table).
 * <p>
 * <ul>
 *   <li><b>Kinship</b>: how the first is related by blood to the second (through the most recent common ancestor), and the relationships
 *   that join them directly (spouse, parent and child, associate, ...).</li>
 *   <li><b>Events</b>: the events both take part in, with the role of each.</li>
 *   <li><b>Groups</b>: the groups both belong to.</li>
 *   <li><b>Places</b>: the places where both have an event, even at different times.</li>
 *   <li><b>Sources</b>: the sources cited by the records of both (the individual and the events it takes part in).</li>
 * </ul>
 * The records the privacy policy hides are not read. Nothing is written to the model.
 * </p>
 */
public final class FanConnectionService{

	private final FLEFModel model;
	private final DossierFormatting formatting;


	public FanConnectionService(final FLEFModel model){
		this.model = model;
		this.formatting = new DossierFormatting(model);
	}


	/**
	 * Tells why two individuals are connected. The model is read as it is now: nothing is kept between two calls.
	 *
	 * @param firstId	the identifier of the first individual
	 * @param secondId	the identifier of the second individual
	 * @return	what the two have in common, empty if an individual is unknown, hidden, or the same as the other
	 */
	public FanConnection explain(final String firstId, final String secondId){
		if(!isVisibleIndividual(firstId) || !isVisibleIndividual(secondId) || firstId.equals(secondId))
			return new FanConnection(firstId, nameOf(firstId), secondId, nameOf(secondId), null, List.of(), List.of(), List.of(), List.of(),
				List.of());

		final Map<String, String> firstEvents = new LinkedHashMap<>();
		final Map<String, String> secondEvents = new LinkedHashMap<>();
		for(final FLEFRecord participation : PrivacyService.visible(model, model.getRecordsByType(EventParticipationReader.TYPE))){
			final String personId = EventParticipationReader.extractParticipantRef(participation,
				EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL);
			final String eventId = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_EVENT);
			if(personId == null || eventId == null)
				continue;

			final String role = StringUtils.defaultString(FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE))
				.trim()
				.toLowerCase(Locale.ROOT);
			if(personId.equals(firstId))
				firstEvents.putIfAbsent(eventId, role);
			else if(personId.equals(secondId))
				secondEvents.putIfAbsent(eventId, role);
		}

		return new FanConnection(firstId, nameOf(firstId), secondId, nameOf(secondId), kinshipOf(firstId, secondId),
			relationshipTypes(firstId, secondId), sharedEvents(firstEvents, secondEvents), sharedGroups(firstId, secondId),
			sharedPlaces(firstEvents.keySet(), secondEvents.keySet()), sharedSources(firstId, firstEvents.keySet(), secondId,
			secondEvents.keySet()));
	}


	private String kinshipOf(final String firstId, final String secondId){
		final KinshipResult result = KinshipCalculator.forModel(model)
			.calculate(firstId, secondId);
		return (result.mrca() != null || result.directLine()? result.relationshipDescription(): null);
	}

	private List<String> relationshipTypes(final String firstId, final String secondId){
		final Set<String> types = new TreeSet<>();
		for(final FLEFRecord relationship : PrivacyService.visible(model, model.getRecordsByType(RelationshipReader.TYPE))){
			final String subjectId = individualOf(relationship, RelationshipReader.TAG_SUBJECT);
			final String targetId = individualOf(relationship, RelationshipReader.TAG_TARGET);
			final String type = RelationshipReader.extractType(relationship);
			if(type != null && subjectId != null && targetId != null
					&& ((subjectId.equals(firstId) && targetId.equals(secondId)) || (subjectId.equals(secondId) && targetId.equals(firstId))))
				types.add(type);
		}
		return new ArrayList<>(types);
	}

	private List<FanConnection.SharedEvent> sharedEvents(final Map<String, String> firstEvents, final Map<String, String> secondEvents){
		final Map<String, Long> dates = new HashMap<>();
		final List<FanConnection.SharedEvent> events = new ArrayList<>();
		for(final Map.Entry<String, String> entry : firstEvents.entrySet())
			if(secondEvents.containsKey(entry.getKey())){
				events.add(new FanConnection.SharedEvent(entry.getKey(), entry.getValue(), secondEvents.get(entry.getKey())));
				dates.put(entry.getKey(), jdnOf(entry.getKey()));
			}
		events.sort(Comparator.comparing((FanConnection.SharedEvent event) -> dates.get(event.eventId()),
				Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(FanConnection.SharedEvent::eventId));
		return events;
	}

	private List<String> sharedGroups(final String firstId, final String secondId){
		final Set<String> first = groupsOf(firstId);
		final Set<String> second = groupsOf(secondId);
		first.retainAll(second);
		return new ArrayList<>(first);
	}

	private Set<String> groupsOf(final String individualId){
		final Set<String> groups = new TreeSet<>();
		for(final FLEFRecord relationship : PrivacyService.visible(model, model.getRecordsByType(RelationshipReader.TYPE))){
			if(!RelationshipReader.ENUM_TYPE_GROUP_MEMBER.equalsIgnoreCase(RelationshipReader.extractType(relationship))
					|| !individualId.equals(individualOf(relationship, RelationshipReader.TAG_SUBJECT)))
				continue;

			final String groupId = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET + "." + GroupReader.TYPE);
			if(groupId != null)
				groups.add(groupId);
		}
		return groups;
	}

	private List<String> sharedPlaces(final Set<String> firstEventIds, final Set<String> secondEventIds){
		final Set<String> first = placesOf(firstEventIds);
		first.retainAll(placesOf(secondEventIds));
		return new ArrayList<>(first);
	}

	private Set<String> placesOf(final Set<String> eventIds){
		final Set<String> places = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		for(final String eventId : eventIds){
			final FLEFRecord event = model.getRecordById(eventId);
			final String place = (event != null? formatting.resolvePlaceName(event): null);
			if(StringUtils.isNotEmpty(place))
				places.add(place);
		}
		return places;
	}

	private List<String> sharedSources(final String firstId, final Set<String> firstEventIds, final String secondId,
			final Set<String> secondEventIds){
		final Set<String> first = sourcesOf(firstId, firstEventIds);
		first.retainAll(sourcesOf(secondId, secondEventIds));
		return new ArrayList<>(first);
	}

	private Set<String> sourcesOf(final String individualId, final Set<String> eventIds){
		final Set<String> sources = new TreeSet<>();
		collectSources(model.getRecordById(individualId), sources);
		for(final String eventId : eventIds)
			collectSources(model.getRecordById(eventId), sources);
		return sources;
	}

	private void collectSources(final FLEFRecord record, final Set<String> sources){
		if(record == null)
			return;

		for(final FLEFRecord child : record.getChildren()){
			if(SourceCitationReader.TAG_SOURCE.equalsIgnoreCase(child.getTag())){
				final String sourceId = sourceIdOf(child);
				if(sourceId != null && model.hasRecord(sourceId))
					sources.add(sourceId);
			}
			collectSources(child, sources);
		}
	}

	/** @return the identifier of the source a citation points to */
	private static String sourceIdOf(final FLEFRecord citation){
		final String direct = FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_SOURCE);
		if(direct != null)
			return direct;

		final FLEFRecord inner = FLEFRecordHelper.findChild(citation, SourceReader.TYPE);
		if(inner == null)
			return null;
		return (inner.getTheOnlyChild() != null? inner.getTheOnlyChild().getValue(): inner.getValue());
	}

	private Long jdnOf(final String eventId){
		final FLEFRecord event = model.getRecordById(eventId);
		final FLEFRecord dateStruct = (event != null? FLEFRecordHelper.findChild(event, EventReader.TAG_DATE): null);
		final TemporalSpan span = (dateStruct != null? DateNormalizer.normalize(dateStruct): null);
		if(span == null)
			return null;

		final NormalizedDate date = (span.start() != null? span.start(): span.end());
		return (date != null? date.jdn(): null);
	}

	private static String individualOf(final FLEFRecord relationship, final String tag){
		final FLEFRecord field = FLEFRecordHelper.findChild(relationship, tag);
		final FLEFRecord ref = (field != null? field.getTheOnlyChild(): null);
		return (ref != null && RelationshipReader.TAG_INDIVIDUAL.equalsIgnoreCase(ref.getTag())? ref.getValue(): null);
	}

	private boolean isVisibleIndividual(final String id){
		final FLEFRecord record = (id != null? model.getRecordById(id): null);
		return (IndividualReader.isOfType(record) && !PrivacyService.isHidden(model, record));
	}

	private String nameOf(final String individualId){
		final FLEFRecord record = (individualId != null? model.getRecordById(individualId): null);
		if(record == null)
			return StringUtils.defaultString(individualId);

		final String name = IndividualReader.displayText(record);
		return (StringUtils.isNotBlank(name)? name: individualId);
	}

}

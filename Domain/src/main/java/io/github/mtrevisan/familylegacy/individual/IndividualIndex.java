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
package io.github.mtrevisan.familylegacy.individual;

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.events.EventTimeline;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


/**
 * What is known of each individual, gathered once: the names, the sex, the events with the days they can be, the attributes, the parents,
 * the partners and the children. It is the shared reading of the file for whoever has to ask questions to all the individuals (the
 * structured search first), instead of each one walking the events and the relationships again for every individual.
 * <p>
 * The index of a model is made once and kept until the model changes (see {@link FLEFModel#derived}); it does not look at the privacy of
 * the records (the one that uses it does), and it does not hold the tags of the records, that are not in the file but change on their own
 * ({@link FLEFModel#tags()}).
 */
public final class IndividualIndex{

	/**
	 * An event the individual takes part in as the main person (or with no role stated).
	 *
	 * @param type	The type of the event, in lower case ({@code birth}, {@code marriage}, ...), empty if it has none.
	 * @param range	The days its date can be, {@code null} if it has no usable date.
	 * @param place	The name of its place (or the text written as the place), {@code null} if it has none.
	 * @param hasSource	Whether the event cites a source.
	 * @param event	The event.
	 */
	public record EventFact(String type, EventTimeline.DayRange range, String place, boolean hasSource, FLEFRecord event){}

	/**
	 * @param type	The type of the attribute, in lower case ({@code occupation}, ...).
	 * @param value	Its value, empty if it has none.
	 */
	public record AttributeFact(String type, String value){}

	/**
	 * What is known of an individual.
	 *
	 * @param record	The individual.
	 * @param name	All its names, one after the other, without accents and in lower case (for the search).
	 * @param sex	Its sex.
	 * @param events	Its events, in the order of the file.
	 * @param attributes	Its attributes (without the sex), in the order of the file.
	 * @param parents	The identifiers of its parents, in the order of the file.
	 * @param fathers	The ones of them that are male.
	 * @param mothers	The ones of them that are female.
	 * @param partners	The identifiers of its partners (spouses and the like), in the order of the file.
	 * @param children	The identifiers of its children, in the order of the file.
	 * @param hasNote	Whether it has a note.
	 * @param hasSource	Whether it cites a source.
	 */
	public record Entry(FLEFRecord record, String name, SexType sex, List<EventFact> events, List<AttributeFact> attributes,
			List<String> parents, List<String> fathers, List<String> mothers, List<String> partners, List<String> children,
			boolean hasNote, boolean hasSource){

		/** @return	The identifier of the individual. */
		public String id(){
			return record.getId();
		}

		/** @return	Its occupations, in the order of the file, without the empty ones and the repeated ones. */
		public List<String> occupations(){
			final List<String> occupations = new ArrayList<>(1);
			for(final AttributeFact attribute : attributes)
				if(IndividualAttributeReader.ENUM_TYPE_OCCUPATION.equals(attribute.type()) && StringUtils.isNotBlank(attribute.value())){
					final String value = attribute.value()
						.strip();
					if(!occupations.contains(value))
						occupations.add(value);
				}
			return occupations;
		}

		/** @return	Its events of a type (any case; {@code null} for all of them). */
		public List<EventFact> eventsOf(final String type){
			if(type == null)
				return events;

			final String key = type.toLowerCase(Locale.ROOT);
			return events.stream()
				.filter(event -> key.equals(event.type()))
				.toList();
		}

	}


	private static final Object KEY = new Object();
	private static final String TAG_NOTE = "note";
	private static final String TAG_SOURCE = "source";


	private final Map<String, Entry> entries;


	private IndividualIndex(final Map<String, Entry> entries){
		this.entries = entries;
	}


	/**
	 * @param model	The model.
	 * @return	The index of the model.
	 */
	public static IndividualIndex of(final FLEFModel model){
		return model.derived(KEY, () -> build(model));
	}


	/** @return	What is known of the individual, {@code null} if the file has no such individual. */
	public Entry get(final String individualId){
		return entries.get(individualId);
	}

	/** @return	Everything that is known, one entry for each individual, in the order of the file. */
	public List<Entry> all(){
		return List.copyOf(entries.values());
	}


	private static IndividualIndex build(final FLEFModel model){
		final Map<String, List<EventFact>> eventsByIndividual = eventsByIndividual(model);
		final Map<String, List<AttributeFact>> attributesByIndividual = attributesByIndividual(model);
		final Relatives relatives = relatives(model);

		final Map<String, Entry> entries = new LinkedHashMap<>();
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE)){
			final String id = individual.getId();
			if(id == null)
				continue;

			final List<String> parents = relatives.parents.getOrDefault(id, List.of());
			final List<EventFact> events = eventsByIndividual.getOrDefault(id, List.of());
			entries.put(id, new Entry(individual, nameKey(individual), PreferredSex.of(individual, model), events,
				attributesByIndividual.getOrDefault(id, List.of()), parents, ofSex(parents, SexType.MALE, model),
				ofSex(parents, SexType.FEMALE, model), relatives.partners.getOrDefault(id, List.of()),
				relatives.children.getOrDefault(id, List.of()), individual.countChildrenWithTag(TAG_NOTE) > 0,
				individual.countChildrenWithTag(TAG_SOURCE) > 0 || events.stream().anyMatch(EventFact::hasSource)));
		}
		return new IndividualIndex(entries);
	}

	private static String nameKey(final FLEFRecord individual){
		final String names = StringUtils.join(IndividualReader.extractSearchableNames(individual), StringUtils.SPACE);
		return StringUtils.stripAccents(names)
			.toLowerCase(Locale.ROOT);
	}

	private static List<String> ofSex(final List<String> ids, final SexType sex, final FLEFModel model){
		final List<String> result = new ArrayList<>(ids.size());
		for(final String id : ids)
			if(PreferredSex.of(model.getRecordById(id), model) == sex)
				result.add(id);
		return result;
	}

	private static Map<String, List<EventFact>> eventsByIndividual(final FLEFModel model){
		final Map<String, List<EventFact>> events = new HashMap<>();
		for(final FLEFRecord participation : model.getRecordsByType(EventParticipationReader.TYPE)){
			final EventHelper.Participation p = EventHelper.toParticipation(participation);
			if(p.participantId() == null || !EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL.equalsIgnoreCase(p.participantType()))
				continue;
			//a witness or a midwife is in the event, but the event is not theirs
			if(StringUtils.isNotBlank(p.role()) && !EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(p.role()))
				continue;

			final FLEFRecord event = (p.eventId() != null? model.getRecordById(p.eventId()): null);
			if(event == null)
				continue;

			final String type = StringUtils.defaultString(EventReader.extractType(event))
				.toLowerCase(Locale.ROOT);
			events.computeIfAbsent(p.participantId(), k -> new ArrayList<>())
				.add(new EventFact(type, EventTimeline.dayRange(event), PlaceCitationReader.extractPlace(event, model),
					event.countChildrenWithTag(TAG_SOURCE) > 0, event));
		}
		return events;
	}

	private static Map<String, List<AttributeFact>> attributesByIndividual(final FLEFModel model){
		final Map<String, List<AttributeFact>> attributes = new HashMap<>();
		for(final FLEFRecord attribute : model.getRecordsByType(IndividualAttributeReader.TYPE)){
			final String individualId = IndividualAttributeReader.extractIndividualId(attribute);
			final String type = StringUtils.defaultString(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_TYPE))
				.toLowerCase(Locale.ROOT);
			if(individualId == null || IndividualAttributeReader.ENUM_TYPE_SEX.equals(type))
				continue;

			attributes.computeIfAbsent(individualId, k -> new ArrayList<>())
				.add(new AttributeFact(type, StringUtils.defaultString(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_VALUE))));
		}
		return attributes;
	}

	private record Relatives(Map<String, List<String>> parents, Map<String, List<String>> partners, Map<String, List<String>> children){}

	private static Relatives relatives(final FLEFModel model){
		final Map<String, List<String>> parents = new HashMap<>();
		final Map<String, List<String>> partners = new HashMap<>();
		final Map<String, List<String>> children = new HashMap<>();
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			final String subjectId = relationship.extractReferencedId(RelationshipReader.TAG_SUBJECT, IndividualReader.TYPE);
			final String targetId = relationship.extractReferencedId(RelationshipReader.TAG_TARGET, IndividualReader.TYPE);
			final String type = RelationshipReader.extractType(relationship);
			if(subjectId == null || targetId == null || subjectId.equals(targetId) || type == null)
				continue;

			final String lowerType = type.toLowerCase(Locale.ROOT);
			if(RelationshipReader.isTypeChild(lowerType)){
				//the subject is the child of the target
				addDistinct(parents, subjectId, targetId);
				addDistinct(children, targetId, subjectId);
			}
			else if(RelationshipReader.isTypePartner(lowerType)){
				addDistinct(partners, subjectId, targetId);
				addDistinct(partners, targetId, subjectId);
			}
		}
		return new Relatives(parents, partners, children);
	}

	private static void addDistinct(final Map<String, List<String>> map, final String key, final String value){
		final List<String> list = map.computeIfAbsent(key, k -> new ArrayList<>());
		if(!list.contains(value))
			list.add(value);
	}

}

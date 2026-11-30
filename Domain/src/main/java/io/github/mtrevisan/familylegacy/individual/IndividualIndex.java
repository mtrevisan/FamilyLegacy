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
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * What a file says about each individual, read once: the events they take part in (as principal, or in any role), the attributes, and the
 * parents, the spouses and the children given by the relationships. It is for whoever needs to look at many individuals (a search, a
 * context for an AI): asking the model for each one would scan all the records each time.
 * <p>
 * It is a snapshot (a change of the file is not seen), reads the model and never changes it, and does not look at the privacy of
 * anything.
 * </p>
 */
public final class IndividualIndex{

	private static final Set<String> CHILD_TYPES = Set.of(RelationshipReader.ENUM_TYPE_CHILD, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD,
		RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD, RelationshipReader.ENUM_TYPE_FOSTER_CHILD, RelationshipReader.ENUM_TYPE_GUARDED_CHILD);
	private static final Set<String> SPOUSE_TYPES = Set.of(RelationshipReader.ENUM_TYPE_SPOUSE, RelationshipReader.ENUM_TYPE_CIVIL_SPOUSE,
		RelationshipReader.ENUM_TYPE_RELIGIOUS_SPOUSE, RelationshipReader.ENUM_TYPE_CUSTOMARY_SPOUSE);


	private final Map<String, FLEFRecord> individuals = new LinkedHashMap<>();
	private final Map<String, List<FLEFRecord>> principalEvents = new HashMap<>();
	private final Map<String, List<FLEFRecord>> allEvents = new HashMap<>();
	private final Map<String, List<EventHelper.Participation>> participations = new HashMap<>();
	private final Map<String, List<FLEFRecord>> attributes = new HashMap<>();
	private final Map<String, Set<String>> parents = new HashMap<>();
	private final Map<String, Set<String>> children = new HashMap<>();
	private final Map<String, Set<String>> spouses = new HashMap<>();


	public IndividualIndex(final FLEFModel model){
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE))
			individuals.put(individual.getId(), individual);
		indexEvents(model);
		indexAttributes(model);
		indexRelationships(model);
	}


	/** @return	The individuals of the file, by identifier, in the order of the file. */
	public Map<String, FLEFRecord> individuals(){
		return individuals;
	}

	/** @return	The events of which the individual is a principal, in the order of the file. */
	public List<FLEFRecord> principalEvents(final String individualId){
		return principalEvents.getOrDefault(individualId, List.of());
	}

	/** @return	The events the individual takes part in, in any role (a witness, a godparent...), in the order of the file. */
	public List<FLEFRecord> events(final String individualId){
		return allEvents.getOrDefault(individualId, List.of());
	}

	/** @return	Who takes part in the event, and how (individuals, groups and places). */
	public List<EventHelper.Participation> participations(final String eventId){
		return participations.getOrDefault(eventId, List.of());
	}

	/** @return	The attribute records of the individual (the sex too), in the order of the file. */
	public List<FLEFRecord> attributes(final String individualId){
		return attributes.getOrDefault(individualId, List.of());
	}

	/** @return	The identifiers of the parents (biological, adoptive, foster, guardians). */
	public Set<String> parents(final String individualId){
		return parents.getOrDefault(individualId, Set.of());
	}

	/** @return	The identifiers of the children (biological, adoptive, foster, wards). */
	public Set<String> children(final String individualId){
		return children.getOrDefault(individualId, Set.of());
	}

	/** @return	The identifiers of the spouses (any kind of marriage). */
	public Set<String> spouses(final String individualId){
		return spouses.getOrDefault(individualId, Set.of());
	}


	private void indexEvents(final FLEFModel model){
		final Map<String, FLEFRecord> events = model.getEventsById();
		for(final FLEFRecord participation : model.getRecordsByType(EventParticipationReader.TYPE)){
			final EventHelper.Participation p = EventHelper.toParticipation(participation);
			final FLEFRecord event = (p.eventId() != null? events.get(p.eventId()): null);
			if(event == null || p.participantId() == null)
				continue;

			participations.computeIfAbsent(p.eventId(), k -> new ArrayList<>(2))
				.add(p);
			if(!IndividualReader.TYPE.equalsIgnoreCase(p.participantType()))
				continue;

			final List<FLEFRecord> all = allEvents.computeIfAbsent(p.participantId(), k -> new ArrayList<>(3));
			if(!all.contains(event))
				all.add(event);
			if(EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(p.role())){
				final List<FLEFRecord> principal = principalEvents.computeIfAbsent(p.participantId(), k -> new ArrayList<>(3));
				if(!principal.contains(event))
					principal.add(event);
			}
		}
	}

	private void indexAttributes(final FLEFModel model){
		for(final FLEFRecord attribute : model.getRecordsByType(IndividualAttributeReader.TYPE)){
			final String individualId = FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_INDIVIDUAL);
			if(individualId != null)
				attributes.computeIfAbsent(individualId, k -> new ArrayList<>(3))
					.add(attribute);
		}
	}

	private void indexRelationships(final FLEFModel model){
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			final String subject = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL);
			final String target = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_INDIVIDUAL);
			final String type = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TYPE);
			if(subject == null || target == null || type == null)
				continue;

			final String kind = type.toLowerCase(Locale.ROOT);
			if(CHILD_TYPES.contains(kind)){
				//the subject is the child, the target the parent
				parents.computeIfAbsent(subject, k -> new LinkedHashSet<>())
					.add(target);
				children.computeIfAbsent(target, k -> new LinkedHashSet<>())
					.add(subject);
			}
			else if(SPOUSE_TYPES.contains(kind)){
				spouses.computeIfAbsent(subject, k -> new LinkedHashSet<>())
					.add(target);
				spouses.computeIfAbsent(target, k -> new LinkedHashSet<>())
					.add(subject);
			}
		}
	}

}

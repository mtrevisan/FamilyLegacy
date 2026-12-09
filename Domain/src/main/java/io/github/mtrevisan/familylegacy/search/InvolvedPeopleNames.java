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
package io.github.mtrevisan.familylegacy.search;

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * The names of the individuals a record is about, so that the record is found by any name of those individuals and not only by the one its
 * text shows: an event by the names of the participants, a participation by the participant, a relationship by the two individuals it links.
 * <p>
 * Every name of every individual is included (a person can have many). The individuals hidden by the privacy policy are not, so that they
 * cannot be found through their records.
 * <p>
 * The participations are indexed once, when the object is created, so it is meant to be created once and used for many records.
 */
public final class InvolvedPeopleNames{

	private final FLEFModel model;
	private final Map<String, List<EventHelper.Participation>> participationsByEvent;


	public InvolvedPeopleNames(final FLEFModel model){
		this.model = model;
		participationsByEvent = EventHelper.participationsByEvent(model);
	}


	/** @return	Whether the type of record is one this class gives names for. */
	public static boolean appliesTo(final String recordType){
		return (EventReader.TYPE.equals(recordType) || EventParticipationReader.TYPE.equals(recordType)
			|| RelationshipReader.TYPE.equals(recordType));
	}

	/**
	 * @param record	An event, a participation or a relationship.
	 * @return	All the names of the visible individuals the record is about; empty if there are none.
	 */
	public List<String> names(final FLEFRecord record){
		if(record == null)
			return List.of();

		final Set<String> ids = new LinkedHashSet<>();
		switch(record.getTag().toUpperCase(java.util.Locale.ROOT)){
			case EventReader.TYPE -> {
				for(final EventHelper.Participation participation : participationsByEvent.getOrDefault(record.getId(), List.of()))
					addParticipant(ids, participation);
			}
			case EventParticipationReader.TYPE -> addParticipant(ids, EventHelper.toParticipation(record));
			case RelationshipReader.TYPE -> {
				ids.add(record.extractReferencedId(RelationshipReader.TAG_SUBJECT, IndividualReader.TYPE));
				ids.add(record.extractReferencedId(RelationshipReader.TAG_TARGET, IndividualReader.TYPE));
			}
			default -> {
				//(no individual to name)
			}
		}

		final List<String> names = new ArrayList<>();
		for(final String id : ids){
			final FLEFRecord individual = (id != null? model.getRecordById(id): null);
			if(individual != null && PrivacyService.isVisible(model, individual))
				names.addAll(IndividualReader.extractSearchableNames(individual));
		}
		return names;
	}


	private static void addParticipant(final Set<String> ids, final EventHelper.Participation participation){
		if(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL.equalsIgnoreCase(participation.participantType()))
			ids.add(participation.participantId());
	}

}

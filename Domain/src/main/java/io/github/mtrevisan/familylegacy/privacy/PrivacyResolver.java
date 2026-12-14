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
package io.github.mtrevisan.familylegacy.privacy;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.CropReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PrivacyReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.temporal.JulianFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Computes the <em>effective</em> privacy level of the records of a model, as defined by the FLEF protocol.
 * <p>
 * The effective level of a record is the most restrictive of:
 * <ul>
 *   <li>its own {@code privacy} block, unless the {@code expires} date has passed;</li>
 *   <li>the effective level of every individual or group it references (for an event, of the participants of the
 *       participations that reference it; for a media, of the individuals and groups that use it as preferred image);</li>
 * </ul>
 * and, when no {@code privacy} block applies, it is public, except:
 * <ul>
 *   <li>an individual that may be living is {@link PrivacyLevel#RESTRICTED}: an individual may be living unless it is the
 *       principal of a death event, or the principal of a birth event dated more than 110 years before the evaluation date
 *       (an unknown date, or one that cannot be converted, does not exclude that the individual is living);</li>
 *   <li>an individual attribute of type {@code national_id} is {@link PrivacyLevel#CONFIDENTIAL}.</li>
 * </ul>
 * An individual or a group does not inherit from the other individuals and groups it mentions, to avoid cycles.
 * <p>
 * The resolver is a snapshot: it indexes the model on first use and caches the results, so it must be discarded when the
 * model changes (see {@link PrivacyService}).
 */
public final class PrivacyResolver{

	/** Where the effective level of a record comes from. */
	public enum Origin{
		/** No restriction applies. */
		NONE,
		/** The record declares it in its own {@code privacy} block. */
		DECLARED,
		/** The record references an individual or a group that is restricted. */
		INHERITED,
		/** The individual may be living. */
		LIVING_PERSON,
		/** The record is a national identification number. */
		NATIONAL_ID
	}


	/**
	 * The effective privacy of a record.
	 *
	 * @param level	The effective level.
	 * @param origin	Where the level comes from.
	 * @param reason	The reason of the restriction, if any.
	 * @param expires	The date the restriction expires, as written in the record, if any.
	 */
	public record Effective(PrivacyLevel level, Origin origin, String reason, String expires){

		static final Effective PUBLIC = new Effective(PrivacyLevel.PUBLIC, Origin.NONE, null, null);


		public boolean isRestricted(){
			return (level != PrivacyLevel.PUBLIC);
		}

	}


	private static final int LIVING_YEARS = 110;
	private static final String TAG_PRIVACY = EventReader.TAG_PRIVACY;
	private static final String TAG_DATE = EventReader.TAG_DATE;
	private static final String ROLE_PRINCIPAL = EventParticipationReader.ENUM_ROLE_PRINCIPAL;
	private static final String TYPE_NATIONAL_ID = IndividualAttributeReader.ENUM_TYPE_NATIONAL_ID;


	private final FLEFModel model;
	private final LocalDate evaluationDate;

	private final Map<String, Effective> cache = new HashMap<>();
	private final Set<String> inProgress = new HashSet<>();
	/** The records in progress whose provisional value was skipped by the computation under way: what depends on them is not final. */
	private Set<String> skipped = new HashSet<>();

	private boolean indexed;
	/** Event id -> ids of the individuals and groups that participate in it. */
	private final Map<String, List<String>> participantsByEvent = new HashMap<>();
	/** Media id -> ids of the individuals and groups that use it as preferred image or cite it (an event cites it for its participants). */
	private final Map<String, List<String>> ownersByMedia = new HashMap<>();
	/** Event id -> ids of the individuals that are principals of it. */
	private final Map<String, List<String>> principalsByEvent = new HashMap<>();
	/** Individual id -> ids of the events in which it is a principal (the dates are looked at when the individual is, not for everybody). */
	private final Map<String, List<String>> principalEventsByIndividual = new HashMap<>();
	/** Individuals whose events were looked at: whether they are certainly not living. */
	private final Map<String, Boolean> notLiving = new HashMap<>();


	public PrivacyResolver(final FLEFModel model){
		this(model, LocalDate.now());
	}

	public PrivacyResolver(final FLEFModel model, final LocalDate evaluationDate){
		this.model = model;
		this.evaluationDate = evaluationDate;
	}


	/** The effective privacy level of the record; {@link PrivacyLevel#PUBLIC} for a {@code null} record. */
	public PrivacyLevel effectiveLevel(final FLEFRecord record){
		return describe(record).level();
	}

	/**
	 * The effective level of a structure nested in a record, at any depth (for example a source citation of a name of an individual,
	 * which may carry its own {@code privacy} block): the most restrictive of
	 * <ul>
	 *   <li>the effective level of the record;</li>
	 *   <li>the {@code privacy} block of every structure that contains the structure, from the record down to it, and its own;</li>
	 *   <li>the effective level of the individuals and groups that those structures reference directly, and that the structure itself
	 *       references at any depth.</li>
	 * </ul>
	 * A structure that is not in the record (or is the record) has only its own block and references considered.
	 *
	 * @param container	The record that contains the structure.
	 * @param nested	The nested structure.
	 * @return	The effective level.
	 */
	public synchronized PrivacyLevel effectiveLevel(final FLEFRecord container, final FLEFRecord nested){
		PrivacyLevel level = effectiveLevel(container);
		if(nested == null || nested == container)
			return level;

		final List<FLEFRecord> path = new ArrayList<>();
		if(!pathTo(container, nested, path))
			path.add(nested);
		for(final FLEFRecord structure : path){
			final Effective declared = declared(structure);
			if(declared != null)
				level = PrivacyLevel.mostRestrictive(level, declared.level());

			final List<String> referenced = new ArrayList<>();
			if(structure == nested)
				collectReferencedPeople(structure, referenced, false);
			else
				for(final FLEFRecord child : structure.getChildren())
					if(isPersonReference(child))
						referenced.add(child.getValue());
			for(final String personId : referenced){
				final FLEFRecord person = model.getRecordById(personId);
				if(person != null && person != container)
					level = PrivacyLevel.mostRestrictive(level, describe(person).level());
			}
		}
		return level;
	}

	/**
	 * Fills the structures that lead from the node (excluded) to the target (included), by identity, using an explicit stack: the
	 * nesting of a record is not deep, but the search does not depend on it.
	 *
	 * @return	Whether the target is a descendant of the node.
	 */
	private static boolean pathTo(final FLEFRecord node, final FLEFRecord target, final List<FLEFRecord> path){
		for(final FLEFRecord child : node.getChildren()){
			path.add(child);
			if(child == target || pathTo(child, target, path))
				return true;
			path.removeLast();
		}
		return false;
	}

	private static boolean isEventReference(final FLEFRecord node){
		return (Strings.CI.equals(node.getTag(), EventReader.TYPE) && StringUtils.isNotBlank(node.getValue()));
	}

	private static boolean isPersonReference(final FLEFRecord node){
		return ((Strings.CI.equals(node.getTag(), IndividualReader.TYPE) || Strings.CI.equals(node.getTag(), GroupReader.TYPE))
			&& StringUtils.isNotBlank(node.getValue()));
	}

	/**
	 * Whether the record is about an individual that may be living: the individual itself, or a record that inherits the restriction
	 * from it (an attribute, a relationship, a media, ...).
	 * <p>
	 * An event is about the individuals that are its <em>principals</em>: a living midwife, witness or declarant does not make the
	 * birth or the death of somebody who died long ago an event about a living person.
	 * </p>
	 *
	 * @param record	A record.
	 * @return	Whether it is about an individual that may be living.
	 */
	public synchronized boolean concernsLiving(final FLEFRecord record){
		final Effective effective = describe(record);
		if(!effective.isRestricted() || !PrivacyReader.ENUM_REASON_LIVING_PERSON.equals(effective.reason())
				|| (effective.origin() != Origin.LIVING_PERSON && effective.origin() != Origin.INHERITED))
			return false;
		if(!EventReader.isOfType(record))
			return true;

		ensureIndexed();
		for(final String principalId : principalsByEvent.getOrDefault(record.getId(), List.of())){
			final FLEFRecord principal = model.getRecordById(principalId);
			if(principal != null && describe(principal).origin() == Origin.LIVING_PERSON)
				return true;
		}
		return false;
	}

	/** The effective privacy of the record, with its origin. */
	public synchronized Effective describe(final FLEFRecord record){
		if(record == null)
			return Effective.PUBLIC;
		//a nested structure has no id: only its own block counts
		if(record.getId() == null){
			final Effective own = declared(record);
			return (own != null? own: Effective.PUBLIC);
		}

		final Effective cached = cache.get(record.getId());
		if(cached != null)
			return cached;

		//a cycle of references: compute() skips a source in progress, so this fallback is never merged into a result nor cached
		if(!inProgress.add(record.getId())){
			skipped.add(record.getId());
			return Effective.PUBLIC;
		}
		final Set<String> outer = skipped;
		skipped = new HashSet<>();
		try{
			final Effective effective = compute(record);
			//a value computed while a record of the cycle was skipped may be less restrictive than the final one: it is cached only when
			//every record it depended on is complete (the record itself is the last of the cycle to complete)
			skipped.remove(record.getId());
			if(skipped.isEmpty())
				cache.put(record.getId(), effective);
			return effective;
		}
		finally{
			inProgress.remove(record.getId());
			outer.addAll(skipped);
			skipped = outer;
		}
	}


	private Effective compute(final FLEFRecord record){
		ensureIndexed();

		Effective result = declared(record);
		if(result == null)
			result = defaultFor(record);

		for(final String sourceId : inheritanceSources(record)){
			final FLEFRecord source = model.getRecordById(sourceId);
			//a source whose resolution is in progress is part of a cycle: skip it instead of letting it count as PUBLIC
			if(source == null || source == record)
				continue;
			if(inProgress.contains(sourceId)){
				skipped.add(sourceId);
				continue;
			}

			final Effective inherited = describe(source);
			if(inherited.level().compareTo(result.level()) > 0)
				result = new Effective(inherited.level(), Origin.INHERITED, inherited.reason(), inherited.expires());
		}
		return result;
	}

	/** The restriction declared by the {@code privacy} block of the node, {@code null} if absent or expired. */
	private Effective declared(final FLEFRecord node){
		if(node == null)
			return null;

		final List<FLEFRecord> blocks = FLEFRecordHelper.findChildren(node, TAG_PRIVACY);
		if(blocks.isEmpty())
			return null;

		final FLEFRecord privacy = blocks.getFirst();
		final String expires = PrivacyReader.extractExpires(privacy);
		if(isExpired(expires))
			return null;

		final PrivacyLevel level = PrivacyLevel.of(FLEFRecordHelper.getChildValue(privacy, PrivacyReader.TAG_LEVEL));
		return new Effective(level, Origin.DECLARED, PrivacyReader.extractReason(privacy), expires);
	}

	private boolean isExpired(final String expires){
		if(StringUtils.isBlank(expires))
			return false;

		final LocalDate lastDay = lastDayOf(expires.trim());
		return (lastDay != null && lastDay.isBefore(evaluationDate));
	}

	/**
	 * @param text	The value of {@code expires}: a {@code DateTime} of the protocol (date, time and offset from UTC), or, as the files written
	 * 	before it was enforced have it, a date, a month or a year.
	 * @return	The last day of validity (the day as written, a partial date counts as its last day), or {@code null} if not understood.
	 */
	static LocalDate lastDayOf(final String text){
		if(text == null)
			return null;

		//the shape of the text tells the reading to try (no exception for each of the wrong ones)
		try{
			if(text.indexOf('T') >= 0)
				return OffsetDateTime.parse(text)
					.toLocalDate();
			return switch(text.length()){
				case 10 -> LocalDate.parse(text);
				case 7 -> YearMonth.parse(text)
					.atEndOfMonth();
				//(a year: four digits, or with a sign and more)
				default -> Year.parse(text)
					.atMonth(12)
					.atEndOfMonth();
			};
		}
		catch(final RuntimeException ignored){
			return null;
		}
	}

	/** The level that applies when the record declares no (non-expired) privacy. */
	private Effective defaultFor(final FLEFRecord record){
		if(IndividualReader.isOfType(record)){
			if(!isNotLiving(record.getId()))
				return new Effective(PrivacyLevel.RESTRICTED, Origin.LIVING_PERSON, PrivacyReader.ENUM_REASON_LIVING_PERSON, null);
		}
		else if(IndividualAttributeReader.isOfType(record)
				&& Strings.CI.equals(FLEFRecordHelper.getChildValue(record, IndividualAttributeReader.TAG_TYPE), TYPE_NATIONAL_ID))
			return new Effective(PrivacyLevel.CONFIDENTIAL, Origin.NATIONAL_ID, PrivacyReader.ENUM_REASON_SENSITIVE_INFORMATION, null);
		return Effective.PUBLIC;
	}

	/** The ids of the records whose effective level the record inherits. */
	private List<String> inheritanceSources(final FLEFRecord record){
		final List<String> sources = new ArrayList<>();
		if(IndividualReader.isOfType(record) || GroupReader.isOfType(record))
			return sources;

		if(EventReader.isOfType(record))
			sources.addAll(participantsByEvent.getOrDefault(record.getId(), List.of()));
		else if(MediaReader.isOfType(record))
			sources.addAll(ownersByMedia.getOrDefault(record.getId(), List.of()));
		collectReferencedPeople(record, sources, !EventParticipationReader.isOfType(record));
		return sources;
	}

	/** Adds the ids of the individuals and groups referenced by the descendants of the node. */
	private void collectReferencedPeople(final FLEFRecord node, final List<String> sources, final boolean throughEvents){
		for(final FLEFRecord child : node.getChildren()){
			//a record that refers to an event is as private as the individuals that take part in it (the event is the way to them); a
			//participation is the link itself: it is hidden for its own participant, not for the others of the event
			if(isPersonReference(child) || (throughEvents && isEventReference(child)))
				sources.add(child.getValue());
			collectReferencedPeople(child, sources, throughEvents);
		}
	}


	/* ======================================================================
	 *                          Indexes
	 * ====================================================================== */

	private void ensureIndexed(){
		if(indexed)
			return;
		indexed = true;

		final List<FLEFRecord> participations = model.getRecordsByType(EventParticipationReader.TYPE);
		for(final FLEFRecord participation : participations){
			final Participant participant = participantOf(participation);
			final String eventId = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_EVENT);
			if(participant == null || eventId == null)
				continue;

			final String participantId = participant.id();
			participantsByEvent.computeIfAbsent(eventId, k -> new ArrayList<>())
				.add(participantId);

			if(participant.individual() && isPrincipal(participation)){
				principalsByEvent.computeIfAbsent(eventId, k -> new ArrayList<>())
					.add(participantId);
				principalEventsByIndividual.computeIfAbsent(participantId, k -> new ArrayList<>(2))
					.add(eventId);
			}
		}

		final List<FLEFRecord> individuals = model.getRecordsByType(IndividualReader.TYPE);
		for(final FLEFRecord owner : individuals)
			indexPreferredImage(owner);
		final List<FLEFRecord> groups = model.getRecordsByType(GroupReader.TYPE);
		for(final FLEFRecord owner : groups)
			indexPreferredImage(owner);
		//the media cited by an event are as private as the people that take part in it
		final List<FLEFRecord> events = model.getRecordsByType(EventReader.TYPE);
		for(final FLEFRecord event : events)
			for(final FLEFRecord citation : FLEFRecordHelper.findChildren(event, MediaCitationReader.TAG)){
				final String mediaId = FLEFRecordHelper.getChildValue(citation, MediaCitationReader.TAG_MEDIA);
				if(StringUtils.isNotBlank(mediaId))
					ownersByMedia.computeIfAbsent(mediaId, k -> new ArrayList<>())
						.addAll(participantsByEvent.getOrDefault(event.getId(), List.of()));
			}
	}

	/** Whether one of the events of which the individual is a principal proves that it is not living (decided once, when asked). */
	private boolean isNotLiving(final String individualId){
		Boolean known = notLiving.get(individualId);
		if(known == null){
			known = false;
			for(final String eventId : principalEventsByIndividual.getOrDefault(individualId, List.of()))
				if(isCertainlyDead(model.getRecordById(eventId))){
					known = true;

					break;
				}
			notLiving.put(individualId, known);
		}
		return known;
	}

	private void indexPreferredImage(final FLEFRecord owner){
		final String mediaId = FLEFRecordHelper.getChildValue(owner,
			FLEFRecordHelper.composePath(IndividualReader.TAG_PREFERRED_IMAGE, CropReader.TAG_MEDIA));
		if(StringUtils.isNotBlank(mediaId))
			ownersByMedia.computeIfAbsent(mediaId, k -> new ArrayList<>())
				.add(owner.getId());
		//(the media of a name are cited by the individual, through the name)
		final List<FLEFRecord> citations = new ArrayList<>(FLEFRecordHelper.findChildren(owner, MediaCitationReader.TAG));
		for(final FLEFRecord name : FLEFRecordHelper.findChildren(owner, IndividualReader.TAG_NAME))
			citations.addAll(FLEFRecordHelper.findChildren(name, MediaCitationReader.TAG));
		for(final FLEFRecord citation : citations){
			final String cited = FLEFRecordHelper.getChildValue(citation, MediaCitationReader.TAG_MEDIA);
			if(StringUtils.isNotBlank(cited))
				ownersByMedia.computeIfAbsent(cited, k -> new ArrayList<>())
					.add(owner.getId());
		}
	}

	/** The individual or group that participates, {@code null} if none. */
	private static Participant participantOf(final FLEFRecord participation){
		final FLEFRecord block = FLEFRecordHelper.findChild(participation, EventParticipationReader.TAG_PARTICIPANT);
		final FLEFRecord oneOf = (block != null? block.getTheOnlyChild(): null);
		if(!(IndividualReader.isOfType(oneOf) || GroupReader.isOfType(oneOf)))
			return null;

		final FLEFRecord reference = oneOf.getTheOnlyChild();
		final String id = (reference != null? reference.getValue(): oneOf.getValue());
		return (StringUtils.isNotBlank(id)? new Participant(id, IndividualReader.isOfType(oneOf)): null);
	}

	private record Participant(String id, boolean individual){}

	private static boolean isPrincipal(final FLEFRecord participation){
		for(final FLEFRecord role : FLEFRecordHelper.findChildren(participation, EventParticipationReader.TAG_ROLE))
			if(Strings.CI.equals(role.getValue(), ROLE_PRINCIPAL))
				return true;
		return false;
	}

	/** Whether the event proves that its principal is not living: a death, or a birth more than 110 years ago. */
	private boolean isCertainlyDead(final FLEFRecord event){
		if(event == null)
			return false;

		final String type = FLEFRecordHelper.getChildValue(event, EventReader.TAG_TYPE);
		if(Strings.CI.equals(type, EventReader.ENUM_TYPE_DEATH))
			return true;
		if(!Strings.CI.equals(type, EventReader.ENUM_TYPE_BIRTH))
			return false;

		final FLEFRecord date = FLEFRecordHelper.findChildren(event, TAG_DATE)
			.stream()
			.findFirst()
			.orElse(null);
		if(date == null)
			return false;

		try{
			final TemporalSpan span = DateNormalizer.normalize(date);
			final long limit = evaluationDate.minusYears(LIVING_YEARS)
				.getLong(JulianFields.JULIAN_DAY);
			return (span != null && span.maxJdn() < limit);
		}
		catch(final RuntimeException ignored){
			//a date that cannot be converted does not exclude that the individual is living
			return false;
		}
	}

}

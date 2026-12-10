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
package io.github.mtrevisan.familylegacy.quickentry;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.AuditStamp;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


/**
 * The entry of one record of a register (the act of a birth, of a marriage, of a burial...) in one step: the form of a
 * {@link RecordTemplate} filled by the user, written as the records that the full editors would write, one for each thing the document
 * says.
 * <p>
 * One entry writes: the event of the record (type, date, place) cited with the source, the locator and the transcript; the transcript as
 * an {@code extract} of the source (type {@code verbatim}, with the part of the scan that holds it); each person named (a new
 * individual with its name, sex, the birth that the age implies and the occupation, or an individual of the file), with a participation in
 * the event that has the role the document gives it; and the relationships: the parents of the people who have them, the union of the
 * two spouses of a marriage. The source, and its repository, are created if they are new.
 * <p>
 * A <b>household</b> (a census) is the same record with many people, each with how it is related to the head: the spouse, the children and
 * the parents of the head are linked to it ({@link HouseholdRelation}), the words of the document are kept in a note of the participation.
 * A relationship that the file has already (the same family met in another census) is not written twice.
 * <p>
 * The creation is <b>atomic</b>, like the other quick entries: the records are built apart and added together, and what was added to the
 * file before (a new source) is taken back if something is wrong. The relationships are left to the caller, which creates them through
 * the view that must know them (see {@link Created#relationships()}, or {@link #addRelationships} for whoever has no view); each cites the
 * source too.
 */
public final class RecordEntry{

	/**
	 * A person of the record, with what the document says of the person besides the name.
	 *
	 * @param person	The person (an individual of the file, or a new one with the name, the sex and the birth that the age implies).
	 * @param occupation	The occupation (blank if the document does not say it); written only for a new individual.
	 */
	public record PersonEntry(FamilyQuickEntry.Person person, String occupation){

		public PersonEntry{
			person = (person != null? person: new FamilyQuickEntry.Person(null, null, null, null, null));
			occupation = StringUtils.defaultString(StringUtils.normalizeSpace(occupation));
		}

		public PersonEntry(final FamilyQuickEntry.Person person){
			this(person, null);
		}


		/** @return	Whether there is nothing of the person. */
		public boolean isEmpty(){
			return (person.isEmpty() && occupation.isEmpty());
		}

	}

	/**
	 * A person that a slot of the record names.
	 *
	 * @param role	The role of the person in the event (blank: the principal).
	 * @param person	The person.
	 * @param father	The father of the person ({@code null} or empty: not named).
	 * @param mother	The mother of the person ({@code null} or empty: not named).
	 * @param relation	How the person is related to the head of the household, as the document says it (blank: not said).
	 */
	public record Participant(String role, PersonEntry person, PersonEntry father, PersonEntry mother, String relation){

		public Participant{
			relation = StringUtils.defaultString(StringUtils.normalizeSpace(relation));
		}

		public Participant(final String role, final PersonEntry person, final PersonEntry father, final PersonEntry mother){
			this(role, person, father, mother, null);
		}

		public Participant(final String role, final PersonEntry person){
			this(role, person, null, null, null);
		}

	}

	/**
	 * What the user filled in.
	 *
	 * @param template	The kind of record.
	 * @param fact	When and where the event happened ({@code null}: not said).
	 * @param source	The source (an existing one, or the title of a new one; none if the record is not cited).
	 * @param repository	Where a new source is kept (used only for a new source).
	 * @param locator	Where in the source (blank if not said).
	 * @param transcript	The text of the record, as the document writes it (blank if not copied).
	 * @param mediaId	The id of the media (a scan) that holds the record ({@code null} if none); it is added to the source if it is not there.
	 * @param mediaPage	The page of the media that holds the record (blank if none or not a paginated document).
	 * @param participants	The people the document names.
	 */
	public record Input(RecordTemplate template, QuickEntryService.LifeFact fact, RecordRef source, RecordRef repository, String locator,
			String transcript, String mediaId, String mediaPage, List<Participant> participants){

		public Input{
			fact = (fact != null? fact: QuickEntryService.LifeFact.NONE);
			source = (source != null? source: RecordRef.NONE);
			repository = (repository != null? repository: RecordRef.NONE);
			participants = (participants != null? List.copyOf(participants): List.of());
		}

	}

	/**
	 * How the records that a creation made are cited (the source, the locator, the extract with the transcript).
	 *
	 * @param sourceId	The id of the source.
	 * @param locator	Where in the source (blank if not said).
	 * @param extractId	The id of the extract ({@code null} if there is none).
	 */
	public record Citation(String sourceId, String locator, String extractId){

		/** @return	A new {@code source} structure with the citation (each record that is cited has its own). */
		public FLEFRecord toRecord(){
			final FLEFRecord citation = FLEFRecord.createChildWithTag(EventReader.TAG_SOURCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, sourceId));
			if(StringUtils.isNotBlank(locator))
				citation.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_LOCATOR, locator));
			if(extractId != null)
				citation.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_EXTRACT, extractId));
			return citation.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_STANCE,
				SourceCitationReader.STANCE_SUPPORTS));
		}

	}

	/**
	 * What a creation added to the model.
	 *
	 * @param eventId	The id of the event ({@code null} if the record has no event: nothing was said of it).
	 * @param sourceId	The id of the source ({@code null} if the record is not cited).
	 * @param citation	How the records are cited ({@code null} if the record is not cited).
	 * @param firstId	The id of the first person that is a principal of the event (the first person if there is none), {@code null} if
	 * 	nobody was named.
	 * @param recordIds	The ids of every record that was added, in order (the source and the repository, if new, included).
	 * @param relationships	The relationships that link the people (not created yet); the ones that the file has already are left out.
	 * @param people	The individuals of the people that were written, in the order of the participants that are
	 * 	{@linkplain #isEntered entered} (the ones the user chose and the new ones alike).
	 */
	public record Created(String eventId, String sourceId, Citation citation, String firstId, List<String> recordIds,
			List<FamilyQuickEntry.Relationship> relationships, List<People> people){

		public Created{
			recordIds = List.copyOf(recordIds);
			relationships = List.copyOf(relationships);
			people = List.copyOf(people);
		}

	}

	/**
	 * The individuals of a participant.
	 *
	 * @param personId	The individual of the participant.
	 * @param fatherId	The individual of the father ({@code null}: not named).
	 * @param motherId	The individual of the mother ({@code null}: not named).
	 */
	public record People(String personId, String fatherId, String motherId){}


	private RecordEntry(){}


	/**
	 * Writes the record.
	 *
	 * @param model	The model to add the records to.
	 * @param input	What the user filled in.
	 * @return	What was added, {@code null} if there is nothing to write (no person, no fact, no transcript).
	 * @throws IllegalArgumentException	If a source, a media, a place or an individual that is said to be in the file is not, if there is a
	 * 	locator, a transcript or a media but no source to cite (nothing is added).
	 */
	public static Created create(final FLEFModel model, final Input input){
		final List<Participant> participants = input.participants().stream()
			.filter(RecordEntry::isEntered)
			.toList();
		final boolean hasTranscript = StringUtils.isNotBlank(input.transcript());
		final boolean hasMedia = StringUtils.isNotBlank(input.mediaId());
		if(participants.isEmpty() && input.fact().isEmpty() && !hasTranscript && !hasMedia)
			return null;

		if(input.source().isNone() && (hasTranscript || hasMedia || StringUtils.isNotBlank(input.locator())))
			throw new IllegalArgumentException("A locator, a transcript or a scan needs a source");
		requireSource(model, input.source());
		requireMedia(model, input.mediaId());
		requirePlaces(model, input, participants);

		final List<FLEFRecord> records = new ArrayList<>();
		final List<String> sourceRecordIds = new ArrayList<>();
		FLEFRecord mediaChild = null;
		FLEFRecord sourceWithMedia = null;
		try{
			String sourceId = input.source().existingId();
			if(input.source().newName() != null){
				final SourceQuickEntry.Created created = SourceQuickEntry.createSource(model, input.source().newName(), input.repository());
				sourceId = created.sourceId();
				sourceRecordIds.addAll(created.recordIds());
			}

			if(hasMedia && sourceId != null){
				final FLEFRecord source = model.getRecordById(sourceId);
				if(!sourceHasMedia(source, input.mediaId())){
					mediaChild = FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_MEDIA, input.mediaId());
					source.addChild(mediaChild);
					sourceWithMedia = source;
				}
			}

			final String locator = StringUtils.normalizeSpace(input.locator());
			String extractId = null;
			if(sourceId != null && (hasTranscript || hasMedia)){
				final FLEFRecord extract = buildExtract(model, sourceId, input);
				records.add(extract);
				extractId = extract.getId();
			}
			final Citation citation = (sourceId != null? new Citation(sourceId, locator, extractId): null);

			final Map<String, String> newPlaces = new HashMap<>();
			final List<String> principalIds = new ArrayList<>();
			final List<FamilyQuickEntry.Relationship> relationships = new ArrayList<>();
			final List<String> participantRoles = new ArrayList<>();
			final List<String> participantIds = new ArrayList<>();
			final List<People> people = new ArrayList<>();
			String firstId = null;
			for(final Participant participant : participants){
				final String id = idOf(model, records, participant.person(), newPlaces);
				if(firstId == null)
					firstId = id;
				participantIds.add(id);
				participantRoles.add(StringUtils.defaultString(participant.role()));
				if(isPrincipal(participant.role()))
					principalIds.add(id);

				final String fatherId = addParent(model, records, relationships, id, participant.father(), newPlaces);
				final String motherId = addParent(model, records, relationships, id, participant.mother(), newPlaces);
				people.add(new People(id, fatherId, motherId));
			}
			if(!principalIds.isEmpty())
				firstId = principalIds.getFirst();
			if(input.template().unionType() != null && principalIds.size() >= 2)
				relationships.add(new FamilyQuickEntry.Relationship(principalIds.get(0), principalIds.get(1), input.template().unionType()));
			addHouseholdRelationships(relationships, participants, participantIds);
			relationships.removeIf(relationship -> alreadyInFile(model, relationship));

			String eventId = null;
			if(!input.fact().isEmpty() || !participantIds.isEmpty() || citation != null){
				final FLEFRecord event = buildEvent(model, records, input, citation, newPlaces);
				eventId = event.getId();
				for(int i = 0; i < participantIds.size(); i ++)
					records.add(buildParticipation(model, eventId, participantIds.get(i), participantRoles.get(i),
						participants.get(i).relation()));
			}

			final List<String> ids = new ArrayList<>(sourceRecordIds);
			ids.addAll(QuickEntryService.commit(model, records));
			return new Created(eventId, sourceId, citation, firstId, ids, relationships, people);
		}
		catch(final RuntimeException re){
			if(sourceWithMedia != null)
				sourceWithMedia.removeChild(mediaChild);
			QuickEntryService.release(model, records);
			for(final String id : sourceRecordIds)
				model.removeRecord(id);
			throw re;
		}
	}

	/**
	 * Creates, in the model, the relationships of a creation, each with the citation of the record: for whoever has no view that has to
	 * know them.
	 *
	 * @param model	The model.
	 * @param created	What the creation added.
	 * @return	The ids of the records that were added.
	 */
	public static List<String> addRelationships(final FLEFModel model, final Created created){
		final List<String> ids = new ArrayList<>(created.relationships().size());
		for(final FamilyQuickEntry.Relationship relationship : created.relationships()){
			final FLEFRecord record = FLEFRecord.createMainRecord(RelationshipReader.TYPE, RelationshipReader.ID_PREFIX, model)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, relationship.type()))
				.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
					.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE, relationship.subjectId())))
				.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
					.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE, relationship.targetId())));
			if(created.citation() != null)
				record.addChild(created.citation().toRecord());
			record.addChild(AuditStamp.now());
			model.addRecord(record);
			ids.add(record.getId());
		}
		return ids;
	}


	/** @return	Whether the participant has something of the person (the rows that have only a father or a mother are not entered). */
	public static boolean isEntered(final Participant participant){
		return (participant != null && participant.person() != null && !participant.person().isEmpty());
	}

	/** @return	The id of the parent, {@code null} if it is not named (the relationship of the child with it is added). */
	private static String addParent(final FLEFModel model, final List<FLEFRecord> records,
			final List<FamilyQuickEntry.Relationship> relationships, final String childId, final PersonEntry parent,
			final Map<String, String> newPlaces){
		if(parent == null || parent.isEmpty())
			return null;

		final String parentId = idOf(model, records, parent, newPlaces);
		relationships.add(new FamilyQuickEntry.Relationship(childId, parentId, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD));
		return parentId;
	}

	/**
	 * The relationships of a household: each person that is the spouse, a child or a parent of the head is linked to the head (a child is
	 * linked to the head only: the other parent is not said by the document). A person with any other relation takes part in the record and
	 * is not linked.
	 */
	private static void addHouseholdRelationships(final List<FamilyQuickEntry.Relationship> relationships,
			final List<Participant> participants, final List<String> participantIds){
		String headId = null;
		for(int i = 0; i < participants.size() && headId == null; i ++)
			if(HouseholdRelation.of(participants.get(i).relation()) == HouseholdRelation.HEAD)
				headId = participantIds.get(i);
		if(headId == null)
			return;

		for(int i = 0; i < participants.size(); i ++){
			final HouseholdRelation relation = HouseholdRelation.of(participants.get(i).relation());
			final String id = participantIds.get(i);
			if(relation == null || relation.relationshipType() == null || id.equals(headId))
				continue;

			relationships.add(relation.headIsSubject()
				? new FamilyQuickEntry.Relationship(headId, id, relation.relationshipType())
				: new FamilyQuickEntry.Relationship(id, headId, relation.relationshipType()));
		}
	}

	/** @return	Whether the file has the relationship (or one of the same family: a kind of child, a kind of partner) between the two people. */
	private static boolean alreadyInFile(final FLEFModel model, final FamilyQuickEntry.Relationship relationship){
		if(model.getRecordById(relationship.subjectId()) == null || model.getRecordById(relationship.targetId()) == null)
			return false;

		final boolean child = RelationshipReader.CHILD_TYPES.contains(relationship.type());
		final boolean partner = RelationshipReader.PARTNER_TYPES.contains(relationship.type());
		for(final FLEFRecord record : model.getRecordsByType(RelationshipReader.TYPE)){
			final String type = FLEFRecordHelper.getChildValue(record, RelationshipReader.TAG_TYPE);
			final boolean sameKind = (relationship.type().equals(type) || child && RelationshipReader.CHILD_TYPES.contains(type)
				|| partner && RelationshipReader.PARTNER_TYPES.contains(type));
			if(!sameKind)
				continue;

			final String subject = FLEFRecordHelper.getChildValue(record, RelationshipReader.TAG_SUBJECT_INDIVIDUAL);
			final String target = FLEFRecordHelper.getChildValue(record, RelationshipReader.TAG_TARGET_INDIVIDUAL);
			if(relationship.subjectId().equals(subject) && relationship.targetId().equals(target)
					|| partner && relationship.subjectId().equals(target) && relationship.targetId().equals(subject))
				return true;
		}
		return false;
	}

	private static boolean isPrincipal(final String role){
		return (StringUtils.isBlank(role) || EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(role));
	}

	private static boolean sourceHasMedia(final FLEFRecord source, final String mediaId){
		for(final FLEFRecord media : FLEFRecordHelper.findChildren(source, SourceReader.TAG_MEDIA))
			if(mediaId.equals(media.getValue()))
				return true;
		return false;
	}

	private static void requireSource(final FLEFModel model, final RecordRef source){
		if(source.existingId() == null)
			return;

		final FLEFRecord record = model.getRecordById(source.existingId());
		if(!SourceReader.isOfType(record))
			throw new IllegalArgumentException("Not a source of the file: " + source.existingId());
	}

	private static void requireMedia(final FLEFModel model, final String mediaId){
		if(StringUtils.isBlank(mediaId))
			return;

		final FLEFRecord record = model.getRecordById(mediaId);
		if(!MediaReader.isOfType(record))
			throw new IllegalArgumentException("Not a media of the file: " + mediaId);
	}

	private static void requirePlaces(final FLEFModel model, final Input input, final List<Participant> participants){
		QuickEntryService.requireExistingPlace(model, input.fact().place());
		for(final Participant participant : participants)
			for(final PersonEntry entry : new PersonEntry[]{participant.person(), participant.father(), participant.mother()}){
				if(entry == null)
					continue;

				requireIndividual(model, entry.person());
				QuickEntryService.requireExistingPlace(model, entry.person().birth().place());
				QuickEntryService.requireExistingPlace(model, entry.person().death().place());
			}
	}

	private static void requireIndividual(final FLEFModel model, final FamilyQuickEntry.Person person){
		if(person.existingId() == null)
			return;

		final FLEFRecord record = model.getRecordById(person.existingId());
		if(record == null || !Strings.CI.equals(IndividualReader.TYPE, record.getTag()))
			throw new IllegalArgumentException("Not an individual of the file: " + person.existingId());
	}

	/** @return	The id of the person: the one of the file, or the one of the individual that is built (with its occupation). */
	private static String idOf(final FLEFModel model, final List<FLEFRecord> records, final PersonEntry entry,
			final Map<String, String> newPlaces){
		final FamilyQuickEntry.Person person = entry.person();
		if(person.existingId() != null)
			return person.existingId();

		final String id = QuickEntryService.buildIndividual(model, records, person.name(), person.sex(), person.birth(), person.death(),
			newPlaces);
		if(!entry.occupation().isEmpty())
			records.add(QuickEntryService.buildOccupation(model, id, entry.occupation()));
		return id;
	}

	private static FLEFRecord buildExtract(final FLEFModel model, final String sourceId, final Input input){
		final FLEFRecord extract = FLEFRecord.createMainRecord(ExtractReader.TYPE, ExtractReader.ID_PREFIX, model)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, sourceId));
		if(StringUtils.isNotBlank(input.mediaId())){
			final FLEFRecord part = FLEFRecord.createChildWithTag(ExtractReader.TAG_MEDIA_PART)
				.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_MEDIA, input.mediaId()));
			if(StringUtils.isNumeric(StringUtils.trim(input.mediaPage())) && !StringUtils.isBlank(input.mediaPage()))
				part.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_PAGE, StringUtils.trim(input.mediaPage())));
			extract.addChild(part);
		}
		if(StringUtils.isNotBlank(input.transcript())){
			extract.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, StringUtils.strip(input.transcript())));
			extract.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TYPE, ExtractReader.ENUM_TYPE_VERBATIM));
		}
		return extract.addChild(AuditStamp.now());
	}

	private static FLEFRecord buildEvent(final FLEFModel model, final List<FLEFRecord> records, final Input input, final Citation citation,
			final Map<String, String> newPlaces){
		final QuickEntryService.LifeFact fact = input.fact();
		final FLEFRecord event = FLEFRecord.createMainRecord(EventReader.TYPE, EventReader.ID_PREFIX, model);
		records.add(event);
		event.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, input.template().eventType()));
		if(fact.date() != null && fact.date().hasData())
			event.addChild(fact.date());
		final String placeId = QuickEntryService.resolvePlaceId(model, records, fact.place(), newPlaces);
		if(placeId != null)
			event.addChild(FLEFRecord.createChildWithTag(EventReader.TAG_PLACE)
				.addChild(FLEFRecord.createChildWithTagAndValue(PlaceCitationReader.TAG_PLACE, placeId)));
		if(citation != null)
			event.addChild(citation.toRecord());
		return event.addChild(AuditStamp.now());
	}

	private static FLEFRecord buildParticipation(final FLEFModel model, final String eventId, final String individualId, final String role,
			final String relation){
		final FLEFRecord participation = FLEFRecord.createMainRecord(EventParticipationReader.TYPE, EventParticipationReader.ID_PREFIX, model)
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, individualId)))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, eventId));
		if(StringUtils.isNotBlank(role))
			participation.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_ROLE, role));
		//what the document says of the relation to the head is kept as it is written, even if a relationship says it too
		if(StringUtils.isNotBlank(relation))
			participation.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_NOTE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, I18N.tf("text.record_entry.relation", relation)))
				.addChild(AuditStamp.now()));
		return participation.addChild(AuditStamp.now());
	}

}

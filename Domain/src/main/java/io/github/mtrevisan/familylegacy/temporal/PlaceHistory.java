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
package io.github.mtrevisan.familylegacy.temporal;

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.HistoricEventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


/**
 * The history of a place, seen from the place: who lived there, what happened there in chronological order, and which places it was part
 * of, era by era.
 * <ul>
 *   <li><b>Chronology</b>: in one list, in order of date, the jurisdiction relationships of the place (it became part of, or was the
 *   successor of, another place; another place became part of it), the historic events held there, the events of the people and their
 *   attributes (a residence, an occupation) at the place. What has no date, or a date that cannot be read, is listed last;</li>
 *   <li><b>Residents</b>: the individuals who took part in an event at the place, in any role, or have an attribute there, with the
 *   first and last date at the place and what they did there;</li>
 *   <li><b>Eras</b>: for each kind of jurisdiction (administrative, ecclesiastical, ...), the chain of places that contained the place in
 *   each period, from the nearest to the largest ("Sacile, Pordenone, Italia" in one era, "Sacile, Treviso, Veneto" in another). The
 *   periods are cut where a relationship of the chain, at any level, begins or ends; periods with the same chain are one.</li>
 * </ul>
 * The places inside the place (a hamlet, a parish, a district: those that are part of it, at any depth and in any period) can be taken
 * into account too, for the events, the attributes and the historic events: a town is lived in through its districts. Records that are not
 * visible under the current privacy policy are left out.
 */
public final class PlaceHistory{

	/** What a line of the chronology is, in the order they come on the same date. */
	public enum Kind{
		/** A place relationship of the place: it became part of another, succeeded it, or another became part of it. */
		JURISDICTION,
		/** A historic event held at the place. */
		HISTORIC_EVENT,
		/** An event held at the place. */
		EVENT,
		/** An attribute of an individual recorded at the place. */
		ATTRIBUTE
	}


	/**
	 * A line of the chronology.
	 *
	 * @param kind	What it is.
	 * @param span	When it was; unbounded if there is no date, or it cannot be read.
	 * @param date	The date as written ("1850", "1850-03-02 – 1852"), empty if it has none.
	 * @param label	What it is: the type of the event or of the relationship, the title of the historic event.
	 * @param detail	More about it: the description of the event, the value of the attribute, the other place of a relationship.
	 * @param place	Where it was held, if that is not the place itself (a place inside it); empty otherwise.
	 * @param people	Who took part, empty if nobody.
	 * @param record	The record.
	 */
	public record Item(Kind kind, TemporalSpan span, String date, String label, String detail, String place, String people,
			FLEFRecord record){

		/** @return	Whether the item has a date that tells when it was. */
		public boolean isDated(){
			return (span.minJdn() != Long.MIN_VALUE || span.maxJdn() != Long.MAX_VALUE);
		}

	}

	/**
	 * An individual who was at the place.
	 *
	 * @param individual	The individual.
	 * @param name	The text that names them.
	 * @param from	The date of the first fact at the place, as written; empty if no fact has a date.
	 * @param to	The date of the last one, empty if it is the first, or no fact has a date.
	 * @param facts	How many facts (events and attributes) put them at the place.
	 * @param what	What they did there: the types of the facts, in order of date, with the role if it is not the principal's.
	 */
	public record Resident(FLEFRecord individual, String name, String from, String to, int facts, String what){}

	/**
	 * A period in which the places that contain a place were the same.
	 *
	 * @param from	When it began, as written; empty if it has always been so, or the date is not known.
	 * @param to	When it ended, as written; empty if it still is, or the date is not known.
	 * @param containers	The places that contained the place, the nearest first; empty if it was contained in none.
	 */
	public record Era(String from, String to, List<FLEFRecord> containers){

		/** @return	The place that directly contained the place, {@code null} if there is none. */
		public FLEFRecord nearest(){
			return (containers.isEmpty()? null: containers.getFirst());
		}

	}

	/**
	 * @param place	The place.
	 * @param insidePlaces	How many places inside it are taken into account, the place excluded.
	 * @param items	The chronology.
	 * @param residents	The individuals who were at the place, the earliest first.
	 * @param kinds	The kinds of jurisdiction the place is part of (see {@link PlaceRelationshipReader#TYPES}), in the order of the protocol.
	 * @param eras	The eras of each kind of jurisdiction, the earliest first.
	 */
	public record Result(FLEFRecord place, int insidePlaces, List<Item> items, List<Resident> residents, List<String> kinds,
			Map<String, List<Era>> eras){

		/** @return	An empty result. */
		public static Result empty(){
			return new Result(null, 0, List.of(), List.of(), List.of(), Map.of());
		}

		/** @return	Whether there is no such place. */
		public boolean isEmpty(){
			return (place == null);
		}

	}


	private static final String SUFFIX_PART_OF = "_part_of";

	/** A place relationship, with the places it relates (the subject is part of the target) and when it was in force. */
	private record Relation(FLEFRecord record, String type, String subjectId, String targetId, TemporalSpan span, String fromText,
			String toText){

		boolean isContainment(){
			return type.endsWith(SUFFIX_PART_OF);
		}

		long startJdn(){
			if(span == null || span.start() == null)
				return Long.MIN_VALUE;
			return span.start().jdn();
		}

		/** @return	The last day it was in force: a date of reduced precision (a year) covers all its days. */
		long endJdn(){
			if(span == null)
				return Long.MAX_VALUE;

			final NormalizedDate end = span.effectiveEnd();
			if(end == null)
				return Long.MAX_VALUE;
			return end.jdn() + Math.max(1L, end.precisionSpanInDays()) - 1L;
		}

		boolean isValidAt(final long jdn){
			return (jdn >= startJdn() && jdn <= endJdn());
		}

	}

	/** A fact that puts an individual at the place. */
	private record Fact(Item item, String role){}


	private PlaceHistory(){}


	/**
	 * @param model	The file.
	 * @param placeId	The identifier of the place.
	 * @param includeInside	Whether the places inside the place count as the place.
	 * @return	The history of the place, empty if there is no such visible place.
	 */
	public static Result build(final FLEFModel model, final String placeId, final boolean includeInside){
		final FLEFRecord place = (placeId != null? model.getRecordById(placeId): null);
		if(!PlaceReader.isOfType(place) || PrivacyService.isHidden(model, place))
			return Result.empty();

		final Scan scan = scan(model);
		final List<Relation> relations = scan.relations();
		final Set<String> scope = new LinkedHashSet<>();
		scope.add(placeId);
		if(includeInside)
			addInside(placeId, relations, scope);

		final List<Item> items = new ArrayList<>();
		final Map<String, List<Fact>> factsByIndividual = new LinkedHashMap<>();
		addEvents(model, scan, placeId, scope, items, factsByIndividual);
		addAttributes(model, scan, placeId, scope, items, factsByIndividual);
		addHistoricEvents(model, scan, placeId, scope, items);
		addJurisdictions(model, placeId, relations, items);
		items.sort(Comparator.comparingLong(PlaceHistory::sortKey)
			.thenComparingInt((Item item) -> item.kind().ordinal())
			.thenComparing(Item::label, String.CASE_INSENSITIVE_ORDER));

		final List<String> kinds = new ArrayList<>();
		final Map<String, List<Era>> eras = new LinkedHashMap<>();
		for(final String type : PlaceRelationshipReader.TYPES)
			if(type.endsWith(SUFFIX_PART_OF) && relations.stream().anyMatch(r -> r.isContainment() && r.type().equals(type)
					&& r.subjectId().equals(placeId))){
				kinds.add(type);
				eras.put(type, erasOf(model, placeId, type, relations));
			}
		return new Result(place, scope.size() - 1, List.copyOf(items), residentsOf(model, factsByIndividual), List.copyOf(kinds),
			Map.copyOf(eras));
	}


	/* ======================================================================
	 *                          Scope
	 * ====================================================================== */

	/**
	 * What the history of any place of a file reads, made once for each state of the file: the events, the attributes and the historic
	 * events by the place they are at, the participations, the relationships between places. A book that tells the story of every place
	 * would scan the whole file for each of them.
	 */
	private record Scan(java.lang.ref.WeakReference<FLEFModel> model, long stamp, List<Relation> relations,
			Map<String, List<EventHelper.Participation>> participations, List<FLEFRecord> events, Map<String, List<Integer>> eventsByPlace,
			List<FLEFRecord> attributes, Map<String, List<Integer>> attributesByPlace, List<FLEFRecord> historic,
			Map<String, List<Integer>> historicByPlace){

		/** @return	The records that are at one of the places of the scope, in the order of the file. */
		List<FLEFRecord> inScope(final List<FLEFRecord> records, final Map<String, List<Integer>> byPlace, final Set<String> scope){
			final TreeSet<Integer> indexes = new TreeSet<>();
			for(final String place : scope)
				indexes.addAll(byPlace.getOrDefault(place, List.of()));
			final List<FLEFRecord> found = new ArrayList<>(indexes.size());
			for(final int index : indexes)
				found.add(records.get(index));
			return found;
		}
	}

	private static volatile Scan lastScan;

	private static Scan scan(final FLEFModel model){
		final long stamp = model.modificationStamp();
		final Scan last = lastScan;
		if(last != null && last.model().get() == model && last.stamp() == stamp)
			return last;

		final List<FLEFRecord> events = new ArrayList<>(EventHelper.listAllEvents(model));
		final List<FLEFRecord> attributes = new ArrayList<>(PrivacyService.visible(model, model.getRecordsByType(IndividualAttributeReader.TYPE)));
		final List<FLEFRecord> historic = new ArrayList<>(PrivacyService.visible(model, model.getRecordsByType(HistoricEventReader.TYPE)));
		final Scan scan = new Scan(new java.lang.ref.WeakReference<>(model), stamp, relationsOf(model),
			EventHelper.participationsByEvent(model), events, indexByPlace(events), attributes, indexByPlace(attributes), historic,
			indexByPlace(historic));
		lastScan = scan;
		return scan;
	}

	private static Map<String, List<Integer>> indexByPlace(final List<FLEFRecord> records){
		final Map<String, List<Integer>> byPlace = new HashMap<>();
		for(int i = 0; i < records.size(); i ++){
			final String place = EventHelper.eventPlaceId(records.get(i));
			if(place != null)
				byPlace.computeIfAbsent(place, k -> new ArrayList<>()).add(i);
		}
		return byPlace;
	}

	private static List<Relation> relationsOf(final FLEFModel model){
		final List<Relation> relations = new ArrayList<>();
		for(final FLEFRecord relationship : PrivacyService.visible(model, model.getRecordsByType(PlaceRelationshipReader.TYPE))){
			final String type = PlaceRelationshipReader.extractType(relationship);
			final String subjectId = relationship.extractReferencedId(PlaceRelationshipReader.TAG_SUBJECT, PlaceReader.TYPE);
			final String targetId = relationship.extractReferencedId(PlaceRelationshipReader.TAG_TARGET, PlaceReader.TYPE);
			if(type == null || subjectId == null || targetId == null || subjectId.equals(targetId))
				continue;

			final FLEFRecord subject = model.getRecordById(subjectId);
			final FLEFRecord target = model.getRecordById(targetId);
			if(!PlaceReader.isOfType(subject) || !PlaceReader.isOfType(target) || PrivacyService.isHidden(model, subject)
					|| PrivacyService.isHidden(model, target))
				continue;

			relations.add(new Relation(relationship, type, subjectId, targetId,
				DateNormalizer.combineBounds(FLEFRecordHelper.findChild(relationship, PlaceRelationshipReader.TAG_VALID_FROM),
					FLEFRecordHelper.findChild(relationship, PlaceRelationshipReader.TAG_VALID_TO)),
				StringUtils.defaultString(EventHelper.dateText(relationship, PlaceRelationshipReader.TAG_VALID_FROM)),
				StringUtils.defaultString(EventHelper.dateText(relationship, PlaceRelationshipReader.TAG_VALID_TO))));
		}
		return relations;
	}

	/** The places that are part of the place, at any depth, through any kind of jurisdiction and in any period. */
	private static void addInside(final String placeId, final List<Relation> relations, final Set<String> scope){
		final Map<String, List<String>> contained = new LinkedHashMap<>();
		for(final Relation relation : relations)
			if(relation.isContainment())
				contained.computeIfAbsent(relation.targetId(), k -> new ArrayList<>())
					.add(relation.subjectId());

		final Deque<String> queue = new ArrayDeque<>();
		queue.add(placeId);
		while(!queue.isEmpty())
			for(final String child : contained.getOrDefault(queue.poll(), List.of()))
				if(scope.add(child))
					queue.add(child);
	}


	/* ======================================================================
	 *                          Chronology
	 * ====================================================================== */

	private static void addEvents(final FLEFModel model, final Scan scan, final String placeId, final Set<String> scope, final List<Item> items,
			final Map<String, List<Fact>> factsByIndividual){
		final Map<String, List<EventHelper.Participation>> participations = scan.participations();
		for(final FLEFRecord event : scan.inScope(scan.events(), scan.eventsByPlace(), scope)){
			final String eventPlace = EventHelper.eventPlaceId(event);

			final FLEFRecord dateStructure = FLEFRecordHelper.findChild(event, EventReader.TAG_DATE);
			final TemporalSpan span = (dateStructure != null? DateNormalizer.normalize(dateStructure): null);
			final String type = EventHelper.eventType(event);
			final Item item = new Item(Kind.EVENT, (span != null? span: TemporalSpan.unbounded()),
				StringUtils.defaultString(EventHelper.eventDateRaw(event)),
				(StringUtils.isNotBlank(type)? typeLabel("enum.event.type.", type): I18N.t("text.dossier.event")),
				StringUtils.defaultString(EventHelper.eventDescription(event)), placeText(model, placeId, eventPlace, event),
				StringUtils.defaultString(EventSummary.participantNames(event, model)), event);
			items.add(item);

			//(a person with two participations in the same event, principal and witness, has the fact once)
			final Set<String> counted = new HashSet<>();
			for(final EventHelper.Participation participation : participations.getOrDefault(event.getId(), List.of())){
				final FLEFRecord participant = (participation.participantId() != null? model.getRecordById(participation.participantId()): null);
				if(IndividualReader.isOfType(participant) && !PrivacyService.isHidden(model, participant) && counted.add(participant.getId()))
					factsByIndividual.computeIfAbsent(participant.getId(), k -> new ArrayList<>())
						.add(new Fact(item, isPrincipal(participation.role())? StringUtils.EMPTY: participation.role()));
			}
		}
	}

	private static boolean isPrincipal(final String role){
		return (role == null || EventParticipationReader.ROLES[0].equalsIgnoreCase(role));
	}

	private static void addAttributes(final FLEFModel model, final Scan scan, final String placeId, final Set<String> scope,
			final List<Item> items, final Map<String, List<Fact>> factsByIndividual){
		for(final FLEFRecord attribute : scan.inScope(scan.attributes(), scan.attributesByPlace(), scope)){
			final String attributePlace = EventHelper.eventPlaceId(attribute);

			final String individualId = IndividualAttributeReader.extractIndividualId(attribute);
			final FLEFRecord individual = (individualId != null? model.getRecordById(individualId): null);
			if(!IndividualReader.isOfType(individual) || PrivacyService.isHidden(model, individual))
				continue;

			final TemporalSpan span = DateNormalizer.combineBounds(FLEFRecordHelper.findChild(attribute, IndividualAttributeReader.TAG_VALID_FROM),
				FLEFRecordHelper.findChild(attribute, IndividualAttributeReader.TAG_VALID_TO));
			final String type = FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_TYPE);
			final Item item = new Item(Kind.ATTRIBUTE, (span != null? span: TemporalSpan.unbounded()),
				validityOf(attribute, IndividualAttributeReader.TAG_VALID_FROM, IndividualAttributeReader.TAG_VALID_TO),
				(StringUtils.isNotBlank(type)? typeLabel("enum.individual_attribute.type.", type): StringUtils.EMPTY),
				StringUtils.defaultString(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_VALUE)),
				placeText(model, placeId, attributePlace, attribute), RecordDisplay.describe(individual, model), attribute);
			items.add(item);
			factsByIndividual.computeIfAbsent(individual.getId(), k -> new ArrayList<>())
				.add(new Fact(item, StringUtils.EMPTY));
		}
	}

	private static void addHistoricEvents(final FLEFModel model, final Scan scan, final String placeId, final Set<String> scope,
			final List<Item> items){
		for(final FLEFRecord record : scan.inScope(scan.historic(), scan.historicByPlace(), scope)){
			final String recordPlace = EventHelper.eventPlaceId(record);

			final FLEFRecord dateStructure = FLEFRecordHelper.findChild(record, HistoricEventReader.TAG_DATE);
			final TemporalSpan span = (dateStructure != null? DateNormalizer.normalize(dateStructure): null);
			final String title = FLEFRecordHelper.getChildValue(record, HistoricEventReader.TAG_TITLE);
			final String type = FLEFRecordHelper.getChildValue(record, HistoricEventReader.TAG_TYPE);
			final String typeLabel = (StringUtils.isBlank(type)? StringUtils.EMPTY: typeLabel("enum.historic_event.type.", type));
			final String label = (StringUtils.isNotBlank(title)? title
				: (!typeLabel.isEmpty()? typeLabel: I18N.t("text.temporal.historic_event")));
			items.add(new Item(Kind.HISTORIC_EVENT, (span != null? span: TemporalSpan.unbounded()),
				StringUtils.defaultString(EventHelper.dateText(record, HistoricEventReader.TAG_DATE)), label,
				(StringUtils.isNotBlank(title)? typeLabel: StringUtils.EMPTY), placeText(model, placeId, recordPlace, record),
				StringUtils.EMPTY, record));
		}
	}

	/** The relationships of the place itself: the ones that go away from it (it is part of, it succeeded) and the ones that point to it. */
	private static void addJurisdictions(final FLEFModel model, final String placeId, final List<Relation> relations, final List<Item> items){
		for(final Relation relation : relations){
			final boolean outgoing = placeId.equals(relation.subjectId());
			if(!outgoing && !placeId.equals(relation.targetId()))
				continue;

			final FLEFRecord other = model.getRecordById(outgoing? relation.targetId(): relation.subjectId());
			final String label = typeLabel("enum.place_relationship.type.", relation.type());
			items.add(new Item(Kind.JURISDICTION, (relation.span() != null? relation.span(): TemporalSpan.unbounded()),
				validityOf(relation.record(), PlaceRelationshipReader.TAG_VALID_FROM, PlaceRelationshipReader.TAG_VALID_TO),
				(outgoing? label: label + " (" + I18N.t("text.timeline.incoming") + ")"), RecordDisplay.describe(other, model),
				StringUtils.EMPTY, StringUtils.EMPTY, relation.record()));
		}
	}

	/** @return	The place where the record was, if that is not the place itself; empty otherwise. */
	private static String placeText(final FLEFModel model, final String placeId, final String recordPlace, final FLEFRecord record){
		return (placeId.equals(recordPlace)? StringUtils.EMPTY: StringUtils.defaultString(EventSummary.placeName(record, model)));
	}

	private static String typeLabel(final String prefix, final String type){
		return I18N.t(prefix + type, type.replace('_', ' '));
	}

	/** @return	The two dates of a validity, as written: "from – to", or the one that is. */
	private static String validityOf(final FLEFRecord record, final String fromTag, final String toTag){
		final String from = StringUtils.defaultString(EventHelper.dateText(record, fromTag));
		final String to = StringUtils.defaultString(EventHelper.dateText(record, toTag));
		if(from.isEmpty() || to.isEmpty())
			return from + to;
		return from + " – " + to;
	}

	private static long sortKey(final Item item){
		final TemporalSpan span = item.span();
		//an interval with no start is placed by its end; what has no date comes last
		return (span.minJdn() != Long.MIN_VALUE? span.minJdn(): span.maxJdn());
	}


	/* ======================================================================
	 *                          Residents
	 * ====================================================================== */

	private static List<Resident> residentsOf(final FLEFModel model, final Map<String, List<Fact>> factsByIndividual){
		final List<Resident> residents = new ArrayList<>(factsByIndividual.size());
		final Map<String, Long> keys = new LinkedHashMap<>();
		for(final Map.Entry<String, List<Fact>> entry : factsByIndividual.entrySet()){
			final List<Fact> facts = new ArrayList<>(entry.getValue());
			facts.sort(Comparator.comparingLong((Fact fact) -> sortKey(fact.item())));

			final Set<String> what = new LinkedHashSet<>();
			for(final Fact fact : facts){
				final String label = fact.item().label();
				if(!label.isEmpty())
					what.add(fact.role().isEmpty()? label: label + " (" + fact.role() + ")");
			}
			final List<Fact> dated = facts.stream()
				.filter(fact -> fact.item().isDated())
				.toList();
			final String from = (dated.isEmpty()? StringUtils.EMPTY: dated.getFirst().item().date());
			final String last = (dated.isEmpty()? StringUtils.EMPTY: dated.getLast().item().date());
			final FLEFRecord individual = model.getRecordById(entry.getKey());
			residents.add(new Resident(individual, RecordDisplay.describe(individual, model), from,
				(dated.size() > 1 && !last.equals(from)? last: StringUtils.EMPTY), facts.size(), String.join(", ", what)));
			keys.put(entry.getKey(), (dated.isEmpty()? Long.MAX_VALUE: sortKey(dated.getFirst().item())));
		}
		residents.sort(Comparator.comparingLong((Resident resident) -> keys.get(resident.individual().getId()))
			.thenComparing(Resident::name, String.CASE_INSENSITIVE_ORDER));
		return List.copyOf(residents);
	}


	/* ======================================================================
	 *                          Eras
	 * ====================================================================== */

	/**
	 * The periods of a kind of jurisdiction: the time is cut where a relationship of the kind, on any level above the place, begins or ends;
	 * for each period the chain of containers is followed from the place, taking at each step the first relationship in force.
	 */
	private static List<Era> erasOf(final FLEFModel model, final String placeId, final String kind, final List<Relation> relations){
		final Map<String, List<Relation>> outgoing = new LinkedHashMap<>();
		for(final Relation relation : relations)
			if(relation.type().equals(kind))
				outgoing.computeIfAbsent(relation.subjectId(), k -> new ArrayList<>())
					.add(relation);

		//what can matter: the relationships that are reachable from the place, whenever they were in force
		final Set<String> seen = new HashSet<>();
		final Deque<String> queue = new ArrayDeque<>();
		final TreeSet<Long> boundaries = new TreeSet<>();
		final Map<Long, String> startTexts = new LinkedHashMap<>();
		final Map<Long, String> endTexts = new LinkedHashMap<>();
		queue.add(placeId);
		seen.add(placeId);
		while(!queue.isEmpty())
			for(final Relation relation : outgoing.getOrDefault(queue.poll(), List.of())){
				if(relation.startJdn() != Long.MIN_VALUE){
					boundaries.add(relation.startJdn());
					startTexts.putIfAbsent(relation.startJdn(), relation.fromText());
				}
				if(relation.endJdn() != Long.MAX_VALUE){
					boundaries.add(relation.endJdn() + 1);
					endTexts.putIfAbsent(relation.endJdn() + 1, relation.toText());
				}
				if(seen.add(relation.targetId()))
					queue.add(relation.targetId());
			}

		final List<Long> cuts = new ArrayList<>(boundaries);
		final List<Era> eras = new ArrayList<>(cuts.size() + 1);
		final List<List<String>> chains = new ArrayList<>(cuts.size() + 1);
		for(int i = 0; i <= cuts.size(); i ++){
			final Long start = (i > 0? cuts.get(i - 1): null);
			final Long end = (i < cuts.size()? cuts.get(i): null);
			final long moment = (start != null? start: (end != null? end - 1: 0L));
			final List<FLEFRecord> chain = chainAt(model, placeId, moment, outgoing);

			final List<String> ids = chain.stream()
				.map(FLEFRecord::getId)
				.toList();
			final String from = (start != null? textOf(startTexts.get(start), endTexts.get(start), "text.place_history.after"): StringUtils.EMPTY);
			final String to = (end != null? textOf(endTexts.get(end), startTexts.get(end), "text.place_history.before"): StringUtils.EMPTY);
			//the same containers as the period before: one period
			if(!eras.isEmpty() && chains.getLast().equals(ids))
				eras.set(eras.size() - 1, new Era(eras.getLast().from(), to, chain));
			else{
				eras.add(new Era(from, to, chain));
				chains.add(ids);
			}
		}
		return List.copyOf(eras);
	}

	/** @return	The text of a boundary: the date as written, or, if it was cut by the other end of a relationship, that date with a word. */
	private static String textOf(final String own, final String other, final String key){
		if(StringUtils.isNotBlank(own))
			return own;
		return (StringUtils.isNotBlank(other)? I18N.tf(key, other): StringUtils.EMPTY);
	}

	private static List<FLEFRecord> chainAt(final FLEFModel model, final String placeId, final long moment,
			final Map<String, List<Relation>> outgoing){
		final List<FLEFRecord> chain = new ArrayList<>();
		final Set<String> visited = new HashSet<>();
		visited.add(placeId);
		String current = placeId;
		while(true){
			Relation next = null;
			for(final Relation relation : outgoing.getOrDefault(current, List.of()))
				if(relation.isValidAt(moment)){
					next = relation;
					break;
				}
			//a cycle in a malformed file is cut at the first repeated place
			if(next == null || !visited.add(next.targetId()))
				return chain;

			chain.add(model.getRecordById(next.targetId()));
			current = next.targetId();
		}
	}

}

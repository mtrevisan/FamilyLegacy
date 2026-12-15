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
package io.github.mtrevisan.familylegacy.assistant.relationship;

import io.github.mtrevisan.familylegacy.assistant.AssistantCategory;
import io.github.mtrevisan.familylegacy.assistant.Diagnostic;
import io.github.mtrevisan.familylegacy.assistant.DiagnosticKeys;
import io.github.mtrevisan.familylegacy.assistant.Sentences;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateRange;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.DoubleConsumer;
import java.util.stream.Stream;


/**
 * Helps to choose the right type of the relationships, and finds the ones that are missing or inconsistent.
 * <p>
 * It suggests a type only when the evidence of the research points to it (an adoption event, a marriage that came after the birth of
 * the child, the banns or the license of a marriage), says what that evidence is, and leaves the choice to the researcher: a
 * relationship is never created or changed by the assistant. For a relationship that is missing it prepares the draft of a new one,
 * to be completed and confirmed in the usual editor.
 * </p>
 * <p>
 * What other assistants already report is not repeated: the conflicting parentage and the descent cycles are findings of the
 * Conclusion Assistant, the ages of the parents of the Chronology Assistant.
 * </p>
 */
public final class RelationshipChecker{

	private static final String CHILD = RelationshipReader.ENUM_TYPE_CHILD;
	private static final String BIOLOGICAL_CHILD = RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD;
	private static final String ADOPTIVE_CHILD = RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD;
	private static final String STEP_CHILD = RelationshipReader.ENUM_TYPE_STEP_CHILD;
	private static final String SPOUSE = RelationshipReader.ENUM_TYPE_SPOUSE;
	private static final String ASSOCIATE = RelationshipReader.ENUM_TYPE_ASSOCIATE;
	private static final String INFORMANT_ROLE = EventParticipationReader.ENUM_ROLE_INFORMANT;
	private static final String CIVIL_SPOUSE = RelationshipReader.ENUM_TYPE_CIVIL_SPOUSE;
	private static final String RELIGIOUS_SPOUSE = RelationshipReader.ENUM_TYPE_RELIGIOUS_SPOUSE;
	private static final String ENGAGED_PARTNER = RelationshipReader.ENUM_TYPE_ENGAGED_PARTNER;

	/** The relationships that make two individuals a married couple. */
	private static final Set<String> MARRIAGE_TYPES = Set.of(SPOUSE, CIVIL_SPOUSE, RELIGIOUS_SPOUSE, RelationshipReader.ENUM_TYPE_CUSTOMARY_SPOUSE);
	private static final Set<String> CHILD_TYPES = Set.of(RelationshipReader.INDIVIDUAL_TO_INDIVIDUAL_CHILD_TYPES);
	private static final Set<String> PARTNER_TYPES = Set.copyOf(RelationshipReader.PARTNER_TYPES);
	/** The relationships that are the same whichever of the two is the subject. */
	private static final Set<String> SYMMETRIC_TYPES;
	private static final Set<String> INDIVIDUAL_TO_INDIVIDUAL = Set.of(RelationshipReader.INDIVIDUAL_TO_INDIVIDUAL_TYPES);
	static{
		final Set<String> symmetric = new LinkedHashSet<>(PARTNER_TYPES);
		symmetric.add(RelationshipReader.ENUM_TYPE_ASSOCIATE);
		SYMMETRIC_TYPES = Set.copyOf(symmetric);
	}
	private static final Set<String> INDIVIDUAL_TO_GROUP = Set.of(RelationshipReader.INDIVIDUAL_TO_GROUP_TYPES);
	private static final Set<String> GROUP_TO_GROUP = Set.of(RelationshipReader.GROUP_TO_GROUP_TYPES);

	private static final String EVENT_MARRIAGE = EventReader.ENUM_TYPE_MARRIAGE;
	private static final String EVENT_BANNS = EventReader.ENUM_TYPE_MARRIAGE_BANN;
	private static final String EVENT_LICENSE = EventReader.ENUM_TYPE_MARRIAGE_LICENSE;
	private static final String EVENT_ADOPTION = EventReader.ENUM_TYPE_ADOPTION;
	private static final Set<String> MARRIAGE_EVENTS = Set.of(EVENT_MARRIAGE, EVENT_BANNS, EVENT_LICENSE, EventReader.ENUM_TYPE_MARRIAGE_CONTRACT,
		EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT);

	/** The longest time between the death of the father and the birth of the child, in days. */
	private static final int GESTATION_DAYS = 300;



	/** The number of reports of progress of {@link #findings(RelationshipData, double, double, DoubleConsumer)}. */
	private static final int CHECKS = 7;


	private RelationshipChecker(){}


	/** @return the findings, without the drafts of the relationships */
	static List<Diagnostic> check(final RelationshipData data){
		return findings(data).stream()
			.map(RelationshipFinding::diagnostic)
			.toList();
	}

	/** @return the findings, each with the draft of the relationship that would settle it (if it is about a missing one) */
	public static List<RelationshipFinding> findings(final RelationshipData data){
		return findings(data, 0., 1., fraction -> {});
	}

	/**
	 * The same, telling how far it got: the checks are equal shares of the part of the progress from {@code from} to {@code to}.
	 *
	 * @param data      the data to check
	 * @param from      the progress when the checks start
	 * @param to        the progress when the checks end
	 * @param progress  told, from time to time, the share of the work done (0 to 1)
	 * @return	The findings.
	 */
	public static List<RelationshipFinding> findings(final RelationshipData data, final double from, final double to,
			final DoubleConsumer progress){
		final List<RelationshipFinding> findings = new ArrayList<>();
		final double step = (to - from) / CHECKS;
		progress.accept(from);
		final Index index = new Index(data);
		checkSelf(data, findings);
		checkParticipants(data, findings);
		checkDuplicates(data, findings);
		progress.accept(from + step);
		checkDates(data, findings);
		checkParentage(data, findings);
		checkRoles(data, findings);
		progress.accept(from + 2 * step);
		final Set<String> explained = new LinkedHashSet<>();
		checkChildTypes(data, index, findings, explained);
		progress.accept(from + 3 * step);
		checkSpouseTypes(data, index, findings, explained);
		progress.accept(from + 4 * step);
		checkGenericTypes(data, findings, explained);
		checkMissingMarriages(data, index, findings);
		progress.accept(from + 5 * step);
		checkEngagements(data, index, findings);
		checkPartnersOfParents(data, index, findings);
		progress.accept(from + 6 * step);
		checkBirthInformants(data, index, findings);
		checkAssociates(data, index, findings);
		progress.accept(to);
		return findings;
	}


	/** The relationships between two individuals, and the events they both took part in. */
	private static final class Index{

		private final Map<String, List<RelationshipData.Relationship>> byPair = new HashMap<>();
		private final Map<String, List<RelationshipData.Relationship>> bySubject = new HashMap<>();
		private final Map<String, List<RelationshipData.Relationship>> byPerson = new HashMap<>();
		private final Map<String, List<RelationshipData.Event>> byPairEvents = new HashMap<>();
		private static final int MAX_PAIR_EVENT_PARTICIPANTS = 30;


		Index(final RelationshipData data){
			for(final RelationshipData.Relationship relationship : data.relationships()){
				if(relationship.subjectKind() != RelationshipData.Kind.INDIVIDUAL
						|| relationship.targetKind() != RelationshipData.Kind.INDIVIDUAL)
					continue;

				byPair.computeIfAbsent(pair(relationship.subjectId(), relationship.targetId()), k -> new ArrayList<>())
					.add(relationship);
				bySubject.computeIfAbsent(relationship.subjectId(), k -> new ArrayList<>())
					.add(relationship);
				byPerson.computeIfAbsent(relationship.subjectId(), k -> new ArrayList<>())
					.add(relationship);
				if(!relationship.targetId().equals(relationship.subjectId()))
					byPerson.computeIfAbsent(relationship.targetId(), k -> new ArrayList<>())
						.add(relationship);
			}
			for(final RelationshipData.Event event : data.events()){
				//an event with a crowd (a census, a parish) says nothing about two of them in particular, and its pairs are quadratic
				if(event.participants().size() > MAX_PAIR_EVENT_PARTICIPANTS)
					continue;

				final List<String> people = event.participants().stream()
					.map(RelationshipData.Participant::personId)
					.distinct()
					.toList();
				for(int i = 0; i < people.size(); i ++)
					for(int j = i + 1; j < people.size(); j ++)
						byPairEvents.computeIfAbsent(pair(people.get(i), people.get(j)), k -> new ArrayList<>())
							.add(event);
			}
		}

		List<RelationshipData.Relationship> between(final String first, final String second){
			return byPair.getOrDefault(pair(first, second), List.of());
		}

		List<RelationshipData.Relationship> of(final String subjectId){
			return bySubject.getOrDefault(subjectId, List.of());
		}

		/** @return the relationships between individuals that have the individual as the subject or as the target */
		List<RelationshipData.Relationship> involving(final String personId){
			return byPerson.getOrDefault(personId, List.of());
		}

		/** @return the biological parents of the individual, as far as the relationships say (generic child included) */
		Set<String> biologicalParents(final String childId){
			final Set<String> parents = new LinkedHashSet<>();
			for(final RelationshipData.Relationship relationship : of(childId))
				if((CHILD.equals(relationship.type()) || BIOLOGICAL_CHILD.equals(relationship.type()))
						&& !relationship.targetId().equals(childId))
					parents.add(relationship.targetId());
			return parents;
		}

		List<RelationshipData.Event> eventsOf(final String first, final String second){
			return byPairEvents.getOrDefault(pair(first, second), List.of());
		}

	}

	private static String pair(final String first, final String second){
		return (first.compareTo(second) <= 0? first + "|" + second: second + "|" + first);
	}


	private static void checkSelf(final RelationshipData data, final List<RelationshipFinding> findings){
		for(final RelationshipData.Relationship relationship : data.relationships())
			if(relationship.subjectId().equals(relationship.targetId()))
				findings.add(finding(Diagnostic.Severity.ERROR, "self_relationship", List.of(relationship.subjectId(), relationship.id()),
					null, name(data, relationship.subjectId()), type(relationship.type()), relationship.id()));
	}

	/** A relationship whose type does not fit what it links (a spouse that is a group, a membership between two individuals). */
	private static void checkParticipants(final RelationshipData data, final List<RelationshipFinding> findings){
		for(final RelationshipData.Relationship relationship : data.relationships()){
			if(relationship.subjectId().equals(relationship.targetId()))
				continue;

			final Set<String> valid = validTypes(relationship.subjectKind(), relationship.targetKind());
			if(!valid.contains(relationship.type()))
				findings.add(finding(Diagnostic.Severity.ERROR, "invalid_for_participants",
					List.of(relationship.subjectId(), relationship.targetId(), relationship.id()), null,
					type(relationship.type()), kind(relationship.subjectKind()), kind(relationship.targetKind()), name(data, relationship.subjectId()),
					name(data, relationship.targetId()), relationship.id()));
		}
	}

	private static Set<String> validTypes(final RelationshipData.Kind subject, final RelationshipData.Kind target){
		if(subject == RelationshipData.Kind.INDIVIDUAL)
			return (target == RelationshipData.Kind.INDIVIDUAL? INDIVIDUAL_TO_INDIVIDUAL: INDIVIDUAL_TO_GROUP);
		return (target == RelationshipData.Kind.GROUP? GROUP_TO_GROUP: Set.of());
	}

	/** The same relationship written more than once (a pair of spouses written from both sides is the same relationship). */
	private static void checkDuplicates(final RelationshipData data, final List<RelationshipFinding> findings){
		final Map<String, List<RelationshipData.Relationship>> same = new LinkedHashMap<>();
		for(final RelationshipData.Relationship relationship : data.relationships()){
			if(relationship.subjectId().equals(relationship.targetId()))
				continue;

			//an association with a role is not symmetric: the role is the one of the subject, so the same two written from both sides
				//with different roles (e.g. "witness" and "newborn") are different relationships
			final String key = getKey(relationship);
			same.computeIfAbsent(key, k -> new ArrayList<>())
				.add(relationship);
		}

		for(final List<RelationshipData.Relationship> duplicates : same.values()){
			if(duplicates.size() < 2)
				continue;

			final RelationshipData.Relationship first = duplicates.getFirst();
			final List<String> ids = new ArrayList<>(List.of(first.subjectId(), first.targetId()));
			duplicates.forEach(r -> ids.add(r.id()));
			findings.add(finding(Diagnostic.Severity.WARNING, "duplicate_relationship", ids, null, name(data, first.subjectId()),
				name(data, first.targetId()), type(first.type()), duplicates.size(), idsOf(duplicates)));
		}
	}

	private static String getKey(final RelationshipData.Relationship relationship){
		final boolean hasRole = (ASSOCIATE.equals(relationship.type()) && relationship.role() != null
			&& !relationship.role().isBlank());
		final boolean symmetric = (SYMMETRIC_TYPES.contains(relationship.type()) && !hasRole);
		return (symmetric
			? pair(relationship.subjectId(), relationship.targetId())
			: relationship.subjectId() + ">" + relationship.targetId()) + "|" + relationship.type()
				+ (hasRole? "|" + relationship.role().strip().toLowerCase(Locale.ROOT): "");
	}

	private static void checkDates(final RelationshipData data, final List<RelationshipFinding> findings){
		for(final RelationshipData.Relationship relationship : data.relationships())
			if(relationship.from() != null && relationship.to() != null && relationship.to().isBefore(relationship.from()))
				findings.add(finding(Diagnostic.Severity.ERROR, "dates_reversed",
					List.of(relationship.subjectId(), relationship.targetId(), relationship.id()), null, type(relationship.type()),
					name(data, relationship.subjectId()), name(data, relationship.targetId()), relationship.fromText(), relationship.id()));
	}

	/**
	 * What the biological parentage cannot be together with: a child and the parent who are also spouses, and a parent who is also a
	 * sibling of the child (they share a biological parent). Both are provable, so errors, as in Validate File: only the
	 * {@code biological_child} type counts (a step-parent or an adoptive parent is not biological).
	 */
	private static void checkParentage(final RelationshipData data, final List<RelationshipFinding> findings){
		//the biological parents of each child, with the relationship that says so
		final Map<String, Map<String, List<String>>> parentsOf = new LinkedHashMap<>();
		final Map<String, List<String>> marriages = new HashMap<>();
		for(final RelationshipData.Relationship relationship : data.relationships()){
			if(relationship.subjectKind() != RelationshipData.Kind.INDIVIDUAL || relationship.targetKind() != RelationshipData.Kind.INDIVIDUAL
					|| relationship.subjectId().equals(relationship.targetId()))
				continue;

			if(BIOLOGICAL_CHILD.equals(relationship.type()))
				parentsOf.computeIfAbsent(relationship.subjectId(), k -> new LinkedHashMap<>())
					.computeIfAbsent(relationship.targetId(), k -> new ArrayList<>())
					.add(relationship.id());
			else if(MARRIAGE_TYPES.contains(relationship.type()))
				marriages.computeIfAbsent(pairKey(relationship.subjectId(), relationship.targetId()), k -> new ArrayList<>())
					.add(relationship.id());
		}

		for(final Map.Entry<String, Map<String, List<String>>> entry : new TreeMap<>(parentsOf).entrySet()){
			final String childId = entry.getKey();
			final Map<String, List<String>> parents = entry.getValue();
			for(final Map.Entry<String, List<String>> parent : parents.entrySet()){
				final String parentId = parent.getKey();
				final List<String> marriage = marriages.get(pairKey(childId, parentId));
				if(marriage != null){
					//every relationship of the pair is named, none is left out
					final List<String> ids = new ArrayList<>(List.of(childId, parentId));
					ids.addAll(parent.getValue());
					ids.addAll(marriage);
					findings.add(finding(Diagnostic.Severity.ERROR, "child_married_to_parent", ids, null, name(data, childId),
						name(data, parentId), Sentences.list(parent.getValue()), Sentences.list(marriage)));
				}

				final Map<String, List<String>> grandparents = parentsOf.get(parentId);
				if(grandparents == null)
					continue;

				final Set<String> shared = new LinkedHashSet<>(grandparents.keySet());
				shared.retainAll(parents.keySet());
				if(!shared.isEmpty()){
					final String commonId = shared.iterator().next();
					final List<String> ids = new ArrayList<>(List.of(childId, parentId, commonId));
					ids.addAll(parent.getValue());
					ids.addAll(grandparents.get(commonId));
					ids.addAll(parents.get(commonId));
					findings.add(finding(Diagnostic.Severity.ERROR, "sibling_and_parent", ids, null,
						name(data, childId), name(data, parentId), name(data, commonId), Sentences.list(parent.getValue()),
						Sentences.list(grandparents.get(commonId)), Sentences.list(parents.get(commonId))));
				}
			}
		}
	}

	/**
	 * Relationships between the same two individuals that a text refers to: the checks use the first one, and the text gives the
	 * identifier of every one, so that none is left out.
	 */
	private record Group(List<RelationshipData.Relationship> all){

		boolean isEmpty(){
			return all.isEmpty();
		}

		RelationshipData.Relationship first(){
			return all.getFirst();
		}

		/** @return the identifiers, to put in a text between brackets (several are separated by commas) */
		String ids(){
			return Sentences.list(idList());
		}

		List<String> idList(){
			return all.stream()
				.map(RelationshipData.Relationship::id)
				.toList();
		}

	}

	private static Group group(final Stream<RelationshipData.Relationship> candidates){
		return new Group(candidates.toList());
	}

	/** @return the identifiers of the relationships, to put in a text between brackets (several are separated by commas) */
	private static String idsOf(final List<RelationshipData.Relationship> relationships){
		return Sentences.list(relationships.stream()
			.map(RelationshipData.Relationship::id)
			.toList());
	}


	private static String pairKey(final String first, final String second){
		return (first.compareTo(second) <= 0? first + "|" + second: second + "|" + first);
	}

	/** The role of the subject says nothing more than the type does, for the relationships of the family. */
	private static void checkRoles(final RelationshipData data, final List<RelationshipFinding> findings){
		for(final RelationshipData.Relationship relationship : data.relationships())
			if(relationship.role() != null && !relationship.role().isBlank()
					&& (CHILD_TYPES.contains(relationship.type()) || PARTNER_TYPES.contains(relationship.type())))
				findings.add(finding(Diagnostic.Severity.INFORMATION, "unnecessary_role",
					List.of(relationship.subjectId(), relationship.targetId(), relationship.id()), null, type(relationship.type()),
					relationship.role(), name(data, relationship.subjectId()), name(data, relationship.targetId()), relationship.id()));
	}


	/**
	 * A child of the generic type, or recorded as biological, whose parent the evidence points to be something else: an adoption in
	 * which both took part, or a parent married to the other (biological) parent after the child was born, that is a step-parent.
	 *
	 * @param explained the relationships already given a suggestion, that the finding about the generic types leaves out
	 */
	private static void checkChildTypes(final RelationshipData data, final Index index,
			final List<RelationshipFinding> findings, final Set<String> explained){
		for(final RelationshipData.Relationship relationship : data.relationships()){
			if(!CHILD.equals(relationship.type()) && !BIOLOGICAL_CHILD.equals(relationship.type()))
				continue;
			if(relationship.subjectKind() != RelationshipData.Kind.INDIVIDUAL
					|| relationship.targetKind() != RelationshipData.Kind.INDIVIDUAL
					|| relationship.subjectId().equals(relationship.targetId()))
				continue;

			final String child = relationship.subjectId();
			final String parent = relationship.targetId();
			final boolean generic = CHILD.equals(relationship.type());

			final RelationshipData.Event adoption = index.eventsOf(child, parent).stream()
				.filter(e -> EVENT_ADOPTION.equals(e.type()))
				.findFirst()
				.orElse(null);
			if(adoption != null){
				findings.add(finding((generic? Diagnostic.Severity.INFORMATION: Diagnostic.Severity.WARNING),
					(generic? "suggest_adoptive": "conflicting_adoption"), List.of(child, parent, relationship.id(), adoption.id()),
					null, name(data, child), name(data, parent), adoption.id(), adoption.dateText(), relationship.id(), type(ADOPTIVE_CHILD))
					.withTypeChange(new RelationshipTypeChange(relationship.id(), ADOPTIVE_CHILD)));
				explained.add(relationship.id());
				continue;
			}

			if(generic){
				final RelationshipData.Person childPerson = data.persons().get(child);
				if(childPerson == null || childPerson.birth() == null)
					continue;

				for(final RelationshipData.Relationship other : index.of(child)){
					final String otherParent = other.targetId();
					if(otherParent.equals(parent) || other.id().equals(relationship.id())
							|| !(CHILD.equals(other.type()) || BIOLOGICAL_CHILD.equals(other.type())))
						continue;

					//the parent married the other parent when the child was already born
					final Group marriages = group(index.between(parent, otherParent).stream()
						.filter(u -> PARTNER_TYPES.contains(u.type()) && u.from() != null
							&& u.from().min() > childPerson.birth().max()));
					if(!marriages.isEmpty()){
						final List<String> ids = new ArrayList<>(List.of(child, parent, otherParent, relationship.id()));
						ids.addAll(marriages.idList());
						findings.add(finding(Diagnostic.Severity.INFORMATION, "suggest_step", ids, null, name(data, child),
							name(data, parent), name(data, otherParent), marriages.first().fromText(), relationship.id(), marriages.ids(), type(STEP_CHILD))
							.withTypeChange(new RelationshipTypeChange(relationship.id(), STEP_CHILD)));
						explained.add(relationship.id());
						break;
					}
				}
			}
		}
	}

	/** A spouse of the generic type: the banns and the license of the marriage say which kind of marriage it is, if they are known. */
	private static void checkSpouseTypes(final RelationshipData data, final Index index,
			final List<RelationshipFinding> findings, final Set<String> explained){
		for(final RelationshipData.Relationship relationship : data.relationships()){
			if(!SPOUSE.equals(relationship.type()) || relationship.subjectKind() != RelationshipData.Kind.INDIVIDUAL
					|| relationship.targetKind() != RelationshipData.Kind.INDIVIDUAL
					|| relationship.subjectId().equals(relationship.targetId()))
				continue;

			final List<RelationshipData.Event> events = index.eventsOf(relationship.subjectId(), relationship.targetId());
			//what the events and their sources say; if nothing, the period and the country, as a weak hint
			MarriageEvidence marriage = marriageEvidence(data, events);
			if(marriage == null)
				marriage = periodEvidence(data, relationship, events);
			if(marriage == null)
				continue;

			final String suggested = marriage.type();
			final String evidence = marriage.description();
			findings.add(finding(Diagnostic.Severity.INFORMATION, "suggest_spouse",
				List.of(relationship.subjectId(), relationship.targetId(), relationship.id()), null,
				name(data, relationship.subjectId()), name(data, relationship.targetId()), type(suggested), evidence, relationship.id())
				.withTypeChange(new RelationshipTypeChange(relationship.id(), suggested)));
			explained.add(relationship.id());
		}
	}

	/**
	 * @param type        the suggested type
	 * @param description what points to it, for the explanation
	 */
	private record MarriageEvidence(String type, String description){}

	/**
	 * The kind of marriage the events of a couple point to, only as a hint: the banns are announced by the church, and so are the
	 * marriage and the banns held in a place of the church (a parish) or in front of an officiant who is of the clergy (religious);
	 * the license is issued by the civil authority (civil). {@code null} if they do not tell, or they point to both.
	 */
	private static MarriageEvidence marriageEvidence(final RelationshipData data, final List<RelationshipData.Event> events){
		final List<String> religious = new ArrayList<>();
		if(events.stream().anyMatch(e -> EVENT_BANNS.equals(e.type())))
			religious.add(EVENT_BANNS);
		for(final RelationshipData.Event event : events){
			if(!EVENT_MARRIAGE.equals(event.type()) && !EVENT_BANNS.equals(event.type()))
				continue;

			if(event.placeId() != null && data.ecclesiasticalPlaces().contains(event.placeId()))
				religious.add(I18N.t("relationship.evidence.church_place"));
			for(final RelationshipData.Participant participant : event.participants())
				if(EventParticipationReader.ENUM_ROLE_OFFICIANT.equals(participant.role()) && data.clergy().contains(participant.personId()))
					religious.add(I18N.tf("relationship.evidence.clergy_officiant", name(data, participant.personId())));
		}
		//the title of a source of the marriage that says its kind ("marriage Rossi Mario + Bianchi Anna 18500112 religious")
		final List<String> civilSources = new ArrayList<>();
		for(final RelationshipData.Event event : events)
			if(EVENT_MARRIAGE.equals(event.type()) || EVENT_BANNS.equals(event.type()))
				for(final String title : event.sourceTitles()){
					final String lower = title.toLowerCase(Locale.ROOT);
					if(lower.endsWith(" religious"))
						religious.add(I18N.tf("relationship.evidence.source_title", title));
					else if(lower.endsWith(" civil"))
						civilSources.add(I18N.tf("relationship.evidence.source_title", title));
				}
		final boolean license = events.stream().anyMatch(e -> EVENT_LICENSE.equals(e.type()));
		final boolean civil = (license || !civilSources.isEmpty());
		if(religious.isEmpty() == !civil)
			return null;

		return (civil? new MarriageEvidence(CIVIL_SPOUSE, (license? EVENT_LICENSE: civilSources.getFirst()))
			: new MarriageEvidence(RELIGIOUS_SPOUSE, Sentences.list(religious.stream().distinct().toList())));
	}

	/** The first day of 1806, the year the civil marriage of the Napoleonic Kingdom of Italy came into force (a Julian Day Number). */
	private static final long NAPOLEONIC_CODE = LocalDate.of(1806, 1, 1).toEpochDay() + 2_440_588L;
	/** The first day of 1816, when the Napoleonic code ceased to apply in the states of the Restoration. */
	private static final long RESTORATION = LocalDate.of(1816, 1, 1).toEpochDay() + 2_440_588L;
	/** The first day of 1866, from which the civil marriage of the Kingdom of Italy applied (1871 in the Veneto). */
	private static final long KINGDOM_OF_ITALY = LocalDate.of(1866, 1, 1).toEpochDay() + 2_440_588L;

	/**
	 * A weak hint, when the events and their sources say nothing: in Italy only the religious marriage was recognised before the
	 * Napoleonic code (1806) and from the Restoration (1816) until the Kingdom of Italy (1866), so a marriage dated in those periods in a
	 * place of Italy was most probably a religious one. It is a hint about the law of the territory, not evidence about this marriage: the
	 * dates and the territory must be checked, so it says so.
	 *
	 * @return {@code null} if the place is not in Italy, or the date is unknown or in another period
	 */
	private static MarriageEvidence periodEvidence(final RelationshipData data, final RelationshipData.Relationship relationship,
			final List<RelationshipData.Event> events){
		DateRange date = relationship.from();
		String dateText = relationship.fromText();
		String placeId = null;
		for(final RelationshipData.Event event : events)
			if(EVENT_MARRIAGE.equals(event.type()) && event.placeId() != null){
				placeId = event.placeId();
				if(date == null){
					date = event.date();
					dateText = event.dateText();
				}
				break;
			}
		if(date == null || placeId == null)
			return null;

		final String country = data.countries().get(placeId);
		if(!"italia".equals(country) && !"italy".equals(country))
			return null;

		final boolean beforeCode = (date.max() < NAPOLEONIC_CODE);
		final boolean restoration = (date.min() >= RESTORATION && date.max() < KINGDOM_OF_ITALY);
		return ((beforeCode || restoration)
			? new MarriageEvidence(RELIGIOUS_SPOUSE, I18N.tf("relationship.evidence.period_italy", dateText))
			: null);
	}

	/**
	 * The relationships of a generic type that the evidence does not help to specify: one finding for each of them
	 * (an import from GEDCOM gives the generic type to every marriage that does not say which kind it is), grouped by kind in the palette.
	 */
	private static void checkGenericTypes(final RelationshipData data, final List<RelationshipFinding> findings,
			final Set<String> explained){
		for(final String type : List.of(SPOUSE, CHILD)){
			final List<RelationshipData.Relationship> generic = data.relationships().stream()
				.filter(r -> type.equals(r.type()) && !explained.contains(r.id())
					&& r.subjectKind() == RelationshipData.Kind.INDIVIDUAL && r.targetKind() == RelationshipData.Kind.INDIVIDUAL
					&& !r.subjectId().equals(r.targetId()))
				.toList();
			if(generic.isEmpty())
				continue;

			for(final RelationshipData.Relationship relationship : generic){
				final List<String> ids = List.of(relationship.subjectId(), relationship.targetId(), relationship.id());
				final Object[] arguments = {name(data, relationship.subjectId()), name(data, relationship.targetId()), relationship.id()};
				findings.add(new RelationshipFinding(new Diagnostic(Diagnostic.Severity.INFORMATION, AssistantCategory.RELATIONSHIPS,
					I18N.tf("relationship.generic_" + type + ".title", arguments),
					I18N.tf("relationship.generic_" + type + ".explanation", arguments),
					ids, null, DiagnosticKeys.of("relationship.generic_" + type, ids)), null));
			}
		}
	}

	/** A marriage event of two individuals that no relationship of marriage links. */
	private static void checkMissingMarriages(final RelationshipData data, final Index index,
			final List<RelationshipFinding> findings){
		final Map<String, List<RelationshipData.Event>> marriages = new LinkedHashMap<>();
		final Map<String, List<String>> couples = new LinkedHashMap<>();
		for(final RelationshipData.Event event : data.events()){
			if(!EVENT_MARRIAGE.equals(event.type()))
				continue;

			final List<String> principals = event.participants().stream()
				.filter(RelationshipData.Participant::principal)
				.map(RelationshipData.Participant::personId)
				.filter(data.persons()::containsKey)
				.distinct()
				.toList();
			if(principals.size() != 2)
				continue;

			final String key = pair(principals.get(0), principals.get(1));
			marriages.computeIfAbsent(key, k -> new ArrayList<>())
				.add(event);
			couples.putIfAbsent(key, principals);
		}

		for(final Map.Entry<String, List<RelationshipData.Event>> entry : marriages.entrySet()){
			final List<String> couple = couples.get(entry.getKey());
			final boolean linked = index.between(couple.get(0), couple.get(1)).stream()
				.anyMatch(r -> MARRIAGE_TYPES.contains(r.type()));
			if(linked)
				continue;

			final List<String> ids = new ArrayList<>(couple);
			entry.getValue().forEach(e -> ids.add(e.id()));
			final MarriageEvidence evidence = marriageEvidence(data, index.eventsOf(couple.get(0), couple.get(1)));
			final String type = (evidence != null? evidence.type(): null);
			findings.add(finding(Diagnostic.Severity.INFORMATION, "marriage_without_relationship", ids,
				new RelationshipDraft(couple.get(0), couple.get(1), type, entry.getValue().getFirst().id(), true), name(data, couple.get(0)),
				name(data, couple.get(1)),
				entry.getValue().getFirst().dateText(), entry.getValue().getFirst().id()));
		}
	}

	/** An engagement that the marriage of the couple has not closed. */
	private static void checkEngagements(final RelationshipData data, final Index index, final List<RelationshipFinding> findings){
		for(final RelationshipData.Relationship engagement : data.relationships()){
			if(!ENGAGED_PARTNER.equals(engagement.type()) || engagement.ended() || engagement.to() != null
					|| engagement.subjectKind() != RelationshipData.Kind.INDIVIDUAL
					|| engagement.targetKind() != RelationshipData.Kind.INDIVIDUAL)
				continue;

			final String first = engagement.subjectId();
			final String second = engagement.targetId();
			final Group marriages = group(index.between(first, second).stream()
				.filter(r -> MARRIAGE_TYPES.contains(r.type())));
			final RelationshipData.Event event = (marriages.isEmpty()
				? index.eventsOf(first, second).stream().filter(e -> EVENT_MARRIAGE.equals(e.type())).findFirst().orElse(null)
				: null);
			if(marriages.isEmpty() && event == null)
				continue;

			final List<String> ids = new ArrayList<>(List.of(first, second, engagement.id()));
			if(!marriages.isEmpty())
				ids.addAll(marriages.idList());
			else
				ids.add(event.id());
			findings.add(finding(Diagnostic.Severity.INFORMATION, "open_engagement", ids, null, name(data, first),
				name(data, second), engagement.id(), (!marriages.isEmpty()? marriages.ids(): event.id())));
		}
	}


	/**
	 * The spouse of a parent that has no relationship with the child: it may be another parent (the relationship is missing), a
	 * step-parent, or nothing to do with the child. It is a question, not an error: the draft starts the relationship without a type,
	 * for the researcher to choose it. A union that ended before the child was born is not asked about.
	 */
	private static void checkPartnersOfParents(final RelationshipData data, final Index index, final List<RelationshipFinding> findings){
		final Set<String> asked = new LinkedHashSet<>();
		//a child with two biological parents already has the ones it can have: another partner of a parent is not a missing parent
		final Map<String, Set<String>> biologicalParents = new HashMap<>();
		for(final RelationshipData.Relationship tie : data.relationships())
			if((BIOLOGICAL_CHILD.equals(tie.type()) || RelationshipReader.ENUM_TYPE_CHILD.equals(tie.type()))
					&& tie.subjectKind() == RelationshipData.Kind.INDIVIDUAL && tie.targetKind() == RelationshipData.Kind.INDIVIDUAL)
				biologicalParents.computeIfAbsent(tie.subjectId(), k -> new LinkedHashSet<>())
					.add(tie.targetId());
		for(final RelationshipData.Relationship tie : data.relationships()){
			if(!CHILD_TYPES.contains(tie.type()) || tie.subjectKind() != RelationshipData.Kind.INDIVIDUAL
					|| tie.targetKind() != RelationshipData.Kind.INDIVIDUAL || tie.subjectId().equals(tie.targetId()))
				continue;

			final String child = tie.subjectId();
			final String parent = tie.targetId();
			final RelationshipData.Person childPerson = data.persons().get(child);
			for(final RelationshipData.Relationship union : index.involving(parent)){
				if(!MARRIAGE_TYPES.contains(union.type()))
					continue;

				final String partner = (union.subjectId().equals(parent)? union.targetId(): union.subjectId());
				if(partner.equals(child) || partner.equals(parent) || !data.persons().containsKey(partner)
						|| !index.between(child, partner).isEmpty() || !asked.add(child + ">" + partner))
					continue;
				if(union.to() != null && childPerson != null && childPerson.birth() != null && union.to().max() < childPerson.birth().min())
					continue;
				if(biologicalParents.getOrDefault(child, Set.of()).size() >= 2)
					continue;
				//a partner who died before the child was conceived can be neither another parent nor a step-parent
				final RelationshipData.Person partnerPerson = data.persons().get(partner);
				if(partnerPerson != null && partnerPerson.death() != null && childPerson != null && childPerson.birth() != null
						&& partnerPerson.death().max() + GESTATION_DAYS < childPerson.birth().min())
					continue;

				findings.add(finding(Diagnostic.Severity.INFORMATION, "partner_of_parent_not_linked",
					List.of(child, partner, parent, union.id()), new RelationshipDraft(child, partner, null), name(data, child),
					name(data, partner), name(data, parent), union.id()));
			}
		}
	}

	/**
	 * Who declared a birth (the informant) and has no relationship with the child: often a parent, but it may be a relative, the
	 * midwife or a neighbour, so it is a question. The protocol does not let a role say kinship, so nothing is concluded from it: the
	 * draft starts the relationship with no type, cites what the birth event cites, and the researcher chooses. An informant who was
	 * certainly born after the child is not asked about.
	 */
	private static void checkBirthInformants(final RelationshipData data, final Index index, final List<RelationshipFinding> findings){
		final Set<String> asked = new LinkedHashSet<>();
		for(final RelationshipData.Event event : data.events()){
			if(!EventReader.ENUM_TYPE_BIRTH.equals(event.type()))
				continue;

			final List<String> children = event.participants().stream()
				.filter(RelationshipData.Participant::principal)
				.map(RelationshipData.Participant::personId)
				.distinct()
				.toList();
			if(children.size() != 1)
				continue;

			final String child = children.getFirst();
			final RelationshipData.Person childPerson = data.persons().get(child);
			for(final RelationshipData.Participant participant : event.participants()){
				final String informant = participant.personId();
				if(participant.principal() || !INFORMANT_ROLE.equals(participant.role()) || informant.equals(child))
					continue;

				final RelationshipData.Person informantPerson = data.persons().get(informant);
				if(informantPerson == null || !index.between(child, informant).isEmpty() || !asked.add(child + ">" + informant))
					continue;
				if(childPerson != null && childPerson.birth() != null && informantPerson.birth() != null
						&& childPerson.birth().max() < informantPerson.birth().min())
					continue;

				findings.add(finding(Diagnostic.Severity.INFORMATION, "birth_informant_not_linked",
					List.of(child, informant, event.id()), new RelationshipDraft(child, informant, null, event.id(), false),
					name(data, child), name(data, informant), event.id()));
			}
		}
	}

	/**
	 * The associations of two individuals that say nothing: one without a role between two individuals already linked by a
	 * relationship of the family. The role is free text, in any language, and is never interpreted.
	 */
	private static void checkAssociates(final RelationshipData data, final Index index, final List<RelationshipFinding> findings){
		for(final RelationshipData.Relationship relationship : data.relationships()){
			if(!ASSOCIATE.equals(relationship.type()) || relationship.subjectKind() != RelationshipData.Kind.INDIVIDUAL
					|| relationship.targetKind() != RelationshipData.Kind.INDIVIDUAL
					|| relationship.subjectId().equals(relationship.targetId()))
				continue;


			final Group families = group(index.between(relationship.subjectId(), relationship.targetId()).stream()
				.filter(r -> CHILD_TYPES.contains(r.type()) || PARTNER_TYPES.contains(r.type())));
			//an association with a role says something that the tie does not (a witness, a ward, the birth it took part in): only one
			//without a role adds nothing to the tie of the family
			if(!families.isEmpty() && (relationship.role() == null || relationship.role().isBlank())){
				final List<String> tieIds = new ArrayList<>(List.of(relationship.subjectId(), relationship.targetId(), relationship.id()));
				tieIds.addAll(families.idList());
				findings.add(finding(Diagnostic.Severity.INFORMATION, "associate_redundant", tieIds, null,
					name(data, relationship.subjectId()), name(data, relationship.targetId()), type(families.first().type()), relationship.id(),
					families.ids()));
			}
		}
	}

	private static String name(final RelationshipData data, final String id){
		final RelationshipData.Person person = data.persons().get(id);
		if(person != null)
			return person.name();

		return data.groups().getOrDefault(id, id);
	}

	/**
	 * @param draft the relationship that would settle the finding ({@code null} if there is none)
	 */
	private static RelationshipFinding finding(final Diagnostic.Severity severity, final String key, final List<String> recordIds,
			final RelationshipDraft draft, final Object... arguments){
		//the key is made of the stable values (the enum), the texts of the language of the user
		final Object[] stable = Arrays.stream(arguments).map(a -> a instanceof Enumerated e? e.value(): a).toArray();
		final Object[] display = Arrays.stream(arguments).map(a -> a instanceof Enumerated e? e.label(): a).toArray();
		return new RelationshipFinding(new Diagnostic(severity, AssistantCategory.RELATIONSHIPS,
			I18N.tf("relationship." + key + ".title", display), I18N.tf("relationship." + key + ".explanation", display),
			recordIds, null, DiagnosticKeys.of("relationship." + key, recordIds, stable)), draft);
	}

	/** An enumerated value (a relationship type, a kind of participant) that is shown translated and keyed as it is. */
	private record Enumerated(String prefix, String value){

		String label(){
			return I18N.t(prefix + value, value);
		}

	}

	private static Enumerated type(final String type){
		return new Enumerated("enum.relationship.type.", type);
	}

	private static Enumerated kind(final RelationshipData.Kind kind){
		return new Enumerated("enum.relationship.kind.", kind.name().toLowerCase(Locale.ROOT));
	}

}

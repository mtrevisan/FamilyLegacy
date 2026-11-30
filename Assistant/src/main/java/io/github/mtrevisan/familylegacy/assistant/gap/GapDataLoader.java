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
package io.github.mtrevisan.familylegacy.assistant.gap;

import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.familylegacy.assistant.PlaceAncestors;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.ConclusionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentityHypothesisReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchActivityReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchQuestionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchTaskReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateRange;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


/**
 * Reads from the model what the research gap checks need. The individuals hidden by the privacy settings are left out, as they are from
 * the views.
 */
public final class GapDataLoader{

	private static final String TAG_FOLLOW_UP = ResearchActivityReader.TAG_FOLLOW_UP;
	/** How many repositories of the relatives are kept for an individual. */
	private static final int MAX_LEADS = 6;
	private static final long UNIX_EPOCH_JDN = 2_440_588L;
	/** The place of an event is the place of the place citation of the event. */
	private static final String EVENT_PLACE = FLEFRecordHelper.composePath(PlaceReader.TYPE, PlaceReader.TYPE);


	private GapDataLoader(){}


	public static GapData load(final FLEFModel model, final LocalDate today){
		final Map<String, FLEFRecord> filteredIndividuals = new LinkedHashMap<>();
		final List<FLEFRecord> individuals = model.getRecordsByType(IndividualReader.TYPE);
		for(final FLEFRecord individual : individuals)
			if(individual.getId() != null && !PrivacyService.isHidden(model, individual))
				filteredIndividuals.put(individual.getId(), individual);

		final Map<String, List<String>> principals = new HashMap<>();
		final Map<String, Set<String>> eventsOfPerson = new HashMap<>();
		final Map<String, Integer> participationSources = new HashMap<>();
		final Map<String, Set<String>> sourcesOfPerson = new HashMap<>();
		for(final FLEFRecord individual : filteredIndividuals.values())
			collectSources(individual, sourcesOfPerson.computeIfAbsent(individual.getId(), k -> new LinkedHashSet<>()));
		final List<FLEFRecord> eventParticipations = model.getRecordsByType(EventParticipationReader.TYPE);
		for(final FLEFRecord eventParticipation : eventParticipations){
			final String personId = armValue(FLEFRecordHelper.findChild(eventParticipation, EventParticipationReader.TAG_PARTICIPANT));
			final String eventId = FLEFRecordHelper.getChildValue(eventParticipation, EventParticipationReader.TAG_EVENT);
			final String role = FLEFRecordHelper.getChildValue(eventParticipation, EventParticipationReader.TAG_ROLE);
			if(personId == null || eventId == null || !filteredIndividuals.containsKey(personId)
					|| (role != null && !EventParticipationReader.ENUM_ROLE_PRINCIPAL.equals(role)))
				continue;

			principals.computeIfAbsent(eventId, k -> new ArrayList<>())
				.add(personId);
			collectSources(eventParticipation, sourcesOfPerson.get(personId));
			participationSources.merge(eventId, FLEFRecordHelper.findChildren(eventParticipation, EventParticipationReader.TAG_SOURCE).size(),
				Integer::sum);
			eventsOfPerson.computeIfAbsent(personId, k -> new HashSet<>())
				.add(eventId);
		}

		final List<GapData.Event> events = new ArrayList<>();
		final Map<String, Integer> birthYears = new HashMap<>();
		final Map<String, Integer> deathYears = new HashMap<>();
		final Set<String> withBirth = new HashSet<>();
		final Set<String> withDeath = new HashSet<>();
		final Set<String> withCensus = new HashSet<>();
		final Map<String, Set<String>> placesOfPerson = new HashMap<>();
		final Map<String, Set<String>> placeIdsOfPerson = new HashMap<>();
		for(final Map.Entry<String, List<String>> entry : principals.entrySet()){
			final FLEFRecord event = model.getRecordById(entry.getKey());
			if(!EventReader.isOfType(event))
				continue;

			final String type = EventReader.extractType(event);
			//a source may cite the event, the participation of its principals or the principals themselves: any of them backs the event
			int sources = FLEFRecordHelper.findChildren(event, EventReader.TAG_SOURCE).size()
				+ participationSources.getOrDefault(entry.getKey(), 0);
			for(final String personId : entry.getValue())
				sources += FLEFRecordHelper.findChildren(filteredIndividuals.get(personId), IndividualReader.TAG_SOURCE).size();
			events.add(new GapData.Event(entry.getKey(), type, sources, entry.getValue()));
			for(final String personId : entry.getValue())
				collectSources(event, sourcesOfPerson.get(personId));
			final String placeId = FLEFRecordHelper.getChildValue(event, EVENT_PLACE);
			if(placeId != null)
				for(final String personId : entry.getValue())
					placeIdsOfPerson.computeIfAbsent(personId, k -> new HashSet<>())
						.add(placeId);
			final String placeName = (EventReader.ENUM_TYPE_BIRTH.equals(type)? null: placeName(model, event));
			if(placeName != null)
				for(final String personId : entry.getValue())
					placesOfPerson.computeIfAbsent(personId, k -> new TreeSet<>())
						.add(placeName);
			for(final String personId : entry.getValue())
				if(EventReader.ENUM_TYPE_BIRTH.equals(type)){
					withBirth.add(personId);
					final Integer year = year(event);
					if(year != null)
						birthYears.merge(personId, year, Math::min);
				}
				else if(EventReader.ENUM_TYPE_DEATH.equals(type)){
					withDeath.add(personId);
					final Integer year = year(event);
					if(year != null)
						deathYears.merge(personId, year, Math::min);
				}
				else if(EventReader.ENUM_TYPE_CENSUS.equals(type))
					withCensus.add(personId);
		}

		final Set<String> withResidence = new HashSet<>();
		final List<FLEFRecord> individualAttributes = model.getRecordsByType(IndividualAttributeReader.TYPE);
		for(final FLEFRecord individualAttribute : individualAttributes){
			if(!IndividualAttributeReader.ENUM_TYPE_RESIDENCE.equals(FLEFRecordHelper.getChildValue(individualAttribute, IndividualAttributeReader.TAG_TYPE)))
				continue;

			final String personId = FLEFRecordHelper.getChildValue(individualAttribute, IndividualAttributeReader.TAG_INDIVIDUAL);
			withResidence.add(personId);
			//the place of a residence is a place where the individual is known to have been, as the place of an event
			if(!filteredIndividuals.containsKey(personId))
				continue;

			final String placeId = FLEFRecordHelper.getChildValue(individualAttribute, EVENT_PLACE);
			if(placeId != null)
				placeIdsOfPerson.computeIfAbsent(personId, k -> new HashSet<>())
					.add(placeId);
			final String placeName = placeName(model, individualAttribute);
			if(placeName != null)
				placesOfPerson.computeIfAbsent(personId, k -> new TreeSet<>())
					.add(placeName);
		}

		final List<GapData.ParentLink> parents = new ArrayList<>();
		final List<GapData.Union> unions = new ArrayList<>();
		final List<FLEFRecord> relationships = model.getRecordsByType(RelationshipReader.TYPE);
		for(final FLEFRecord relationship : relationships){
			final String type = RelationshipReader.extractType(relationship);
			final String subject = relationship.extractReferencedId(RelationshipReader.TAG_SUBJECT, IndividualReader.TYPE);
			final String target = relationship.extractReferencedId(RelationshipReader.TAG_TARGET, IndividualReader.TYPE);
			if(type == null || subject == null || target == null || !filteredIndividuals.containsKey(subject) || !filteredIndividuals.containsKey(target))
				continue;

			collectSources(relationship, sourcesOfPerson.get(subject));
			collectSources(relationship, sourcesOfPerson.get(target));
			//the subject of a relationship of descent is the child, the target the parent
			if(RelationshipReader.isTypeChild(type))
				parents.add(new GapData.ParentLink(subject, target, FLEFRecordHelper.findChildren(relationship, RelationshipReader.TAG_SOURCE).size()));
			else if(RelationshipReader.isTypePartner(type))
				unions.add(new GapData.Union(subject, target, FLEFRecordHelper.findChildren(relationship, RelationshipReader.TAG_SOURCE).size()));
		}

		final Map<String, Set<String>> repositoriesOfPlace = repositoriesByPlace(model);
		final Map<String, Set<String>> ancestors = (repositoriesOfPlace.isEmpty()? Map.of(): PlaceAncestors.of(model));
		final Map<String, List<Relative>> relatives = relativesOf(parents, unions);
		final Map<String, String> names = new HashMap<>();
		for(final FLEFRecord individual : filteredIndividuals.values()){
			final String name = IndividualReader.extractPrimaryFullname(individual);
			names.put(individual.getId(), (name != null && !name.isBlank()? name: individual.getId()));
		}
		final Map<String, GapData.Person> persons = new LinkedHashMap<>();
		for(final FLEFRecord individual : filteredIndividuals.values()){
			final String id = individual.getId();
			final List<String> repositories = repositoriesOf(placeIdsOfPerson.getOrDefault(id, Set.of()), repositoriesOfPlace, ancestors);
			final List<GapData.RepositoryLead> leads = new ArrayList<>();
			final Set<String> seen = new HashSet<>(repositories);
			for(final Relative relative : relatives.getOrDefault(id, List.of()))
				for(final String repository : repositoriesOf(placeIdsOfPerson.getOrDefault(relative.id(), Set.of()), repositoriesOfPlace, ancestors))
					if(leads.size() < MAX_LEADS && seen.add(repository))
						leads.add(new GapData.RepositoryLead(repository, names.get(relative.id()) + " [" + relative.id() + "]", relative.relation()));
			persons.put(id, new GapData.Person(id, names.get(id), birthYears.get(id),
				withBirth.contains(id), withDeath.contains(id), withResidence.contains(id), withCensus.contains(id),
				eventsOfPerson.getOrDefault(id, Set.of()).size(), List.copyOf(placesOfPerson.getOrDefault(id, Set.of())), deathYears.get(id),
				repositories).withLeads(kindsOf(model, sourcesOfPerson.getOrDefault(id, Set.of())), leads));
		}

		return loadResearch(model, today, persons, events, parents, unions);
	}


	/** The relatives of an individual that are looked at for the places where its records may be: parents, partners and children. */
	private record Relative(String id, String relation){}

	private static Map<String, List<Relative>> relativesOf(final List<GapData.ParentLink> parents, final List<GapData.Union> unions){
		final Map<String, List<Relative>> relatives = new HashMap<>();
		for(final GapData.ParentLink link : parents){
			relatives.computeIfAbsent(link.childId(), k -> new ArrayList<>()).add(new Relative(link.parentId(), GapData.RELATION_PARENT));
			relatives.computeIfAbsent(link.parentId(), k -> new ArrayList<>()).add(new Relative(link.childId(), GapData.RELATION_CHILD));
		}
		for(final GapData.Union union : unions){
			relatives.computeIfAbsent(union.firstId(), k -> new ArrayList<>()).add(new Relative(union.secondId(), GapData.RELATION_PARTNER));
			relatives.computeIfAbsent(union.secondId(), k -> new ArrayList<>()).add(new Relative(union.firstId(), GapData.RELATION_PARTNER));
		}
		return relatives;
	}

	/** @return the kinds of the sources (the sources with no known kind are left out) */
	private static Set<String> kindsOf(final FLEFModel model, final Set<String> sourceIds){
		final Set<String> kinds = new HashSet<>();
		for(final String sourceId : sourceIds){
			final FLEFRecord source = model.getRecordById(sourceId);
			final String kind = (SourceReader.isOfType(source)? SourceReader.extractKind(source): null);
			if(notBlank(kind))
				kinds.add(kind.strip());
		}
		return kinds;
	}

	/** Adds the identifiers of the sources that a record cites. */
	private static void collectSources(final FLEFRecord record, final Set<String> out){
		if(out == null)
			return;

		for(final FLEFRecord child : record.getChildren()){
			if(!SourceCitationReader.TAG_SOURCE.equalsIgnoreCase(child.getTag()))
				continue;

			final String sourceId = FLEFRecordHelper.getChildValue(child, SourceCitationReader.TAG_SOURCE);
			if(sourceId != null)
				out.add(sourceId);
			else{
				//the nested form: source { source S1 }
				final FLEFRecord inner = FLEFRecordHelper.findChild(child, SourceCitationReader.TAG_SOURCE);
				final String value = (inner == null? null: (inner.getTheOnlyChild() != null? inner.getTheOnlyChild().getValue(): inner.getValue()));
				if(value != null)
					out.add(value);
			}
		}
	}

	/** @return the identity hypotheses between two individuals, and whether a conclusion evaluates each */
	private static List<GapData.Hypothesis> loadHypotheses(final FLEFModel model, final Map<String, GapData.Person> persons){
		final Set<String> evaluated = new HashSet<>();
		final List<FLEFRecord> conclusions = model.getRecordsByType(ConclusionReader.TYPE);
		for(final FLEFRecord conclusion : conclusions)
			for(final FLEFRecord target : FLEFRecordHelper.findChildren(conclusion, ConclusionReader.TAG_RESOLVES))
				if(armValue(target) != null)
					evaluated.add(armValue(target));

		final List<GapData.Hypothesis> hypotheses = new ArrayList<>();
		final List<FLEFRecord> records = model.getRecordsByType(IdentityHypothesisReader.TYPE);
		for(final FLEFRecord hypothesis : records){
			final List<String> candidates = new ArrayList<>();
			for(final FLEFRecord identity : FLEFRecordHelper.findChildren(hypothesis, IdentityHypothesisReader.TAG_IDENTITY))
				if(!identity.getChildren().isEmpty()
						&& IdentityHypothesisReader.TAG_IDENTITY_INDIVIDUAL.equals(identity.getChildren().getFirst().getTag())
						&& armValue(identity) != null)
					candidates.add(armValue(identity));
			if(hypothesis.getId() != null && candidates.size() == 2 && persons.containsKey(candidates.get(0)) && persons.containsKey(candidates.get(1)))
				hypotheses.add(new GapData.Hypothesis(hypothesis.getId(), candidates.get(0), candidates.get(1),
					FLEFRecordHelper.getChildValue(hypothesis, IdentityHypothesisReader.TAG_CONFIDENCE), evaluated.contains(hypothesis.getId())));
		}
		return hypotheses;
	}

	private static GapData loadResearch(final FLEFModel model, final LocalDate today, final Map<String, GapData.Person> persons,
			final List<GapData.Event> events, final List<GapData.ParentLink> parents, final List<GapData.Union> unions){
		final List<GapData.Question> filteredQuestions = new ArrayList<>();
		final List<FLEFRecord> questions = model.getRecordsByType(ResearchQuestionReader.TYPE);
		for(final FLEFRecord question : questions)
			if(question.getId() != null)
				filteredQuestions.add(new GapData.Question(question.getId(), ResearchQuestionReader.extractTitle(question),
					ResearchQuestionReader.extractStatus(question), notBlank(FLEFRecordHelper.getChildValue(question,
						ResearchQuestionReader.TAG_CONCLUSION)),
					targets(question)));

		final List<FLEFRecord> activityRecords = model.getRecordsByType(ResearchActivityReader.TYPE);
		final List<FLEFRecord> taskRecords = model.getRecordsByType(ResearchTaskReader.TYPE);
		final Set<String> parentActivities = new HashSet<>();
		for(final FLEFRecord activity : activityRecords){
			final String parent = FLEFRecordHelper.getChildValue(activity, ResearchActivityReader.TAG_PARENT_ACTIVITY);
			if(parent != null)
				parentActivities.add(parent);
		}
		final Set<String> activitiesWithTasks = new HashSet<>();
		for(final FLEFRecord task : taskRecords){
			final String createdBy = FLEFRecordHelper.getChildValue(task, ResearchTaskReader.TAG_CREATED_BY);
			if(createdBy != null)
				activitiesWithTasks.add(createdBy);
		}

		final List<GapData.Activity> activities = new ArrayList<>();
		for(final FLEFRecord activity : activityRecords)
			if(activity.getId() != null)
				activities.add(new GapData.Activity(activity.getId(), ResearchActivityReader.extractAction(activity),
					ResearchActivityReader.extractStatus(activity), ResearchActivityReader.extractResult(activity),
					values(activity, ResearchActivityReader.TAG_QUESTION),
					!FLEFRecordHelper.findChildren(activity, TAG_FOLLOW_UP).isEmpty() || activitiesWithTasks.contains(activity.getId()),
					parentActivities.contains(activity.getId())));

		final List<GapData.Task> tasks = new ArrayList<>();
		for(final FLEFRecord task : taskRecords)
			if(task.getId() != null)
				tasks.add(new GapData.Task(task.getId(), ResearchTaskReader.extractDescription(task), ResearchTaskReader.extractStatus(task),
					ResearchTaskReader.extractPriority(task), due(FLEFRecordHelper.getChildValue(task, ResearchTaskReader.TAG_DUE_DATE)),
					values(task, ResearchTaskReader.TAG_QUESTION)));

		return new GapData(today, persons, events, parents, unions, filteredQuestions, activities, tasks, loadHypotheses(model, persons));
	}


	/** @return the names of the repositories, by the identifier of the place they are placed at (the repositories with no place or no name are left out) */
	private static Map<String, Set<String>> repositoriesByPlace(final FLEFModel model){
		final Map<String, Set<String>> repositories = new HashMap<>();
		final List<FLEFRecord> records = model.getRecordsByType(RepositoryReader.TYPE);
		for(final FLEFRecord repository : records){
			final String placeId = FLEFRecordHelper.getChildValue(repository, EVENT_PLACE);
			final String name = RepositoryReader.extractPrimaryName(repository);
			if(placeId != null && notBlank(name))
				repositories.computeIfAbsent(placeId, k -> new TreeSet<>())
					.add(name);
		}
		return repositories;
	}

	/** @return the repositories at the places, or at the places that contain them */
	private static List<String> repositoriesOf(final Set<String> placeIds, final Map<String, Set<String>> repositoriesOfPlace,
			final Map<String, Set<String>> ancestors){
		final Set<String> names = new TreeSet<>();
		for(final String placeId : placeIds){
			names.addAll(repositoriesOfPlace.getOrDefault(placeId, Set.of()));
			for(final String ancestor : ancestors.getOrDefault(placeId, Set.of()))
				names.addAll(repositoriesOfPlace.getOrDefault(ancestor, Set.of()));
		}
		return List.copyOf(names);
	}

	/** @return the primary name of the place of an event, or {@code null} if the event has no place or it has no name */
	/** @return the primary name of the place of an event or of an attribute, or {@code null} */
	private static String placeName(final FLEFModel model, final FLEFRecord record){
		final String placeId = FLEFRecordHelper.getChildValue(record, EVENT_PLACE);
		if(placeId == null)
			return null;

		final FLEFRecord place = model.getRecordById(placeId);
		if(!PlaceReader.isOfType(place))
			return null;

		final String name = PlaceReader.extractPrimaryName(place);
		return (notBlank(name)? name: null);
	}

	private static List<String> values(final FLEFRecord record, final String tag){
		final List<String> values = new ArrayList<>();
		for(final FLEFRecord child : FLEFRecordHelper.findChildren(record, tag))
			if(child.getValue() != null)
				values.add(child.getValue());
		return values;
	}

	/** @return the records a question is about: each target is a "oneof" that holds one reference */
	private static List<String> targets(final FLEFRecord question){
		final List<String> targets = new ArrayList<>();
		for(final FLEFRecord target : FLEFRecordHelper.findChildren(question, ResearchQuestionReader.TAG_TARGET)){
			final String id = armValue(target);
			if(id != null)
				targets.add(id);
		}
		return targets;
	}

	private static boolean notBlank(final String text){
		return (text != null && !text.isBlank());
	}

	/** @return the day a task is due (an ISO date), or {@code null} if there is none or it cannot be read */
	private static DateRange due(final String text){
		if(!notBlank(text))
			return null;

		try{
			return DateRange.day(LocalDate.parse(text.strip().substring(0, Math.min(10, text.strip().length()))).toEpochDay()
				+ UNIX_EPOCH_JDN);
		}
		catch(final DateTimeParseException ignored){
			return null;
		}
	}

	/** @return the year of the date of an event, or {@code null} if it has none, or not a bounded one */
	private static Integer year(final FLEFRecord event){
		final List<FLEFRecord> dates = FLEFRecordHelper.extractStructures(event, EventReader.TAG_DATE);
		if(dates.isEmpty())
			return null;

		try{
			final DateRange range = DateRange.of(DateNormalizer.normalize(dates.getFirst()));
			return (range != null && range.min() != Long.MIN_VALUE
				? CalendarType.jdnToProlepticGregorianLocalDate(range.min()).getYear()
				: null);
		}
		catch(final RuntimeException ignored){
			return null;
		}
	}

	/** @return the value of the alternative a "oneof" holds (an Xref), or {@code null} */
	private static String armValue(final FLEFRecord union){
		return (union == null || union.getChildren().isEmpty()? null: union.getChildren().getFirst().getValue());
	}

}

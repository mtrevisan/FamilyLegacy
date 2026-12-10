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
package io.github.mtrevisan.familylegacy.assistant.conclusion;

import io.github.mtrevisan.familylegacy.assistant.PlaceAncestors;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.ConclusionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentityHypothesisReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.Name;
import io.github.mtrevisan.familylegacy.io.model.readers.NameAnatomyService;
import io.github.mtrevisan.familylegacy.io.model.readers.NamePart;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateRange;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.CancellationException;


/**
 * Reads from the model what the conclusion checks need. The individuals hidden by the privacy settings are left out, as they are
 * from the views.
 */
public final class ConclusionDataLoader{



	/** The events an individual has only one of. */
	private static final Set<String> SINGLE_VALUED_EVENTS = Set.of(EventReader.ENUM_TYPE_BIRTH, EventReader.ENUM_TYPE_DEATH,
		EventReader.ENUM_TYPE_BURIAL);
	private static final String PLACE_OF = FLEFRecordHelper.composePath(PlaceReader.TYPE, PlaceReader.TYPE);


	private ConclusionDataLoader(){}


	public static ConclusionData load(final FLEFModel model){
		final Map<String, ConclusionData.Person> persons = new LinkedHashMap<>();
		final List<FLEFRecord> individuals = model.getRecordsByType(IndividualReader.TYPE);
		final Map<String, List<FLEFRecord>> sexes = PreferredSex.indexByIndividual(model);
		for(final FLEFRecord individual : individuals){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException();

			if(individual.getId() != null && !PrivacyService.isHidden(model, individual)){
				final String name = IndividualReader.extractPrimaryFullname(individual);
				persons.put(individual.getId(), new ConclusionData.Person(individual.getId(),
					(name != null && !name.isBlank()? name + " [" + individual.getId() + "]": individual.getId()), PreferredSex.of(individual, sexes, model)));
			}
		}

		return new ConclusionData(persons, loadEvents(model, persons.keySet()), loadParents(model, persons.keySet()),
			loadAttributes(model, persons.keySet()), loadHypotheses(model), loadConclusions(model), PlaceAncestors.of(model),
			loadNames(model, persons.keySet()));
	}


	/** The births, baptisms, deaths and burials: for each individual, the events of that type they are the principal of. */
	private static List<ConclusionData.PrincipalEvent> loadEvents(final FLEFModel model, final Set<String> individualIds){
		final Map<String, Set<String>> recordIds = new LinkedHashMap<>();
		final Map<String, String[]> keys = new LinkedHashMap<>();
		final List<FLEFRecord> eventParticipations = model.getRecordsByType(EventParticipationReader.TYPE);
		for(final FLEFRecord participation : eventParticipations){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException();
			final String personId = armValue(FLEFRecordHelper.findChild(participation, EventParticipationReader.TAG_PARTICIPANT));
			final String eventId = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_EVENT);
			final String role = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE);
			if(personId == null || eventId == null || !individualIds.contains(personId)
					|| (role != null && !EventParticipationReader.ENUM_ROLE_PRINCIPAL.equals(role)))
				continue;

			final FLEFRecord event = model.getRecordById(eventId);
			final String type = (EventReader.isOfType(event)? EventReader.extractType(event): null);
			if(type == null || !SINGLE_VALUED_EVENTS.contains(type))
				continue;

			final String key = personId + "|" + eventId;
			keys.putIfAbsent(key, new String[]{personId, eventId, type});
			final Set<String> ids = recordIds.computeIfAbsent(key, k -> new LinkedHashSet<>());
			ids.add(eventId);
			if(participation.getId() != null)
				ids.add(participation.getId());
		}

		final List<ConclusionData.PrincipalEvent> events = new ArrayList<>();
		for(final Map.Entry<String, String[]> entry : keys.entrySet()){
			final FLEFRecord event = model.getRecordById(entry.getValue()[1]);
			final List<FLEFRecord> dates = FLEFRecordHelper.extractStructures(event, EventReader.TAG_DATE);
			final FLEFRecord date = (dates.isEmpty()? null: dates.getFirst());
			events.add(new ConclusionData.PrincipalEvent(entry.getValue()[1], entry.getValue()[0], entry.getValue()[2], range(date),
				(date != null? DateReader.extractPrettyPrintDate(date): StringUtils.EMPTY), recordIds.get(entry.getKey()),
				FLEFRecordHelper.findChildren(event, EventReader.TAG_SOURCE).size(),
				FLEFRecordHelper.getChildValue(event, EventReader.TAG_CONFIDENCE), FLEFRecordHelper.getChildValue(event, PLACE_OF),
				SourceCitationReader.supportWeight(event)));
		}
		return events;
	}

	private static List<ConclusionData.ParentLink> loadParents(final FLEFModel model, final Set<String> individualIds){
		final List<ConclusionData.ParentLink> parents = new ArrayList<>();
		final List<FLEFRecord> relationships = model.getRecordsByType(RelationshipReader.TYPE);
		for(final FLEFRecord relationship : relationships){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException();
			final String type = RelationshipReader.extractType(relationship);
			if(type == null || !RelationshipReader.isTypeChild(type))
				continue;

			//the subject is the child, the target the parent
			final String childId = relationship.extractReferencedId(RelationshipReader.TAG_SUBJECT, IndividualReader.TYPE);
			final String parentId = relationship.extractReferencedId(RelationshipReader.TAG_TARGET, IndividualReader.TYPE);
			if(childId != null && parentId != null && relationship.getId() != null && individualIds.contains(childId)
					&& individualIds.contains(parentId))
				parents.add(new ConclusionData.ParentLink(relationship.getId(), childId, parentId, type,
					backing(relationship, RelationshipReader.TAG_SOURCE, RelationshipReader.TAG_CONFIDENCE)));
		}
		return parents;
	}

	private static List<ConclusionData.Attribute> loadAttributes(final FLEFModel model, final Set<String> individualIds){
		final List<ConclusionData.Attribute> attributes = new ArrayList<>();
		final List<FLEFRecord> individualAttributes = model.getRecordsByType(IndividualAttributeReader.TYPE);
		for(final FLEFRecord attribute : individualAttributes){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException();
			final String personId = FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_INDIVIDUAL);
			final String type = FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_TYPE);
			if(attribute.getId() != null && personId != null && type != null && individualIds.contains(personId))
				attributes.add(new ConclusionData.Attribute(attribute.getId(), personId, type,
					FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_VALUE),
						backing(attribute, IndividualAttributeReader.TAG_SOURCE, IndividualAttributeReader.TAG_CONFIDENCE)));
		}
		return attributes;
	}

	/** The names of the individuals, with the citations that support and contradict each. */
	private static List<ConclusionData.Name> loadNames(final FLEFModel model, final Set<String> individualIds){
		final List<ConclusionData.Name> names = new ArrayList<>();
		for(final String id : individualIds){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException();
			final FLEFRecord individual = model.getRecordById(id);
			if(individual == null)
				continue;

			for(final Name name : NameAnatomyService.extractForIndividual(individual)){
				final StringJoiner text = new StringJoiner(StringUtils.SPACE);
				for(final NamePart part : name.parts())
					if(StringUtils.isNotBlank(part.value()) && !NameReader.isPartTypeExcludedFromPersonalName(part.type()))
						text.add(part.value().strip());
				if(text.length() == 0)
					continue;

				int contradicting = 0;
				for(final FLEFRecord citation : name.sources())
					if(SourceCitationReader.isContradicting(citation))
						contradicting ++;
				names.add(new ConclusionData.Name(id, name.type(), text.toString(), name.sources().size() - contradicting, contradicting));
			}
		}
		return names;
	}

	/** The hypotheses between two individuals. */
	private static List<ConclusionData.Hypothesis> loadHypotheses(final FLEFModel model){
		final List<ConclusionData.Hypothesis> hypotheses = new ArrayList<>();
		final List<FLEFRecord> identityHypotheses = model.getRecordsByType(IdentityHypothesisReader.TYPE);
		for(final FLEFRecord hypothesis : identityHypotheses){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException();
			final List<String> candidates = new ArrayList<>();
			for(final FLEFRecord identity : FLEFRecordHelper.findChildren(hypothesis, IdentityHypothesisReader.TAG_IDENTITY))
				if(!identity.getChildren().isEmpty() && IdentityHypothesisReader.TAG_IDENTITY_INDIVIDUAL.equals(identity.getChildren().getFirst().getTag())
						&& armValue(identity) != null)
					candidates.add(armValue(identity));
			if(hypothesis.getId() != null && candidates.size() == 2)
				hypotheses.add(new ConclusionData.Hypothesis(hypothesis.getId(), candidates.get(0), candidates.get(1)));
		}
		return hypotheses;
	}

	private static List<ConclusionData.Conclusion> loadConclusions(final FLEFModel model){
		final List<ConclusionData.Conclusion> filteredConclusions = new ArrayList<>();
		final List<FLEFRecord> conclusions = model.getRecordsByType(ConclusionReader.TYPE);
		for(final FLEFRecord conclusion : conclusions){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException();
			final Set<String> resolves = new LinkedHashSet<>();
			for(final FLEFRecord target : FLEFRecordHelper.findChildren(conclusion, ConclusionReader.TAG_RESOLVES))
				if(armValue(target) != null)
					resolves.add(armValue(target));
			filteredConclusions.add(new ConclusionData.Conclusion(conclusion.getId(), resolves,
				armValue(FLEFRecordHelper.findChild(conclusion, ConclusionReader.TAG_PREFERRED)),
				ConclusionReader.extractProofStatus(conclusion)));
		}
		return filteredConclusions;
	}


	private static ConclusionData.Backing backing(final FLEFRecord assertion, final String sourceTag, final String confidenceTag){
		return new ConclusionData.Backing(FLEFRecordHelper.getChildValue(assertion, confidenceTag),
			FLEFRecordHelper.findChildren(assertion, sourceTag).size(), SourceCitationReader.supportWeight(assertion));
	}

	/** @return the value of the alternative a "oneof" holds (an Xref), or {@code null} */
	private static String armValue(final FLEFRecord union){
		return (union == null || union.getChildren().isEmpty()? null: union.getChildren().getFirst().getValue());
	}

	private static DateRange range(final FLEFRecord dateStructure){
		if(dateStructure == null)
			return null;

		try{
			return DateRange.of(DateNormalizer.normalize(dateStructure));
		}
		catch(final RuntimeException ignored){
			return null;
		}
	}

}

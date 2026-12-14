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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.familylegacy.reports.index.EventIndex;
import io.github.mtrevisan.familylegacy.reports.index.KinshipResolver;
import io.github.mtrevisan.familylegacy.reports.index.RelationIndex;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;


/**
 * Builds a rich, chronological narrative biography of an individual from events,
 * attributes, notes, and relationships stored in the FLEF model.
 *
 * <p>Sentence order follows the individual's life flow:</p>
 * <ol>
 *   <li>birth (date, place);</li>
 *   <li>baptism / early life rites;</li>
 *   <li>titles, noble status, and physical characteristics;</li>
 *   <li>marriages and divorces (with status checking);</li>
 *   <li>children grouped by co-parent and relationship type;</li>
 *   <li>occupations, military service/rank, and education;</li>
 *   <li>scalar attributes (religion, ethnicity, citizenship, nationality, social class, caste, literacy, language);</li>
 *   <li>emigration / immigration events;</li>
 *   <li>residences and moves;</li>
 *   <li>custom life events with narrative descriptions or honors;</li>
 *   <li>biographical notes and oral history anecdotes;</li>
 *   <li>death, cause of death, and burial or cremation.</li>
 * </ol>
 */
public final class IndividualNarrator{

	/** The attribute types that are narrated by their own sentences (or not at all), so not by the generic one. */
	private static final Set<String> NARRATED_ELSEWHERE = Set.of(IndividualAttributeReader.ENUM_TYPE_SEX,
		IndividualAttributeReader.ENUM_TYPE_TITLE, IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC,
		IndividualAttributeReader.ENUM_TYPE_OCCUPATION, IndividualAttributeReader.ENUM_TYPE_RESIDENCE);


	private final FLEFModel model;
	private final RelationIndex idx;
	private final ReportLabels labels;
	/** How the name of the person the sentences are about is written. */
	private final Function<FLEFRecord, String> names;
	/** How the name of another person (a spouse, a child) is written. */
	private final Function<FLEFRecord, String> mentions;


	public IndividualNarrator(final FLEFModel model, final RelationIndex idx, final ReportLabels labels){
		this(model, idx, labels, rec -> PersonNames.plain(rec, GivenNameStyle.ALL, StringUtils.EMPTY),
			rec -> PersonNames.plain(rec, GivenNameStyle.ALL, StringUtils.EMPTY));
	}

	/**
	 * @param names	How the name of the person is written.
	 * @param mentions	How the name of the other persons is written (it may have their number, or be in bold).
	 */
	IndividualNarrator(final FLEFModel model, final RelationIndex idx, final ReportLabels labels, final Function<FLEFRecord, String> names,
			final Function<FLEFRecord, String> mentions){
		this.model = model;
		this.idx = idx;
		this.labels = labels;
		this.names = names;
		this.mentions = mentions;
	}


	/* ======================================================================
	 *                          Entry point
	 * ====================================================================== */

	/**
	 * One sentence of the narrative, with the record of the file it comes from (the event or the attribute that says it), {@code null} if
	 * it comes from none (the sentence of the children, the one of a birth that is not known).
	 */
	public record Fact(String text, FLEFRecord source){}


	/** The sentences, each with where it comes from. */
	private static final class Facts{

		private final List<Fact> facts = new ArrayList<>();


		void add(final String text){
			facts.add(new Fact(text, null));
		}

		void add(final String text, final FLEFRecord source){
			facts.add(new Fact(text, source));
		}

	}


	public String narrate(final FLEFRecord person){
		final StringBuilder out = new StringBuilder();
		for(final Fact fact : narrateFacts(person)){
			if(!out.isEmpty())
				out.append(StringUtils.SPACE);
			out.append(fact.text());
		}
		return out.toString();
	}

	/** @return	The sentences of {@link #narrate(FLEFRecord)}, one by one, each with the event or the attribute it comes from. */
	public List<Fact> narrateFacts(final FLEFRecord person){
		if(person == null)
			return List.of();

		final List<FLEFRecord> events = idx.eventsOf(person);
		final List<FLEFRecord> attrs = idx.attributesOf(person);

		final FLEFRecord birth = findEvent(events, EventReader.ENUM_TYPE_BIRTH);
		final FLEFRecord death = findEvent(events, EventReader.ENUM_TYPE_DEATH);
		final FLEFRecord burial = findEvent(events, EventReader.ENUM_TYPE_BURIAL);
		final FLEFRecord cremation = findEvent(events, EventReader.ENUM_TYPE_CREMATION);
		final FLEFRecord emigration = findEvent(events, EventReader.ENUM_TYPE_EMIGRATION);
		final FLEFRecord immigration = findEvent(events, EventReader.ENUM_TYPE_IMMIGRATION);

		final List<FLEFRecord> marriages = IndividualLifeStorySection.chronological(findEvents(events, EventReader.ENUM_TYPE_MARRIAGE));
		final List<FLEFRecord> divorces = findEvents(events, EventReader.DIVORCE_TYPES);
		final List<FLEFRecord> characteristics = findAttrs(attrs, IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC);
		final List<FLEFRecord> residences = findAttrs(attrs, IndividualAttributeReader.ENUM_TYPE_RESIDENCE);
		final List<FLEFRecord> occupations = findAttrs(attrs, IndividualAttributeReader.ENUM_TYPE_OCCUPATION);
		final List<FLEFRecord> titles = findAttrs(attrs, IndividualAttributeReader.ENUM_TYPE_TITLE);

		final String name = displayName(person);
		final Facts sentences = new Facts();

		// 0. Varianti del nome (Name Variants)
		addNameVariants(sentences, person);

		// 1. Birth
		final String birthDate = (birth != null? orNull(labels.dateText(birth)): null);
		final String birthPlace = (birth != null? orNull(PlaceCitationReader.extractPlace(birth, model)): null);
		//a birth without date and place says nothing
		if(birthDate != null || birthPlace != null)
			sentences.add(labels.narrativeBirth(name, birthDate, birthPlace), birth);
		else
			sentences.add(labels.narrativeBirthUnknown(name));

		// 2. Titles and Physical characteristics
		for(final FLEFRecord t : titles){
			final String v = FLEFRecordHelper.getChildValue(t, IndividualAttributeReader.TAG_VALUE);
			if(v != null && !v.isBlank())
				sentences.add(labels.narrativeTitle(name, v.trim()), t);
		}
		for(final FLEFRecord c : characteristics){
			final String v = FLEFRecordHelper.getChildValue(c, IndividualAttributeReader.TAG_VALUE);
			if(v != null && !v.isBlank())
				sentences.add(labels.narrativeCharacteristic(name, v.trim()), c);
		}

		// 3. Marriages
		for(final FLEFRecord m : marriages){
			final String d = orNull(labels.dateText(m));
			final String p = orNull(PlaceCitationReader.extractPlace(m, model));
			final FLEFRecord spouse = spouseFromEvent(person, m);
			final String spouseName = (spouse != null? mentionName(spouse): null);
			if(spouseName != null || d != null || p != null)
				sentences.add(labels.narrativeMarriage(name, spouseName, d, p), m);
		}

		// 3b. Divorces / annulments events
		for(final FLEFRecord d : divorces){
			final String dt = orNull(labels.dateText(d));
			final FLEFRecord spouse = spouseFromEvent(person, d);
			final String spouseName = (spouse != null? mentionName(spouse): "?");
			sentences.add(labels.narrativeDivorce(name, spouseName, dt), d);
		}

		// 4. Children grouped by (co-parent, relationship type)
		addChildrenSentences(sentences, person, name);

		// 5. Occupations
		for(final FLEFRecord occ : occupations){
			final String v = FLEFRecordHelper.getChildValue(occ, IndividualAttributeReader.TAG_VALUE);
			if(v != null && !v.isBlank())
				sentences.add(labels.narrativeOccupation(name, v.trim()), occ);
		}

		// 6. Scalar attributes (Military, Education, Religion, Ethnicity, etc.)
		for(final String type : IndividualAttributeReader.TYPES){
			//the types already told above (or that are not a fact to narrate) are not repeated here
			if(NARRATED_ELSEWHERE.contains(type))
				continue;

			for(final FLEFRecord a : findAttrs(attrs, type)){
				final String v = FLEFRecordHelper.getChildValue(a, IndividualAttributeReader.TAG_VALUE);
				if(v != null && !v.isBlank())
				   sentences.add(labels.narrativeAttribute(name, I18N.t("enum.individual_attribute.type." + (StringUtils.isNotEmpty(type)? type: "none")), v.trim()), a);
			}
		}

		// 7. Migration events
		if(emigration != null){
			final String d = orNull(labels.dateText(emigration));
			final String p = orNull(PlaceCitationReader.extractPlace(emigration, model));
			if(d != null || p != null)
				sentences.add(labels.narrativeEmigration(name, d, p), emigration);
		}
		if(immigration != null){
			final String d = orNull(labels.dateText(immigration));
			final String p = orNull(PlaceCitationReader.extractPlace(immigration, model));
			if(d != null || p != null)
				sentences.add(labels.narrativeImmigration(name, d, p), immigration);
		}

		// 8. Residences and moves
		addResidenceSentences(sentences, name, residences);
		for(final FLEFRecord relocation : IndividualLifeStorySection.chronological(findEvents(events, EventReader.ENUM_TYPE_RELOCATION))){
			final String place = orNull(PlaceCitationReader.extractPlace(relocation, model));
			if(place != null)
				sentences.add(labels.narrativeRelocation(withCompanions(person, name, relocation), place, orNull(labels.dateText(relocation))), relocation);
		}

		// 9. Custom events with descriptions (awards, honors, military events, etc.)
		addDescribedEvents(sentences, events, name);

		// 10. (the notes of the person are not narrated: they are written once, in the section of the notes, where the options
		// and the privacy policy of the report apply)

		// 11. Death, cause, burial/cremation
		if(death != null){
			final String d = orNull(labels.dateText(death));
			final String p = orNull(PlaceCitationReader.extractPlace(death, model));
			final String cause = orNull(FLEFRecordHelper.getChildValue(death, EventReader.TAG_CAUSE_REASON));
			//a death without date, place and cause says nothing
			if(d != null || p != null || cause != null)
				sentences.add(labels.narrativeDeath(name, d, p, cause), death);
		}

		if(burial != null){
			final String d = orNull(labels.dateText(burial));
			final String p = orNull(PlaceCitationReader.extractPlace(burial, model));
			if(d != null || p != null)
				sentences.add(labels.narrativeBurial(name, d, p), burial);
		}
		else if(cremation != null){
			final String d = orNull(labels.dateText(cremation));
			final String p = orNull(PlaceCitationReader.extractPlace(cremation, model));
			if(d != null || p != null)
				sentences.add(labels.narrativeCremation(name, d, p), cremation);
		}

		return sentences.facts;
	}

	/**
	 * Appends sentences describing secondary/variant names for the individual.
	 */
	private void addNameVariants(final Facts sentences, final FLEFRecord person){
		for(final FLEFRecord nameRec : FLEFRecordHelper.findChildren(person, IndividualReader.TAG_NAME)){
			for(final FLEFRecord variant : FLEFRecordHelper.findChildren(nameRec, NameReader.TAG_PART_VARIANT)){
				final String v = ReportFormatters.renderNameVariant(variant);
				if(v != null && !v.isBlank())
					sentences.add("*" + labels.sections().nameVariant() + ":* "
						+ ReportFormatters.escape(v));
			}
		}
	}


	/* ======================================================================
	 *                          Described events & Notes
	 * ====================================================================== */

	/**
	 * Appends custom narrative events carrying human-readable descriptions
	 * (e.g. military awards, honors, legal proceedings).
	 */
	private void addDescribedEvents(final Facts sentences, final List<FLEFRecord> events, final String name){
		for(final FLEFRecord e : events){
			final String type = FLEFRecordHelper.getChildValue(e, EventReader.TAG_TYPE);
			if(isCoreLifeEvent(type))
				continue;

			final String desc = FLEFRecordHelper.getChildValue(e, EventReader.TAG_DESCRIPTION);
			if(desc != null && !desc.isBlank()){
				final String d = orNull(labels.dateText(e));
				final String p = orNull(PlaceCitationReader.extractPlace(e, model));

				final StringBuilder valueBuilder = new StringBuilder(desc.trim());
				if(d != null || p != null){
					valueBuilder.append(StringUtils.SPACE)
						.append('(');
					if(d != null)
						valueBuilder.append(d);
					if(p != null){
						if(d != null)
							valueBuilder.append(", ");
						valueBuilder.append(p);
					}
					valueBuilder.append(')');
				}

				final String eventLabel = (type != null? labels.enumValue("enum.individual_attribute.type", type): labels.sections().eventGenericLower());
				sentences.add(labels.narrativeAttribute(name, eventLabel, valueBuilder.toString()), e);
			}
		}
	}

	private boolean isCoreLifeEvent(final String type){
		if(type == null)
			return false;
		for(final String core : EventReader.CORE_LIFE_EVENTS)
			if(core.equalsIgnoreCase(type))
				return true;
		if(EventReader.ENUM_TYPE_MARRIAGE.equalsIgnoreCase(type))
			return true;
		for(final String m : RelationshipReader.PARTNER_TYPES)
			if(m.equalsIgnoreCase(type))
				return true;
		for(final String div : EventReader.DIVORCE_TYPES)
			if(div.equalsIgnoreCase(type))
				return true;
		return false;
	}


	/* ======================================================================
	 *                          Children
	 * ====================================================================== */

	private record ChildGroupKey(String otherParentId, String relationshipType){
	}

	/**
	 * Groups the children of {@code person} by (co-parent, relationship type)
	 * and emits one sentence per group. Step-children are reported without a
	 * co-parent, because their other parent is not the person being described.
	 */
	private void addChildrenSentences(final Facts sentences, final FLEFRecord person,
		final String name){
		final List<FLEFRecord> children = idx.childrenOf(person);
		if(children.isEmpty())
			return;

		final Map<ChildGroupKey, List<FLEFRecord>> groups = new LinkedHashMap<>();
		for(final FLEFRecord child : children){
			final String relType = relationshipTypeFrom(person, child);
			final boolean isStep = RelationshipReader.isTypeStepChild(relType);
			final FLEFRecord otherParent = (isStep? null: otherParentOf(child, person));
			final ChildGroupKey key = new ChildGroupKey(
				(otherParent != null? otherParent.getId(): null), relType);

			groups.computeIfAbsent(key, k -> new ArrayList<>())
				.add(child);
		}

		for(final Map.Entry<ChildGroupKey, List<FLEFRecord>> e : groups.entrySet()){
			final ChildGroupKey key = e.getKey();
			final List<FLEFRecord> kids = e.getValue();
			final String groupLabel = labels.childGroupLabel(key.relationshipType(), kids.size());
			final String names = joinNames(kids);

			if(key.otherParentId() != null){
				final FLEFRecord other = model.getRecordById(key.otherParentId());
				final String otherName = (other != null? mentionName(other): "?");
				sentences.add(labels.narrativeChildrenGroupWith(
					name, otherName, kids.size(), groupLabel, names));
			}
			else
				sentences.add(labels.narrativeChildrenGroup(
					name, kids.size(), groupLabel, names));
		}
	}

	private String relationshipTypeFrom(final FLEFRecord parent, final FLEFRecord child){
		for(final RelationIndex.ParentEdge edge : idx.parentEdgesOf(child))
			if(edge.parent().getId().equals(parent.getId()))
				return edge.relationshipType();
		return RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD;
	}

	/**
	 * Returns the parent of {@code child} that is not {@code person}, choosing
	 * the most "primary" relationship by rank: biological, adoptive, foster,
	 * guarded, step.
	 */
	private FLEFRecord otherParentOf(final FLEFRecord child, final FLEFRecord person){
		FLEFRecord fallback = null;
		FLEFRecord best = null;
		int bestRank = Integer.MAX_VALUE;
		for(final RelationIndex.ParentEdge edge : idx.parentEdgesOf(child)){
			final FLEFRecord candidate = edge.parent();
			if(candidate.getId().equals(person.getId()))
				continue;
			if(fallback == null)
				fallback = candidate;
			final int rank = KinshipResolver.rankOf(edge.relationshipType());
			if(rank < bestRank){
				bestRank = rank;
				best = candidate;
			}
		}
		return (best != null? best: fallback);
	}


	/* ======================================================================
	 *                          Residence / move helpers
	 * ====================================================================== */

	private void addResidenceSentences(final Facts sentences, final String name,
		final List<FLEFRecord> residences){
		if(residences.isEmpty())
			return;

		final List<FLEFRecord> sorted = new ArrayList<>(residences);
		sorted.sort(Comparator.comparing(IndividualNarrator::residenceStart, Comparator.nullsLast(Comparator.naturalOrder())));

		final LinkedHashMap<String, FLEFRecord> byPlace = new LinkedHashMap<>();
		for(final FLEFRecord r : sorted){
			final String place = resolvePlace(r);
			if(place == null)
				continue;
			byPlace.putIfAbsent(place, r);
		}

		boolean first = true;
		for(final FLEFRecord r : byPlace.values()){
			final String place = resolvePlace(r);
			final String from = extractValidDate(r, IndividualAttributeReader.TAG_VALID_FROM);
			final String to = extractValidDate(r, IndividualAttributeReader.TAG_VALID_TO);
			if(first){
				sentences.add(labels.narrativeResidence(name, place, from, to), r);
				first = false;
			}
			else
				sentences.add(labels.narrativeMove(name, place, from, to), r);
		}
	}

	/** @return	The normalized start of the residence, {@code null} if it has no date (those sort last). */
	private static NormalizedDate residenceStart(final FLEFRecord attr){
		final FLEFRecord validFrom = FLEFRecordHelper.findChild(attr, IndividualAttributeReader.TAG_VALID_FROM);
		if(validFrom == null)
			return null;

		final TemporalSpan span = DateReader.extractTemporalSpan(validFrom);
		return (span != null? span.start(): null);
	}

	private String extractValidDate(final FLEFRecord attr, final String fieldTag){
		final String original = FLEFRecordHelper.getChildValue(attr, FLEFRecordHelper.composePath(fieldTag, PlaceCitationReader.TAG_ASSISTANT_FINDING_IDAL_TEXT));
		if(original != null && !original.isBlank())
			return original;

		final String full = FLEFRecordHelper.getChildValue(attr,
			fieldTag + ".value.point.full_date.value");
		if(full != null && !full.isBlank())
			return full;

		final String decade = FLEFRecordHelper.getChildValue(attr,
			fieldTag + ".value.point.decade.start_year");
		if(decade != null && !decade.isBlank())
			return String.format(labels.dates().dateDecade(), decade.trim());

		final String century = FLEFRecordHelper.getChildValue(attr,
			fieldTag + ".value.point.century.ordinal");
		if(century != null && !century.isBlank())
			return String.format(labels.dates().dateCentury(), century.trim());

		return null;
	}

	private String resolvePlace(final FLEFRecord attr){
		final String original = FLEFRecordHelper.getChildValue(attr, FLEFRecordHelper.composePath(IndividualAttributeReader.TAG_PLACE, PlaceCitationReader.TAG_ASSISTANT_FINDING_IDAL_TEXT));
		if(original != null && !original.isBlank())
			return original.trim();

		final String ref = FLEFRecordHelper.getChildValue(attr, FLEFRecordHelper.composePath(IndividualAttributeReader.TAG_PLACE, PlaceCitationReader.TAG_PLACE));
		if(ref == null)
			return null;

		final FLEFRecord place = model.getRecordById(ref);
		if(place == null)
			return null;

		for(final FLEFRecord n : FLEFRecordHelper.findChildren(place, PlaceReader.TAG_NAME)){
			final String v = FLEFRecordHelper.getChildValue(n, NameReader.TAG_VALUE);
			if(v != null && !v.isBlank())
				return v.trim();
		}
		return null;
	}


	/* ======================================================================
	 *                          Event / attribute lookups
	 * ====================================================================== */

	private FLEFRecord findEvent(final List<FLEFRecord> events, final String type){
		return EventHelper.preferredOfType(events, type, model);
	}

	private List<FLEFRecord> findEvents(final List<FLEFRecord> events, final String... types){
		final List<FLEFRecord> out = new ArrayList<>();
		for(final FLEFRecord e : events){
			final String t = FLEFRecordHelper.getChildValue(e, EventReader.TAG_TYPE);
			if(t == null)
				continue;
			for(final String type : types)
				if(type.equalsIgnoreCase(t)){
					out.add(e);
					break;
				}
		}
		return out;
	}

	private List<FLEFRecord> findAttrs(final List<FLEFRecord> attrs, final String type){
		final List<FLEFRecord> out = new ArrayList<>();
		for(final FLEFRecord a : attrs){
			final String t = FLEFRecordHelper.getChildValue(a, IndividualAttributeReader.TAG_TYPE);
			if(type.equalsIgnoreCase(t))
				out.add(a);
		}
		return out;
	}


	/* ======================================================================
	 *                          Spouse lookup
	 * ====================================================================== */

	/**
	 * @return	The name of the person followed by the other principals of the event (individuals and groups) that moved with them, if any:
	 *		{@code Anna, together with Carlo, Maria, the Rossi family,}.
	 */
	private String withCompanions(final FLEFRecord person, final String name, final FLEFRecord event){
		final List<String> companions = new ArrayList<>();
		for(final EventIndex.Participant participant : idx.participantsOf(event)){
			if(!EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(participant.role())
					|| Objects.equals(participant.record().getId(), person.getId()))
				continue;
			if(IndividualReader.TYPE.equalsIgnoreCase(participant.kind()))
				companions.add(mentionName(participant.record()));
			else if(GroupReader.TYPE.equalsIgnoreCase(participant.kind()))
				companions.add(ReportFormatters.escape(GroupReader.displayName(participant.record())));
		}
		return (companions.isEmpty()? name: labels.narrativeTogetherWith(name, String.join(", ", companions)));
	}

	private FLEFRecord spouseFromEvent(final FLEFRecord person, final FLEFRecord event){
		//only an individual can be the spouse (not a place or a group that takes part in the event)
		for(final EventIndex.Participant participant : idx.participantsOf(event))
			if(IndividualReader.TYPE.equalsIgnoreCase(participant.kind()) && !Objects.equals(participant.record().getId(), person.getId()))
				return participant.record();
		return null;
	}


	/* ======================================================================
	 *                          Name rendering
	 * ====================================================================== */

	private String joinNames(final List<FLEFRecord> people){
		final List<String> names = new ArrayList<>(people.size());
		for(final FLEFRecord p : people){
			//with the years of birth and death: children with the same name ("Lucia", "Lucia") are told apart
			final String years = lifeYears(p);
			names.add(mentionName(p) + (years != null? " (" + years + ")": StringUtils.EMPTY));
		}
		return String.join(", ", names);
	}

	/** @return	The years of birth and death of the person ({@code 1662–1664}, {@code 1659–?}), {@code null} if none is known. */
	private String lifeYears(final FLEFRecord person){
		final String birth = yearOf(person, EventReader.ENUM_TYPE_BIRTH);
		final String death = yearOf(person, EventReader.ENUM_TYPE_DEATH);
		if(birth == null && death == null)
			return null;

		return (birth != null? birth: "?") + "–" + (death != null? death: "?");
	}

	/** @return	The year of the event in the calendar of its date ({@code null} if there is none). */
	private String yearOf(final FLEFRecord person, final String type){
		final FLEFRecord event = EventHelper.preferredOfType(idx.eventsOf(person), type, model);
		final String year = (event != null? GenealogicalDateHelper.yearLabel(event): null);
		return (StringUtils.isNotEmpty(year)? year: null);
	}

	private String displayName(final FLEFRecord rec){
		return names.apply(rec);
	}

	/** @return	The name of another person, as the report mentions it (in bold if it is a direct ancestor, with the number of the person). */
	private String mentionName(final FLEFRecord rec){
		return mentions.apply(rec);
	}


	private static String orNull(final String s){
		return (StringUtils.isNotEmpty(s)? s: null);
	}

}

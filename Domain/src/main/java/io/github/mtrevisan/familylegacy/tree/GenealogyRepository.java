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
package io.github.mtrevisan.familylegacy.tree;

import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import org.apache.commons.lang3.ArrayUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;


/**
 * Centralized repository providing single-pass indexing and flyweight caching
 * for genealogical data shared across multiple application projections.
 */
public class GenealogyRepository{

	/**
	 * A parent relationship of a child. The type is the relationship type
	 * (e.g. biological_child, adoptive_child, ...), which is what allows
	 * pairing parents that belong to the same couple.
	 */
	public record ParentLink(FLEFRecord parent, String relationshipType){}

	/**
	 * The parents of an individual that go together: the ones by birth, or the ones that adopted (took in, ...) the individual at the
	 * same time, with the same kind of link (a couple of partners is one set).
	 */
	public record ParentSet(List<FLEFRecord> parents, String relationshipType){

		public boolean biological(){
			return RelationshipReader.isTypeBiologicalChild(relationshipType);
		}

	}

	/**
	 * The set of parents shown in the tree for an individual that has more than one (presentation only: it is not stored anywhere), as
	 * {@link #signature(ParentSet)}: an index would point to another set if the order changed.
	 */
	private final Map<String, String> parentSetChoice = new HashMap<>();
	/** The sets of parents already worked out (the partners of every step-parent are sorted by the date of the union): cleared with the indices. */
	private final Map<String, List<ParentSet>> parentSetsCache = new HashMap<>();
	private final List<Runnable> parentSetListeners = new CopyOnWriteArrayList<>();

	private final FLEFModel model;
	private final String[] relationshipAllowedTypes;
	private final Predicate<String> relationshipTypeFilter;

	// Global inverted indices
	private final Map<String, List<FLEFRecord>> individualToParentsMap = new HashMap<>();
	private final Map<String, List<ParentLink>> individualToParentLinksMap = new HashMap<>();
	private final Map<String, List<FLEFRecord>> parentToChildrenMap = new HashMap<>();
	private final Map<String, List<FLEFRecord>> individualToEventMap = new HashMap<>();
	private final Set<String> individualsWithDescendantsSet = new HashSet<>();
	private final Map<String, List<String>> individualToRelationshipIdsMap = new HashMap<>();
	private final Map<String, List<String>> individualToPartnerIdsMap = new HashMap<>();
	// earliest valid_from of the partner relationships between two individuals (key: see partnerKey), used to order the partners
	private final Map<String, NormalizedDate> partnerValidFromMap = new HashMap<>();

	// Flyweight caches
	private final Map<String, IndividualSummary> individualDataCache = new HashMap<>();

	private boolean initialized;
	/** Incremented every time the indices are dropped, so that whatever was derived from them can tell it is stale. */
	private int indicesVersion;


	public GenealogyRepository(final String[] relationshipAllowedTypes, final FLEFModel model){
		this.model = model;
		this.relationshipAllowedTypes = relationshipAllowedTypes;

		relationshipTypeFilter = type ->
			ArrayUtils.contains(relationshipAllowedTypes, type.toLowerCase(Locale.ROOT));
	}


	/**
	 * Ensures global indices are populated in a single pass across the FLEFModel.
	 */
	public synchronized void ensureIndices(){
		if(initialized)
			return;

		// Index relationships
		final List<FLEFRecord> relationships = model.getRecordsByType(RelationshipReader.TYPE);
		for(int i = 0, size = relationships.size(); i < size; i ++){
			final FLEFRecord relationship = relationships.get(i);
			indexRelationship(relationship);
		}

		// Index events
		final List<FLEFRecord> eventParticipations = model.getRecordsByType(EventParticipationReader.TYPE);
		for(int i = 0, size = eventParticipations.size(); i < size; i ++){
			final FLEFRecord eventParticipation = eventParticipations.get(i);
			indexEventParticipation(eventParticipation);
		}

		initialized = true;
	}

	private void indexRelationship(final FLEFRecord relationship){
		final String type = RelationshipReader.extractType(relationship);
		if(type == null)
			return;

		final String subjectId = relationship.extractReferencedId(RelationshipReader.TAG_SUBJECT, IndividualReader.TYPE);
		final String objectId = relationship.extractReferencedId(RelationshipReader.TAG_TARGET, IndividualReader.TYPE);
		if(subjectId == null || objectId == null)
			return;

		//a relationship with a hidden individual is not part of the views
		if(isHidden(subjectId) || isHidden(objectId))
			return;

		final String relationshipId = relationship.getId();
		if(relationshipId != null){
			individualToRelationshipIdsMap.computeIfAbsent(subjectId, k -> new ArrayList<>())
				.add(relationshipId);
			individualToRelationshipIdsMap.computeIfAbsent(objectId, k -> new ArrayList<>())
				.add(relationshipId);
		}

		if(relationshipTypeFilter.test(type)){
			final FLEFRecord child = model.getRecordById(subjectId);
			final FLEFRecord parent = model.getRecordById(objectId);
			if(parent != null){
				individualToParentsMap.computeIfAbsent(subjectId, k -> new ArrayList<>())
					.add(parent);
				individualToParentLinksMap.computeIfAbsent(subjectId, k -> new ArrayList<>())
					.add(new ParentLink(parent, type));
			}
			if(child != null){
				parentToChildrenMap.computeIfAbsent(objectId, k -> new ArrayList<>())
					.add(child);
				individualsWithDescendantsSet.add(objectId);
			}
		}

		// partner index (union types are not part of the biological filter) ---
		if(RelationshipReader.isTypePartner(type)){
			addPartnerId(subjectId, objectId);
			addPartnerId(objectId, subjectId);
			indexPartnerValidFrom(relationship, subjectId, objectId);
		}
	}

	private void indexPartnerValidFrom(final FLEFRecord relationship, final String subjectId, final String objectId){
		final TemporalSpan span = DateReader.extractTemporalSpan(FLEFRecordHelper.findChild(relationship, RelationshipReader.TAG_VALID_FROM));
		if(span == null)
			return;

		//several relationships may link the same couple (e.g. civil and religious spouse): the earliest wins
		final NormalizedDate validFrom = span.representativeDate();
		partnerValidFromMap.merge(partnerKey(subjectId, objectId), validFrom, (a, b) -> (b.compareTo(a) < 0? b: a));
	}

	private static String partnerKey(final String id1, final String id2){
		return (id1.compareTo(id2) <= 0? id1 + "|" + id2: id2 + "|" + id1);
	}

	private boolean isHidden(final String individualId){
		return PrivacyService.isHidden(model, model.getRecordById(individualId));
	}

	private void addPartnerId(final String individualId, final String partnerId){
		if(individualId.equals(partnerId))
			return;

		final List<String> partners = individualToPartnerIdsMap
			.computeIfAbsent(individualId, k -> new ArrayList<>());
		if(!partners.contains(partnerId))
			partners.add(partnerId);
	}

	/**
	 * Returns the partners of an individual, ordered by the date of the union (see {@link UnionChronology}); the partners whose
	 * union cannot be dated come last, in the order of the model.
	 * <p>
	 * The order is computed at render time from the evidence and is not genealogical data: nothing is written to the model.
	 */
	public synchronized List<String> getPartnerIds(final String individualId){
		if(individualId == null)
			return Collections.emptyList();

		ensureIndices();

		final List<String> ids = individualToPartnerIdsMap.get(individualId);
		return (ids != null? sortPartners(individualId, ids): Collections.emptyList());
	}

	/** Orders the partners of an individual by the date of the union (presentation only, see {@link PresentationOrder}). */
	public synchronized List<String> sortPartners(final String individualId, final Collection<String> partnerIds){
		return PresentationOrder.partners(partnerIds, partnerId -> unionDate(individualId, partnerId), partnerId -> {
			final IndividualSummary data = getIndividualData(partnerId);
			return (data != null && data.hasName()? data.getNameText(): null);
		});
	}

	/**
	 * @return	The date of the union of two partners, derived from the shared events and from the relationships, or {@code null} if it
	 * 	cannot be determined.
	 */
	public synchronized NormalizedDate unionDate(final String individualId, final String partnerId){
		ensureIndices();

		final List<UnionChronology.SharedEvent> sharedEvents = new ArrayList<>();
		final List<FLEFRecord> partnerEvents = individualToEventMap.getOrDefault(partnerId, Collections.emptyList());
		final Set<String> partnerEventIds = new HashSet<>();
		for(final FLEFRecord event : partnerEvents)
			partnerEventIds.add(event.getId());
		for(final FLEFRecord event : individualToEventMap.getOrDefault(individualId, Collections.emptyList()))
			if(partnerEventIds.contains(event.getId())){
				final TemporalSpan span = DateReader.extractTemporalSpan(FLEFRecordHelper.findChild(event, EventReader.TAG_DATE));
				sharedEvents.add(new UnionChronology.SharedEvent(EventReader.extractType(event),
					(span != null? span.representativeDate(): null)));
			}

		return UnionChronology.unionDate(sharedEvents, partnerValidFromMap.get(partnerKey(individualId, partnerId)));
	}

	/** A marriage event (civil, religious, ...) shared by two partners; any field may be {@code null} if not recorded. */
	public record UnionMarriage(String description, String date, String place, NormalizedDate sortDate){}

	/**
	 * @return	The marriage events both partners took part in (civil, religious, ...), the dated ones first, in chronological order.
	 */
	public synchronized List<UnionMarriage> getUnionMarriages(final String individualId, final String partnerId){
		ensureIndices();

		final Set<String> partnerEventIds = new HashSet<>();
		for(final FLEFRecord event : individualToEventMap.getOrDefault(partnerId, Collections.emptyList()))
			partnerEventIds.add(event.getId());

		final List<UnionMarriage> marriages = new ArrayList<>();
		final Set<String> seen = new HashSet<>();
		for(final FLEFRecord event : individualToEventMap.getOrDefault(individualId, Collections.emptyList())){
			final String eventId = event.getId();
			if(!partnerEventIds.contains(eventId) || !seen.add(eventId)
					|| !EventReader.ENUM_TYPE_MARRIAGE.equalsIgnoreCase(EventReader.extractType(event)))
				continue;

			final FLEFRecord dateRecord = FLEFRecordHelper.findChild(event, EventReader.TAG_DATE);
			final TemporalSpan span = DateReader.extractTemporalSpan(dateRecord);
			marriages.add(new UnionMarriage(EventReader.extractDescription(event), DateReader.extractPrettyPrintDate(dateRecord),
				PlaceCitationReader.extractPlace(event, model), (span != null? span.representativeDate(): null)));
		}
		marriages.sort((a, b) -> {
			if(a.sortDate() == null || b.sortDate() == null)
				return Boolean.compare(a.sortDate() == null, b.sortDate() == null);
			return a.sortDate().compareTo(b.sortDate());
		});
		return marriages;
	}

	private void indexEventParticipation(final FLEFRecord eventParticipation){
		final FLEFRecord participant = FLEFRecordHelper.findChild(eventParticipation, EventParticipationReader.TAG_PARTICIPANT);
		if(participant == null)
			return;

		final FLEFRecord individualRef = participant.getTheOnlyChild();
		if(individualRef == null)
			return;

		final String individualId = individualRef.getValue();
		if(individualId == null)
			return;

		final String eventId = FLEFRecordHelper.getChildValue(eventParticipation, EventParticipationReader.TAG_EVENT);
		if(eventId == null)
			return;

		final FLEFRecord event = model.getRecordById(eventId);
		if(EventReader.isOfType(event))
			individualToEventMap.computeIfAbsent(individualId, k -> new ArrayList<>())
				.add(event);
	}

	/**
	 * Flyweight retriever for IndividualSummary instances.
	 */
	public synchronized IndividualSummary getIndividualData(final String individualId){
		if(individualId == null)
			return null;

		ensureIndices();

		return individualDataCache.computeIfAbsent(individualId, id -> {
			final FLEFRecord record = model.getRecordById(id);
			return (record != null? IndividualSummary.create(record, individualToEventMap, model): null);
		});
	}

	public synchronized IndividualSummary getIndividualData(final FLEFRecord individual){
		if(individual == null || individual.getId() == null)
			return null;

		ensureIndices();

		return individualDataCache.computeIfAbsent(individual.getId(),
			id -> IndividualSummary.create(individual, individualToEventMap, model));
	}

	public synchronized List<FLEFRecord> getParents(final String individualId){
		ensureIndices();

		final List<FLEFRecord> parents = individualToParentsMap.get(individualId);
		if(parents == null || parents.isEmpty())
			return Collections.emptyList();

		//the parents by birth come first (the stable sort keeps the order of the model otherwise): the ancestors view takes the first father
		//and the first mother, and an adoptive parent, however old the relationship, must not take the place of a parent by birth
		//(the generic child type, what a GEDCOM import produces, is a biological one too, as in getParentSets; the types are read once)
		final Map<String, String> typeByParent = new HashMap<>();
		final List<ParentLink> links = individualToParentLinksMap.get(individualId);
		if(links != null)
			for(final ParentLink link : links)
				typeByParent.putIfAbsent(link.parent().getId(), link.relationshipType());
		final List<FLEFRecord> sorted = new ArrayList<>(parents);
		sorted.sort(Comparator.comparingInt(parent -> (RelationshipReader.isTypeBiologicalChild(typeByParent.get(parent.getId()))? 0: 1)));
		return sorted;
	}

	/**
	 * The sets of parents of an individual: the one by birth first (if any), then one for each adoption (partners with the same kind of
	 * link are one set, the others are a set each).
	 */
	public synchronized List<ParentSet> getParentSets(final String individualId){
		final List<ParentSet> cached = parentSetsCache.get(individualId);
		if(cached != null)
			return cached;

		final List<ParentSet> sets = List.copyOf(computeParentSets(individualId));
		parentSetsCache.put(individualId, sets);
		return sets;
	}

	private List<ParentSet> computeParentSets(final String individualId){
		final List<ParentLink> links = getParentLinks(individualId);
		if(links.isEmpty())
			return Collections.emptyList();

		final List<FLEFRecord> biological = new ArrayList<>(2);
		String biologicalType = null;
		final List<List<ParentLink>> others = new ArrayList<>();
		for(final ParentLink link : links){
			if(RelationshipReader.isTypeBiologicalChild(link.relationshipType())){
				biological.add(link.parent());
				if(biologicalType == null || RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD.equals(link.relationshipType()))
					biologicalType = link.relationshipType();
				continue;
			}

			final List<String> partnerIds = getPartnerIds(link.parent().getId());
			List<ParentLink> group = null;
			for(final List<ParentLink> candidate : others)
				if(Objects.equals(candidate.getFirst().relationshipType(), link.relationshipType())
						&& candidate.stream().anyMatch(other -> partnerIds.contains(other.parent().getId()))){
					group = candidate;
					break;
				}
			if(group == null){
				group = new ArrayList<>(2);
				others.add(group);
			}
			group.add(link);
		}

		final List<ParentSet> sets = new ArrayList<>(others.size() + 1);
		if(!biological.isEmpty())
			sets.add(new ParentSet(List.copyOf(biological), biologicalType));
		for(final List<ParentLink> group : others){
			final List<FLEFRecord> parents = new ArrayList<>(group.stream().map(ParentLink::parent).toList());
			//a step-parent comes with the partner who is a parent of the individual too (the father who married again): the couple the
			//individual lived with is shown together, the partner is also in the set by birth
			final Set<String> inSet = new HashSet<>();
			for(final FLEFRecord parent : parents)
				inSet.add(parent.getId());
			for(final ParentLink link : group)
				for(final String partnerId : getPartnerIds(link.parent().getId()))
					for(final ParentLink other : links)
						if(other.parent().getId().equals(partnerId) && inSet.add(partnerId))
							parents.add(other.parent());
			sets.add(new ParentSet(List.copyOf(parents), group.getFirst().relationshipType()));
		}
		return sets;
	}

	/** @return	The position, among {@link #getParentSets(String)}, of the set shown in the tree (the first one unless the user chose another). */
	public synchronized int getParentSetIndex(final String individualId){
		return indexOf(getParentSets(individualId), parentSetChoice.get(individualId));
	}

	/** @return	The position of the chosen set, the first one if there is no choice or the set is no longer there. */
	private static int indexOf(final List<ParentSet> sets, final String chosen){
		if(chosen != null)
			for(int i = 0, size = sets.size(); i < size; i ++)
				if(chosen.equals(signature(sets.get(i))))
					return i;
		return 0;
	}

	/** @return	What tells a set from the others whatever its position: the kind of link and the parents. */
	private static String signature(final ParentSet set){
		final List<String> ids = new ArrayList<>(set.parents().size());
		for(final FLEFRecord parent : set.parents())
			ids.add(parent.getId());
		Collections.sort(ids);
		return set.relationshipType() + ":" + String.join(",", ids);
	}

	/** @return	The parents shown in the tree for the individual, {@code null} if it has none. */
	public synchronized ParentSet getSelectedParentSet(final String individualId){
		final List<ParentSet> sets = getParentSets(individualId);
		return (sets.isEmpty()? null: sets.get(indexOf(sets, parentSetChoice.get(individualId))));
	}

	/** Shows in the tree the next set of parents of the individual (the first one after the last) and tells the listeners. */
	public synchronized void cycleParentSet(final String individualId){
		final List<ParentSet> sets = getParentSets(individualId);
		final int count = sets.size();
		if(count < 2)
			return;

		final int next = (indexOf(sets, parentSetChoice.get(individualId)) + 1) % count;
		parentSetChoice.put(individualId, signature(sets.get(next)));
		for(final Runnable listener : parentSetListeners)
			listener.run();
	}

	/** Registers who is told when the set of parents shown for an individual changes. */
	public void addParentSetListener(final Runnable listener){
		parentSetListeners.add(listener);
	}

	/**
	 * Returns the typed parent links of the given child: for each parent,
	 * both the {@link FLEFRecord} and the relationship type through which
	 * that parent is linked to the child.
	 *
	 * @param childId the child id
	 * @return the typed parent links; empty list if none or if the id is null
	 */
	public synchronized List<ParentLink> getParentLinks(final String childId){
		if(childId == null)
			return Collections.emptyList();

		ensureIndices();

		final List<ParentLink> links = individualToParentLinksMap.get(childId);
		return (links != null? List.copyOf(links): Collections.emptyList());
	}

	/**
	 * Returns the relationship type through which {@code parentId} is a
	 * parent of {@code childId}, or {@code null} if no such link exists.
	 * <p>
	 * Example: for a child X that is a biological child of A and an adopted
	 * child of B, this method returns {@code "biological_child"} when called
	 * with {@code (X, A)} and {@code "adoptive_child"} when called with
	 * {@code (X, B)}.
	 *
	 * @param childId  the child id
	 * @param parentId the parent id
	 * @return the relationship type, or {@code null}
	 */
	public synchronized String getParentLinkType(final String childId, final String parentId){
		if(childId == null || parentId == null)
			return null;

		ensureIndices();

		final List<ParentLink> links = individualToParentLinksMap.get(childId);
		if(links == null)
			return null;

		for(final ParentLink link : links)
			if(parentId.equals(link.parent().getId()))
				return link.relationshipType();

		return null;
	}

	/**
	 * Returns the children of a parent, ordered by birth (see {@link PresentationOrder}): the preferred birth of each child decides,
	 * whatever the type of the relationship, and the children without a known birth come last, in the order of the model.
	 * <p>
	 * The order is computed at render time from the evidence and is not genealogical data: nothing is written to the model.
	 */
	public synchronized List<FLEFRecord> getChildren(final String parentId){
		ensureIndices();

		final List<FLEFRecord> children = parentToChildrenMap.get(parentId);
		if(children == null || children.isEmpty())
			return Collections.emptyList();

		return PresentationOrder.children(children, OrderPreferences.children(), this::getIndividualData);
	}

	public synchronized List<String> getRelationshipIdsForIndividual(final String individualId){
		if(individualId == null)
			return Collections.emptyList();

		ensureIndices();

		final List<String> ids = individualToRelationshipIdsMap.get(individualId);
		return (ids != null? new ArrayList<>(ids): Collections.emptyList());
	}

	public synchronized boolean hasDescendants(final String individualId){
		ensureIndices();

		return individualsWithDescendantsSet.contains(individualId);
	}

	/* ======================================================================
	 *                       Delta-Update Invalidation
	 * ====================================================================== */

	/**
	 * Selective Delta-Update when a relationship is added.
	 */
	public synchronized void notifyRelationshipAdded(final String subjectId, final String targetId,
			final String relationshipId){
		if(!initialized)
			return;

		//the hidden individuals depend on the whole model: re-index lazily
		if(PrivacyService.policy() != PrivacyPolicy.SHOW_ALL){
			PrivacyService.invalidate();
			invalidateIndices();
			return;
		}

		//only a parent-child link is applied as a delta: a partner, an associate, ... is not an ancestry link (and the partner index is
		//not updated here), so the indices are re-built lazily
		final FLEFRecord relationship = (relationshipId != null? model.getRecordById(relationshipId): null);
		final String type = (relationship != null? RelationshipReader.extractType(relationship): null);
		if(type == null || !relationshipTypeFilter.test(type)){
			invalidateIndices();
			return;
		}

		//(each entry is added only once: a repeated notification must not duplicate nodes in the tree, or double count the parents)
		if(relationshipId != null){
			if(subjectId != null)
				addOnce(individualToRelationshipIdsMap, subjectId, relationshipId);
			if(targetId != null)
				addOnce(individualToRelationshipIdsMap, targetId, relationshipId);
		}

		if(subjectId != null && targetId != null){
			final FLEFRecord parent = model.getRecordById(targetId);
			final FLEFRecord child = model.getRecordById(subjectId);
			if(parent != null){
				addOnce(individualToParentsMap, subjectId, parent);
				addOnce(individualToParentLinksMap, subjectId, new ParentLink(parent, type));
			}
			if(child != null){
				addOnce(parentToChildrenMap, targetId, child);
				individualsWithDescendantsSet.add(targetId);
			}
		}

		invalidateIndividual(subjectId);
		invalidateIndividual(targetId);
	}

	private static <T> void addOnce(final Map<String, List<T>> index, final String key, final T value){
		final List<T> values = index.computeIfAbsent(key, k -> new ArrayList<>());
		if(!values.contains(value))
			values.add(value);
	}

	/**
	 * Selective Delta-Update when a relationship is removed.
	 */
	public synchronized void notifyRelationshipRemoved(final String relationshipId){
		if(!initialized)
			return;

		// Perform full re-index of relationships only if necessary
		invalidateIndices();
	}

	/**
	 * Invalidates a specific individual entry in the flyweight cache.
	 */
	public synchronized void invalidateIndividual(final String individualId){
		if(individualId != null){
			individualDataCache.remove(individualId);
			//(the sets of parents of any individual can depend on the data of this one: the partners are sorted by the date of the union)
			parentSetsCache.clear();
		}
	}

	/**
	 * Full cache invalidation (triggered on structural model reload).
	 */
	public synchronized void invalidateIndices(){
		individualToParentsMap.clear();
		parentToChildrenMap.clear();
		individualToEventMap.clear();
		individualsWithDescendantsSet.clear();
		individualToRelationshipIdsMap.clear();
		individualToParentLinksMap.clear();
		//a partner whose relationship was removed must not stay connected
		individualToPartnerIdsMap.clear();
		partnerValidFromMap.clear();

		// Clear the flyweight cache so IndividualSummary instances are recreated without deleted relations
		individualDataCache.clear();
		parentSetsCache.clear();

		initialized = false;
		indicesVersion ++;
	}

	/** @return	A number that changes every time the indices are invalidated. */
	public synchronized int indicesVersion(){
		return indicesVersion;
	}

	public String[] getRelationshipAllowedTypes(){
		return relationshipAllowedTypes;
	}

	public Predicate<String> getRelationshipTypeFilter(){
		return relationshipTypeFilter;
	}

}

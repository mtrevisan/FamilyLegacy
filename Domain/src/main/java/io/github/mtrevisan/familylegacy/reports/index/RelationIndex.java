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
package io.github.mtrevisan.familylegacy.reports.index;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;


/**
 * High-level facade orchestrating specialized indices for events, attributes,
 * relationships, lineage, place reverse-lookups, groups, documents, sources, and research questions.
 */
public final class RelationIndex{

	public record ParentEdge(FLEFRecord parent, String relationshipType){}

	private final EventIndex eventIndex;
	private final AttributeIndex attributeIndex;
	private final RelationshipIndex relationshipIndex;
	private final PedigreeIndex pedigreeIndex;
	private final PlaceIndex placeIndex;
	private final GroupIndex groupIndex;
	private final SourceAndMediaIndex sourceAndDocumentIndex;
	private final ResearchIndex researchIndex;
	private final KinshipResolver kinshipResolver;


	private RelationIndex(final FLEFModel model, final Predicate<FLEFRecord> filter){
		this.eventIndex = new EventIndex(model, filter);
		this.attributeIndex = new AttributeIndex(model, filter);
		this.relationshipIndex = new RelationshipIndex(model, filter);
		this.pedigreeIndex = new PedigreeIndex(model, filter);
		this.placeIndex = new PlaceIndex(model, filter);
		this.groupIndex = new GroupIndex(model, filter);
		this.sourceAndDocumentIndex = new SourceAndMediaIndex(model, filter);
		this.researchIndex = new ResearchIndex(model, filter);
		this.kinshipResolver = new KinshipResolver(this.pedigreeIndex, this.relationshipIndex, model);
	}


	public static RelationIndex build(final FLEFModel model){
		return build(model, r -> true);
	}

	public static RelationIndex build(final FLEFModel model, final Predicate<FLEFRecord> isVisibleFilter){
		return new RelationIndex(model, isVisibleFilter != null? isVisibleFilter: r -> true);
	}

	/**
	 * Returns the root followed by every ancestor, grouped by generation:
	 * root, parents, grandparents, great-grandparents, and so on. Within a
	 * generation, order follows the model. Each individual appears at most
	 * once.
	 */
	public List<FLEFRecord> ancestorsByGeneration(final FLEFRecord root){
		return ancestorsByGeneration(root, 0);
	}

	/**
	 * Returns the root followed by the ancestors, grouped by generation, as far as the generation asked.
	 *
	 * @param generations	How many generations of ancestors to follow (1 is the parents), 0 for all of them.
	 */
	public List<FLEFRecord> ancestorsByGeneration(final FLEFRecord root, final int generations){
		return flatten(ancestorLevels(root, generations));
	}

	/**
	 * @param root	The root.
	 * @param generations	How many generations of ancestors to follow (1 is the parents), 0 for all of them.
	 * @return	The generations: the first has the root, the next its parents, then the grandparents, and so on; a person is in the first
	 * 	generation it is found in.
	 */
	public List<List<FLEFRecord>> ancestorLevels(final FLEFRecord root, final int generations){
		return levels(root, generations, this::parentsOf);
	}

	/**
	 * @param root	The root.
	 * @param generations	How many generations of descendants to follow (1 is the children), 0 for all of them.
	 * @return	The generations: the first has the root, the next its children, then the grandchildren, and so on; a person is in the first
	 * 	generation it is found in.
	 */
	public List<List<FLEFRecord>> descendantLevels(final FLEFRecord root, final int generations){
		return levels(root, generations, this::childrenOf);
	}

	private static List<List<FLEFRecord>> levels(final FLEFRecord root, final int generations,
			final Function<FLEFRecord, List<FLEFRecord>> next){
		final List<List<FLEFRecord>> out = new ArrayList<>();
		final Set<String> seen = new HashSet<>();
		seen.add(root.getId());
		List<FLEFRecord> level = List.of(root);
		while(!level.isEmpty()){
			out.add(level);
			if(generations > 0 && out.size() > generations)
				break;

			final List<FLEFRecord> following = new ArrayList<>();
			for(final FLEFRecord current : level)
				for(final FLEFRecord relative : next.apply(current))
					if(seen.add(relative.getId()))
						following.add(relative);
			level = following;
		}
		return out;
	}

	/**
	 * Adds, in the order of the generations, the descendants of a person that are not in {@code seen} yet. The descendants of a person that
	 * was walked by a previous call are all in {@code seen} already, so that person is not walked again (two siblings whose families married
	 * share a branch: it would be visited once for each of them).
	 *
	 * @param root	The person.
	 * @param seen	The people already collected (and the ones that are added).
	 * @param expanded	The people whose descendants have been collected by a previous call (and the ones that are walked now).
	 * @param out	Where the new people are added.
	 */
	private void addNewDescendants(final FLEFRecord root, final Set<String> seen, final Set<String> expanded, final List<FLEFRecord> out){
		final Set<String> visited = new HashSet<>();
		visited.add(root.getId());
		List<FLEFRecord> level = List.of(root);
		while(!level.isEmpty()){
			final List<FLEFRecord> following = new ArrayList<>();
			for(final FLEFRecord current : level){
				if(!expanded.add(current.getId()))
					continue;

				for(final FLEFRecord child : childrenOf(current))
					if(visited.add(child.getId())){
						following.add(child);
						if(seen.add(child.getId()))
							out.add(child);
					}
			}
			level = following;
		}
	}

	private static List<FLEFRecord> flatten(final List<List<FLEFRecord>> levels){
		final List<FLEFRecord> out = new ArrayList<>();
		for(final List<FLEFRecord> level : levels)
			out.addAll(level);
		return out;
	}

	public List<FLEFRecord> ancestorsWithCollaterals(final FLEFRecord root, final CollateralScope scope){
		return ancestorsWithCollaterals(root, scope, 0);
	}

	/** The same as {@link #ancestorsWithCollaterals(FLEFRecord, CollateralScope)}, as far as the generation asked (0 for all of them). */
	public List<FLEFRecord> ancestorsWithCollaterals(final FLEFRecord root, final CollateralScope scope, final int generations){
		return ancestorsWithCollaterals(ancestorsByGeneration(root, generations), scope);
	}

	/**
	 * @param direct	The ancestors the report is about.
	 * @param scope	The collaterals to add.
	 * @return	The ancestors, followed by the collaterals of those ancestors.
	 */
	public List<FLEFRecord> ancestorsWithCollaterals(final List<FLEFRecord> direct, final CollateralScope scope){
		if(scope == CollateralScope.NONE)
			return direct;

		final List<FLEFRecord> out = new ArrayList<>(direct);
		final Set<String> seen = new HashSet<>();
		for(final FLEFRecord r : direct)
			seen.add(r.getId());
		final Set<String> directIds = new HashSet<>(seen);

		// Layer 1: siblings of each direct ancestor.
		if(scope.ordinal() >= CollateralScope.SIBLINGS.ordinal()){
			for(final FLEFRecord ancestor : direct){
				final FLEFRecord parent = firstParentOf(ancestor);
				if(parent == null)
					continue;
				for(final FLEFRecord sibling : childrenOf(parent))
					if(seen.add(sibling.getId()))
						out.add(sibling);
			}
		}

		// Layer 2: descendants of those siblings.
		if(scope.ordinal() >= CollateralScope.COUSINS.ordinal()){
			final int snap = out.size();
			final Set<String> expanded = new HashSet<>();
			for(int i = 0; i < snap; i ++){
				final FLEFRecord r = out.get(i);
				if(directIds.contains(r.getId()))
					continue;
				addNewDescendants(r, seen, expanded, out);
			}
		}

		// Layer 3 (EXTENDED): associates of everyone already collected.
		if(scope == CollateralScope.EXTENDED){
			final int snap = out.size();
			for(int i = 0; i < snap; i ++)
				for(final FLEFRecord a : associatesOf(out.get(i)))
					if(seen.add(a.getId()))
						out.add(a);
		}

		return out;
	}

	/**
	 * Returns the root followed by every descendant, grouped by generation:
	 * root, children, grandchildren, and so on.
	 */
	public List<FLEFRecord> descendantsByGeneration(final FLEFRecord root){
		return descendantsByGeneration(root, 0);
	}

	/**
	 * Returns the root followed by the descendants, grouped by generation, as far as the generation asked.
	 *
	 * @param generations	How many generations of descendants to follow (1 is the children), 0 for all of them.
	 */
	public List<FLEFRecord> descendantsByGeneration(final FLEFRecord root, final int generations){
		return flatten(descendantLevels(root, generations));
	}

	public List<FLEFRecord> descendantsWithCollaterals(final FLEFRecord root, final CollateralScope scope){
		return descendantsWithCollaterals(root, scope, 0);
	}

	/** The same as {@link #descendantsWithCollaterals(FLEFRecord, CollateralScope)}, as far as the generation asked (0 for all of them). */
	public List<FLEFRecord> descendantsWithCollaterals(final FLEFRecord root, final CollateralScope scope, final int generations){
		return descendantsWithCollaterals(root, descendantsByGeneration(root, generations), scope);
	}

	/**
	 * @param root	The root of the report.
	 * @param direct	The descendants the report is about.
	 * @param scope	The collaterals to add.
	 * @return	The descendants, followed by the collaterals of those descendants.
	 */
	public List<FLEFRecord> descendantsWithCollaterals(final FLEFRecord root, final List<FLEFRecord> direct, final CollateralScope scope){
		if(scope == CollateralScope.NONE)
			return direct;

		final List<FLEFRecord> out = new ArrayList<>(direct);
		final Set<String> seen = new HashSet<>();
		for(final FLEFRecord r : direct)
			seen.add(r.getId());
		final Set<String> directIds = new HashSet<>(seen);

		// Layer 1: spouses of each descendant.
		if(scope.ordinal() >= CollateralScope.SPOUSES.ordinal()){
			for(final FLEFRecord desc : direct)
				for(final FLEFRecord spouse : spousesOf(desc))
					if(seen.add(spouse.getId()))
						out.add(spouse);
		}

		// Layer 2: step-children (children of a spouse, from a different
		// union, that are not descendants of the root).
		if(scope.ordinal() >= CollateralScope.SIBLINGS.ordinal()){
			//(all the descendants of the root, found once: asking it of every child of every spouse is a walk up the tree each time)
			final Set<String> descendantIds = new HashSet<>();
			for(final FLEFRecord descendant : descendantsByGeneration(root, 0))
				descendantIds.add(descendant.getId());
			descendantIds.remove(root.getId());
			for(final FLEFRecord desc : direct){
				for(final FLEFRecord spouse : spousesOf(desc))
					for(final FLEFRecord child : childrenOf(spouse))
						if(!descendantIds.contains(child.getId()) && seen.add(child.getId()))
							out.add(child);
			}
		}

		// Layer 3: descendants of step-children.
		if(scope.ordinal() >= CollateralScope.COUSINS.ordinal()){
			final int snap = out.size();
			final Set<String> expanded = new HashSet<>();
			for(int i = 0; i < snap; i ++){
				final FLEFRecord r = out.get(i);
				if(directIds.contains(r.getId()))
					continue;
				addNewDescendants(r, seen, expanded, out);
			}
		}

		// Layer 4 (EXTENDED): associates.
		if(scope == CollateralScope.EXTENDED){
			final int snap = out.size();
			for(int i = 0; i < snap; i ++)
				for(final FLEFRecord a : associatesOf(out.get(i)))
					if(seen.add(a.getId()))
						out.add(a);
		}

		return out;
	}

	/* ======================================================================
	 *                          Internal helpers
	 * ====================================================================== */

	/**
	 * Returns the first parent of the given person, or {@code null} when the
	 * person has no parents documented. The choice is deterministic (the
	 * first in model order) but arbitrary: it is used only to climb one step
	 * up the pedigree when generating collateral lines, so which parent is
	 * chosen does not matter as long as the sibling set is explored.
	 */
	private FLEFRecord firstParentOf(final FLEFRecord person){
		final List<FLEFRecord> parents = parentsOf(person);
		return (parents.isEmpty()? null: parents.getFirst());
	}


	// --- Individual & Kinship ---
	public List<FLEFRecord> eventsOf(final FLEFRecord person){
		return eventIndex.eventsOf(person);
	}

	public List<FLEFRecord> attributesOf(final FLEFRecord person){
		return attributeIndex.attributesOf(person);
	}

	public List<FLEFRecord> relationshipsOfSubject(final FLEFRecord person){
		return relationshipIndex.relationshipsOf(person);
	}

	public List<FLEFRecord> relationshipsOf(final FLEFRecord person){
		return relationshipIndex.relationshipsOf(person);
	}

	public List<KinshipResolver.IndirectRelation> indirectRelationsDetailed(final FLEFRecord root){
		return kinshipResolver.indirectRelationsDetailed(root);
	}

	// --- Events & Participations ---
	public List<FLEFRecord> participationsOfEvent(final FLEFRecord e){
		return eventIndex.participationsOfEvent(e);
	}

	public List<EventIndex.Participant> participantsOf(final FLEFRecord event){
		//the participants are immutable records, in a list built at each call: no defensive copy is needed
		return eventIndex.participantsOf(event);
	}

	public List<FLEFRecord> participationsOfParticipant(final FLEFRecord p){
		return eventIndex.participationsOfParticipant(p);
	}

	public List<FLEFRecord> groupMembershipsOf(final FLEFRecord person){
		return relationshipIndex.groupMembershipsOf(person);
	}

	public List<FLEFRecord> childrenOf(final FLEFRecord parent){
		return pedigreeIndex.childrenOf(parent);
	}

	/**
	 * @param person	The person.
	 * @param sexOf	The preferred sex of a record.
	 * @return	The father and the mother of the person, by the rule that the whole of the reports share.
	 */
	public ParentSlots parentSlotsOf(final FLEFRecord person, final Function<FLEFRecord, SexType> sexOf){
		return ParentSlots.of(pedigreeIndex.parentEdgesOf(person), sexOf);
	}

	public List<ParentEdge> parentEdgesOf(final FLEFRecord child){
		final List<PedigreeIndex.ParentEdge> edges = pedigreeIndex.parentEdgesOf(child);
		if(edges.isEmpty())
			return List.of();

		final ParentEdge[] result = new ParentEdge[edges.size()];
		for(int i = 0; i < edges.size(); i ++){
			final PedigreeIndex.ParentEdge e = edges.get(i);
			result[i] = new ParentEdge(e.parent(), e.relationshipType());
		}
		return List.of(result);
	}

	public String relationshipTypeFrom(final FLEFRecord parent, final FLEFRecord child){
		return kinshipResolver.relationshipTypeFrom(parent, child);
	}

	public FLEFRecord otherParentOf(final FLEFRecord child, final FLEFRecord person){
		return kinshipResolver.otherParentOf(child, person);
	}


	// --- Group ---
	public List<FLEFRecord> attributesOfGroup(final FLEFRecord g){
		return groupIndex.attributesOfGroup(g);
	}

	public List<FLEFRecord> eventsOfGroup(final FLEFRecord g){
		return eventIndex.eventsOf(g);
	}

	public List<FLEFRecord> membersOf(final FLEFRecord g){
		return groupIndex.membersOf(g);
	}

	public List<FLEFRecord> parentGroupsOf(final FLEFRecord g){
		return groupIndex.parentGroupsOf(g);
	}

	public List<FLEFRecord> childGroupsOf(final FLEFRecord g){
		return groupIndex.childGroupsOf(g);
	}


	// --- Place ---
	public List<FLEFRecord> eventsAtPlace(final FLEFRecord place){
		return placeIndex.eventsAtPlace(place != null? place.getId(): null);
	}

	public List<FLEFRecord> eventsByPlace(final FLEFRecord place){
		return placeIndex.eventsByPlace(place != null? place.getId(): null);
	}

	public List<FLEFRecord> attributesAtPlace(final FLEFRecord place){
		return placeIndex.attributesAtPlace(place != null? place.getId(): null);
	}

	public List<FLEFRecord> placeRelationshipsAsSubject(final FLEFRecord place){
		return placeIndex.placeRelationshipsAsSubject(place);
	}

	public List<FLEFRecord> placeRelationshipsAsTarget(final FLEFRecord place){
		return placeIndex.placeRelationshipsAsTarget(place);
	}


	// --- Source / Repository / Document ---
	public List<FLEFRecord> citationsOfSource(final FLEFRecord s){
		return sourceAndDocumentIndex.citationsOfSource(s);
	}

	public List<FLEFRecord> documentsOfSource(final FLEFRecord s){
		return sourceAndDocumentIndex.documentsOfSource(s);
	}

	public List<FLEFRecord> repositoriesOfSource(final FLEFRecord s){
		return sourceAndDocumentIndex.repositoriesOfSource(s);
	}

	public List<FLEFRecord> sourcesOfRepository(final FLEFRecord r){
		return sourceAndDocumentIndex.sourcesOfRepository(r);
	}

	public List<FLEFRecord> repositoryCitationsOf(final FLEFRecord r){
		return sourceAndDocumentIndex.repositoryCitationsOf(r);
	}

	public List<FLEFRecord> sourcesOfDocument(final FLEFRecord d){
		return sourceAndDocumentIndex.sourcesOfDocument(d);
	}

	public List<FLEFRecord> citationsOfDocument(final FLEFRecord d){
		return sourceAndDocumentIndex.citationsOfDocument(d);
	}


	// --- Research ---
	public List<FLEFRecord> activitiesForQuestion(final FLEFRecord q){
		return researchIndex.activitiesForQuestion(q);
	}

	public List<FLEFRecord> tasksForQuestion(final FLEFRecord q){
		return researchIndex.tasksForQuestion(q);
	}

	public List<FLEFRecord> conclusionsForQuestion(final FLEFRecord q){
		return researchIndex.conclusionsForQuestion(q);
	}

	// --- Direct Group & Ancestry ---
	public List<FLEFRecord> parentsOf(final FLEFRecord ind){
		return pedigreeIndex.parentsOf(ind);
	}

	public List<FLEFRecord> spousesOf(final FLEFRecord ind){
		return relationshipIndex.spousesOf(ind);
	}

	public List<FLEFRecord> associatesOf(final FLEFRecord ind){
		return relationshipIndex.associatesOf(ind);
	}

	public List<FLEFRecord> paternalAncestors(final FLEFRecord root){
		return kinshipResolver.paternalAncestors(root);
	}

	public List<FLEFRecord> maternalAncestors(final FLEFRecord root){
		return kinshipResolver.maternalAncestors(root);
	}

	public List<FLEFRecord> reachable(final FLEFRecord start){
		return kinshipResolver.reachable(start);
	}

	public List<FLEFRecord> indirectRelations(final FLEFRecord root){
		return kinshipResolver.indirectRelationsDetailed(root).stream().map(KinshipResolver.IndirectRelation::individual).toList();
	}

	// --- Research Tasks & Context ---
	public List<FLEFRecord> tasksForActivity(final FLEFRecord activity){
		return researchIndex.tasksForActivity(activity);
	}

	public List<FLEFRecord> contextImpactsFor(final Set<String> targetIds){
		return researchIndex.contextImpactsFor(targetIds);
	}

	public List<FLEFRecord> researchQuestionsFor(final Set<String> targetIds){
		return researchIndex.researchQuestionsFor(targetIds);
	}

}

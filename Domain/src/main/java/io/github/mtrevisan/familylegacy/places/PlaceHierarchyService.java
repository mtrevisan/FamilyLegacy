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
package io.github.mtrevisan.familylegacy.places;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;


/**
 * Pure service that reads the place hierarchy from a {@link FLEFModel}.
 * <p>
 * The hierarchy is not a tree: a place can be the subject of several
 * {@code place_relationship} records (for example, a town can be
 * administratively part of a province and ecclesiastically part of a
 * diocese), so the data is a directed acyclic graph, not a tree. The
 * service preserves the DAG and leaves to the panel the task of
 * presenting it as a tree, by duplicating a place under each of its
 * parents.
 * <p>
 * <b>Direction.</b> The FLEF protocol defines
 * {@code place_relationship} as "subject is part of object". For
 * example, {@code administrative_part_of(Treviso -> Veneto)} means that
 * Treviso is administratively part of Veneto. In tree terms, the
 * {@code subject} is the <b>child</b> (the smaller entity) and the
 * {@code object} is the <b>parent</b> (the containing entity). The
 * service exposes the graph with the parent/child naming, so the panel
 * does not have to remember the inversion.
 * <p>
 * <b>Orphan places.</b> Not every place has a declared hierarchy: some
 * places are recorded with no {@code place_relationship} at all, and
 * some are recorded only as subjects of a relationship whose target is
 * missing from the model. Both cases are handled by treating a place as
 * a <b>root</b> whenever it never appears as a child of a valid
 * relationship. This is a deliberate choice: an orphan place is still a
 * place, not an error, and it belongs at the top level of the
 * presentation, next to the places that are genuinely at the top of a
 * hierarchy.
 * <p>
 * <b>Cycles.</b> The FLEF specification recommends preventing cycles in
 * place relationships, but a malformed file could still contain one.
 * The service detects reachability without recursion and, when a cycle
 * exists, the panel breaks it at the first repeated node and marks the
 * node as a cycle so the renderer can flag it. The service never throws
 * on cycles.
 */
public final class PlaceHierarchyService{

	/** A minimal, immutable view of a {@code PlaceRecord}. */
	public record PlaceReference(String id, String name, String type, String coordinates, List<String> notes,
			String displayText){

		public PlaceReference{
			notes = (notes != null? List.copyOf(notes): List.of());
		}

		/** Returns {@code true} when the place has a usable display name. */
		public boolean hasName(){
			return name != null && !name.isBlank();
		}
	}

	/**
	 * A relation between two places, as declared by a
	 * {@code PlaceRelationshipRecord}.
	 * <p>
	 * The naming follows the tree semantics: {@code parentId} is the
	 * containing place (the FLEF {@code object}), {@code childId} is the
	 * contained place (the FLEF {@code subject}). The protocol defines
	 * the relationship as "subject is part of object", so this mapping
	 * is not intuitive from the field names alone.
	 */
	public record PlaceRelation(
		String relationshipId,
		String parentId,
		String childId,
		String relationType,
		String validFrom,
		String validTo){}

	/**
	 * The complete hierarchy: places indexed by id, relations, and the
	 * indexes needed to walk the graph in either direction.
	 */
	public record Hierarchy(
		Map<String, PlaceReference> places,
		List<PlaceRelation> relations,
		Map<String, List<PlaceRelation>> outgoingByParent,
		Map<String, List<PlaceRelation>> incomingByChild,
		List<String> rootIds,
		Set<String> rootIdSet){

		/** The roots are given in order; the set to look them up is made from them. */
		public Hierarchy(final Map<String, PlaceReference> places, final List<PlaceRelation> relations,
				final Map<String, List<PlaceRelation>> outgoingByParent, final Map<String, List<PlaceRelation>> incomingByChild,
				final List<String> rootIds){
			this(places, relations, outgoingByParent, incomingByChild, rootIds, new HashSet<>(rootIds));
		}

		/** Returns the outgoing relations of the given place, in stable order. */
		public List<PlaceRelation> childrenOf(final String parentId){
			return outgoingByParent.getOrDefault(parentId, List.of());
		}

		/** Returns the incoming relations of the given place, in stable order. */
		public List<PlaceRelation> parentsOf(final String childId){
			return incomingByChild.getOrDefault(childId, List.of());
		}

		/** Returns whether the given place is presented as a root. */
		public boolean isRoot(final String placeId){
			return rootIdSet.contains(placeId);
		}
	}


	private PlaceHierarchyService(){}


	/**
	 * Reads the place hierarchy from the given model.
	 *
	 * @param model the model; must not be {@code null}
	 * @return the hierarchy, never {@code null}
	 */
	public static Hierarchy load(final FLEFModel model){
		return load(model, true);
	}

	/**
	 * Reads the place hierarchy, optionally without the display text of the places (their name is used instead): describing every place is
	 * what costs most, and who only needs the structure (types, relations) does not need it.
	 *
	 * @param model	The model.
	 * @param describe	Whether the display text of each place is built.
	 * @return	The hierarchy.
	 */
	public static Hierarchy load(final FLEFModel model, final boolean describe){
		// --- 1. Index every place ---
		final Map<String, PlaceReference> places = new LinkedHashMap<>();
		final List<FLEFRecord> placeRecords = PrivacyService.visible(model, model.getRecordsByType(PlaceReader.TYPE));
		for(final FLEFRecord place : placeRecords){
			final String displayText = (describe? RecordDisplay.describe(place, model): null);
			final PlaceReference ref = toPlaceReference(place, displayText);
			if(ref != null)
				places.put(ref.id(), ref);
		}

		// --- 2. Index every relation that resolves to two known places ---
		final List<PlaceRelation> relations = new ArrayList<>();
		final List<FLEFRecord> placeRelationshipRecords = PrivacyService.visible(model, model.getRecordsByType(PlaceRelationshipReader.TYPE));
		for(final FLEFRecord placeRelationship : placeRelationshipRecords){
			final PlaceRelation rel = toPlaceRelation(placeRelationship, places);
			if(rel != null)
				relations.add(rel);
		}

		// --- 3. Group relations by parent and by child, sorting each
		//         group by name for a stable, readable order ---
		final Map<String, List<PlaceRelation>> outgoing = new LinkedHashMap<>();
		final Map<String, List<PlaceRelation>> incoming = new LinkedHashMap<>();
		for(final PlaceRelation rel : relations){
			outgoing.computeIfAbsent(rel.parentId(), k -> new ArrayList<>())
				.add(rel);
			incoming.computeIfAbsent(rel.childId(), k -> new ArrayList<>())
				.add(rel);
		}
		for(final List<PlaceRelation> list : outgoing.values())
			sortRelationsByName(list, places, PlaceRelation::childId);
		for(final List<PlaceRelation> list : incoming.values())
			sortRelationsByName(list, places, PlaceRelation::parentId);

		// --- 4. Compute the roots ---
		// A place is a root when it never appears as a child of a valid
		// relation. This includes:
		//   - places that are at the top of a hierarchy;
		//   - places with no relations at all (orphans);
		//   - places that are only subjects of a relationship whose
		//     object is missing from the model.
		final Set<String> children = new LinkedHashSet<>(incoming.keySet());
		final List<String> roots = new ArrayList<>();
		for(final String id : places.keySet())
			if(!children.contains(id))
				roots.add(id);

		// --- 5. Handle cycles and unreachable places ---
		// A place that only appears inside a cycle would never be reached
		// from a root. We compute the set of reachable places and promote
		// the unreachable ones to roots, so nothing is silently dropped.
		// The promoted set is computed first, then appended, to avoid
		// mutating `roots` while it is being iterated.
		final Set<String> reachable = computeReachable(roots, outgoing);
		final List<String> promoted = new ArrayList<>();
		for(final String id : places.keySet())
			//(the roots are reachable, being the starting points)
			if(!reachable.contains(id))
				promoted.add(id);
		roots.addAll(promoted);

		// --- 6. Sort the roots by name for a stable, readable order ---
		roots.sort((a, b) -> compareByName(places, a, b));

		return new Hierarchy(places, relations, outgoing, incoming, roots);
	}


	/* ======================================================================
	 *                          Extraction helpers
	 * ====================================================================== */

	private static PlaceReference toPlaceReference(final FLEFRecord record, final String displayText){
		final String id = record.getId();
		if(id == null)
			return null;

		final String name = PlaceReader.extractPrimaryName(record);
		final String type = PlaceReader.extractType(record);
		final String coordinates = PlaceReader.extractCoordinates(record);
		final List<String> notes = extractNotes(record);
		return new PlaceReference(id, (name != null? name: record.getId()), type, coordinates, notes, (displayText != null? displayText: (name != null? name: id)));
	}

	/**
	 * Extracts the text of every {@code note} child of the place. The
	 * text is taken from the {@code text} child of the note structure,
	 * which is the mandatory field of {@code NoteStructure} in the FLEF
	 * protocol. Blank notes are skipped.
	 */
	private static List<String> extractNotes(final FLEFRecord record){
		final List<String> notes = new ArrayList<>();
		for(final FLEFRecord note : FLEFRecordHelper.findChildren(record, PlaceReader.TAG_NOTE)){
			final String text = FLEFRecordHelper.getChildValue(note, NoteReader.TAG_TEXT);
			if(text != null && !text.isBlank())
				notes.add(text.trim());
		}
		return notes;
	}

	private static PlaceRelation toPlaceRelation(final FLEFRecord record,
			final Map<String, PlaceReference> places){
		// FLEF: place_relationship is "subject is part of object". The
		// subject is the contained place (the child in tree terms), the
		// object is the containing place (the parent). The naming in the
		// returned record follows the tree semantics, not the field names.
		final String childId = record.extractReferencedId(PlaceRelationshipReader.TAG_SUBJECT, PlaceReader.TYPE);
		final String parentId = record.extractReferencedId(PlaceRelationshipReader.TAG_TARGET, PlaceReader.TYPE);
		if(parentId == null || childId == null)
			return null;

		// Both endpoints must resolve to a place that exists in the model.
		// A relation that points to a missing place is ignored: it would
		// produce a dangling edge in the tree.
		if(!places.containsKey(parentId) || !places.containsKey(childId))
			return null;

		final String relationType = PlaceRelationshipReader.extractType(record);
		final String validFrom = extractDateValue(record, PlaceRelationshipReader.TAG_VALID_FROM);
		final String validTo = extractDateValue(record, PlaceRelationshipReader.TAG_VALID_TO);
		return new PlaceRelation(record.getId(), parentId, childId, relationType, validFrom, validTo);
	}

	/**
	 * Extracts the value of a nested {@code DateStructure}, or
	 * {@code null} when the field is absent or empty.
	 * <p>
	 * In FLEF 0.2.0, {@code DateStructure.value} is a {@code DateValue}
	 * oneof: {@code point.full_date.value},
	 * {@code bounded.not_before.full_date.value},
	 * {@code bounded.not_after.full_date.value},
	 * {@code spanning.from.full_date.value},
	 * {@code spanning.to.full_date.value}. The first non-empty leaf
	 * value found by a depth-first walk is returned. The tree is small,
	 * so the walk is negligible.
	 */
	private static String extractDateValue(final FLEFRecord record, final String tag){
		final FLEFRecord dateStruct = FLEFRecordHelper.findChild(record, tag);
		if(dateStruct == null)
			return null;

		return findFirstNonBlankValue(dateStruct);
	}

	private static String findFirstNonBlankValue(final FLEFRecord record){
		for(final FLEFRecord child : record.getChildren()){
			final String direct = child.getValue();
			if(direct != null && !direct.isBlank())
				return direct;

			final String nested = findFirstNonBlankValue(child);
			if(nested != null)
				return nested;
		}
		return null;
	}

	/**
	 * Computes the set of places reachable from the given roots, walking
	 * the outgoing relations. Uses an iterative stack rather than
	 * recursion, so a deep or malformed hierarchy cannot overflow the
	 * call stack.
	 */
	private static Set<String> computeReachable(final List<String> roots,
			final Map<String, List<PlaceRelation>> outgoing){
		final Set<String> reachable = new HashSet<>();
		final Deque<String> stack = new ArrayDeque<>(roots);
		while(!stack.isEmpty()){
			final String id = stack.pop();
			if(!reachable.add(id))
				continue;

			for(final PlaceRelation rel : outgoing.getOrDefault(id, List.of()))
				stack.push(rel.childId());
		}
		return reachable;
	}

	private static void sortRelationsByName(final List<PlaceRelation> list,
			final Map<String, PlaceReference> places,
			final Function<PlaceRelation, String> idExtractor){
		list.sort((a, b) -> compareByName(places, idExtractor.apply(a), idExtractor.apply(b)));
	}

	private static int compareByName(final Map<String, PlaceReference> places, final String a, final String b){
		final PlaceReference ra = places.get(a);
		final PlaceReference rb = places.get(b);
		final String na = (ra != null? ra.name(): a);
		final String nb = (rb != null? rb.name(): b);
		return String.CASE_INSENSITIVE_ORDER.compare(
			(na != null? na: StringUtils.EMPTY),
			(nb != null? nb: StringUtils.EMPTY));
	}

	/**
	 * Returns the declared relationship types as a list. Kept here so
	 * the panel does not need to know the reader's array shape.
	 */
	public static List<String> declaredRelationTypes(){
		return Arrays.stream(PlaceRelationshipReader.TYPES).toList();
	}

}

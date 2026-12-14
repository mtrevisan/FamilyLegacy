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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyExporter;
import io.github.mtrevisan.familylegacy.search.query.QueryEvaluator;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * Reduces a model to what an export writes: first the records and the data that the privacy policy hides are removed (as the FLEF
 * export does), then the part of the tree the user chose is kept. The model is not modified.
 * <p>
 * For a part of the tree, what is kept is the chosen individuals, their attributes, the relationships among them, the events they
 * take part in, and what these refer to (places and their containers, sources, repositories, extracts, media, groups). The research
 * records are not kept: no format of the exchange can hold them.
 * </p>
 */
public final class ExportPreparer{

	/** The outcome of the preparation. */
	public record Prepared(FLEFModel model, int omittedRecords, int omittedNodes){}


	/** The records that a kept record can pull in by referring to them. */
	private static final Set<String> FOLLOWED_TYPES = Set.of(PlaceReader.TYPE, SourceReader.TYPE, RepositoryReader.TYPE, MediaReader.TYPE,
		ExtractReader.TYPE, GroupReader.TYPE);


	private ExportPreparer(){}


	/**
	 * @param model	The model.
	 * @param options	What the user chose.
	 * @return	The model to write, with what the privacy policy omitted.
	 */
	public static Prepared prepare(final FLEFModel model, final ExportOptions options){
		final PrivacyExporter.Result filtered = PrivacyExporter.filter(model, options.privacy());
		final FLEFModel visible = filtered.model();
		if(options.scope() == ExportScope.WHOLE_TREE)
			return new Prepared(visible, filtered.omittedRecords(), filtered.omittedNodes());

		final Set<String> individuals = switch(options.scope()){
			case TAGGED -> taggedIndividuals(model, visible, options.tag());
			case GROUP -> groupIndividuals(model, visible, options.group());
			case MARKED -> markedIndividuals(model, visible);
			default -> relatives(visible, options.focusId());
		};
		return new Prepared(subset(visible, individuals), filtered.omittedRecords(), filtered.omittedNodes());
	}

	/**
	 * The individuals that hold the query now. The query is asked of the whole model (a condition can look at what the privacy policy
	 * hides, as the tags do), and only the individuals that survive the privacy policy are kept.
	 */
	public static Set<String> groupIndividuals(final FLEFModel source, final FLEFModel visible, final QueryNode group){
		final Set<String> ids = new HashSet<>();
		if(group == null)
			return ids;

		for(final FLEFRecord member : QueryEvaluator.evaluate(source, group))
			if(visible.hasRecord(member.getId()))
				ids.add(member.getId());
		return ids;
	}

	/** The marked individuals that are in the file and survive the privacy policy. */
	public static Set<String> markedIndividuals(final FLEFModel source, final FLEFModel visible){
		final Set<String> ids = new HashSet<>();
		for(final String id : source.marks().ids())
			if(visible.hasRecord(id))
				ids.add(id);
		return ids;
	}

	public static Set<String> taggedIndividuals(final FLEFModel source, final FLEFModel visible, final String tag){
		final Set<String> ids = new HashSet<>();
		if(tag != null)
			for(final FLEFRecord individual : visible.getRecordsByType(IndividualReader.TYPE))
				if(source.tags().has(individual.getId(), tag))
					ids.add(individual.getId());
		return ids;
	}

	/** The individual, the ancestors, the descendants, the siblings, and the spouses of the individual and of the descendants. */
	private static Set<String> relatives(final FLEFModel model, final String focusId){
		final Set<String> ids = new HashSet<>();
		if(focusId == null || !model.hasRecord(focusId) || model.getRecordById(focusId) == null)
			return ids;

		final Map<String, List<String>> parents = new HashMap<>();
		final Map<String, List<String>> children = new HashMap<>();
		final Map<String, List<String>> partners = new HashMap<>();
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			final String subject = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL);
			final String target = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_INDIVIDUAL);
			if(subject == null || target == null)
				continue;

			final String type = RelationshipReader.extractType(relationship);
			if(RelationshipReader.isTypeChild(type)){
				parents.computeIfAbsent(subject, k -> new ArrayList<>()).add(target);
				children.computeIfAbsent(target, k -> new ArrayList<>()).add(subject);
			}
			else if(RelationshipReader.isTypePartner(type)){
				partners.computeIfAbsent(subject, k -> new ArrayList<>()).add(target);
				partners.computeIfAbsent(target, k -> new ArrayList<>()).add(subject);
			}
		}

		ids.add(focusId);
		//the ancestors
		walk(focusId, parents, ids);
		//the siblings: the other children of the parents
		for(final String parent : parents.getOrDefault(focusId, List.of()))
			ids.addAll(children.getOrDefault(parent, List.of()));
		//the descendants
		final Set<String> descendants = new HashSet<>();
		descendants.add(focusId);
		walk(focusId, children, descendants);
		ids.addAll(descendants);
		//the spouses
		for(final String descendant : descendants)
			ids.addAll(partners.getOrDefault(descendant, List.of()));
		return ids;
	}

	private static void walk(final String start, final Map<String, List<String>> next, final Set<String> visited){
		final Deque<String> queue = new ArrayDeque<>();
		queue.add(start);
		while(!queue.isEmpty())
			for(final String id : next.getOrDefault(queue.poll(), List.of()))
				if(visited.add(id))
					queue.add(id);
	}

	private static FLEFModel subset(final FLEFModel model, final Set<String> individuals){
		final Set<String> keep = new HashSet<>(individuals);
		final List<FLEFRecord> roots = new ArrayList<>();
		final Set<String> keptEvents = new HashSet<>();

		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE))
			if(individuals.contains(individual.getId()))
				roots.add(individual);
		for(final FLEFRecord attribute : model.getRecordsByType(IndividualAttributeReader.TYPE))
			if(individuals.contains(IndividualAttributeReader.extractIndividualId(attribute)))
				roots.add(attribute);
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			final String subject = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL);
			final String target = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_INDIVIDUAL);
			final String group = (subject == null? FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_GROUP)
				: FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_GROUP));
			final boolean subjectKept = (subject == null || individuals.contains(subject));
			final boolean targetKept = (target == null || individuals.contains(target));
			//a relationship between two individuals needs both; one with a group needs the individual (the group is then followed)
			if(subjectKept && targetKept && (subject != null || target != null)){
				roots.add(relationship);
				if(group != null)
					keep.add(group);
			}
		}
		for(final FLEFRecord participation : model.getRecordsByType(EventParticipationReader.TYPE)){
			final String individual = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_PARTICIPANT + "."
				+ EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL);
			if(individual != null && individuals.contains(individual)){
				roots.add(participation);
				final String event = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_EVENT);
				if(event != null && keptEvents.add(event)){
					final FLEFRecord record = model.getRecordById(event);
					if(record != null)
						roots.add(record);
				}
			}
		}
		//the participations of the other individuals in the kept events are not kept: the events stay with the individuals chosen

		for(final FLEFRecord root : roots)
			keep.add(root.getId());
		follow(model, roots, keep);

		final FLEFModel result = new FLEFModel();
		final FLEFRecord header = FLEFRecord.createEmpty();
		model.getHeader()
			.deepCopyTo(header);
		result.setHeader(header);
		for(final FLEFRecord record : model.getRecords())
			if(keep.contains(record.getId())){
				final FLEFRecord copy = FLEFRecord.createEmpty();
				record.deepCopyTo(copy);
				result.addRecord(copy);
			}
		return result;
	}

	/** Adds the records the kept ones refer to (places and the places that contain them, sources, repositories, extracts, media, groups). */
	private static void follow(final FLEFModel model, final List<FLEFRecord> roots, final Set<String> keep){
		final Deque<FLEFRecord> queue = new ArrayDeque<>(roots);
		final Set<String> scanned = new HashSet<>();
		while(true){
			while(!queue.isEmpty()){
				final FLEFRecord record = queue.poll();
				if(scanned.add(record.getId()))
					scan(model, record, keep, queue);
			}
			//a kept place brings the places that contain it
			boolean added = false;
			for(final FLEFRecord relationship : model.getRecordsByType(PlaceRelationshipReader.TYPE)){
				final String subject = FLEFRecordHelper.getChildValue(relationship, PlaceRelationshipReader.TAG_SUBJECT_PLACE);
				final String target = FLEFRecordHelper.getChildValue(relationship, PlaceRelationshipReader.TAG_TARGET_PLACE);
				if(subject != null && target != null && keep.contains(subject)){
					added |= keep.add(relationship.getId());
					//(a place that is not in the model, a dangling reference, has nothing to bring)
					final FLEFRecord container = model.getRecordById(target);
					if(container != null && keep.add(target)){
						added = true;
						queue.add(container);
					}
				}
			}
			if(!added && queue.isEmpty())
				return;
		}
	}

	private static void scan(final FLEFModel model, final FLEFRecord node, final Set<String> keep, final Deque<FLEFRecord> queue){
		final String value = node.getValue();
		if(value != null && node.getTag() != null && !value.isEmpty() && value.length() < 64){
			final FLEFRecord target = model.getRecordById(value);
			if(target != null && target != node && FOLLOWED_TYPES.contains(target.getTag().toUpperCase(Locale.ROOT)) && keep.add(target.getId()))
				queue.add(target);
		}
		for(final FLEFRecord child : node.getChildren())
			scan(model, child, keep, queue);
	}

}

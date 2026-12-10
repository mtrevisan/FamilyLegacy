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
package io.github.mtrevisan.familylegacy.io.merger;

import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordTags;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Adds the research of another file to the open one: the people, the places, the sources of the other file are compared with the ones of
 * the open file (see {@link FLEFMerger}), what is the same is united, what is new is added.
 * <p>
 * It works in two steps, so that the user decides with the result in front of them:
 * <ol>
 *   <li>{@link #preview} merges the two files <em>in memory</em>, without touching the open one, and tells what would happen: what
 *     would be united, what would be added, which pairs are probable matches only, and whether the people of the other file join the
 *     tree of the open one or stay in separate branches;</li>
 *   <li>{@link #apply} writes that result into the open model, so that a single step of the history undoes it. The ids of the open file
 *     never change, and what the open file had is never lost: a person of the other file that matches nobody is added as a new one.</li>
 * </ol>
 */
public final class FileJoin{

	/** What may be united by itself. */
	public enum Mode{
		/** The matches that are certain are united, the probable ones become identity hypotheses to be evaluated. */
		UNITE_CERTAIN,
		/**
		 * The likely matches are united too: for a file that is a new copy of the one that is open (the same research read again), where
		 * the same person, with nothing to tell it from another of the same name, scores a little under the certain ones.
		 */
		UNITE_LIKELY,
		/** Nothing is united by itself: every match, also a certain one, becomes an identity hypothesis. */
		PROPOSE_ONLY
	}

	/** A pair of records that may be the same entity, and was not united. */
	public record Probable(String kind, String openId, String incomingId, double probability, String rationale, String hypothesisId){}

	/**
	 * A group of people of the other file that are connected to each other (by kinship) and to nobody of the open file.
	 *
	 * @param representativeId	A person to tell the branch by: the one that has no known parents in the branch, if any.
	 * @param name	Its name.
	 * @param size	The people of the branch.
	 * @param probableMatches	How many of them are in a probable pair (a decision of the researcher may still join the branch).
	 * @param people	The ids of the people of the branch (in the result).
	 */
	public record Branch(String representativeId, String name, int size, int probableMatches, List<String> people){

		public Branch{
			people = List.copyOf(people);
		}

	}

	/**
	 * What the user decided in the preview.
	 *
	 * @param leftOutBranches	The {@link Branch#representativeId() representatives} of the branches that are not added.
	 * @param unite	The hypotheses ({@link Probable#hypothesisId()}) of the probable pairs that are united now.
	 */
	public record Selection(Set<String> leftOutBranches, Set<String> unite){

		public static final Selection NONE = new Selection(Set.of(), Set.of());


		public Selection{
			leftOutBranches = Set.copyOf(leftOutBranches);
			unite = Set.copyOf(unite);
		}

	}

	/**
	 * @param unitedPeople	The people of the other file that are the same as people of the open one: where the two trees meet.
	 * @param attachedPeople	The people of the other file that end up in the tree of the open one (the united ones and the ones
	 * 	connected to them), at least one connection exists.
	 * @param separate	The branches of the other file that do not join the open tree.
	 */
	public record Connectivity(int unitedPeople, int attachedPeople, List<Branch> separate){

		public Connectivity{
			separate = List.copyOf(separate);
		}


		/** @return	Whether the whole other file joins the open tree. */
		public boolean joins(){
			return (unitedPeople > 0 && separate.isEmpty());
		}

	}

	/**
	 * What the join would do.
	 *
	 * @param report	The decisions taken by the comparison, and the merged file.
	 * @param openIds	The ids the open file has now.
	 * @param incomingPeople	The people of the other file.
	 * @param newPeople	The ids (in the result) of the people of the other file that match nobody.
	 * @param united	How many records of the other file are united with one of the open file, by kind.
	 * @param added	How many records of the other file are added as new, by kind.
	 * @param probable	The pairs that may be the same entity and were not united.
	 * @param connectivity	Whether the two trees join.
	 */
	public record Preview(MergeReport report, Set<String> openIds, int incomingPeople, List<String> newPeople, Map<String, Integer> united,
			Map<String, Integer> added, List<Probable> probable, Connectivity connectivity){

		public Preview{
			openIds = Set.copyOf(openIds);
			newPeople = List.copyOf(newPeople);
			united = Map.copyOf(united);
			added = Map.copyOf(added);
			probable = List.copyOf(probable);
		}


		/** @return	Whether the join changes nothing (the other file has nothing that the open one lacks). */
		public boolean isEmpty(){
			return (added.isEmpty() && report.decisions().isEmpty());
		}

	}

	/**
	 * What was written to the open file.
	 *
	 * @param recordsAdded	The new records.
	 * @param recordsChanged	The records of the open file that gained something from the other one.
	 * @param recordsRemoved	The records that the union made useless (their content is in the survivor).
	 * @param tagged	The people that were tagged as imported.
	 */
	public record Applied(int recordsAdded, int recordsChanged, int recordsRemoved, int tagged){}


	/** The probability from which a match is united in {@link Mode#UNITE_LIKELY}. */
	public static final double LIKELY_THRESHOLD = 0.8;


	private FileJoin(){}


	/**
	 * Compares the other file with the open one and tells what a join would do. Nothing is modified.
	 *
	 * @param grammar	The FLEF grammar.
	 * @param open	The open model.
	 * @param incoming	The model of the other file (read, not to be used again after the join).
	 * @param mode	How much may be united without asking.
	 * @param clock	The clock of the audit entries.
	 */
	public static Preview preview(final FLEFGrammar grammar, final FLEFModel open, final FLEFModel incoming, final Mode mode,
			final Clock clock){
		final double auto = switch(mode){
			case UNITE_CERTAIN -> FLEFMerger.DEFAULT_AUTO_THRESHOLD;
			case UNITE_LIKELY -> LIKELY_THRESHOLD;
			case PROPOSE_ONLY -> 1.01;
		};
		final MergeReport report = new FLEFMerger(grammar, auto, FLEFMerger.DEFAULT_REVIEW_THRESHOLD, clock)
			.merge(open, incoming);
		final FLEFModel merged = report.mergedModel();

		final Set<String> openIds = new HashSet<>(open.getRecordCount());
		for(final FLEFRecord record : open.getRecords())
			openIds.add(record.getId());

		//(the ids that the incoming records have in the result; the ones of records that were united are the ones of the open file)
		final Set<String> incomingIds = new LinkedHashSet<>(report.idMapping().values());
		final Set<String> incomingPeople = new LinkedHashSet<>();
		for(final FLEFRecord individual : incoming.getRecordsByType(IndividualReader.TYPE)){
			final String id = report.idMapping().get(individual.getId());
			if(id != null)
				incomingPeople.add(id);
		}

		final Map<String, Integer> united = new LinkedHashMap<>();
		for(final MergeReport.Decision decision : report.decisions(MergeReport.DecisionType.AUTO_MERGED))
			united.merge(decision.kind(), 1, Integer::sum);

		final Map<String, Integer> added = new LinkedHashMap<>();
		final List<String> newPeople = new ArrayList<>();
		for(final String id : incomingIds){
			if(openIds.contains(id))
				continue;

			final FLEFRecord record = merged.getRecordById(id);
			if(record == null)
				continue;

			added.merge(record.getTag(), 1, Integer::sum);
			if(incomingPeople.contains(id))
				newPeople.add(id);
		}

		final List<Probable> probable = probablePairs(report, openIds, incomingIds, merged);

		return new Preview(report, openIds, incomingPeople.size(), newPeople, united, added, probable,
			connectivity(merged, openIds, incomingPeople, report, probable));
	}

	private static List<Probable> probablePairs(final MergeReport report, final Set<String> openIds, final Set<String> incomingIds,
			final FLEFModel merged){
		final List<Probable> pairs = new ArrayList<>();
		for(final MergeReport.Decision decision : report.decisionsNeedingReview()){
			if(decision.relatedIds().size() != 2)
				continue;

			//the one of the open file is the one that was there before
			String openId = decision.relatedIds().get(0);
			String incomingId = decision.relatedIds().get(1);
			if(!openIds.contains(openId) && openIds.contains(incomingId)){
				final String swap = openId;
				openId = incomingId;
				incomingId = swap;
			}
			if(!openIds.contains(openId) || openIds.contains(incomingId) || !incomingIds.contains(incomingId))
				continue;

			pairs.add(new Probable(decision.kind(), openId, incomingId, decision.probability(), decision.rationale(), decision.recordId()));
		}
		return pairs;
	}

	/**
	 * The people of the other file are grouped by kinship, in the result: a group that holds somebody of the open file is attached, one
	 * that does not is a separate branch.
	 */
	private static Connectivity connectivity(final FLEFModel merged, final Set<String> openIds, final Set<String> incomingPeople,
			final MergeReport report, final List<Probable> probable){
		final Set<String> probableIncoming = new HashSet<>();
		for(final Probable pair : probable)
			probableIncoming.add(pair.incomingId());

		int attached = 0;
		final List<Branch> separate = new ArrayList<>();
		for(final UnconnectedTrees.Tree tree : UnconnectedTrees.of(merged)){
			int fromIncoming = 0;
			boolean hasOpen = false;
			int probableMatches = 0;
			for(final String id : tree.people()){
				if(incomingPeople.contains(id))
					fromIncoming ++;
				if(openIds.contains(id))
					hasOpen = true;
				if(probableIncoming.contains(id))
					probableMatches ++;
			}
			if(fromIncoming == 0)
				continue;

			if(hasOpen)
				attached += fromIncoming;
			else
				separate.add(new Branch(tree.rootId(), nameOf(merged.getRecordById(tree.rootId())), tree.size(), probableMatches, tree.people()));
		}
		//the biggest branches first: they are the ones the researcher wants to look at
		separate.sort((a, b) -> Integer.compare(b.size(), a.size()));

		int unitedPeople = 0;
		for(final MergeReport.Decision decision : report.decisions(MergeReport.DecisionType.AUTO_MERGED))
			if(IndividualReader.TYPE.equalsIgnoreCase(decision.kind()))
				unitedPeople ++;
		return new Connectivity(unitedPeople, attached, separate);
	}

	/** @return	The name of a person as written in the record (the parts, in order), the id if it has none. */
	public static String nameOf(final FLEFRecord individual){
		if(individual == null)
			return StringUtils.EMPTY;

		final List<String> parts = new ArrayList<>();
		final List<FLEFRecord> names = FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NAME);
		if(!names.isEmpty())
			for(final FLEFRecord part : FLEFRecordHelper.findChildren(names.getFirst(), NameReader.TAG_PART)){
				final String value = FLEFRecordHelper.getChildValue(part, NameReader.TAG_PART_VALUE);
				if(StringUtils.isNotBlank(value))
					parts.add(value.strip());
			}
		return (parts.isEmpty()? individual.getId(): String.join(StringUtils.SPACE, parts));
	}


	/** Applies the decisions of the user to the result, still in memory: the unions first, then what is left out. */
	private static void refine(final FLEFGrammar grammar, final FLEFModel merged, final Preview preview, final Selection selection){
		if(!selection.unite().isEmpty()){
			final RecordAbsorber absorber = new RecordAbsorber(grammar);
			for(final Probable pair : preview.probable()){
				if(!selection.unite().contains(pair.hypothesisId()))
					continue;

				final FLEFRecord survivor = merged.getRecordById(pair.openId());
				final FLEFRecord absorbed = merged.getRecordById(pair.incomingId());
				if(survivor == null || absorbed == null || survivor == absorbed)
					continue;

				absorber.mergeFields(survivor, absorbed);
				absorber.absorb(merged, pair.incomingId(), pair.openId(), pair.rationale());
			}
		}

		if(selection.leftOutBranches().isEmpty())
			return;

		final ReferenceRewriter references = new ReferenceRewriter(new GrammarSupport(grammar));
		final Set<String> openIds = preview.openIds();
		//what is used by something of the other file now may be used by nobody once the branch is gone: only that is taken away with it
		//(a source nobody ever cited is not the branch's)
		final ModelIndex before = new ModelIndex(new ArrayList<>(merged.getRecords()), references);
		final Set<String> candidates = new LinkedHashSet<>();
		for(final FLEFRecord record : merged.getRecords())
			if(!openIds.contains(record.getId()) && !isOwnedByPeople(record) && before.referenceCount(record.getId()) > 0)
				candidates.add(record.getId());

		final RecordDeleter deleter = new RecordDeleter(grammar);
		for(final Branch branch : preview.connectivity().separate())
			if(selection.leftOutBranches().contains(branch.representativeId()))
				for(final String id : branch.people())
					if(!openIds.contains(id) && merged.hasRecord(id))
						deleter.delete(merged, id);

		boolean changed;
		do{
			changed = false;
			final ModelIndex index = new ModelIndex(new ArrayList<>(merged.getRecords()), references);
			for(final String id : new ArrayList<>(candidates))
				if(!merged.hasRecord(id))
					candidates.remove(id);
				else if(index.referenceCount(id) == 0){
					deleter.delete(merged, id);
					candidates.remove(id);
					changed = true;
				}
		}while(changed);
	}

	/** @return	Whether the record goes with the people it is about (it is deleted with them by the cascade, or is a person). */
	private static boolean isOwnedByPeople(final FLEFRecord record){
		final String tag = record.getTag();
		return (IndividualReader.TYPE.equalsIgnoreCase(tag) || RelationshipReader.TYPE.equalsIgnoreCase(tag)
			|| EventParticipationReader.TYPE.equalsIgnoreCase(tag));
	}

	/**
	 * Writes the result of the join into the open model, so that it is one change (the history makes one step of it).
	 * <p>
	 * The records of the open file that gained something are replaced (they keep their tags and their place in the file), the records the
	 * union made useless are removed, the new ones are added; the people of the other file that match nobody are tagged.
	 *
	 * @param open	The open model: the same one the preview was made of, not changed since.
	 * @param preview	What {@link #preview} said.
	 * @param importedTag	The tag to give to the new people ({@code null} or blank for none).
	 */
	public static Applied apply(final FLEFModel open, final Preview preview, final String importedTag){
		return apply(null, open, preview, importedTag, Selection.NONE);
	}

	/**
	 * The same, with what the user decided in the preview: some probable pairs are united, some branches are left out.
	 *
	 * @param grammar	The FLEF grammar (needed when the selection is not empty).
	 * @param selection	The decisions.
	 */
	public static Applied apply(final FLEFGrammar grammar, final FLEFModel open, final Preview preview, final String importedTag,
			final Selection selection){
		final FLEFModel merged = preview.report().mergedModel();
		refine(grammar, merged, preview, selection);
		final RecordTags tags = open.tags();

		final Set<String> mergedIds = new HashSet<>(merged.getRecordCount());
		for(final FLEFRecord record : merged.getRecords())
			mergedIds.add(record.getId());

		//the records of the result, in its order: the ones of the open file that did not change are the very same objects, so whoever
		//holds them (the history, the views) keeps them
		int added = 0;
		int changed = 0;
		final List<FLEFRecord> inOrder = new ArrayList<>(merged.getRecordCount());
		for(final FLEFRecord record : merged.getRecords()){
			final FLEFRecord existing = open.getRecordById(record.getId());
			if(existing == null){
				added ++;
				inOrder.add(record);
			}
			else if(existing.equals(record))
				inOrder.add(existing);
			else{
				changed ++;
				inOrder.add(record);
			}
		}
		int removed = 0;
		for(final FLEFRecord record : open.getRecords())
			if(!mergedIds.contains(record.getId())){
				//(the identifier may be given to another record: it does not inherit the tags)
				tags.clear(record.getId());
				removed ++;
			}
		open.replaceAllRecords(inOrder);

		if(preview.report().mergedModel().getHeader() != null && !preview.report().mergedModel().getHeader().equals(open.getHeader()))
			open.setHeader(preview.report().mergedModel().getHeader());

		int tagged = 0;
		if(StringUtils.isNotBlank(importedTag)){
			for(final String id : preview.newPeople()){
				if(!open.hasRecord(id))
					continue;

				final List<String> current = new ArrayList<>(tags.get(id));
				if(!current.contains(importedTag))
					current.add(importedTag);
				tags.set(id, current);
				tagged ++;
			}
		}
		return new Applied(added, changed, removed, tagged);
	}

}

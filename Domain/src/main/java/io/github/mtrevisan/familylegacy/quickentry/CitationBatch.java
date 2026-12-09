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
package io.github.mtrevisan.familylegacy.quickentry;

import io.github.mtrevisan.familylegacy.io.model.RecordChangeSummary;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;


/**
 * One citation on several records: the same register often proves the birth, the baptism and the parents of a person, and the citation
 * is made once and copied on each of the records the user chose (the events, the attributes and the relationships), with the same source,
 * locator, stance, extracts and evidence qualifiers. The copies are independent: each can be edited on its own afterwards.
 * <p>
 * The citation is not added to a record that already cites the same source with the same locator. All the records are changed together
 * (the caller makes one undoable step of it) and {@link Applied#undo()} gives them back as they were.
 */
public final class CitationBatch{

	/** The tags of the records that a citation can be put on from here. */
	private static final Set<String> CITABLE = Set.of(EventReader.TYPE, IndividualAttributeReader.TYPE, RelationshipReader.TYPE);
	/** The tags that come after the citations in these records. */
	private static final Set<String> AFTER_CITATIONS = Set.of("note", "privacy", "audit");


	private CitationBatch(){}


	/**
	 * What a batch did.
	 *
	 * @param changed	The records that got the citation.
	 * @param skipped	The records that already had it.
	 * @param undo	Gives the changed records back as they were.
	 */
	public record Applied(List<FLEFRecord> changed, List<FLEFRecord> skipped, Runnable undo){

		public Applied{
			changed = List.copyOf(changed);
			skipped = List.copyOf(skipped);
		}

	}


	/** @return	Whether a citation can be put on the record with {@link #cite}: an event, an attribute or a relationship. */
	public static boolean isCitable(final FLEFRecord record){
		return (record != null && CITABLE.stream().anyMatch(type -> Strings.CI.equals(type, record.getTag())));
	}

	/**
	 * @param sourceId	The id of the source cited.
	 * @param locator	Where in the source (may be blank).
	 * @param extractIds	The extracts of the source that the citation quotes (may be empty).
	 * @return	The citation to copy: the source, the locator, the extracts and the stance {@code supports}.
	 */
	public static FLEFRecord citation(final String sourceId, final String locator, final List<String> extractIds){
		final FLEFRecord citation = SourceQuickEntry.citationOf(sourceId, locator);
		for(final String extractId : extractIds)
			citation.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_EXTRACT, extractId));
		return citation;
	}

	/**
	 * Puts a copy of the citation on each of the records.
	 *
	 * @param citation	The citation (the children of a {@code source} of a record: source, locator, stance, extracts, evidence); it is not changed.
	 * @param targets	The records (not citable ones are an error).
	 * @return	What was done.
	 * @throws IllegalArgumentException	If the citation cites no source or a record cannot have a citation put on (nothing is changed).
	 */
	public static Applied cite(final FLEFRecord citation, final List<FLEFRecord> targets){
		final String sourceId = FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_SOURCE);
		if(StringUtils.isBlank(sourceId))
			throw new IllegalArgumentException("The citation has no source");
		for(final FLEFRecord target : targets)
			if(!isCitable(target))
				throw new IllegalArgumentException("A citation cannot be put on this record: " + target.getId());

		final String locator = StringUtils.trimToEmpty(FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_LOCATOR));
		final List<FLEFRecord> changed = new ArrayList<>(targets.size());
		final List<FLEFRecord> skipped = new ArrayList<>();
		final List<FLEFRecord> befores = new ArrayList<>(targets.size());
		for(final FLEFRecord target : targets){
			if(changed.contains(target) || skipped.contains(target))
				continue;
			if(alreadyCites(target, sourceId, locator)){
				skipped.add(target);
				continue;
			}

			final FLEFRecord before = FLEFRecord.createEmpty();
			target.deepCopyTo(before);
			befores.add(before);

			final FLEFRecord copy = FLEFRecord.createEmpty();
			citation.deepCopyTo(copy);
			copy.setTag(SourceCitationReader.TAG_SOURCE);
			insert(target, copy);
			RecordChangeSummary.recordUpdate(before, target);
			changed.add(target);
		}

		return new Applied(changed, skipped, () -> {
			for(int i = 0; i < changed.size(); i ++){
				changed.get(i).clear();
				befores.get(i).deepCopyTo(changed.get(i));
			}
		});
	}

	private static boolean alreadyCites(final FLEFRecord record, final String sourceId, final String locator){
		for(final FLEFRecord existing : FLEFRecordHelper.findChildren(record, SourceCitationReader.TAG_SOURCE))
			if(Strings.CS.equals(sourceId, FLEFRecordHelper.getChildValue(existing, SourceCitationReader.TAG_SOURCE))
					&& Strings.CS.equals(locator, StringUtils.trimToEmpty(FLEFRecordHelper.getChildValue(existing, SourceCitationReader.TAG_LOCATOR))))
				return true;
		return false;
	}

	/** Puts the citation after the other citations of the record (before its notes, privacy and audit if it has none). */
	private static void insert(final FLEFRecord record, final FLEFRecord copy){
		final List<FLEFRecord> children = record.getChildren();
		int index = children.size();
		int lastCitation = -1;
		for(int i = 0; i < children.size(); i ++){
			final String tag = children.get(i).getTag();
			if(Strings.CI.equals(SourceCitationReader.TAG_SOURCE, tag))
				lastCitation = i;
			else if(index == children.size() && AFTER_CITATIONS.stream().anyMatch(after -> Strings.CI.equals(after, tag)))
				index = i;
		}
		children.add((lastCitation >= 0? lastCitation + 1: index), copy);
	}

}

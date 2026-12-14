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
package io.github.mtrevisan.familylegacy.io.model.readers;

import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.io.model.record.RecordLookup;

import java.util.HashSet;
import java.util.List;
import java.util.Set;


/**
 * The selection of the preferred assertion among competing records of a single-valued kind (the sex of an individual, a birth, a death),
 * following the "Preferred assertion" rules of the protocol:
 * <ol>
 *   <li>the PREFERRED target of the applicable ConclusionRecord (its RESOLVES contains at least two of the competing records, and its
 *   PREFERRED is one of them) with the strongest PROOF_STATUS (proven, then supported), and among equals the most recent by AUDIT;</li>
 *   <li>otherwise, the only candidate, if there is only one;</li>
 *   <li>otherwise, the candidate with the strictly highest CONFIDENCE;</li>
 *   <li>otherwise, the value is undetermined ({@code null}).</li>
 * </ol>
 * The records are never changed.
 */
public final class PreferredAssertion{

	private static final int NO_RANK = 0;


	private PreferredAssertion(){}


	/**
	 * The shared entry point to find "the" birth or "the" death of a person: the competing records are all the candidates.
	 *
	 * @param events	The events of the same type (birth or death) of a person (nothing is looked up when there are less than two).
	 * @param model	Where the conclusions are looked up.
	 * @return	The preferred event, {@code null} if there is none or it is undetermined.
	 */
	public static FLEFRecord select(final List<FLEFRecord> events, final RecordLookup model){
		if(events.size() < 2)
			return (events.isEmpty()? null: events.getFirst());

		return select(events, events, model);
	}

	/**
	 * @param competing	All the competing records (the ones the conclusions are about).
	 * @param candidates	The competing records that count for the steps 2 and 3 (all of them, or the informative ones).
	 * @param model	Where the conclusions are looked up.
	 * @return	The preferred record, {@code null} if it is undetermined.
	 */
	public static FLEFRecord select(final List<FLEFRecord> competing, final List<FLEFRecord> candidates, final RecordLookup model){
		if(competing.isEmpty())
			return null;

		final FLEFRecord concluded = concludedAssertion(competing, model);
		if(concluded != null)
			return concluded;

		if(candidates.size() == 1)
			return candidates.getFirst();

		return strictlyMostConfident(candidates);
	}


	/** Step 1: the preferred record of the strongest, most recent, applicable conclusion. */
	private static FLEFRecord concludedAssertion(final List<FLEFRecord> competing, final RecordLookup model){
		final Set<String> competingIds = new HashSet<>(competing.size() << 1);
		for(final FLEFRecord assertion : competing)
			competingIds.add(assertion.getId());
		if(competingIds.size() < 2)
			return null;

		FLEFRecord bestPreferred = null;
		int bestRank = NO_RANK;
		String bestDate = null;
		final List<FLEFRecord> conclusions = model.getRecordsByType(ConclusionReader.TYPE);
		for(final FLEFRecord conclusion : conclusions){
			final int rank = rankOfStatus(ConclusionReader.extractProofStatus(conclusion));
			if(rank == NO_RANK || rank < bestRank)
				continue;

			final String preferredId = armValue(FLEFRecordHelper.findChild(conclusion, ConclusionReader.TAG_PREFERRED));
			if(preferredId == null || !competingIds.contains(preferredId) || countResolved(conclusion, competingIds) < 2)
				continue;

			final String date = latestAuditDate(conclusion);
			if(rank > bestRank || isMoreRecent(date, bestDate)){
				bestRank = rank;
				bestDate = date;
				bestPreferred = model.getRecordById(preferredId);
			}
		}
		return bestPreferred;
	}

	private static int countResolved(final FLEFRecord conclusion, final Set<String> competingIds){
		final Set<String> resolved = new HashSet<>(4);
		for(final FLEFRecord target : FLEFRecordHelper.findChildren(conclusion, ConclusionReader.TAG_RESOLVES)){
			final String id = armValue(target);
			if(id != null && competingIds.contains(id))
				resolved.add(id);
		}
		return resolved.size();
	}

	private static int rankOfStatus(final String status){
		if(ConclusionReader.ENUM_PROOF_STATUS_PROVEN.equalsIgnoreCase(status))
			return 2;
		if(ConclusionReader.ENUM_PROOF_STATUS_SUPPORTED.equalsIgnoreCase(status))
			return 1;
		return NO_RANK;
	}

	/** @return	The latest of the creation and update dates of the audit (the ISO instants compare as text), {@code null} if it has none. */
	private static String latestAuditDate(final FLEFRecord record){
		String latest = FLEFRecordHelper.getChildValue(record, AuditReader.TAG_AUDIT + "." + AuditReader.TAG_CREATION_DATE);
		final List<FLEFRecord> updates = FLEFRecordHelper.findChildren(record, AuditReader.TAG_AUDIT + "." + AuditReader.TAG_UPDATE);
		for(final FLEFRecord update : updates){
			final String date = FLEFRecordHelper.getChildValue(update, AuditReader.TAG_DATE);
			if(isMoreRecent(date, latest))
				latest = date;
		}
		return latest;
	}

	private static boolean isMoreRecent(final String date, final String than){
		return (date != null && (than == null || date.compareTo(than) > 0));
	}


	/** Step 3: the record with the strictly highest confidence, {@code null} if there is none (a tie, or no confidence at all). */
	private static FLEFRecord strictlyMostConfident(final List<FLEFRecord> candidates){
		FLEFRecord best = null;
		int bestRank = NO_RANK;
		boolean tie = false;
		for(final FLEFRecord candidate : candidates){
			final int rank = rankOfConfidence(FLEFRecordHelper.getChildValue(candidate, EventReader.TAG_CONFIDENCE));
			if(rank > bestRank){
				bestRank = rank;
				best = candidate;
				tie = false;
			}
			else if(rank == bestRank)
				tie = true;
		}
		return (best != null && !tie? best: null);
	}

	private static int rankOfConfidence(final String confidence){
		if(ConfidenceReader.ENUM_HIGH.equalsIgnoreCase(confidence))
			return 3;
		if(ConfidenceReader.ENUM_MEDIUM.equalsIgnoreCase(confidence))
			return 2;
		if(ConfidenceReader.ENUM_LOW.equalsIgnoreCase(confidence))
			return 1;
		return NO_RANK;
	}


	/** @return	The value of the alternative a "oneof" holds (an Xref), {@code null} if there is none. */
	private static String armValue(final FLEFRecord union){
		return (union == null || union.getChildren().isEmpty()? null: union.getChildren().getFirst().getValue());
	}

}

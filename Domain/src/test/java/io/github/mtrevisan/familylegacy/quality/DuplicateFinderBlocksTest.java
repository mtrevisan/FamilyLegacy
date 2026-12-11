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
package io.github.mtrevisan.familylegacy.quality;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;


/**
 * The blocking of the duplicate finder on a big file (a block of more than 2000 individuals is split by the decade of birth) and the
 * heap of the best candidates (only {@code maxResults} pairs are kept, sorted by score).
 */
class DuplicateFinderBlocksTest{

	private FLEFModel model;
	private int sequence;


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		sequence = 0;
	}


	/** @param birthYear the year of birth, or {@code null}; the sex is not given (it is not asked). */
	private void person(final String id, final String given, final String family, final Integer birthYear){
		model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", given)))
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_FAMILY))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", family)))));
		if(birthYear != null)
			birth(id, birthYear);
	}

	private void birth(final String personId, final int year){
		sequence ++;
		final FLEFRecord event = FLEFRecord.createMainRecord("E" + sequence, EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, EventReader.ENUM_TYPE_BIRTH))
			.addChild(FLEFRecord.createChildWithTag("date")
				.addChild(FLEFRecord.createChildWithTag("value")
					.addChild(FLEFRecord.createChildWithTag("point")
						.addChild(FLEFRecord.createChildWithTag("value")
							.addChild(FLEFRecord.createChildWithTagAndValue("full_date", year + "-06-15")))
						.addChild(FLEFRecord.createChildWithTagAndValue("calendar", "gregorian")))));
		model.addRecord(event);
		model.addRecord(FLEFRecord.createMainRecord("EP" + sequence, EventParticipationReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, personId)))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, event.getId()))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_ROLE, EventParticipationReader.ENUM_ROLE_PRINCIPAL)));
	}

	private List<DuplicateFinderService.Candidate> find(final int threshold, final int maxResults){
		final DuplicateFinderService.Options options = new DuplicateFinderService.Options();
		options.threshold = threshold;
		options.maxResults = maxResults;
		options.requireSameSex = false;
		return DuplicateFinderService.find(model, options);
	}

	private static boolean contains(final List<DuplicateFinderService.Candidate> candidates, final String first, final String second){
		return candidates.stream()
			.anyMatch(candidate -> List.of(candidate.left().id(), candidate.right().id()).containsAll(List.of(first, second)));
	}

	/** A family name that is different for each index, and with a different two-letter prefix for most of them. */
	private static String familyName(final int index){
		return "" + (char)('a' + index % 26) + (char)('a' + (index / 26) % 26) + "qz" + index;
	}


	@Test
	void aBlockOfMoreThan2000IsSplitByDecadeAndStillMeetsTheNeighbouringDecades(){
		//the family names differ (in prefix and consonants): the only block they share is the one of the given name
		person("T1", "Maria", "Xavier", 1899);
		person("T2", "Maria", "Zorzi", 1901);
		//with no year of birth, it can be of any decade
		person("T3", "Maria", "Quadri", null);
		//290 years apart
		person("T4", "Maria", "Bonomi", 1700);
		person("T5", "Maria", "Cattaneo", 1990);
		//2100 other Marias: the block of the given name is over the limit of 2000
		for(int i = 0; i < 2_100; i ++)
			person("F" + i, "Maria", familyName(i), 1700 + (i % 30) * 10 + (i % 7));

		final List<DuplicateFinderService.Candidate>[] found = new List[1];
		Assertions.assertTimeoutPreemptively(Duration.ofSeconds(60), () -> found[0] = find(Integer.MIN_VALUE, 1_000_000));

		//no threshold: only whether the pair was compared matters. The decades 189x and 190x are neighbours: 1899 and 1901 meet
		Assertions.assertTrue(contains(found[0], "T1", "T2"), "1899 and 1901 must still meet");
		Assertions.assertTrue(contains(found[0], "T1", "T3"), "someone with no year of birth meets the decade of the other");
		Assertions.assertTrue(contains(found[0], "T2", "T3"));
		Assertions.assertTrue(contains(found[0], "T4", "T3"));
		Assertions.assertTrue(contains(found[0], "T5", "T3"));
		//two people born 290 years apart share no decade of the split block (and no other block): they are never compared
		Assertions.assertFalse(contains(found[0], "T4", "T5"));
		for(final DuplicateFinderService.Candidate candidate : found[0])
			Assertions.assertNotEquals(candidate.left().id(), candidate.right().id());
	}

	@Test
	void aSmallBlockIsNotSplitSoDistantYearsAreCompared(){
		person("T4", "Maria", "Bonomi", 1700);
		person("T5", "Maria", "Cattaneo", 1990);

		//compared (the same name), whatever the score: threshold at zero shows that the pair was met and kept
		final List<DuplicateFinderService.Candidate> all = find(Integer.MIN_VALUE, 100);

		Assertions.assertTrue(contains(all, "T4", "T5"));
	}

	@Test
	void onlyTheBestPairsAreKeptAndTheyAreSortedByScore(){
		//the same name and the year of birth that differs more and more: the score goes down
		person("A1", "Giovanni", "Rossi", 1850);
		person("A2", "Giovanni", "Rossi", 1850);
		person("B1", "Pietro", "Verdi", 1850);
		person("B2", "Pietro", "Verdi", 1852);
		person("C1", "Antonio", "Neri", 1850);
		person("C2", "Antonio", "Neri", 1860);
		person("D1", "Luigi", "Gialli", 1850);
		person("D2", "Luigi", "Gialli", 1880);

		final List<DuplicateFinderService.Candidate> all = find(Integer.MIN_VALUE, 1_000);
		final List<DuplicateFinderService.Candidate> top = find(Integer.MIN_VALUE, 3);

		Assertions.assertTrue(all.size() > 3);
		Assertions.assertEquals(3, top.size());
		for(int i = 1; i < all.size(); i ++)
			Assertions.assertTrue(all.get(i - 1).score() >= all.get(i).score(), "sorted by descending score");
		//the kept ones are the best of all, in the same order
		for(int i = 0; i < top.size(); i ++){
			Assertions.assertEquals(all.get(i).score(), top.get(i).score());
			Assertions.assertEquals(all.get(i).left().id(), top.get(i).left().id());
			Assertions.assertEquals(all.get(i).right().id(), top.get(i).right().id());
		}
		//the exact duplicate is the best
		Assertions.assertTrue(contains(top.subList(0, 1), "A1", "A2"));
	}

	@Test
	void theLimitIsNotExceededAndAZeroLimitGivesNothing(){
		person("A1", "Giovanni", "Rossi", 1850);
		person("A2", "Giovanni", "Rossi", 1850);
		person("B1", "Pietro", "Verdi", 1850);
		person("B2", "Pietro", "Verdi", 1850);

		Assertions.assertEquals(1, find(0, 1).size());
		Assertions.assertEquals(2, find(0, 2).size());
		Assertions.assertTrue(find(0, 0).isEmpty());
		Assertions.assertTrue(find(0, -5).isEmpty());
	}

	@Test
	void theBestPairWinsWhenManyPairsFillTheHeap(){
		//many pairs of a lower score, and the best one comes last in the file: the heap must have dropped the worst, not the best
		for(int i = 0; i < 40; i ++){
			person("L" + i + "a", "Carlo", familyName(i * 2), 1800);
			person("L" + i + "b", "Carlo", familyName(i * 2 + 1), 1830);
		}
		person("Z1", "Zeno", "Zanella", 1850);
		person("Z2", "Zeno", "Zanella", 1850);

		final List<DuplicateFinderService.Candidate> top = find(Integer.MIN_VALUE, 5);

		Assertions.assertEquals(5, top.size());
		Assertions.assertTrue(contains(top.subList(0, 1), "Z1", "Z2"));
	}

}

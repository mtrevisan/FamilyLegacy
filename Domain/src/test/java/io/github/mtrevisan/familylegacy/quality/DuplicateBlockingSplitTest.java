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

import java.util.List;


/** A block of many people that is split by the decade of birth keeps the pairs that matter: the ones with a profile with no birth year too. */
class DuplicateBlockingSplitTest{

	private FLEFModel model;
	private int sequence;


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		sequence = 0;
		//2100 people whose given names start with the same two letters, born in all the decades of a century (more than the size of a block)
		for(int i = 0; i < 2_100; i ++)
			person("F" + i, "Gi" + letters(i), "Fam" + letters(i * 7 + 3), 1800 + (i % 100));
	}


	/** @return	A word that is not like the one of any other number (the names must not look like each other). */
	private static String letters(final int number){
		final StringBuilder word = new StringBuilder();
		int rest = number + 1;
		while(rest > 0){
			word.append((char)('a' + (rest * 11 + word.length() * 5) % 26));
			rest /= 7;
		}
		return word.toString() + number;
	}

	private void person(final String id, final String given, final String family, final Integer birthYear){
		model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", given)))
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_FAMILY))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", family)))));
		if(birthYear != null){
			sequence ++;
			final FLEFRecord event = FLEFRecord.createMainRecord("E" + sequence, EventReader.TYPE)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, EventReader.ENUM_TYPE_BIRTH))
				.addChild(FLEFRecord.createChildWithTag("date")
					.addChild(FLEFRecord.createChildWithTag("value")
						.addChild(FLEFRecord.createChildWithTag("point")
							.addChild(FLEFRecord.createChildWithTag("value")
								.addChild(FLEFRecord.createChildWithTagAndValue("full_date", birthYear + "-06-15")))
							.addChild(FLEFRecord.createChildWithTagAndValue("calendar", "gregorian")))));
			model.addRecord(event);
			model.addRecord(FLEFRecord.createMainRecord("EP" + sequence, EventParticipationReader.TYPE)
				.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
					.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, id)))
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, event.getId()))
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_ROLE,
					EventParticipationReader.ENUM_ROLE_PRINCIPAL)));
		}
	}

	private boolean found(final List<DuplicateFinderService.Candidate> candidates, final String first, final String second){
		return candidates.stream()
			.anyMatch(candidate -> List.of(candidate.left().id(), candidate.right().id()).containsAll(List.of(first, second)));
	}


	@Test
	void twoUndatedProfilesAndAnUndatedWithADatedOneAreComparedInASplitBlock(){
		person("U1", "Giovanni", "Masutti", null);
		person("U2", "Giovanni", "Masutti", null);
		person("D1", "Giovanni", "Masutti", 1850);
		person("D2", "Giovanni", "Masutti", 1850);

		final DuplicateFinderService.Options options = new DuplicateFinderService.Options();
		options.threshold = 0;
		options.requireSameSex = false;
		options.maxResults = 100_000;
		final List<DuplicateFinderService.Candidate> candidates = DuplicateFinderService.find(model, options);

		Assertions.assertTrue(found(candidates, "U1", "U2"), "two undated");
		Assertions.assertTrue(found(candidates, "U1", "D1"), "an undated and a dated");
		Assertions.assertTrue(found(candidates, "D1", "D2"), "two dated");
		//the pair of two undated profiles is given once, not once for each decade
		Assertions.assertEquals(1, candidates.stream()
			.filter(candidate -> List.of(candidate.left().id(), candidate.right().id()).containsAll(List.of("U1", "U2")))
			.count());
	}

}

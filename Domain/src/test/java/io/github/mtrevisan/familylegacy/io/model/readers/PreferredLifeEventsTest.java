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

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;


/** "The" birth and "the" death of a person are the preferred assertion among its births and deaths (the protocol rules). */
class PreferredLifeEventsTest{

	private FLEFModel model;


	@BeforeEach
	void setUp(){
		model = new FLEFModel();
	}


	private FLEFRecord addEvent(final String id, final String type, final String confidence){
		final FLEFRecord event = FLEFRecord.createMainRecord(id, EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, type));
		if(confidence != null)
			event.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_CONFIDENCE, confidence));
		model.addRecord(event);
		return event;
	}

	private void addConclusion(final String id, final String status, final String preferred, final String... resolves){
		final FLEFRecord conclusion = FLEFRecord.createMainRecord(id, ConclusionReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ConclusionReader.TAG_ISSUE, "birth"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ConclusionReader.TAG_PROOF_STATUS, status));
		for(final String target : resolves)
			conclusion.addChild(FLEFRecord.createChildWithTag(ConclusionReader.TAG_RESOLVES)
				.addChild(FLEFRecord.createChildWithTagAndValue("event", target)));
		conclusion.addChild(FLEFRecord.createChildWithTag(ConclusionReader.TAG_PREFERRED)
			.addChild(FLEFRecord.createChildWithTagAndValue("event", preferred)));
		conclusion.addChild(FLEFRecord.createChildWithTag(AuditReader.TAG_AUDIT)
			.addChild(FLEFRecord.createChildWithTag(AuditReader.TAG_CREATION)
				.addChild(FLEFRecord.createChildWithTagAndValue(AuditReader.TAG_DATE, "2020-01-01T00:00:00Z"))));
		model.addRecord(conclusion);
	}


	@Test
	void noEventIsUndetermined(){
		Assertions.assertNull(PreferredAssertion.select(List.of(), model));
	}

	@Test
	void theOnlyCandidateIsThePreferredOne(){
		final FLEFRecord birth = addEvent("E1", EventReader.ENUM_TYPE_BIRTH, null);

		Assertions.assertSame(birth, PreferredAssertion.select(List.of(birth), model));
	}

	@Test
	void ofTwoTheMoreConfidentWins(){
		final FLEFRecord low = addEvent("E1", EventReader.ENUM_TYPE_BIRTH, ConfidenceReader.ENUM_LOW);
		final FLEFRecord high = addEvent("E2", EventReader.ENUM_TYPE_BIRTH, ConfidenceReader.ENUM_HIGH);

		Assertions.assertSame(high, PreferredAssertion.select(List.of(low, high), model));
	}

	@Test
	void equalConfidenceIsUndetermined(){
		final FLEFRecord first = addEvent("E1", EventReader.ENUM_TYPE_BIRTH, ConfidenceReader.ENUM_HIGH);
		final FLEFRecord second = addEvent("E2", EventReader.ENUM_TYPE_BIRTH, ConfidenceReader.ENUM_HIGH);

		Assertions.assertNull(PreferredAssertion.select(List.of(first, second), model));
		Assertions.assertNull(PreferredAssertion.select(List.of(addEvent("E3", EventReader.ENUM_TYPE_BIRTH, null),
			addEvent("E4", EventReader.ENUM_TYPE_BIRTH, null)), model));
	}

	@Test
	void aConclusionWinsOverTheConfidence(){
		final FLEFRecord confident = addEvent("E1", EventReader.ENUM_TYPE_BIRTH, ConfidenceReader.ENUM_HIGH);
		final FLEFRecord concluded = addEvent("E2", EventReader.ENUM_TYPE_BIRTH, ConfidenceReader.ENUM_LOW);
		addConclusion("C1", ConclusionReader.ENUM_PROOF_STATUS_SUPPORTED, "E2", "E1", "E2");

		Assertions.assertSame(concluded, PreferredAssertion.select(List.of(confident, concluded), model));
	}

	@Test
	void theBirthAndTheDeathOfAPersonFollowTheSameRule(){
		final FLEFRecord early = addEvent("E1", EventReader.ENUM_TYPE_BIRTH, null);
		final FLEFRecord late = addEvent("E2", EventReader.ENUM_TYPE_BIRTH, null);
		final FLEFRecord death = addEvent("E3", EventReader.ENUM_TYPE_DEATH, null);
		final List<FLEFRecord> events = List.of(early, late, death);

		//two births that nothing sets apart: no birth (and not the first one in the file)
		Assertions.assertNull(EventHelper.preferredOfType(events, EventReader.ENUM_TYPE_BIRTH, model));
		Assertions.assertSame(death, EventHelper.preferredOfType(events, EventReader.ENUM_TYPE_DEATH, model));
		Assertions.assertNull(EventHelper.preferredOfType(events, EventReader.ENUM_TYPE_BURIAL, model));

		addConclusion("C1", ConclusionReader.ENUM_PROOF_STATUS_PROVEN, "E2", "E1", "E2");
		Assertions.assertSame(late, EventHelper.preferredOfType(events, EventReader.ENUM_TYPE_BIRTH, model));
	}

}

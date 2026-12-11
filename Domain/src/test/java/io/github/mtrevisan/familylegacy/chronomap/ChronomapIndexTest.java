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
package io.github.mtrevisan.familylegacy.chronomap;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;


/** The date range of the axis, the liveness test and the anchors of the chronomap, from a small model. */
class ChronomapIndexTest{

	/** The Julian Day Number of the day 0 of {@link LocalDate#toEpochDay()}. */
	private static final long JDN_OF_EPOCH_DAY_ZERO = 2_440_588L;
	private static final double DAYS_PER_YEAR = 365.2425;

	private FLEFModel model;
	private int sequence;


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		sequence = 0;
	}


	private static long jdn(final int year, final int month, final int day){
		return LocalDate.of(year, month, day).toEpochDay() + JDN_OF_EPOCH_DAY_ZERO;
	}

	private void person(final String id){
		model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
	}

	private void place(final String id, final String name, final String coordinates){
		final FLEFRecord place = FLEFRecord.createMainRecord(id, PlaceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(PlaceReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTagAndValue(PlaceReader.TAG_NAME_VALUE, name)));
		if(coordinates != null)
			place.addChild(FLEFRecord.createChildWithTag(PlaceReader.TAG_LOCATION)
				.addChild(FLEFRecord.createChildWithTagAndValue(PlaceReader.TAG_COORDINATES, coordinates)));
		model.addRecord(place);
	}

	private static FLEFRecord date(final String fullDate){
		return FLEFRecord.createChildWithTag("date")
			.addChild(FLEFRecord.createChildWithTag("value")
				.addChild(FLEFRecord.createChildWithTag("point")
					.addChild(FLEFRecord.createChildWithTag("value")
						.addChild(FLEFRecord.createChildWithTagAndValue("full_date", fullDate)))
					.addChild(FLEFRecord.createChildWithTagAndValue("calendar", "gregorian"))));
	}

	/** @param placeId the place, or {@code null} for an event without a position. */
	private void event(final String personId, final String type, final String fullDate, final String placeId){
		sequence ++;
		final FLEFRecord event = FLEFRecord.createMainRecord("E" + sequence, EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, type))
			.addChild(date(fullDate));
		if(placeId != null)
			event.addChild(FLEFRecord.createChildWithTag(PlaceReader.TYPE)
				.addChild(FLEFRecord.createChildWithTagAndValue(PlaceReader.TYPE, placeId)));
		model.addRecord(event);
		model.addRecord(FLEFRecord.createMainRecord("EP" + sequence, EventParticipationReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, personId)))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, event.getId()))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_ROLE, EventParticipationReader.ENUM_ROLE_PRINCIPAL)));
	}

	private ChronomapIndex index(){
		return new ChronomapIndex(model, new PlaceCoordinateResolver(model, null));
	}


	@Test
	void noDateGivesNoRange(){
		person("I1");

		Assertions.assertNull(index().computeGlobalDateRange());
	}

	@Test
	void theRangeGoesFromTheEarliestToTheLatestDate(){
		person("I1");
		person("I2");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", null);
		event("I1", EventReader.ENUM_TYPE_DEATH, "1920-11-02", null);
		event("I2", EventReader.ENUM_TYPE_BIRTH, "1875-01-01", null);

		final long[] range = index().computeGlobalDateRange();

		Assertions.assertNotNull(range);
		Assertions.assertEquals(jdn(1850, 3, 10), range[0]);
		Assertions.assertEquals(jdn(1920, 11, 2), range[1]);
	}

	@Test
	void aSingleDateGivesARangeOfOneDay(){
		person("I1");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", null);

		final long[] range = index().computeGlobalDateRange();

		Assertions.assertEquals(jdn(1850, 3, 10), range[0]);
		Assertions.assertEquals(range[0], range[1]);
	}

	@Test
	void aDateInTheFarFutureIsATypoAndDoesNotStretchTheAxis(){
		person("I1");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", null);
		event("I1", EventReader.ENUM_TYPE_DEATH, "9999-01-01", null);

		final long[] range = index().computeGlobalDateRange();

		Assertions.assertEquals(jdn(1850, 3, 10), range[0]);
		Assertions.assertEquals(range[0], range[1], "the year 9999 is out of the plausible window");
	}

	@Test
	void aDateNextYearIsStillPlausible(){
		person("I1");
		final LocalDate soon = LocalDate.now().plusMonths(6);
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", null);
		event("I1", EventReader.ENUM_TYPE_DEATH, soon.toString(), null);

		final long[] range = index().computeGlobalDateRange();

		Assertions.assertEquals(jdn(soon.getYear(), soon.getMonthValue(), soon.getDayOfMonth()), range[1]);
	}

	@Test
	void aDateBeforeTheLowestPlausibleIsIgnored(){
		person("I1");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", null);
		//the year 9000 BC, well before the earliest date that can be on the axis (about 5000 BC)
		event("I1", EventReader.ENUM_TYPE_DEATH, "-9000-01-01", null);

		final long[] range = index().computeGlobalDateRange();

		Assertions.assertEquals(jdn(1850, 3, 10), range[0]);
	}

	@Test
	void anIndexOfAnEmptyModelWorks(){
		final ChronomapIndex empty = index();

		Assertions.assertTrue(empty.owners().isEmpty());
		Assertions.assertTrue(empty.eventTypes().isEmpty());
		Assertions.assertTrue(empty.anchorsOf("nobody").isEmpty());
		Assertions.assertFalse(empty.isAliveAt("nobody", jdn(1900, 1, 1)));
		Assertions.assertFalse(empty.isAliveAt(null, jdn(1900, 1, 1)));
	}

	@Test
	void anEventWithAPositionIsAnAnchorOfItsOwner(){
		person("I1");
		place("P1", "Venezia", "45.4408, 12.3155");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", "P1");

		final ChronomapIndex index = index();

		final List<ChronomapIndex.GeoAnchor> anchors = index.anchorsOf("I1");
		Assertions.assertEquals(1, anchors.size());
		final ChronomapIndex.GeoAnchor anchor = anchors.get(0);
		Assertions.assertEquals(jdn(1850, 3, 10), anchor.startJdn());
		Assertions.assertEquals(anchor.startJdn(), anchor.endJdn());
		Assertions.assertEquals(45.4408, anchor.position().latitude(), 1e-9);
		Assertions.assertEquals(12.3155, anchor.position().longitude(), 1e-9);
		Assertions.assertEquals("Venezia", anchor.placeName());
		Assertions.assertEquals("event:birth", anchor.kind());
		Assertions.assertEquals(Set.of("I1"), index.owners());
		Assertions.assertEquals(Set.of("birth"), index.eventTypes());
	}

	@Test
	void anEventWithoutAPositionIsNotAnAnchorButItsBirthIsKnown(){
		person("I1");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", null);

		final ChronomapIndex index = index();

		Assertions.assertTrue(index.anchorsOf("I1").isEmpty());
		Assertions.assertEquals(jdn(1850, 3, 10), index.birthJdnOf("I1"));
		Assertions.assertEquals(jdn(1850, 3, 10), index.effectiveBirthJdn("I1"));
		Assertions.assertNull(index.deathJdnOf("I1"));
		Assertions.assertNull(index.birthJdnOf(null));
	}

	@Test
	void theAnchorsAreSortedByStart(){
		person("I1");
		place("P1", "Venezia", "45.4408, 12.3155");
		event("I1", EventReader.ENUM_TYPE_DEATH, "1920-11-02", "P1");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", "P1");

		final List<ChronomapIndex.GeoAnchor> anchors = index().anchorsOf("I1");

		Assertions.assertEquals(List.of("event:birth", "event:death"), anchors.stream().map(ChronomapIndex.GeoAnchor::kind).toList());
	}

	@Test
	void someoneIsAliveBetweenBirthAndDeathOnly(){
		person("I1");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", null);
		event("I1", EventReader.ENUM_TYPE_DEATH, "1920-11-02", null);
		final ChronomapIndex index = index();

		Assertions.assertFalse(index.isAliveAt("I1", jdn(1850, 3, 9)));
		Assertions.assertTrue(index.isAliveAt("I1", jdn(1850, 3, 10)));
		Assertions.assertTrue(index.isAliveAt("I1", jdn(1900, 1, 1)));
		Assertions.assertTrue(index.isAliveAt("I1", jdn(1920, 11, 2)), "the day of the death is the last day alive");
		Assertions.assertFalse(index.isAliveAt("I1", jdn(1920, 11, 3)));
	}

	@Test
	void withoutADeathTheLifeEndsAtTheMaximumPlausibleAge(){
		person("I1");
		event("I1", EventReader.ENUM_TYPE_BIRTH, "1700-01-01", null);
		final ChronomapIndex index = index();
		final long born = jdn(1700, 1, 1);

		Assertions.assertTrue(index.isAliveAt("I1", born + (long)(119 * DAYS_PER_YEAR)));
		Assertions.assertTrue(index.isAliveAt("I1", born + (long)(120 * DAYS_PER_YEAR)));
		Assertions.assertFalse(index.isAliveAt("I1", born + (long)(121 * DAYS_PER_YEAR)));
	}

	@Test
	void someoneWithoutABirthIsNotAliveEvenWithADeath(){
		person("I1");
		event("I1", EventReader.ENUM_TYPE_DEATH, "1920-11-02", null);

		Assertions.assertFalse(index().isAliveAt("I1", jdn(1900, 1, 1)));
	}

	@Test
	void theFirstAnchorStandsInForAMissingBirth(){
		person("I1");
		place("P1", "Venezia", "45.4408, 12.3155");
		event("I1", "residence", "1880-05-05", "P1");
		event("I1", "census", "1890-05-05", "P1");

		final ChronomapIndex index = index();

		Assertions.assertNull(index.birthJdnOf("I1"));
		Assertions.assertEquals(jdn(1880, 5, 5), index.effectiveBirthJdn("I1"));
		Assertions.assertTrue(index.isAliveAt("I1", jdn(1885, 1, 1)));
		Assertions.assertFalse(index.isAliveAt("I1", jdn(1879, 1, 1)));
	}

	@Test
	void theRebuildSeesWhatWasAddedAndTellsTheListeners(){
		person("I1");
		final ChronomapIndex index = index();
		final int[] calls = new int[1];
		index.addRebuildListener(() -> calls[0] ++);
		Assertions.assertNull(index.birthJdnOf("I1"));

		event("I1", EventReader.ENUM_TYPE_BIRTH, "1850-03-10", null);
		index.rebuild();

		Assertions.assertEquals(1, calls[0]);
		Assertions.assertEquals(jdn(1850, 3, 10), index.birthJdnOf("I1"));
		Assertions.assertEquals(jdn(1850, 3, 10), index.computeGlobalDateRange()[0]);
	}

}

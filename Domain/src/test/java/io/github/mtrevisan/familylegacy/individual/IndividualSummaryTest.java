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
package io.github.mtrevisan.familylegacy.individual;

import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DatePrecision;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.temporal.JulianFields;
import java.util.Map;


class IndividualSummaryTest{

	@Test
	void parentsAreFoundEvenIfThePartnerAndTheChildrenComeFirst(){
		final FLEFModel model = new FLEFModel();
		for(final String id : new String[]{"I1", "I2", "I3", "I4"})
			model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
		model.addRecord(relationship("R1", RelationshipReader.ENUM_TYPE_SPOUSE, "I1", "I2"));
		model.addRecord(relationship("R2", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "I3", "I1"));
		model.addRecord(relationship("R3", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "I1", "I4"));

		final IndividualSummary summary = IndividualSummary.create(model.getRecordById("I1"), Map.of(), model);

		Assertions.assertTrue(summary.hasPartner());
		Assertions.assertTrue(summary.hasChildren());
		Assertions.assertTrue(summary.hasParents());
	}


	@Test
	void ageOfExactDatesHasNoPrefix(){
		Assertions.assertEquals("67", age(exact(1652), exact(1719)));
	}

	@Test
	void anAgeBetweenYearsIsOneNumberWithATilde(){
		//the birth in 1652 and the death in 1719, with the year only: 66 or 67 (not a day-exact 67): one number, approximate
		final TemporalSpan birth = TemporalSpan.point(NormalizedDate.exact(LocalDate.of(1652, 1, 1).getLong(JulianFields.JULIAN_DAY),
			DatePrecision.YEAR));
		final TemporalSpan death = TemporalSpan.point(NormalizedDate.exact(LocalDate.of(1719, 1, 1).getLong(JulianFields.JULIAN_DAY),
			DatePrecision.YEAR));

		Assertions.assertEquals("~67", age(birth, death));
	}

	@Test
	void ageOfApproximateDatesHasATilde(){
		Assertions.assertEquals("~67", age(about(1652), exact(1719)));
		Assertions.assertEquals("~67", age(exact(1652), about(1719)));
		Assertions.assertEquals("~67", age(about(1652), about(1719)));
	}

	@Test
	void aCalculatedDateIsExactOnlyAgainstAnExactDate(){
		final TemporalSpan calculated = TemporalSpan.point(NormalizedDate.approximated(
			LocalDate.of(1652, 1, 1).getLong(JulianFields.JULIAN_DAY), DatePrecision.DAY, CalendarType.GREGORIAN.getCode(),
			"calculated", null));

		//the birth comes from the age at death: the age is the stated one
		Assertions.assertEquals("67", age(calculated, exact(1719)));
		Assertions.assertEquals("< ~67", age(calculated, before(1719)));
		Assertions.assertEquals("~67", age(calculated, about(1719)));
		Assertions.assertEquals("~67", age(calculated, between(1717, 1721)));
	}

	@Test
	void ageIsALowerBoundWhenBirthIsBeforeOrDeathIsAfter(){
		Assertions.assertEquals("> 67", age(before(1652), exact(1719)));
		Assertions.assertEquals("> 67", age(exact(1652), after(1719)));
		Assertions.assertEquals("> 67", age(before(1652), after(1719)));
	}

	@Test
	void ageIsAnUpperBoundWhenBirthIsAfterOrDeathIsBefore(){
		Assertions.assertEquals("< 67", age(after(1652), exact(1719)));
		Assertions.assertEquals("< 67", age(exact(1652), before(1719)));
		Assertions.assertEquals("< 67", age(after(1652), before(1719)));
	}

	@Test
	void boundsAndApproximationCombine(){
		Assertions.assertEquals("< ~67", age(after(1652), about(1719)));
		Assertions.assertEquals("> ~67", age(about(1652), after(1719)));
		Assertions.assertEquals("> ~67", age(before(1652), about(1719)));
		Assertions.assertEquals("< ~67", age(about(1652), before(1719)));
	}

	@Test
	void ageIsUndeterminedWhenBothBoundsGoTheSameWay(){
		Assertions.assertNull(age(before(1652), before(1719)));
		Assertions.assertNull(age(after(1652), after(1719)));
	}

	@Test
	void aBetweenDateHasNoDirectionButIsApproximate(){
		final TemporalSpan between = TemporalSpan.bounded(exactDate(1650), exactDate(1654));

		Assertions.assertEquals(0, IndividualSummary.boundDirection(between));
		Assertions.assertEquals("~67", age(between, exact(1719)));
		Assertions.assertEquals("~67", age(exact(1652), between(1717, 1721)));
		Assertions.assertEquals("< ~67", age(after(1652), between(1717, 1721)));
	}


	@Test
	void aDeathBeforeTheBirthHasNoAge(){
		Assertions.assertNull(age(exact(1719), exact(1716)));
	}

	private static String age(final TemporalSpan birth, final TemporalSpan death){
		return IndividualSummary.formatAge(birth, death);
	}

	private static NormalizedDate exactDate(final int year){
		return NormalizedDate.exact(LocalDate.of(year, 1, 1).getLong(JulianFields.JULIAN_DAY), DatePrecision.DAY);
	}

	private static NormalizedDate aboutDate(final int year){
		return NormalizedDate.approximated(LocalDate.of(year, 1, 1).getLong(JulianFields.JULIAN_DAY), DatePrecision.DAY,
			CalendarType.GREGORIAN.getCode(), null, null);
	}

	private static TemporalSpan exact(final int year){
		return TemporalSpan.point(exactDate(year));
	}

	private static TemporalSpan about(final int year){
		return TemporalSpan.point(aboutDate(year));
	}

	private static TemporalSpan between(final int from, final int to){
		return TemporalSpan.bounded(exactDate(from), exactDate(to));
	}

	private static TemporalSpan before(final int year){
		return TemporalSpan.bounded(null, exactDate(year));
	}

	private static TemporalSpan after(final int year){
		return TemporalSpan.bounded(exactDate(year), null);
	}

	private static FLEFRecord relationship(final String id, final String type, final String subject, final String target){
		return FLEFRecord.createMainRecord(id, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, type))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE, subject)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE, target)));
	}

}

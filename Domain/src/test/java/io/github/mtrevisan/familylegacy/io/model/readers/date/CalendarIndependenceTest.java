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
package io.github.mtrevisan.familylegacy.io.model.readers.date;

import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.temporal.TimeLabels;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/**
 * Dates in many calendars: the year is the one of the calendar the date was written in (not the Gregorian one of the same day), and the
 * age is counted by the anniversaries of the birth in its own calendar (not by the Gregorian ones, nor by the difference of the years).
 */
class CalendarIndependenceTest{

	private static final String JULIAN = CalendarType.JULIAN.getCode();
	private static final String GREGORIAN = CalendarType.GREGORIAN.getCode();
	private static final String ETHIOPIAN = CalendarType.ETHIOPIAN.getCode();
	private static final String PERSIAN = CalendarType.PERSIAN.getCode();
	private static final String HEBREW = CalendarType.HEBREW.getCode();


	private static NormalizedDate date(final String calendar, final String raw, final DatePrecision precision){
		final long jdn = CalendarType.fromCodeOrThrow(calendar).parseToJdn(raw);
		return NormalizedDate.exact(jdn, precision, calendar)
			.withRawText(raw);
	}

	private static NormalizedDate day(final String calendar, final String raw){
		return date(calendar, raw, DatePrecision.DAY);
	}

	private static int years(final NormalizedDate birth, final NormalizedDate at){
		final int[] age = CalendarYears.age(birth, at.jdn(), at.jdn());
		Assertions.assertNotNull(age);
		return age[1];
	}

	private static FLEFRecord point(final String calendar, final String raw){
		final FLEFRecord single = FLEFRecord.createChildWithTag(DateReader.TAG_POINT);
		if(calendar != null)
			single.addChild(FLEFRecord.createChildWithTagAndValue(DateReader.TAG_CALENDAR, calendar));
		single.addChild(FLEFRecord.createChildWithTag(DateReader.TAG_VALUE)
			.addChild(FLEFRecord.createChildWithTagAndValue(DateReader.TAG_FULL_DATE, raw)));
		return FLEFRecord.createChildWithTag(DateReader.TAG_VALUE)
			.addChild(single);
	}


	@Test
	void theYearIsTheOneOfTheCalendarOfTheDate(){
		//the Julian 25 December 1599 is the Gregorian 4 January 1600
		final NormalizedDate julian = day(JULIAN, "1599-12-25");
		Assertions.assertEquals(1600, CalendarType.jdnToProlepticGregorianLocalDate(julian.jdn()).getYear());
		Assertions.assertEquals(1599, CalendarYears.yearOf(JULIAN, julian.rawText(), julian.jdn()));

		//the Persian year 1378 is, for the most of it, the Gregorian 1999
		final NormalizedDate persian = day(PERSIAN, "10 Mordad 1378");
		Assertions.assertEquals(1378, CalendarYears.yearOf(PERSIAN, persian.rawText(), persian.jdn()));

		final NormalizedDate hebrew = day(HEBREW, "20 Elul 5784");
		Assertions.assertEquals(5784, CalendarYears.yearOf(HEBREW, hebrew.rawText(), hebrew.jdn()));

		final NormalizedDate ethiopian = day(ETHIOPIAN, "1 Meskerem 2016");
		Assertions.assertEquals(2016, CalendarYears.yearOf(ETHIOPIAN, ethiopian.rawText(), ethiopian.jdn()));
	}

	@Test
	void theYearShownIsTheOneOfTheCalendarAndSaysWhichCalendarIt(){
		Assertions.assertEquals("1599 (julian)", DateService.getYearDisplayText(point(JULIAN, "1599-12-25")));
		Assertions.assertEquals("1378 (persian)", DateService.getYearDisplayText(point(PERSIAN, "10 Mordad 1378")));
		Assertions.assertEquals("5784 (hebrew)", DateService.getYearDisplayText(point(HEBREW, "20 Elul 5784")));
		Assertions.assertEquals("2016 (ethiopian)", DateService.getYearDisplayText(point(ETHIOPIAN, "1 Meskerem 2016")));
		//the Gregorian one is the plain year
		Assertions.assertEquals("1850", DateService.getYearDisplayText(point(null, "1850-06-10")));
	}

	@Test
	void theLabelOfADateIsInItsOwnCalendar(){
		Assertions.assertEquals("1599-12-25 (julian)", TimeLabels.date(day(JULIAN, "1599-12-25")));
		Assertions.assertEquals("1599 (julian)", TimeLabels.date(date(JULIAN, "1599-12-25", DatePrecision.YEAR)));
		Assertions.assertEquals("20 Elul 5784 (hebrew)", TimeLabels.date(day(HEBREW, "20 Elul 5784")));
		Assertions.assertEquals("10 Jun 1850", TimeLabels.date(NormalizedDate.exact(CalendarType.GREGORIAN.parseToJdn("1850-06-10"),
			DatePrecision.DAY)));
	}

	@Test
	void theAgeIsCountedByTheAnniversariesInTheCalendarOfTheBirth(){
		//Julian: born on 1 March 1600, the day before the hundredth anniversary is the (leap) 29 February 1700
		final NormalizedDate julianBirth = day(JULIAN, "1600-03-01");
		Assertions.assertEquals(99, years(julianBirth, day(JULIAN, "1700-02-29")));
		Assertions.assertEquals(100, years(julianBirth, day(JULIAN, "1700-03-01")));

		//Ethiopian birth, Gregorian death: the anniversary is the 1st of Meskerem
		final NormalizedDate ethiopianBirth = day(ETHIOPIAN, "1 Meskerem 2000");
		final long anniversary = CalendarType.ETHIOPIAN.parseToJdn("1 Meskerem 2013");
		Assertions.assertEquals(13, years(ethiopianBirth, NormalizedDate.exact(anniversary, DatePrecision.DAY)));
		Assertions.assertEquals(12, years(ethiopianBirth, NormalizedDate.exact(anniversary - 1, DatePrecision.DAY)));

		//Hebrew birth, Julian death
		final NormalizedDate hebrewBirth = day(HEBREW, "20 Elul 5784");
		final long hebrewAnniversary = CalendarType.HEBREW.parseToJdn("20 Elul 5794");
		Assertions.assertEquals(10, years(hebrewBirth, NormalizedDate.exact(hebrewAnniversary, DatePrecision.DAY, JULIAN)));
		Assertions.assertEquals(9, years(hebrewBirth, NormalizedDate.exact(hebrewAnniversary - 1, DatePrecision.DAY, JULIAN)));

		//Persian birth
		final NormalizedDate persianBirth = day(PERSIAN, "10 Mordad 1378");
		final long persianAnniversary = CalendarType.PERSIAN.parseToJdn("10 Mordad 1400");
		Assertions.assertEquals(22, years(persianBirth, NormalizedDate.exact(persianAnniversary, DatePrecision.DAY)));
		Assertions.assertEquals(21, years(persianBirth, NormalizedDate.exact(persianAnniversary - 1, DatePrecision.DAY)));
	}

	@Test
	void aDayThatTheYearDoesNotHaveIsTheLastOneOfTheMonth(){
		final NormalizedDate leap = day(GREGORIAN, "1904-02-29");

		Assertions.assertEquals(0, years(leap, day(GREGORIAN, "1905-02-27")));
		Assertions.assertEquals(1, years(leap, day(GREGORIAN, "1905-03-01")));
		Assertions.assertEquals(4, years(leap, day(GREGORIAN, "1908-02-29")));
	}

	@Test
	void aBirthWithTheYearOnlyIsARangeOfAges(){
		final NormalizedDate birth = date(GREGORIAN, "1850", DatePrecision.YEAR);
		final long death = CalendarType.GREGORIAN.parseToJdn("1900-06-01");

		final int[] age = CalendarYears.age(birth, death, death);
		Assertions.assertArrayEquals(new int[]{49, 50}, age);
	}

	@Test
	void aYearIsTheDaysOfThatYearOfItsCalendar(){
		//a Hebrew leap year has 385 days: the year-only date covers all of them, a Gregorian one is not 366 days
		final NormalizedDate hebrewLeap = date(HEBREW, "5784", DatePrecision.YEAR);
		Assertions.assertEquals(CalendarType.HEBREW.parseToJdn("5785") - 1, hebrewLeap.lastJdn());

		final NormalizedDate gregorian = date(GREGORIAN, "1900", DatePrecision.YEAR);
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1901") - 1, gregorian.lastJdn());
		Assertions.assertEquals(365, gregorian.lastJdn() - gregorian.jdn() + 1);
	}

	@Test
	void aDecadeAndACenturyEndTheDayBeforeTheNextOneStarts(){
		final NormalizedDate decade = date(GREGORIAN, "1900", DatePrecision.DECADE);
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1910") - 1, decade.lastJdn());

		//the Gregorian 1900 is not a leap year: the century 1801-1900 is 36524 days, not 36525
		final NormalizedDate century = date(GREGORIAN, "19", DatePrecision.CENTURY);
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1901") - 1, century.lastJdn());

		final NormalizedDate julian = date(JULIAN, "1500", DatePrecision.DECADE);
		Assertions.assertEquals(CalendarType.JULIAN.parseToJdn("1510") - 1, julian.lastJdn());
	}

	@Test
	void aMonthOfTheGregorianCalendarHasItsOwnDays(){
		final NormalizedDate february = date(GREGORIAN, "1900-02", DatePrecision.MONTH);
		Assertions.assertEquals(28, february.lastJdn() - february.jdn() + 1);

		final NormalizedDate leapFebruary = date(GREGORIAN, "1904-02", DatePrecision.MONTH);
		Assertions.assertEquals(29, leapFebruary.lastJdn() - leapFebruary.jdn() + 1);
	}

	@Test
	void aMonthOfAnotherCalendarHasItsOwnDays(){
		//Tishrei has 30 days, Iyar 29
		final NormalizedDate tishrei = date(HEBREW, "Tishrei 5784", DatePrecision.MONTH);
		Assertions.assertEquals(30, tishrei.lastJdn() - tishrei.jdn() + 1);
		final NormalizedDate iyar = date(HEBREW, "Iyar 5784", DatePrecision.MONTH);
		Assertions.assertEquals(29, iyar.lastJdn() - iyar.jdn() + 1);

		//the Julian 1900 is a leap year
		final NormalizedDate julian = date(JULIAN, "1900-02", DatePrecision.MONTH);
		Assertions.assertEquals(29, julian.lastJdn() - julian.jdn() + 1);
	}

	@Test
	void aDeathBeforeTheBirthHasNoAge(){
		Assertions.assertNull(CalendarYears.age(day(JULIAN, "1700-01-01"), CalendarType.JULIAN.parseToJdn("1699-12-31"),
			CalendarType.JULIAN.parseToJdn("1699-12-31")));
	}

}

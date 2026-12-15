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
package io.github.mtrevisan.familylegacy.exporter.gedcom;

import io.github.mtrevisan.familylegacy.exporter.ExportDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class GedcomDatesTest{

	private static ExportDate.Single single(final String calendar, final int year, final int month, final int day, final boolean bce,
			final boolean dual, final String basis){
		return new ExportDate.Single(calendar, year, month, day, bce, dual, basis);
	}

	private static String point(final ExportDate.Single single, final boolean version7){
		return GedcomDates.format(new ExportDate.Value(ExportDate.Kind.POINT, single, null, null), version7).text();
	}


	@Test
	void aGregorianDateAfterTheReformHasNoEscape(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_GREGORIAN, 1850, 3, 12, false, false, null);

		Assertions.assertEquals("12 MAR 1850", point(date, false));
		Assertions.assertEquals("12 MAR 1850", point(date, true));
	}

	@Test
	void aGregorianDateBeforeTheReformIsMarkedSoThatItIsNotReadAsJulian(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_GREGORIAN, 1500, 3, 12, false, false, null);

		Assertions.assertEquals("@#DGREGORIAN@ 12 MAR 1500", point(date, false));
	}

	@Test
	void aGregorianDateBeforeTheCommonEraIsMarked(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_GREGORIAN, 44, 3, 15, true, false, null);

		Assertions.assertEquals("@#DGREGORIAN@ 15 MAR 44 B.C.", point(date, false));
		Assertions.assertEquals("GREGORIAN 15 MAR 44 BCE", point(date, true));
	}

	@Test
	void aJulianDateKeepsItsEscape(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_JULIAN, 1700, 1, 1, false, false, null);

		Assertions.assertEquals("@#DJULIAN@ 1 JAN 1700", point(date, false));
	}

	@Test
	void version7WritesTheCalendarAsAWordBeforeTheDate(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_JULIAN, 1700, 1, 1, false, false, null);

		Assertions.assertEquals("JULIAN 1 JAN 1700", point(date, true));
	}

	@Test
	void version7HasNoDualDating(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_JULIAN, 1699, 2, 3, false, true, null);

		Assertions.assertEquals("JULIAN 3 FEB 1699", point(date, true));
	}

	@Test
	void aDualDateWritesTheSecondYearOnTwoDigits(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_JULIAN, 1699, 2, 3, false, true, null);

		Assertions.assertEquals("@#DJULIAN@ 3 FEB 1699/00", point(date, false));
	}

	@Test
	void aHebrewDateHasItsEscapeAndMonthCode(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_HEBREW, 5700, 1, 15, false, false, null);

		Assertions.assertEquals("@#DHEBREW@ 15 TSH 5700", point(date, false));
		Assertions.assertEquals("HEBREW 15 TSH 5700", point(date, true));
		Assertions.assertEquals("@#DHEBREW@ ELL 5700", point(single(ExportDate.CALENDAR_HEBREW, 5700, 13, 0, false, false, null), false));
		Assertions.assertEquals("@#DHEBREW@ 5700", point(single(ExportDate.CALENDAR_HEBREW, 5700, 0, 0, false, false, null), false));
	}

	@Test
	void aFrenchRepublicanDateHasItsEscapeAndMonthCode(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_FRENCH, 8, 2, 18, false, false, null);

		Assertions.assertEquals("@#DFRENCH R@ 18 BRUM 8", point(date, false));
		Assertions.assertEquals("FRENCH_R 1 COMP 3", point(single(ExportDate.CALENDAR_FRENCH, 3, 13, 1, false, false, null), true));
	}

	@Test
	void aHebrewOrFrenchRepublicanDateBeforeTheCommonEraCannotBeWritten(){
		final ExportDate.Value hebrew = new ExportDate.Value(ExportDate.Kind.POINT,
			single(ExportDate.CALENDAR_HEBREW, 5, 1, 1, true, false, null), null, null);
		final ExportDate.Value french = new ExportDate.Value(ExportDate.Kind.POINT,
			single(ExportDate.CALENDAR_FRENCH, 5, 1, 1, true, false, null), null, null);

		Assertions.assertNull(GedcomDates.format(hebrew, true).text());
		Assertions.assertNotNull(GedcomDates.format(hebrew, true).note());
		Assertions.assertTrue(GedcomDates.format(french, false).text().startsWith("("));
	}

	@Test
	void aMonthThatTheCalendarDoesNotHaveCannotBeWritten(){
		final ExportDate.Value value = new ExportDate.Value(ExportDate.Kind.POINT,
			single(ExportDate.CALENDAR_HEBREW, 5700, 14, 1, false, false, null), null, null);

		Assertions.assertNull(GedcomDates.format(value, true).text());
	}

	@Test
	void aSpanOfHebrewDatesKeepsTheEscapeOnBothEnds(){
		final ExportDate.Single from = single(ExportDate.CALENDAR_HEBREW, 5700, 1, 1, false, false, null);
		final ExportDate.Single to = single(ExportDate.CALENDAR_HEBREW, 5701, 7, 29, false, false, null);

		Assertions.assertEquals("FROM @#DHEBREW@ 1 TSH 5700 TO @#DHEBREW@ 29 ADS 5701",
			GedcomDates.format(new ExportDate.Value(ExportDate.Kind.SPANNING, from, to, null), false).text());
	}

	@Test
	void anApproximateBoundHasNoQuestionMark(){
		final ExportDate.Single after = single(ExportDate.CALENDAR_GREGORIAN, 1850, 0, 0, false, false, DateReader.ENUM_BASIS_STATED);
		final ExportDate.Single before = single(ExportDate.CALENDAR_GREGORIAN, 1860, 0, 0, false, false, null);

		final String text = GedcomDates.format(new ExportDate.Value(ExportDate.Kind.BOUNDED, after, before, null), false).text();

		Assertions.assertEquals("BET 1850 AND 1860", text);
	}

	@Test
	void aSingleBoundOfAnIntervalKeepsItsQualifier(){
		final ExportDate.Single date = single(ExportDate.CALENDAR_GREGORIAN, 1850, 0, 0, false, false, null);

		Assertions.assertEquals("BEF 1850", GedcomDates.format(new ExportDate.Value(ExportDate.Kind.BOUNDED, null, date, null), false).text());
		Assertions.assertEquals("AFT 1850", GedcomDates.format(new ExportDate.Value(ExportDate.Kind.BOUNDED, date, null, null), false).text());
	}

}

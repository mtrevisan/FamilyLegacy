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
package io.github.mtrevisan.familylegacy.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;


/** The {@code DateTime} type of the protocol: written, validated and read back to a day. */
class DateTimesTest{

	@Test
	void endOfDayIsTheLastSecondWithAnOffset(){
		final String text = DateTimes.endOfDay(LocalDate.of(2030, 5, 31));

		Assertions.assertTrue(text.startsWith("2030-05-31T23:59:59"), text);
		final OffsetDateTime parsed = OffsetDateTime.parse(text);
		Assertions.assertEquals(LocalDate.of(2030, 5, 31), parsed.toLocalDate());
		Assertions.assertEquals(23, parsed.getHour());
		Assertions.assertEquals(59, parsed.getMinute());
		Assertions.assertEquals(59, parsed.getSecond());
		Assertions.assertTrue(DateTimes.isDateTime(text));
	}

	@Test
	void blankIsAcceptedAsDateTime(){
		Assertions.assertTrue(DateTimes.isDateTime(null));
		Assertions.assertTrue(DateTimes.isDateTime(""));
		Assertions.assertTrue(DateTimes.isDateTime("   "));
	}

	@Test
	void aDateTimeNeedsTheOffset(){
		Assertions.assertTrue(DateTimes.isDateTime("2030-05-31T23:59:59+02:00"));
		Assertions.assertTrue(DateTimes.isDateTime("2030-05-31T23:59:59Z"));
		Assertions.assertTrue(DateTimes.isDateTime("  2030-05-31T23:59:59-05:00  "));
		Assertions.assertFalse(DateTimes.isDateTime("2030-05-31T23:59:59"));
		Assertions.assertFalse(DateTimes.isDateTime("2030-05-31"));
		Assertions.assertFalse(DateTimes.isDateTime("tomorrow"));
		Assertions.assertFalse(DateTimes.isDateTime("2030-02-31T10:00:00+01:00"));
	}

	@Test
	void theDayIsTheStartOfADateTimeOrOfAPlainDate(){
		Assertions.assertEquals(LocalDate.of(2030, 5, 31), DateTimes.dayOf("2030-05-31T23:59:59+02:00"));
		Assertions.assertEquals(LocalDate.of(2030, 5, 31), DateTimes.dayOf("2030-05-31"));
		Assertions.assertEquals(LocalDate.of(2030, 5, 31), DateTimes.dayOf("  2030-05-31  "));
	}

	@Test
	void noDayWhenTheTextHasNone(){
		Assertions.assertNull(DateTimes.dayOf(null));
		Assertions.assertNull(DateTimes.dayOf(""));
		Assertions.assertNull(DateTimes.dayOf("  "));
		Assertions.assertNull(DateTimes.dayOf("soon"));
		Assertions.assertNull(DateTimes.dayOf("2030-13-45"));
		Assertions.assertNull(DateTimes.dayOf("2030-5-1"));
	}

	@Test
	void theDayTextKeepsTheTextWithoutADay(){
		Assertions.assertEquals("2030-05-31", DateTimes.dayText("2030-05-31T23:59:59+02:00"));
		Assertions.assertEquals("soon", DateTimes.dayText("soon"));
		Assertions.assertNull(DateTimes.dayText(null));
	}

	@Test
	void endOfDayRoundTripsThroughDayOf(){
		final LocalDate day = LocalDate.of(2031, 12, 31);

		Assertions.assertEquals(day, DateTimes.dayOf(DateTimes.endOfDay(day)));
	}

}

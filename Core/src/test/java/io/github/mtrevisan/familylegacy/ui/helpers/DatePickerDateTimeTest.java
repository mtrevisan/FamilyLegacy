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
package io.github.mtrevisan.familylegacy.ui.helpers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;


/** A field of the protocol type {@code DateTime} (like the expiration of a privacy restriction) holds date, time and offset. */
class DatePickerDateTimeTest{

	@Test
	void theDayChosenIsWrittenAsTheEndOfThatDayWithTheOffset(){
		final String text = DatePicker.endOfDay(LocalDate.of(2030, 5, 31));

		Assertions.assertTrue(DatePicker.isDateTime(text));
		final OffsetDateTime parsed = OffsetDateTime.parse(text);
		Assertions.assertEquals(LocalDate.of(2030, 5, 31), parsed.toLocalDate());
		Assertions.assertEquals(23, parsed.getHour());
		Assertions.assertEquals(59, parsed.getMinute());
	}

	@Test
	void onlyBlankOrADateTimeWithTheOffsetIsAccepted(){
		Assertions.assertTrue(DatePicker.isDateTime(null));
		Assertions.assertTrue(DatePicker.isDateTime("  "));
		Assertions.assertTrue(DatePicker.isDateTime("2030-12-31T23:59:59+01:00"));
		Assertions.assertTrue(DatePicker.isDateTime("2030-12-31T23:59:59Z"));

		Assertions.assertFalse(DatePicker.isDateTime("2030-12-31"));
		Assertions.assertFalse(DatePicker.isDateTime("2030-12"));
		Assertions.assertFalse(DatePicker.isDateTime("2030"));
		Assertions.assertFalse(DatePicker.isDateTime("2030-12-31T23:59:59"));
		Assertions.assertFalse(DatePicker.isDateTime("31/12/2030"));
	}

	@Test
	void theCalendarOpensOnTheDayOfADateTime(){
		Assertions.assertEquals(LocalDate.of(2030, 12, 31), DatePicker.dateOf("2030-12-31T23:59:59+01:00"));
	}

}

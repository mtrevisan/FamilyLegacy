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
package io.github.mtrevisan.calendars;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class NepaliCalendarConverterTest{

	@Test
	void newYear(){
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("14 April 2023"), CalendarType.NEPALI.parseToJdn("1 Baisakh 2080"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("13 April 2024"), CalendarType.NEPALI.parseToJdn("2081/01/01"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("14 April 2025"), CalendarType.NEPALI.parseToJdn("२०८२ बैशाख १"));
	}

	@Test
	void theYearsAreConsecutive(){
		final long length = CalendarType.NEPALI.parseToJdn("1 Baisakh 2081") - CalendarType.NEPALI.parseToJdn("1 Baisakh 2080");

		Assertions.assertTrue(length == 365L || length == 366L, "year of " + length + " days");
	}

	@Test
	void outsideTheTableOrTheMonthIsAnError(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.NEPALI.parseToJdn("1 Baisakh 1950"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.NEPALI.parseToJdn("1 Baisakh 2200"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.NEPALI.parseToJdn("32 Baisakh 2080"));
		//a day written as 0 is not the first
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.NEPALI.parseToJdn("0 Baisakh 2080"));
	}

}

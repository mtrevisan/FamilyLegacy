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
package io.github.mtrevisan.calendars.hebrew;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;


class HebrewNewYearBeforeTheEpochTest{

	private static final long UNIX_EPOCH_JDN = 2440588L;

	@Test
	void yearsBeforeOneHaveValidLengthsAndWeekdays(){
		for(int year = -50; year <= 5; year ++){
			final int length = HebrewCalendarStrategy.yearLength(year);
			Assertions.assertTrue(length >= 353 && length <= 385, "length of the year " + year + ": " + length);
			//Rosh HaShanah is never a Sunday, a Wednesday, or a Friday
			final DayOfWeek weekday = LocalDate.ofEpochDay(HebrewCalendarStrategy.hebrewNewYear(year) - UNIX_EPOCH_JDN).getDayOfWeek();
			Assertions.assertTrue(weekday != DayOfWeek.SUNDAY && weekday != DayOfWeek.WEDNESDAY && weekday != DayOfWeek.FRIDAY,
				"Rosh HaShanah of the year " + year + " is a " + weekday);
		}
	}

}

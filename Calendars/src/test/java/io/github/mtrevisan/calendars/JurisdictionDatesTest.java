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

import io.github.mtrevisan.calendars.gregorian.CalendarReform;
import io.github.mtrevisan.calendars.gregorian.JulianCalendarStrategy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class JurisdictionDatesTest{

	@Test
	void swedenFollowsTheSwedishCalendarBetween1700And1712(){
		//1 March 1700 Swedish was 29 February 1700 Julian
		Assertions.assertEquals(JulianCalendarStrategy.toJdn(1700, 3, 1) - 1, JurisdictionDates.toJdn("Sweden", 1700, 3, 1).orElseThrow());
		Assertions.assertEquals(JulianCalendarStrategy.toJdn(1700, 3, 1) - 1, JurisdictionDates.toJdn("Finland", 1700, 3, 1).orElseThrow());
		Assertions.assertEquals(JulianCalendarStrategy.toJdn(1700, 3, 1) - 1, JurisdictionDates.toJdn("finland", 1700, 3, 1).orElseThrow());
		//before the window the date is Julian, and 1753 is Gregorian
		Assertions.assertEquals(JulianCalendarStrategy.toJdn(1699, 6, 1), JurisdictionDates.toJdn("Sweden", 1699, 6, 1).orElseThrow());
		Assertions.assertEquals(CalendarReform.SWEDEN.toJdn(1753, 3, 1), JurisdictionDates.toJdn("Sweden", 1753, 3, 1).orElseThrow());
	}

	@Test
	void otherJurisdictionsUseTheirOwnReform(){
		Assertions.assertEquals(CalendarReform.BRITAIN.toJdn(1752, 9, 14), JurisdictionDates.toJdn("Great Britain", 1752, 9, 14).orElseThrow());
		Assertions.assertEquals(JulianCalendarStrategy.toJdn(1700, 3, 1), JurisdictionDates.toJdn("Great Britain", 1700, 3, 1).orElseThrow());
	}

	@Test
	void unknownJurisdictionHasNoDate(){
		Assertions.assertTrue(JurisdictionDates.toJdn("Nowhere", 1700, 3, 1).isEmpty());
		Assertions.assertTrue(JurisdictionDates.toJdn(null, 1700, 3, 1).isEmpty());
	}

}

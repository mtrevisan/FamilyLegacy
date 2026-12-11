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


class HinduSolarCalendarConverterTest{

	@Test
	void bengaliPohelaBoishakh(){
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("14 April 2024"), CalendarType.BENGALI.parseToJdn("1 Baishakh 1431"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("15 April 2025"), CalendarType.BENGALI.parseToJdn("1 Baishakh 1432"));
	}

	@Test
	void tamilPuthandu(){
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("14 April 2024"), CalendarType.TAMIL.parseToJdn("1 Chithirai 1946"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("14 April 2025"), CalendarType.TAMIL.parseToJdn("1 Chithirai 1947"));
	}

	@Test
	void malayalamNewYear(){
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("17 August 2024"), CalendarType.MALAYALAM.parseToJdn("1 Chingam 1200"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("17 August 2025"), CalendarType.MALAYALAM.parseToJdn("1 Chingam 1201"));
	}

}

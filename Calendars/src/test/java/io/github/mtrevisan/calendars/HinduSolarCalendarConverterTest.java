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

	/**
	 * Medam 1 (the Mesha sankranti with the critical time of Kerala: if the Sun enters Mesha after three-fifths of the daytime the month
	 * starts the next day, https://keralacalendar.in/how-we-calculate/) against the monthly tables of ProKerala for Medam 1193 and 1201
	 * (https://www.prokerala.com/general/calendar/?year=1193&month=9, year=1201), read on 2026-12-14, and the infobox of the article
	 * "Vishu" of Wikipedia for the other years. In 2018 and 2026 the sankranti falls in the morning of 14 April (08:28 and 09:39 IST):
	 * Medam 1 is that day (Meda Sankramam), while the festival of Vishu, whose Vishukkani is seen at dawn after the sankranti, is on
	 * Medam 2, 15 April: the dates of the festival are not those of the month.
	 */
	@Test
	void malayalamVishu(){
		final int[][] vishu = {{2017, 14}, {2018, 14}, {2019, 15}, {2020, 14}, {2021, 14}, {2024, 14}, {2026, 14}};
		for(final int[] year : vishu)
			Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn(year[1] + " April " + year[0]),
				CalendarType.MALAYALAM.parseToJdn("1 Medam " + (year[0] - 825)), "Vishu " + year[0]);
	}

	/**
	 * Vaisakhadi (Bengal), the first day of Baishakh, is on 25 Chaitra of the Saka calendar: 15 April in 2023 and 2026, 14 April in 2024 (Rashtriya
	 * Panchang of the IMD Kolkata, English editions 1945, 1946, and 1948 SE).
	 */
	@Test
	void bengaliNewYearOfTheRashtriyaPanchang(){
		final int[][] vaisakhadi = {{2023, 15}, {2024, 14}, {2026, 15}};
		for(final int[] year : vaisakhadi)
			Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn(year[1] + " April " + year[0]),
				CalendarType.BENGALI.parseToJdn("1 Boishakh " + (year[0] - 593)), "Vaisakhadi " + year[0]);
	}

	@Test
	void malayalamNewYear(){
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("17 August 2024"), CalendarType.MALAYALAM.parseToJdn("1 Chingam 1200"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("17 August 2025"), CalendarType.MALAYALAM.parseToJdn("1 Chingam 1201"));
	}

}

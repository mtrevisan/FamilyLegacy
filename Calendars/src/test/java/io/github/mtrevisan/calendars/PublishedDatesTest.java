/**
 * Copyright (c) 2026 Mauro Trevisan
 *
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or
 * sell copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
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

import io.github.mtrevisan.calendars.liturgical.Computus;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.MonthDay;
import java.time.format.TextStyle;
import java.util.Locale;


/** Dates published by authoritative sources (Easter tables of the Churches, regnal tables), the calendar-precision rule. */
class PublishedDatesTest{

	/** Western Easter Sunday (Gregorian), from the tables of the Roman Catholic Church and of the US Naval Observatory. */
	private static final String[][] WESTERN = {{"1818", "22 March"}, {"1943", "25 April"}, {"1954", "18 April"}, {"1961", "2 April"},
		{"1981", "19 April"}, {"1983", "3 April"}, {"2000", "23 April"}, {"2024", "31 March"}, {"2025", "20 April"}, {"2038", "25 April"}};
	/** Orthodox Easter Sunday, on the Gregorian calendar (Julian computus plus the difference of the two calendars). */
	private static final String[][] ORTHODOX = {{"1961", "9 April"}, {"2000", "30 April"}, {"2010", "4 April"}, {"2023", "16 April"},
		{"2024", "5 May"}, {"2025", "20 April"}};


	@Test
	void westernEaster(){
		for(final String[] easter : WESTERN){
			final MonthDay computed = Computus.gregorianEaster(Integer.parseInt(easter[0]));

			Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn(easter[1] + " " + easter[0]),
				CalendarType.GREGORIAN.parseToJdn(computed.getDayOfMonth() + " "
					+ computed.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + easter[0]), "Western Easter " + easter[0]);
		}
	}

	@Test
	void orthodoxEaster(){
		for(final String[] easter : ORTHODOX)
			Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn(easter[1] + " " + easter[0]),
				Computus.julianEasterJdn(Integer.parseInt(easter[0])), "Orthodox Easter " + easter[0]);
	}

	@Test
	void georgeIIAcrossTheReformOf1752(){
		//the 26th regnal year of George II runs from 11 June 1752 to 10 June 1753, across the omission of the days in September 1752
		Assertions.assertEquals(CalendarType.JULIAN.parseToJdn("1 September 1752"),
			CalendarType.ENGLISH_REGNAL.parseToJdn("1 September 26 George II"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("20 September 1752"),
			CalendarType.ENGLISH_REGNAL.parseToJdn("20 September 26 George II"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("5 March 1753"),
			CalendarType.ENGLISH_REGNAL.parseToJdn("5 March 26 George II"));
	}

	@Test
	void bengaliMonthsAreContiguousAcrossTheYear(){
		final long newYear = CalendarType.BENGALI.parseToJdn("1 Baishakh 1431");
		final long nextNewYear = CalendarType.BENGALI.parseToJdn("1 Baishakh 1432");

		//the 13th month of the year is the first one of the next (the cache key must tell them apart)
		Assertions.assertTrue(nextNewYear - newYear >= 365 && nextNewYear - newYear <= 366);
		Assertions.assertEquals(newYear, CalendarType.BENGALI.parseToJdn("1 Baishakh 1431"));
		final long lastMonth = CalendarType.BENGALI.parseToJdn("1 Chaitra 1431");
		Assertions.assertTrue(nextNewYear - lastMonth >= 29 && nextNewYear - lastMonth <= 32);
	}

}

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

import io.github.mtrevisan.calendars.astronomy.CalendarSeason;
import io.github.mtrevisan.calendars.gregorian.CalendarReform;
import io.github.mtrevisan.calendars.gregorian.CalendarReforms;
import io.github.mtrevisan.calendars.liturgical.LiturgicalCalendarStrategy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The fixes of the review of 2026-12-14. */
class ReviewOfDecember2026Test{

	@Test
	void rumiBeforeTheFiscalReformFollowsTheHijriYear(){
		//1 Mart 1256 is the fixed point (1840); before it the year is the Hijri one on 1 March of the Julian year
		Assertions.assertEquals(CalendarType.JULIAN.parseToJdn("1 March 1840"), CalendarType.RUMI.parseToJdn("1 mart 1256"));
		//AH 1106 began in September 1694: 1 March 1695 is in it, not in 1111 (584 years of offset)
		Assertions.assertEquals(CalendarType.JULIAN.parseToJdn("1 March 1695"), CalendarType.RUMI.parseToJdn("1 mart 1106"));
		//the years never go back, and a number that was skipped (1020 in 1612, about every 33 years) reads as the next one
		long previous = CalendarType.RUMI.parseToJdn("1 mart 1000");
		for(int year = 1001; year <= 1256; year ++){
			final long jdn = CalendarType.RUMI.parseToJdn("1 mart " + year);
			Assertions.assertTrue(jdn - previous == 0 || jdn - previous >= 354 && jdn - previous <= 750, "year " + year);
			previous = jdn;
		}
	}

	@Test
	void liturgicalFixedFeastsOfSwedenFollowTheSwedishCalendar(){
		final CalendarReform sweden = CalendarReforms.resolve("Sweden").orElseThrow();
		final LiturgicalCalendarStrategy strategy = LiturgicalCalendarStrategy.forReform(sweden, "Sweden");

		//from 1 March 1700 to 30 February 1712 the Swedish date is one day ahead of the Julian one
		Assertions.assertEquals(CalendarType.JULIAN.parseToJdn("24 December 1705"), strategy.parseToJdn("Christmas 1705"));
		//after the window, Julian again
		Assertions.assertEquals(CalendarType.JULIAN.parseToJdn("25 December 1720"), strategy.parseToJdn("Christmas 1720"));
	}

	@Test
	void persianEsfandThirtyFollowsTheLengthOfTheYearAlsoBeyondTheTable(){
		//after the last break of the table (2456) the 33-year pattern goes on
		for(int year = 2450; year <= 2600; year ++){
			final int currentYear = year;
			final long length = CalendarType.PERSIAN.parseToJdn("1 Farvardin " + (year + 1)) - CalendarType.PERSIAN.parseToJdn("1 Farvardin " + year);
			Assertions.assertTrue(length == 365 || length == 366, "year " + year);
			if(length == 366)
				Assertions.assertEquals(CalendarType.PERSIAN.parseToJdn("1 Farvardin " + (year + 1)) - 1,
					CalendarType.PERSIAN.parseToJdn("30 Esfand " + year), "year " + year);
			else
				Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.PERSIAN.parseToJdn("30 Esfand " + currentYear),
					"year " + year);
		}
	}

	@Test
	void sharedFeastNamesTellTheOtherFeasts(){
		final var john = io.github.mtrevisan.calendars.assistant.LiturgicalTool.resolveFeast("John 1498", null);
		Assertions.assertTrue(john.assumptions().stream().anyMatch(m -> "date_assistant.assumption.feast_name_shared".equals(m.key())));
		//the usual feast is still the answer
		Assertions.assertEquals(CalendarType.JULIAN.parseToJdn("24 June 1498"), CalendarType.LITURGICAL_JULIAN.parseToJdn("John 1498"));

		final var evangelist = io.github.mtrevisan.calendars.assistant.LiturgicalTool.resolveFeast("John the Evangelist 1498", null);
		Assertions.assertTrue(evangelist.assumptions().stream().noneMatch(m -> "date_assistant.assumption.feast_name_shared".equals(m.key())));
	}

	@Test
	void dualDatingOnlyFromTheReformOfTheGregorianCalendar(){
		Assertions.assertTrue(io.github.mtrevisan.calendars.assistant.CalendarConversionTool.convertWithDualDating("julian", "12 February 1500")
			.stream().noneMatch(s -> "date_assistant.title.dual_dating".equals(s.title().key())));
		Assertions.assertTrue(io.github.mtrevisan.calendars.assistant.CalendarConversionTool.convertWithDualDating("julian", "12 February 1700")
			.stream().anyMatch(s -> "date_assistant.title.dual_dating".equals(s.title().key())));
	}

	@Test
	void rattanakosinYearsStartOnFirstAprilAlsoBefore1889(){
		//Wikipedia, Thai solar calendar: the dates from January to 5 April belong to the year that adds 1782, the others to 1781
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 January 1889"), CalendarType.BUDDHIST.parseToJdn("1 มกราคม ร.ศ. 107"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 April 1888"), CalendarType.BUDDHIST.parseToJdn("ร.ศ. 107"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 April 1889"), CalendarType.BUDDHIST.parseToJdn("ร.ศ. 108"));
	}

	@Test
	void seasonOfAMonthIsRejected(){
		Assertions.assertEquals(3, CalendarSeason.gregorianSeasonMonth(CalendarSeason.SEASON_SPRING));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarSeason.gregorianSeasonMonth(5));
	}

}

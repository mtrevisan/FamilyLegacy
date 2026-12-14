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
package io.github.mtrevisan.calendars.buddhist;

import io.github.mtrevisan.calendars.astronomy.CalendarSeason;
import io.github.mtrevisan.calendars.dateparsing.YearMonthDay;
import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;
import io.github.mtrevisan.calendars.spi.CalendarConverterPlugin;
import io.github.mtrevisan.calendars.spi.CalendarMetadata;
import io.github.mtrevisan.calendars.spi.SeasonSolver;

import java.time.YearMonth;


/**
 * The Thai solar calendar, with the years of the Buddhist era (BE, พ.ศ., the Gregorian year + 543), or of the
 * Rattanakosin era (RS, ร.ศ., the Gregorian year − 1781, used from 1889 to 1912), e.g. "1 มกราคม 2567", "๑ มกราคม ๒๔๘๔".
 * <p>
 * The proclamation "ประกาศให้ใช้วันอย่างใหม่" (1889) introduced the Rattanakosin era with the year starting on 1 April, from
 * 1 April RS 108; the Thai Wikipedia gives the equivalence BE = RS + 2324 (RS 108 = 2432 BE = 1889), so the Buddhist years
 * are the April ones from 2432 BE. The Buddhist era replaced the Rattanakosin one in the official use on 1 April 2456 BE
 * (1913; the decree is dated 21 February 1912, RS 131 = 2455 BE was the last Rattanakosin year); from 1941 the year starts
 * on 1 January, so that 2483 BE lasted from 1 April to 31 December 1940. The earlier dates are converted proleptically with
 * the Gregorian calendar (the documents of the time used the lunar calendar, and the Gregorian calendar itself, that Siam
 * had not adopted, is only a reference frame).
 * <p>
 * The year starts on 1 April in every year before 1941, for the Buddhist years too (a fixed April year over the whole
 * pre-1941 window, as the Thai year did, since the 1889 proclamation by the formula BE = RS + 2324, and as a convention
 * before it): 2431 BE runs from April 1888 to March 1889, 2432 BE from April 1889 to March 1890, so that January to March
 * 1889 belongs to 2431 BE with no gap, and the Buddhist years are always the Rattanakosin ones + 2324. The English Wikipedia (Thai solar calendar) gives 11 April 1911 as the start of RS 130: the Thai Wikipedia states that the
 * year started on 1 April, and that is what is used. The primary text (Royal Gazette, vol. 4, no. 52, p. 451) could not be
 * read by the tools, the Thai Wikipedia quotes it.
 */
public class BuddhistCalendarStrategy implements CalendarConverterPlugin{

	private static final int BUDDHIST_OFFSET = 543;
	private static final int RATTANAKOSIN_OFFSET = 1781;
	/** The first Gregorian year starting on 1 January (2484 BE). */
	private static final int FIRST_JANUARY_NEW_YEAR = 1941;
	private static final int APRIL = 4;

	@Override
	public long parseToJdn(final String rawDate){
		// 1. Unpack structural items using the specialized text parser
		final BuddhistDateInput input = BuddhistCalendarParser.parse(rawDate);
		final int year = input.year();
		// a missing month stands for the first month of the year
		final int month = YearMonthDay.monthOrFirst(input.month());
		// a missing day stands for the first day of the month
		final int day = YearMonthDay.dayOrFirst(input.day());

		// Resolve true Gregorian temporal mapping baseline (Epoch offset: -543 years, or +1781 for the Rattanakosin era); up to
		// 2483 BE the year started on 1 April, so January to March belong to the next Gregorian year
		final int startYear = (input.rattanakosin()? year + RATTANAKOSIN_OFFSET: year - BUDDHIST_OFFSET);
		//the years (Rattanakosin and Buddhist) start on 1 April up to 2483 BE, so January to March belong to the next Gregorian year
		final boolean aprilNewYear = (startYear < FIRST_JANUARY_NEW_YEAR);
		if(aprilNewYear && input.month() >= 1 && input.month() <= 3 && startYear + 1 >= FIRST_JANUARY_NEW_YEAR)
			throw new IllegalArgumentException("The year 2483 BE lasted from 1 April to 31 December 1940: " + rawDate);
		if(aprilNewYear && input.month() == 0)
			return GregorianCalendarStrategy.toJdn(startYear, APRIL, 1);
		final int gregorianYear = (aprilNewYear && month >= 1 && month < APRIL? startYear + 1: startYear);

		if(month < 0){
			final int m = CalendarSeason.gregorianSeasonMonth(month);
			//in the years that start on 1 April the season that falls from January to March belongs to the next Gregorian year
			final boolean nextYear = (aprilNewYear && m < APRIL);
			if(nextYear && startYear + 1 >= FIRST_JANUARY_NEW_YEAR)
				throw new IllegalArgumentException("The year 2483 BE lasted from 1 April to 31 December 1940: " + rawDate);
			return SeasonSolver.jdnNear(GregorianCalendarStrategy.toJdn(nextYear? startYear + 1: startYear, m, 1), month, "Buddhist");
		}
		else{
			final int length = YearMonth.of(gregorianYear, month).lengthOfMonth();
			if(day > length)
				throw new IllegalArgumentException("The month " + month + " of the year " + gregorianYear + " has " + length + " days: "
					+ rawDate);

			// Standard numeric execution path using the canonical algorithm for regular Gregorian dates via gregorianYear
			return GregorianCalendarStrategy.toJdn(gregorianYear, month, day);
		}
	}

	@Override
	public CalendarMetadata getMetadata(final String rawDate){
		final BuddhistDateInput input = BuddhistCalendarParser.parse(rawDate);
		return CalendarMetadata.createFromYearMonthDay(input.year(), input.month(), input.day());
	}

}

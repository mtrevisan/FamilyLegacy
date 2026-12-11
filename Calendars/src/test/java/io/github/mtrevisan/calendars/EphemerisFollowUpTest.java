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

import io.github.mtrevisan.calendars.assistant.CalendarConversionTool;
import io.github.mtrevisan.calendars.assistant.DateSuggestion;
import io.github.mtrevisan.calendars.assistant.LiturgicalTool;
import io.github.mtrevisan.calendars.bahai.BahaiCalendarStrategy;
import io.github.mtrevisan.calendars.gregorian.CalendarReform;
import io.github.mtrevisan.calendars.gregorian.CalendarReforms;
import io.github.mtrevisan.calendars.liturgical.LiturgicalCalendarStrategy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


class EphemerisFollowUpTest{

	private static final String APPROXIMATE_KEY = "date_assistant.assumption.islamic_approximate";


	@Test
	void bahaiNawRuzRoutedThroughTheSeasonSolverKeepsThePublishedDates(){
		//published by the Baha'i World Centre: 181 BE 20 March 2024, 182 BE 20 March 2025, 183 BE 21 March 2026, 184 BE 21 March 2027
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("20 March 2024"), BahaiCalendarStrategy.computeNawRuzJdn(181));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("20 March 2025"), BahaiCalendarStrategy.computeNawRuzJdn(182));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("21 March 2026"), BahaiCalendarStrategy.computeNawRuzJdn(183));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("21 March 2027"), BahaiCalendarStrategy.computeNawRuzJdn(184));
	}

	@Test
	void islamicYearsOutsideTheOfficialTableCarryTheApproximationWarning(){
		Assertions.assertTrue(hasApproximationWarning(CalendarConversionTool.convert("islamic", "1 ramadan 1250")));
		Assertions.assertTrue(hasApproximationWarning(CalendarConversionTool.convert("islamic", "1 ramadan 1700")));
		Assertions.assertFalse(hasApproximationWarning(CalendarConversionTool.convert("islamic", "1 ramadan 1445")));

		//the check of the date editor (no conversion needed)
		Assertions.assertEquals(1250, CalendarConversionTool.approximateIslamicYear("islamic", "1 ramadan 1250"));
		Assertions.assertEquals(0, CalendarConversionTool.approximateIslamicYear("islamic", "1 ramadan 1445"));
		Assertions.assertEquals(0, CalendarConversionTool.approximateIslamicYear("islamic", "not a date"));
		Assertions.assertEquals(0, CalendarConversionTool.approximateIslamicYear("gregorian", "1 March 1250"));
		Assertions.assertEquals(0, CalendarConversionTool.approximateIslamicYear("custom", "1 ramadan 1250"));
		Assertions.assertFalse(hasApproximationWarning(CalendarConversionTool.convert("gregorian", "1 March 1250")));
	}

	@Test
	void theJurisdictionReachesTheEasterOfTheLiturgicalTools(){
		final CalendarReform reform = CalendarReforms.resolve("Germany/Protestant").orElseThrow();
		final long astronomical = CalendarType.GREGORIAN.parseToJdn("9 April 1724");
		final long gregorian = CalendarType.GREGORIAN.parseToJdn("16 April 1724");

		Assertions.assertEquals(astronomical, LiturgicalCalendarStrategy.forReform(reform, "Germany/Protestant").easterJdn(1724));
		Assertions.assertEquals(gregorian, LiturgicalCalendarStrategy.forReform(reform, null).easterJdn(1724));
		Assertions.assertEquals(gregorian, LiturgicalCalendarStrategy.forReform(reform).easterJdn(1724));

		final DateSuggestion withJurisdiction = LiturgicalTool.relativeToEaster(1724, 0, reform, "Germany/Protestant");
		final DateSuggestion without = LiturgicalTool.relativeToEaster(1724, 0, reform);
		Assertions.assertEquals("9 April 1724", withJurisdiction.normalizedDate());
		Assertions.assertEquals("16 April 1724", without.normalizedDate());
		Assertions.assertEquals("9 April 1724", LiturgicalTool.resolveFeast("Easter 1724", reform, "Germany/Protestant").normalizedDate());
		final List<DateSuggestion> feasts = LiturgicalTool.feasts(1724, reform, "Germany/Protestant");
		Assertions.assertTrue(feasts.stream().anyMatch(s -> "9 April 1724".equals(s.normalizedDate())));
	}


	private static boolean hasApproximationWarning(final List<DateSuggestion> suggestions){
		return suggestions.stream()
			.flatMap(s -> s.assumptions().stream())
			.anyMatch(m -> APPROXIMATE_KEY.equals(m.key()));
	}

}

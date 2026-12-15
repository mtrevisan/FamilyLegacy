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
package io.github.mtrevisan.calendars.astronomy;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class CalendarSeasonTest{

	@Test
	void targetLongitudeOfTheSeasons(){
		Assertions.assertEquals(0., CalendarSeason.getGeneralTargetLongitude(CalendarSeason.SEASON_SPRING));
		Assertions.assertEquals(0.5 * Math.PI, CalendarSeason.getGeneralTargetLongitude(CalendarSeason.SEASON_SUMMER));
		Assertions.assertEquals(Math.PI, CalendarSeason.getGeneralTargetLongitude(CalendarSeason.SEASON_AUTUMN));
		Assertions.assertEquals(1.5 * Math.PI, CalendarSeason.getGeneralTargetLongitude(CalendarSeason.SEASON_WINTER));
	}

	@Test
	void anUnknownSeasonIsRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarSeason.getGeneralTargetLongitude(0));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarSeason.getGeneralTargetLongitude(7));
	}

}

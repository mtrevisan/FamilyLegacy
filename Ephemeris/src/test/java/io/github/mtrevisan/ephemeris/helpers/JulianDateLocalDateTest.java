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
package io.github.mtrevisan.ephemeris.helpers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;


/** The java.time overloads are proleptic Gregorian, the inverse of {@link JulianDate#dateTimeOf(double)}. */
class JulianDateLocalDateTest{

	@Test
	void localDateRoundTripsAlsoBeforeTheReform(){
		for(final LocalDate date : new LocalDate[]{LocalDate.of(1500, 3, 1), LocalDate.of(1582, 10, 10), LocalDate.of(1900, 1, 1),
				LocalDate.of(2000, 1, 1), LocalDate.of(2024, 2, 29)})
			Assertions.assertEquals(date.atStartOfDay(), JulianDate.dateTimeOf(JulianDate.of(date)), date.toString());
	}

	@Test
	void localDateTimeAndZonedDateTimeRoundTrip(){
		final LocalDateTime dateTime = LocalDateTime.of(1500, 3, 1, 6, 0);

		Assertions.assertEquals(dateTime, JulianDate.dateTimeOf(JulianDate.of(dateTime)));
		Assertions.assertEquals(dateTime, JulianDate.dateTimeOf(JulianDate.of(ZonedDateTime.of(dateTime, ZoneOffset.UTC))));
	}

	@Test
	void j2000(){
		Assertions.assertEquals(2451544.5, JulianDate.of(LocalDate.of(2000, 1, 1)), 1.e-9);
	}

	@Test
	void aMonthOutOfRangeIsRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.ofHistorical(2000, 0, 1));
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.ofHistorical(2000, 13, 1));
	}

}

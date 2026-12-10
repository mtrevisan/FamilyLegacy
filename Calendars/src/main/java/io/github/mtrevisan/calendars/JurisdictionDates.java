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
import io.github.mtrevisan.calendars.gregorian.CalendarReforms;
import io.github.mtrevisan.calendars.swedish.SwedishCalendarStrategy;

import java.util.OptionalLong;


/**
 * The civil date of a place (Julian before its Gregorian reform, Gregorian after), including the Swedish calendar of Sweden and
 * Finland between 1700 and 1712, that a single {@link CalendarReform} cannot describe.
 */
public final class JurisdictionDates{

	private JurisdictionDates(){}


	/**
	 * @param jurisdiction	the jurisdiction (see {@link CalendarReforms#resolve(String)})
	 * @param year	the astronomical year
	 * @param month	the month (1 to 12)
	 * @param day	the day of the month
	 * @return	the Julian Day Number, empty if the jurisdiction has no known reform
	 * @throws IllegalArgumentException	if the day was skipped by the reform or does not exist
	 */
	public static OptionalLong toJdn(final String jurisdiction, final int year, final int month, final int day){
		if(CalendarReforms.followsSwedishCalendar(jurisdiction))
			return OptionalLong.of(SwedishCalendarStrategy.toJdn(year, month, day));

		return CalendarReforms.resolve(jurisdiction)
			.map(reform -> OptionalLong.of(reform.toJdn(year, month, day)))
			.orElseGet(OptionalLong::empty);
	}

}

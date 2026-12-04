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
package io.github.mtrevisan.familylegacy.util;

import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;


/**
 * The {@code DateTime} type of the protocol (ISO 8601: date, time and mandatory offset from UTC, e.g. {@code 2030-05-31T23:59:59+02:00}),
 * for the fields that a person fills with a day (the expiration of a privacy restriction, the due date of a task).
 */
public final class DateTimes{

	private static final int ISO_DATE_LENGTH = 10;


	private DateTimes(){}


	/** @return	The last second of the day, with the offset from UTC that the system time zone has then. */
	public static String endOfDay(final LocalDate day){
		return day.atTime(LocalTime.of(23, 59, 59))
			.atZone(ZoneId.systemDefault())
			.toOffsetDateTime()
			.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
	}

	/**
	 * @param text	A text.
	 * @return	Whether it is blank or a date and time with the offset from UTC.
	 */
	public static boolean isDateTime(final String text){
		if(StringUtils.isBlank(text))
			return true;

		try{
			DateTimeFormatter.ISO_OFFSET_DATE_TIME.parse(text.strip());

			return true;
		}
		catch(final DateTimeParseException ignored){
			return false;
		}
	}

	/**
	 * @param text	A date and time, or (as the files written before the protocol type was enforced have it) a date.
	 * @return	The day it starts with, or {@code null} if it has none.
	 */
	public static LocalDate dayOf(final String text){
		final String stripped = StringUtils.strip(text);
		if(StringUtils.isEmpty(stripped))
			return null;

		try{
			return LocalDate.parse(StringUtils.left(stripped, ISO_DATE_LENGTH));
		}
		catch(final DateTimeParseException ignored){
			return null;
		}
	}

	/** @return	The day of a date and time, to show it ({@code 2030-05-31}); the text as it is if it has no day. */
	public static String dayText(final String text){
		final LocalDate day = dayOf(text);
		return (day != null? day.toString(): text);
	}

}

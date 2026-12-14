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
package io.github.mtrevisan.familylegacy.temporal;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.familylegacy.io.model.readers.date.CalendarYears;
import io.github.mtrevisan.familylegacy.io.model.readers.date.JulianDay;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;


/** The words of a time axis (the months, the centuries) and the dates written with them in the language of the user. */
public final class TimeLabels{

	private TimeLabels(){}


	/** @param month	The month, from 1 (January) to 12 (December).
	 * @return	Its short name ("Jan"). */
	public static String monthShort(final int month){
		return I18N.t("text.month.short." + month);
	}

	/** @param century	The century (21 is the 21st).
	 * @return	"21st century". */
	public static String century(final int century){
		return I18N.tf("text.century", century);
	}

	/** @param century	The century (21 is the 21st).
	 * @return	"21st c.". */
	public static String centuryShort(final int century){
		return I18N.tf("text.century.short", century);
	}

	/** @param jdn	A Julian day number.
	 * @return	The Gregorian day it is ("3 Jan 1850"). */
	public static String day(final long jdn){
		final int[] ymd = JulianDay.toGregorian(jdn);
		return ymd[2] + StringUtils.SPACE + monthShort(ymd[1]) + StringUtils.SPACE + ymd[0];
	}

	/**
	 * @param date	A date, {@code null} if unknown.
	 * @return	The Gregorian date at its precision ("3 Jan 1850", "Jan 1850", "1850", "1850s", "19th century"); "?" if unknown.
	 */
	public static String date(final NormalizedDate date){
		return date(date, false);
	}

	/**
	 * @param date	A date, {@code null} if unknown.
	 * @return	As {@link #date(NormalizedDate)}, with the short form of the century ("19th c."), for the places with little room.
	 */
	public static String dateCompact(final NormalizedDate date){
		return date(date, true);
	}

	private static String date(final NormalizedDate date, final boolean compact){
		if(date == null)
			return "?";

		//a date of another calendar is shown in it, as it was written (the Gregorian day of a Julian date is another day, and the Gregorian
		//year of a Persian one is another year), and says which calendar it is
		if(!CalendarType.GREGORIAN.getCode().equalsIgnoreCase(date.calendar()) && date.rawText() != null)
			return inOwnCalendar(date, compact);

		final int[] ymd = JulianDay.toGregorian(date.jdn());
		return switch(date.precision()){
			case DAY -> ymd[2] + StringUtils.SPACE + monthShort(ymd[1]) + StringUtils.SPACE + ymd[0];
			case MONTH -> monthShort(ymd[1]) + StringUtils.SPACE + ymd[0];
			case YEAR -> Integer.toString(ymd[0]);
			case DECADE -> (Math.floorDiv(ymd[0], 10) * 10) + "s";
			case CENTURY -> (compact? centuryShort(Math.floorDiv(ymd[0], 100) + 1): century(Math.floorDiv(ymd[0], 100) + 1));
		};
	}

	private static String inOwnCalendar(final NormalizedDate date, final boolean compact){
		final String suffix = " (" + date.calendar() + ")";
		return switch(date.precision()){
			case DAY, MONTH -> date.rawText() + suffix;
			case YEAR -> {
				final Integer year = CalendarYears.yearOf(date.calendar(), date.rawText(), date.jdn());
				yield (year != null? year.toString(): date.rawText()) + suffix;
			}
			case DECADE -> date.rawText() + "s" + suffix;
			case CENTURY -> {
				final int ordinal = (NumberUtils.isDigits(date.rawText())? Integer.parseInt(date.rawText()): 0);
				yield (ordinal > 0? (compact? centuryShort(ordinal): century(ordinal)): date.rawText()) + suffix;
			}
		};
	}

}

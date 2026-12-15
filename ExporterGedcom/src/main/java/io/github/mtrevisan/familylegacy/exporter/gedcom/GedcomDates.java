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
package io.github.mtrevisan.familylegacy.exporter.gedcom;

import io.github.mtrevisan.familylegacy.exporter.ExportDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import org.apache.commons.lang3.StringUtils;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;


/** Writes the dates of GEDCOM: {@code 12 MAR 1850}, {@code ABT 1850}, {@code BET 1850 AND 1860}, {@code FROM 1850 TO 1860}, {@code @#DJULIAN@ 1 JAN 1700}. */
final class GedcomDates{

	/**
	 * A date ready to be written.
	 *
	 * @param text	The value of the {@code DATE} line, {@code null} if the date cannot be written.
	 * @param phrase	The date as the source wrote it (for a phrase in GEDCOM 7.0), {@code null} if there is none.
	 * @param note	What to tell in a note when the date cannot be written as a date.
	 */
	record Text(String text, String phrase, String note){}


	/** The year from which a date with no calendar escape is read as Gregorian. */
	private static final int GREGORIAN_REFORM_YEAR = 1582;

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);


	private GedcomDates(){}


	/**
	 * @param value	The date.
	 * @param version7	Whether the file is GEDCOM 7.0 (5.5.1 otherwise).
	 * @return	The date to write, {@code null} if there is none.
	 */
	static Text format(final ExportDate.Value value, final boolean version7){
		if(value == null)
			return null;

		final String text = switch(value.kind()){
			case POINT -> point(value.first(), version7);
			case BOUNDED -> bounded(value.first(), value.second(), version7);
			case SPANNING -> spanning(value.first(), value.second(), version7);
		};
		if(text != null)
			return new Text(text, (version7? value.originalText(): null), null);

		//a date that GEDCOM cannot say (a calendar it does not have): the text of the source, as a phrase (5.5.1) or in a note (7.0)
		final String original = (value.originalText() != null? value.originalText(): describe(value));
		return (version7? new Text(null, null, original): new Text("(" + original + ")", null, null));
	}

	private static String describe(final ExportDate.Value value){
		final StringBuilder sb = new StringBuilder();
		if(value.first() != null)
			sb.append(describe(value.first()));
		if(value.second() != null)
			sb.append(value.first() != null? " - ": "").append(describe(value.second()));
		return sb.toString();
	}

	private static String describe(final ExportDate.Single single){
		final StringBuilder sb = new StringBuilder();
		if(single.day() > 0)
			sb.append(single.day()).append(' ');
		if(single.month() > 0){
			final List<String> months = ExportDate.monthsOf(single.calendar());
			sb.append(single.month() <= months.size()? months.get(single.month() - 1): single.month()).append(' ');
		}
		sb.append(single.year());
		if(single.bce())
			sb.append(" BCE");
		return sb + " (" + single.calendar() + ")";
	}

	private static String point(final ExportDate.Single single, final boolean version7){
		final String text = single(single, version7);
		if(text == null)
			return null;

		return switch(StringUtils.defaultString(single.basis())){
			case "" -> text;
			case DateReader.ENUM_BASIS_STATED -> "ABT " + text;
			case DateReader.ENUM_BASIS_CALCULATED -> "CAL " + text;
			default -> "EST " + text;
		};
	}

	private static String bounded(final ExportDate.Single notBefore, final ExportDate.Single notAfter, final boolean version7){
		//GEDCOM has no qualifier for the bounds of an interval: an approximate bound is written as it is
		final String after = (notBefore != null? single(notBefore, version7): null);
		final String before = (notAfter != null? single(notAfter, version7): null);
		if((notBefore != null && after == null) || (notAfter != null && before == null))
			return null;

		if(after != null && before != null)
			return "BET " + after + " AND " + before;
		return (after != null? "AFT " + after: "BEF " + before);
	}

	private static String spanning(final ExportDate.Single from, final ExportDate.Single to, final boolean version7){
		final String start = (from != null? single(from, version7): null);
		final String end = (to != null? single(to, version7): null);
		if((from != null && start == null) || (to != null && end == null))
			return null;

		if(start != null && end != null)
			return "FROM " + start + " TO " + end;
		return (start != null? "FROM " + start: "TO " + end);
	}

	/**
	 * @return	One date with its calendar ({@code @#DJULIAN@} before the date in GEDCOM 5.5.1, {@code JULIAN} in GEDCOM 7), {@code null} if
	 * 	GEDCOM has no calendar for it.
	 */
	private static String single(final ExportDate.Single single, final boolean version7){
		final String calendar = single.calendar();
		final String escape;
		final List<String> months;
		final boolean eraAllowed;
		if(ExportDate.CALENDAR_GREGORIAN.equals(calendar)){
			//a reader takes a date with no escape before the reform as Julian: mark it
			escape = (single.year() < GREGORIAN_REFORM_YEAR || single.bce()? (version7? "GREGORIAN ": "@#DGREGORIAN@ "): "");
			months = ExportDate.MONTHS;
			eraAllowed = true;
		}
		else if(ExportDate.CALENDAR_JULIAN.equals(calendar)){
			escape = (version7? "JULIAN ": "@#DJULIAN@ ");
			months = ExportDate.MONTHS;
			eraAllowed = true;
		}
		else if(ExportDate.CALENDAR_HEBREW.equals(calendar)){
			escape = (version7? "HEBREW ": "@#DHEBREW@ ");
			months = ExportDate.GEDCOM_HEBREW_MONTHS;
			eraAllowed = false;
		}
		else if(ExportDate.CALENDAR_FRENCH.equals(calendar)){
			escape = (version7? "FRENCH_R ": "@#DFRENCH R@ ");
			months = ExportDate.GEDCOM_FRENCH_MONTHS;
			eraAllowed = false;
		}
		else
			return null;
		if(single.bce() && !eraAllowed)
			return null;
		if(single.month() > months.size())
			return null;

		final StringBuilder sb = new StringBuilder(escape);
		if(single.month() > 0){
			if(single.day() > 0)
				sb.append(single.day()).append(' ');
			sb.append(months.get(single.month() - 1)).append(' ');
		}
		sb.append(single.year());
		//(GEDCOM 7 has no dual dating: the year is the one of the calendar of the date)
		if(single.dual() && !version7)
			sb.append('/').append(String.format(Locale.ROOT, "%02d", (single.year() + 1) % 100));
		if(single.bce())
			sb.append(version7? " BCE": " B.C.");
		return sb.toString();
	}

	/**
	 * @param dateTime	A date and time with an offset (ISO 8601), as the audit of a record keeps it.
	 * @return	The date of GEDCOM (in UTC), {@code null} if the text is not a date and time.
	 */
	static String administrativeDate(final String dateTime){
		final OffsetDateTime parsed = parse(dateTime);
		return (parsed != null? parsed.format(DAY).toUpperCase(Locale.ROOT): null);
	}

	/** @return	The time of GEDCOM (in UTC), {@code null} if the text is not a date and time. */
	static String administrativeTime(final String dateTime){
		final OffsetDateTime parsed = parse(dateTime);
		return (parsed != null? parsed.format(TIME): null);
	}

	private static OffsetDateTime parse(final String dateTime){
		if(StringUtils.isBlank(dateTime))
			return null;

		try{
			return OffsetDateTime.parse(dateTime.trim())
				.withOffsetSameInstant(ZoneOffset.UTC);
		}
		catch(final DateTimeParseException ignored){
			return null;
		}
	}

}

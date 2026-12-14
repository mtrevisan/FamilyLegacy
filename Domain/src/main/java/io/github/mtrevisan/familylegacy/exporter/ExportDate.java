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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * Reads a FLEF {@code DateStructure} (or the {@code valid_from} and {@code valid_to} of a fact) into the parts the formats of the
 * exchange write: the calendar, the year, the month and the day of each date, what kind of date it is (a point, an interval it falls
 * within, an interval that lasted), and how approximate it is.
 * <p>
 * The date is in the notation of its calendar: {@code 12 MAR 1850}, {@code MAR 1850}, {@code 1850}, {@code 5 tishrei 5510}, with a year
 * that may be dual ({@code 1750/51}) or before the era ({@code 44 BCE}); the ISO form {@code 1850-03-12} is read too. A decade is an
 * interval of ten years and a century one of a hundred.
 * </p>
 */
public final class ExportDate{

	/** What a date says. */
	public enum Kind{POINT, BOUNDED, SPANNING}


	/**
	 * A date written in a calendar. The month and the day are 0 when unknown; the month is the number of the month in the calendar (the
	 * order of the {@code *_MONTHS} lists).
	 *
	 * @param basis	How approximate the date is ({@code stated}, {@code calculated}, {@code conventional}, {@code unspecified}), {@code null} if it is not.
	 */
	public record Single(String calendar, int year, int month, int day, boolean bce, boolean dual, String basis){}


	/**
	 * What a date structure says.
	 *
	 * @param kind	Whether the date is a point, an interval it falls within, or the interval a fact lasted.
	 * @param first	The date (point), the lower bound (bounded) or the start (spanning); {@code null} when open.
	 * @param second	The upper bound (bounded) or the end (spanning); {@code null} for a point, or when open.
	 * @param originalText	The date as written in the source, {@code null} if it was not kept.
	 */
	public record Value(Kind kind, Single first, Single second, String originalText){}


	public static final String CALENDAR_GREGORIAN = DateReader.ENUM_CALENDAR_GREGORIAN;
	public static final String CALENDAR_JULIAN = DateReader.ENUM_CALENDAR_JULIAN;
	public static final String CALENDAR_HEBREW = DateReader.ENUM_CALENDAR_HEBREW;
	public static final String CALENDAR_FRENCH = DateReader.ENUM_CALENDAR_FRENCH_REPUBLICAN;
	public static final String CALENDAR_ISLAMIC = DateReader.ENUM_CALENDAR_ISLAMIC;
	public static final String CALENDAR_PERSIAN = DateReader.ENUM_CALENDAR_PERSIAN;
	public static final String CALENDAR_SWEDISH = DateReader.ENUM_CALENDAR_SWEDISH;

	/** The months of the Gregorian, Julian and Swedish calendars. */
	public static final List<String> MONTHS = List.of("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC");
	public static final List<String> HEBREW_MONTHS = List.of("tishrei", "cheshvan", "kislev", "tevet", "shevat", "adar", "veadar", "nisan",
		"iyar", "sivan", "tammuz", "av", "elul");
	public static final List<String> FRENCH_MONTHS = List.of("vendemiaire", "brumaire", "frimaire", "nivose", "pluviose", "ventose",
		"germinal", "floreal", "prairial", "messidor", "thermidor", "fructidor", "complementaires");
	public static final List<String> ISLAMIC_MONTHS = List.of("muharram", "safar", "rabi al-awwal", "rabi al-thani", "jumada al-awwal",
		"jumada al-thani", "rajab", "shaban", "ramadan", "shawwal", "dhu al-qadah", "dhu al-hijjah");
	public static final List<String> PERSIAN_MONTHS = List.of("farvardin", "ordibehesht", "khordad", "tir", "mordad", "shahrivar", "mehr",
		"aban", "azar", "dey", "bahman", "esfand");
	/** The codes of the months of the Hebrew calendar in GEDCOM, in the order of {@link #HEBREW_MONTHS}. */
	public static final List<String> GEDCOM_HEBREW_MONTHS = List.of("TSH", "CSH", "KSL", "TVT", "SHV", "ADR", "ADS", "NSN", "IYR", "SVN", "TMZ",
		"AAV", "ELL");
	/** The codes of the months of the French Republican calendar in GEDCOM, in the order of {@link #FRENCH_MONTHS}. */
	public static final List<String> GEDCOM_FRENCH_MONTHS = List.of("VEND", "BRUM", "FRIM", "NIVO", "PLUV", "VENT", "GERM", "FLOR", "PRAI",
		"MESS", "THER", "FRUC", "COMP");

	private static final Pattern TEXTUAL = Pattern.compile("^(?:(?:(\\d{1,2})\\s+)?([\\p{L}.' -]+?)\\s+)?(\\d{1,5})(?:/(\\d{1,4}))?(\\s+BCE)?$",
		Pattern.CASE_INSENSITIVE);
	private static final Pattern ISO = Pattern.compile("^(-)?(\\d{1,5})(?:-(\\d{1,2})(?:-(\\d{1,2}))?)?$");


	private ExportDate(){}


	/**
	 * @param dateStructure	A {@code date}, {@code valid_from} or {@code valid_to} node, may be {@code null}.
	 * @return	What it says, {@code null} if there is no date or it cannot be read (a date of a calendar the formats do not know is read: it is
	 * 	up to the exporter to write it).
	 */
	public static Value read(final FLEFRecord dateStructure){
		if(dateStructure == null)
			return null;

		final FLEFRecord value = FLEFRecordHelper.findChild(dateStructure, DateReader.TAG_VALUE);
		if(value == null)
			return null;

		final String original = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(dateStructure, DateReader.TAG_ASSISTANT_FINDING_IDAL_TEXT));
		final FLEFRecord point = FLEFRecordHelper.findChild(value, DateReader.TAG_POINT);
		if(point != null){
			final Single single = single(point);
			if(single != null)
				return new Value(Kind.POINT, single, null, original);

			//a decade or a century is a point in a coarser notation: the interval that it covers
			final Single[] interval = coarse(point);
			return (interval != null? new Value(Kind.BOUNDED, interval[0], interval[1], original): null);
		}
		final FLEFRecord bounded = FLEFRecordHelper.findChild(value, DateReader.TAG_BOUNDED);
		if(bounded != null)
			return range(Kind.BOUNDED, single(FLEFRecordHelper.findChild(bounded, DateReader.TAG_NOT_BEFORE)),
				single(FLEFRecordHelper.findChild(bounded, DateReader.TAG_NOT_AFTER)), original);
		final FLEFRecord spanning = FLEFRecordHelper.findChild(value, DateReader.TAG_SPANNING);
		if(spanning != null)
			return range(Kind.SPANNING, single(FLEFRecordHelper.findChild(spanning, DateReader.TAG_FROM)),
				single(FLEFRecordHelper.findChild(spanning, DateReader.TAG_TO)), original);
		return null;
	}

	private static Value range(final Kind kind, final Single first, final Single second, final String original){
		return (first != null || second != null? new Value(kind, first, second, original): null);
	}

	/**
	 * @param singleDate	A {@code SingleDate} node ({@code point}, {@code not_before}...), may be {@code null}.
	 * @return	The date, {@code null} if it has no full date or it cannot be read.
	 */
	public static Single single(final FLEFRecord singleDate){
		if(singleDate == null)
			return null;

		final String text = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(singleDate, DateReader.TAG_VALUE_FULL_DATE));
		if(text == null)
			return null;

		final String calendar = calendarOf(singleDate);
		final FLEFRecord approximate = FLEFRecordHelper.findChild(singleDate, DateReader.TAG_APPROXIMATE);
		final String basis = (approximate != null
			? StringUtils.defaultIfBlank(FLEFRecordHelper.getChildValue(approximate, DateReader.TAG_BASIS), DateReader.ENUM_BASIS_UNSPECIFIED)
			: null);
		return parse(text, calendar, basis);
	}

	private static String calendarOf(final FLEFRecord singleDate){
		final String calendar = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(singleDate, DateReader.TAG_CALENDAR));
		return (calendar != null? calendar.toLowerCase(Locale.ROOT): CALENDAR_GREGORIAN);
	}

	/** The interval of a decade or a century, {@code null} if the node is neither. */
	private static Single[] coarse(final FLEFRecord singleDate){
		final String calendar = calendarOf(singleDate);
		final String decade = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(singleDate, DateReader.TAG_VALUE_DECADE));
		try{
			if(decade != null){
				final int year = Integer.parseInt(decade);
				return new Single[]{new Single(calendar, year, 0, 0, false, false, null), new Single(calendar, year + 9, 0, 0, false, false, null)};
			}
			final String ordinal = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(singleDate, DateReader.TAG_VALUE_CENTURY_ORDINAL));
			if(ordinal != null){
				final int century = Integer.parseInt(ordinal);
				return new Single[]{new Single(calendar, (century - 1) * 100 + 1, 0, 0, false, false, null),
					new Single(calendar, century * 100, 0, 0, false, false, null)};
			}
		}
		catch(final NumberFormatException ignored){
			//not a number: not a date that can be written
		}
		return null;
	}

	/**
	 * @param text	A date in the notation of its calendar.
	 * @param calendar	The calendar.
	 * @param basis	How approximate the date is, {@code null} if it is not.
	 * @return	The date, {@code null} if the text is not a date.
	 */
	public static Single parse(final String text, final String calendar, final String basis){
		final String normalized = StringUtils.normalizeSpace(text);
		final Matcher iso = ISO.matcher(normalized);
		try{
			if(iso.matches())
				return new Single(calendar, Integer.parseInt(iso.group(2)), (iso.group(3) != null? Integer.parseInt(iso.group(3)): 0),
					(iso.group(4) != null? Integer.parseInt(iso.group(4)): 0), iso.group(1) != null, false, basis);

			final Matcher m = TEXTUAL.matcher(normalized);
			if(!m.matches())
				return null;

			int month = 0;
			if(m.group(2) != null){
				month = monthNumber(calendar, m.group(2));
				if(month == 0)
					return null;
			}
			final int day = (m.group(1) != null? Integer.parseInt(m.group(1)): 0);
			if(day > 0 && month == 0)
				return null;
			return new Single(calendar, Integer.parseInt(m.group(3)), month, day, m.group(5) != null, m.group(4) != null, basis);
		}
		catch(final NumberFormatException ignored){
			return null;
		}
	}

	/** @return	The number of the month in the calendar (1-based), 0 if the name is not one of its months. */
	private static int monthNumber(final String calendar, final String name){
		final List<String> months = monthsOf(calendar);
		final String key = StringUtils.removeEnd(name.trim(), ".");
		for(int i = 0; i < months.size(); i ++){
			final String month = months.get(i);
			//(the code of three letters, or the English name, or "Sept": not any word that starts like a month, as "Marsh" or "Decade")
			if(month.equalsIgnoreCase(key) || (months == MONTHS
					&& (java.time.Month.of(i + 1).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH).equalsIgnoreCase(key)
					|| "Sept".equalsIgnoreCase(key) && i == 8)))
				return i + 1;
		}
		//the codes of GEDCOM
		if(months == HEBREW_MONTHS)
			return GEDCOM_HEBREW_MONTHS.indexOf(key.toUpperCase(Locale.ROOT)) + 1;
		if(months == FRENCH_MONTHS)
			return GEDCOM_FRENCH_MONTHS.indexOf(key.toUpperCase(Locale.ROOT)) + 1;
		return 0;
	}

	/** @return	The names of the months of the calendar, in order, as the notation of the calendar writes them. */
	public static List<String> monthsOf(final String calendar){
		if(CALENDAR_HEBREW.equalsIgnoreCase(calendar))
			return HEBREW_MONTHS;
		if(CALENDAR_FRENCH.equalsIgnoreCase(calendar))
			return FRENCH_MONTHS;
		if(CALENDAR_ISLAMIC.equalsIgnoreCase(calendar))
			return ISLAMIC_MONTHS;
		if(CALENDAR_PERSIAN.equalsIgnoreCase(calendar))
			return PERSIAN_MONTHS;
		return MONTHS;
	}

}

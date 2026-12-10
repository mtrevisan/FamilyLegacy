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
package io.github.mtrevisan.familylegacy.io.model.readers.date;

import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.time.DateTimeException;
import java.util.function.UnaryOperator;


public class DateService{

	private DateService(){}


	/**
	 * Extracts a human-readable summary from a DATE node.
	 * The DATE node can contain:
	 * - VALUE (with ISO/CENTURY/DECADE + optional APPROXIMATE)
	 * - BOUNDED (with NOT_BEFORE/NOT_AFTER, each containing a date)
	 * - SPANNING (with FROM/TO, each containing a date)
	 */
	public static String getDateDisplayText(final FLEFRecord record){
		return getDateDisplayText(record, UnaryOperator.identity());
	}

	/**
	 * @param record	The record that has the date.
	 * @param fullDateWriter	Writes the value of a full date of the Gregorian calendar (the others are left as they are).
	 * @return	The same text as {@link #getDateDisplayText(FLEFRecord)}, with the full dates written by the writer.
	 */
	public static String getDateDisplayText(final FLEFRecord record, final UnaryOperator<String> fullDateWriter){
		if(record == null)
			return StringUtils.EMPTY;

		final FLEFRecord valueRecord = resolveValue(record);
		if(valueRecord == null)
			return null;

		// Check for POINT
		final FLEFRecord point = FLEFRecordHelper.findChild(valueRecord, DateReader.TAG_POINT);
		if(point != null)
			return getPointDisplayText(point, fullDateWriter);

		// Check for BOUNDED
		final FLEFRecord bounded = FLEFRecordHelper.findChild(valueRecord, DateReader.TAG_BOUNDED);
		if(bounded != null)
			return getBoundedDisplayText(bounded, fullDateWriter);

		// Check for SPANNING
		final FLEFRecord spanning = FLEFRecordHelper.findChild(valueRecord, DateReader.TAG_SPANNING);
		if(spanning != null)
			return getSpanningDisplayText(spanning, fullDateWriter);

		return null;
	}

	/**
	 * Finds the value of a date (the record that holds the {@code point}, {@code bounded} or {@code spanning}) starting from the value
	 * itself, from a date structure (that holds the {@code value}), or from a record that has a {@code date} (an event, a source, ...).
	 *
	 * @return	The value, {@code null} if the record has no date.
	 */
	private static FLEFRecord resolveValue(final FLEFRecord record){
		if(isDateValue(record))
			return record;

		final FLEFRecord value = FLEFRecordHelper.findChild(record, DateReader.TAG_VALUE);
		if(value != null && isDateValue(value))
			return value;

		final FLEFRecord date = FLEFRecordHelper.findChild(record, DateReader.TAG_DATE);
		return (date != null? FLEFRecordHelper.findChild(date, DateReader.TAG_VALUE): null);
	}

	private static boolean isDateValue(final FLEFRecord record){
		return (FLEFRecordHelper.findChild(record, DateReader.TAG_POINT) != null
			|| FLEFRecordHelper.findChild(record, DateReader.TAG_BOUNDED) != null
			|| FLEFRecordHelper.findChild(record, DateReader.TAG_SPANNING) != null);
	}

	/**
	 * Extracts a single date string from a node that may contain FULL_DATE, DECADE, or CENTURY
	 * and optional APPROXIMATE.
	 */
	private static String getPointDisplayText(final FLEFRecord singleDateRecord, final UnaryOperator<String> fullDateWriter){
		final StringBuilder dateStr = new StringBuilder(getSingleDateDisplayText(singleDateRecord, fullDateWriter));
		if(dateStr.isEmpty())
			return "--";

		// Check for APPROXIMATE (direct child of SingleDate struct)
		final FLEFRecord approx = FLEFRecordHelper.findChild(singleDateRecord, DateReader.TAG_APPROXIMATE);
		if(approx != null){
			final String basis = FLEFRecordHelper.getChildValue(approx, DateReader.TAG_BASIS);
			final String margin = FLEFRecordHelper.getChildValue(approx, DateReader.TAG_MARGIN);
			if(basis != null || margin != null){
				//"[approx., calculated, ±2 years]"
				dateStr.append(StringUtils.SPACE)
					.append('[')
					.append(I18N.t("dialog.date.description.approximate.abbreviation"));
				if(basis != null)
					dateStr.append(", ")
						.append(basis);
				if(margin != null)
					dateStr.append(", ")
						.append(margin);
				dateStr.append(']');
			}
			else
				dateStr.append(StringUtils.SPACE)
					.append('[')
					.append(I18N.t("dialog.date.description.approximate.abbreviation"))
					.append(']');
		}
		return dateStr.toString();
	}

	/** @return	The calendar in brackets, unless it is the Gregorian one (the default, that is not worth saying after every date). */
	private static String calendarSuffix(final String calendar){
		return (calendar != null && !"gregorian".equalsIgnoreCase(calendar)? StringUtils.SPACE + "(" + calendar + ")": StringUtils.EMPTY);
	}

	/**
	 * Extracts the actual date value from FULL_DATE, DECADE, or CENTURY (including CALENDAR).
	 */
	private static String getSingleDateDisplayText(final FLEFRecord singleDateRecord, final UnaryOperator<String> fullDateWriter){
		if(singleDateRecord == null)
			return StringUtils.EMPTY;

		final String calendar = FLEFRecordHelper.getChildValue(singleDateRecord, DateReader.TAG_CALENDAR);
		final FLEFRecord valueContainer = FLEFRecordHelper.findChild(singleDateRecord, DateReader.TAG_VALUE);
		if(valueContainer == null)
			return StringUtils.EMPTY;

		final FLEFRecord fullDate = FLEFRecordHelper.findChild(valueContainer, DateReader.TAG_FULL_DATE);
		if(fullDate != null){
			final boolean gregorian = (calendar == null || "gregorian".equalsIgnoreCase(calendar));
			final String value = (gregorian? fullDateWriter.apply(fullDate.getValue()): fullDate.getValue());
			return value + calendarSuffix(calendar);
		}

		final FLEFRecord decade = FLEFRecordHelper.findChild(valueContainer, DateReader.TAG_DECADE);
		if(decade != null){
			final String startYear = decade.getValue();
			return I18N.tf("dialog.date.description.decade", startYear)
				+ calendarSuffix(calendar);
		}

		final FLEFRecord century = FLEFRecordHelper.findChild(valueContainer, DateReader.TAG_CENTURY);
		if(century != null){
			final String ordinal = FLEFRecordHelper.getChildValue(century, DateReader.TAG_ORDINAL);
			final String part = FLEFRecordHelper.getChildValue(century, DateReader.TAG_PART);
			String centuryStr = I18N.tf("dialog.date.description.century", ordinal);
			if(part != null)
				centuryStr += " (" + part + ")";
			centuryStr += calendarSuffix(calendar);
			return centuryStr;
		}

		return StringUtils.EMPTY;
	}

	private static String getBoundedDisplayText(final FLEFRecord boundedRecord, final UnaryOperator<String> fullDateWriter){
		final FLEFRecord notBeforeRecord = FLEFRecordHelper.findChild(boundedRecord, DateReader.TAG_NOT_BEFORE);
		final String notBefore = getSingleDateDisplayText(notBeforeRecord, fullDateWriter);
		final FLEFRecord notAfterRecord = FLEFRecordHelper.findChild(boundedRecord, DateReader.TAG_NOT_AFTER);
		final String notAfter = getSingleDateDisplayText(notAfterRecord, fullDateWriter);
		if(!notBefore.isEmpty() && !notAfter.isEmpty())
			return I18N.tf("dialog.date.description.between.and", notBefore, notAfter);
		if(!notBefore.isEmpty())
			return I18N.tf("dialog.date.description.after", notBefore);
		if(!notAfter.isEmpty())
			return I18N.tf("dialog.date.description.before", notAfter);
		return null;
	}

	private static String getSpanningDisplayText(final FLEFRecord spanningRecord, final UnaryOperator<String> fullDateWriter){
		final FLEFRecord fromRecord = FLEFRecordHelper.findChild(spanningRecord, DateReader.TAG_FROM);
		final String from = getSingleDateDisplayText(fromRecord, fullDateWriter);
		final FLEFRecord toRecord = FLEFRecordHelper.findChild(spanningRecord, DateReader.TAG_TO);
		final String to = getSingleDateDisplayText(toRecord, fullDateWriter);
		if(!from.isEmpty() && !to.isEmpty())
			return I18N.tf("dialog.date.description.from.to", from, to);
		if(!from.isEmpty())
			return I18N.tf("dialog.date.description.from", from);
		if(!to.isEmpty())
			return I18N.tf("dialog.date.description.until", to);
		return null;
	}


	public static String getYearDisplayText(final FLEFRecord record){
		return getYearDisplayText(record, false);
	}

	/**
	 * @param record	The date.
	 * @param instant	Whether the date is of something that happens in an instant (a birth, a death): a {@code from ... to} date of it is
	 * 	then an interval of uncertainty, as a {@code between ... and} one, and is shown as {@code middle±radius} when both limits are years.
	 */
	public static String getYearDisplayText(final FLEFRecord record, final boolean instant){
		if(record == null)
			return StringUtils.EMPTY;

		final FLEFRecord valueRecord = resolveValue(record);
		if(valueRecord == null)
			return StringUtils.EMPTY;

		final FLEFRecord point = FLEFRecordHelper.findChild(valueRecord, DateReader.TAG_POINT);
		if(point != null)
			return getSingleDateYearDisplayText(point);

		final FLEFRecord bounded = FLEFRecordHelper.findChild(valueRecord, DateReader.TAG_BOUNDED);
		if(bounded != null)
			return getBoundedYearDisplayText(bounded);

		final FLEFRecord spanning = FLEFRecordHelper.findChild(valueRecord, DateReader.TAG_SPANNING);
		if(spanning != null)
			return getSpanningYearDisplayText(spanning, instant);

		return StringUtils.EMPTY;
	}

	private static String getSingleDateYearDisplayText(final FLEFRecord singleDateRecord){
		if(singleDateRecord == null)
			return StringUtils.EMPTY;

		final FLEFRecord valueContainer = FLEFRecordHelper.findChild(singleDateRecord, DateReader.TAG_VALUE);
		if(valueContainer == null)
			return StringUtils.EMPTY;

		final FLEFRecord fullDate = FLEFRecordHelper.findChild(valueContainer, DateReader.TAG_FULL_DATE);
		if(fullDate != null){
			final String calendar = FLEFRecordHelper.getChildValue(singleDateRecord, DateReader.TAG_CALENDAR);
			final String date = fullDate.getValue();
			final Integer year = prolepticYearOf(calendar, date);
			//a custom calendar (or a date that cannot be read) has no year to show: its text is shown as it is
			return (year != null? applyApproximatePrefix(singleDateRecord, String.valueOf(year)): StringUtils.defaultString(date));
		}

		final FLEFRecord decade = FLEFRecordHelper.findChild(valueContainer, DateReader.TAG_DECADE);
		if(decade != null){
			final String year = decade.getValue();
			final String value = I18N.tf("dialog.date.description.decade.abbreviation", year);
			return applyApproximatePrefix(singleDateRecord, value);
		}

		final FLEFRecord century = FLEFRecordHelper.findChild(valueContainer, DateReader.TAG_CENTURY);
		if(century != null){
			final String ordinal = FLEFRecordHelper.getChildValue(century, DateReader.TAG_ORDINAL);
			final String part = FLEFRecordHelper.getChildValue(century, DateReader.TAG_PART);

			String value;
			if(part != null)
				value = I18N.tf("dialog.date.description.century.abbreviation_with_part", part, ordinal);
			else
				value = I18N.tf("dialog.date.description.century.abbreviation", ordinal);

			return applyApproximatePrefix(singleDateRecord, value);
		}

		return StringUtils.EMPTY;
	}

	/** @return	The (proleptic Gregorian) year of a single date given as a full date, {@code null} if it is a decade, a century or missing. */
	private static Integer getFullDateYear(final FLEFRecord singleDateRecord){
		if(singleDateRecord == null)
			return null;

		final FLEFRecord valueContainer = FLEFRecordHelper.findChild(singleDateRecord, DateReader.TAG_VALUE);
		final FLEFRecord fullDate = (valueContainer != null? FLEFRecordHelper.findChild(valueContainer, DateReader.TAG_FULL_DATE): null);
		if(fullDate == null)
			return null;

		final String calendar = FLEFRecordHelper.getChildValue(singleDateRecord, DateReader.TAG_CALENDAR);
		return prolepticYearOf(calendar, fullDate.getValue());
	}

	/**
	 * @param calendar	The code of the calendar, {@code null} for the Gregorian one.
	 * @param date	The date in the notation of the calendar.
	 * @return	The proleptic Gregorian year of the date, {@code null} if the calendar is unknown or custom (it has no parser), or the date is
	 * 	missing or cannot be read.
	 */
	private static Integer prolepticYearOf(final String calendar, final String date){
		if(StringUtils.isBlank(date))
			return null;

		final CalendarType calendarType = (calendar != null
			? CalendarType.findByCode(calendar).orElse(null)
			: CalendarType.GREGORIAN);
		if(calendarType == null)
			return null;

		try{
			return CalendarType.jdnToProlepticGregorianLocalDate(calendarType.parseToJdn(date))
				.getYear();
		}
		catch(final IllegalArgumentException | UnsupportedOperationException | DateTimeException ignored){
			return null;
		}
	}

	/** @return	{@code middle±radius} if both limits are plain years, the radius covering the whole interval; {@code null} otherwise. */
	private static String collapseYears(final FLEFRecord firstRecord, final FLEFRecord secondRecord){
		final Integer from = getFullDateYear(firstRecord);
		final Integer to = getFullDateYear(secondRecord);
		if(from == null || to == null || from > to)
			return null;

		final int middle = (int)Math.round((from + to) / 2.);
		final int radius = Math.max(middle - from, to - middle);
		return (radius > 0? middle + "±" + radius: String.valueOf(middle));
	}

	private static String getBoundedYearDisplayText(final FLEFRecord boundedRecord){
		final FLEFRecord notBeforeRecord = FLEFRecordHelper.findChild(boundedRecord, DateReader.TAG_NOT_BEFORE);
		final FLEFRecord notAfterRecord = FLEFRecordHelper.findChild(boundedRecord, DateReader.TAG_NOT_AFTER);
		final String notBefore = getSingleDateYearDisplayText(notBeforeRecord);
		final String notAfter = getSingleDateYearDisplayText(notAfterRecord);

		if(!notBefore.isEmpty() && !notAfter.isEmpty()){
			//two limits that are plain years collapse into "middle±radius" (shorter), the radius covering the whole interval
			final String collapsed = collapseYears(notBeforeRecord, notAfterRecord);
			if(collapsed != null)
				return collapsed;
			return notBefore + "-" + notAfter;
		}

		if(!notBefore.isEmpty())
			return ">" + notBefore;

		if(!notAfter.isEmpty())
			return "<" + notAfter;

		return StringUtils.EMPTY;
	}

	private static String getSpanningYearDisplayText(final FLEFRecord spanningRecord, final boolean instant){
		final FLEFRecord fromRecord = FLEFRecordHelper.findChild(spanningRecord, DateReader.TAG_FROM);
		final FLEFRecord toRecord = FLEFRecordHelper.findChild(spanningRecord, DateReader.TAG_TO);
		final String from = getSingleDateYearDisplayText(fromRecord);
		final String to = getSingleDateYearDisplayText(toRecord);

		if(!from.isEmpty() && !to.isEmpty()){
			final String collapsed = (instant? collapseYears(fromRecord, toRecord): null);
			return (collapsed != null? collapsed: from + "-" + to);
		}

		if(!from.isEmpty())
			return from + "-";

		if(!to.isEmpty())
			return "-" + to;

		return StringUtils.EMPTY;
	}

	private static String applyApproximatePrefix(final FLEFRecord singleDateRecord, final String value){
		if(singleDateRecord == null || value.isEmpty())
			return value;

		final FLEFRecord approximate = FLEFRecordHelper.findChild(singleDateRecord, DateReader.TAG_APPROXIMATE);

		//a calculated date (e.g. a birth derived from the age at death) is not an "about": the tilde would be misleading
		return (approximate != null && !DateReader.ENUM_BASIS_CALCULATED.equals(DateReader.extractBasis(approximate))
			? "~" + value
			: value);
	}

}

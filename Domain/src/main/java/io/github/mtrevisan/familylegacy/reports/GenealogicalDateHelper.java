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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.calendars.spi.CalendarMetadata;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateService;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;


/**
 * Extracts the (approximate) year and the rich display form from any
 * {@code DateStructure} attached to a FLEF record.
 *
 * <p>Two families of methods are provided:</p>
 * <ul>
 *   <li><b>Numeric</b> — {@link #yearOrNull(FLEFRecord)} and
 *       {@link #yearOrMax(FLEFRecord)}, used for chronological sorting and
 *       lifespan computation;</li>
 *   <li><b>Display</b> — {@link #formatEventDate} and
 *       {@link #formatDateStructure}, which combine the source's
 *       {@code original_text}, the normalized date value and the
 *       qualifiers ({@code approximate.basis}, {@code approximate.margin},
 *       {@code approximate.cultural_norm}, {@code calendar},
 *       {@code century_part}) into a single localized string.</li>
 * </ul>
 *
 * <p>Qualifiers are resolved on every branch of the {@code SingleDate}
 * oneof — {@code full_date}, {@code decade} and {@code century} — so a
 * "circa 1950s" or a "circa early 15th century" is displayed with its full
 * qualifier chain.</p>
 */
public final class GenealogicalDateHelper{

	private static final Logger LOGGER = LoggerFactory.getLogger(GenealogicalDateHelper.class);

	/* ======================================================================
	 *                          Numeric paths
	 * ====================================================================== */

	private static final String PATH_FULL_DATE_VALUE = "date.value.point.value.full_date";
	private static final String PATH_FULL_DATE_CAL = "date.value.point.calendar";

	private static final String[] SINGLE_DATE_BASES = {
		"date.value.bounded.not_before",
		"date.value.bounded.not_after",
		"date.value.spanning.from",
		"date.value.spanning.to"
	};

	private static final String DEFAULT_CALENDAR = DateReader.ENUM_CALENDAR_GREGORIAN;


	private GenealogicalDateHelper(){
	}


	/* ======================================================================
	 *                          Numeric API
	 * ====================================================================== */

	/**
	 * @return	The span of the date of the event, {@code null} if it has none or it cannot be read.
	 */
	public static TemporalSpan spanOrNull(final FLEFRecord event){
		final FLEFRecord date = (event != null? FLEFRecordHelper.findChild(event, EventReader.TAG_DATE): null);
		return (date != null? DateNormalizer.tryNormalize(date): null);
	}

	/**
	 * @return	The first day of the date of the event (a Julian Day Number, whatever the calendar it was written in), the last of all the days
	 * 	if it has no date: the key to sort the events in time (the year alone would leave those of the same year as they come).
	 */
	public static long jdnOrMax(final FLEFRecord event){
		final TemporalSpan span = spanOrNull(event);
		if(span == null)
			return Long.MAX_VALUE;
		return (span.isOpenStarted()? span.representativeDate().jdn(): span.minJdn());
	}

	/**
	 * @return	The year of the date of the event to show, in the calendar it was written in and not as the year of the Gregorian day (a decade
	 * 	or a century stays so, a date between two limits shows both, and a calendar that is not the Gregorian one is said); empty if there is
	 * 	no date.
	 */
	public static String yearLabel(final FLEFRecord event){
		final FLEFRecord date = (event != null? FLEFRecordHelper.findChild(event, EventReader.TAG_DATE): null);
		return (date != null? DateService.getYearDisplayText(date, true): StringUtils.EMPTY);
	}

	public static int yearOrMax(final FLEFRecord event){
		final Integer y = yearOrNull(event);
		return (y != null? y: Integer.MAX_VALUE);
	}

	public static Integer yearOrNull(final FLEFRecord event){
		final Integer y = readFullDate(event, "date.value.point");
		if(y != null)
			return y;
		final Integer d = readDecade(event, "date.value.point");
		if(d != null)
			return d;
		final Integer c = readCentury(event, "date.value.point");
		if(c != null)
			return c;
		for(final String base : SINGLE_DATE_BASES){
			final Integer b = readFullDate(event, base);
			if(b != null)
				return b;
			final Integer bd = readDecade(event, base);
			if(bd != null)
				return bd;
			final Integer bc = readCentury(event, base);
			if(bc != null)
				return bc;
		}
		return null;
	}

	public static LocalDate exactDateOrNull(final FLEFRecord event){
		final String value = FLEFRecordHelper.getChildValue(event, PATH_FULL_DATE_VALUE);
		if(StringUtils.isEmpty(value))
			return null;
		final String calendar = FLEFRecordHelper.getChildValue(event, PATH_FULL_DATE_CAL);
		return parseExactDate(calendar, value);
	}


	/* ======================================================================
	 *                          Display API
	 * ====================================================================== */

	public static String formatEventDate(final FLEFRecord event, final ReportLabels labels){
		return formatEventDate(event, labels, null);
	}

	static String formatEventDate(final FLEFRecord event, final ReportLabels labels,
		final Function<String, String> normResolver){
		return formatDateStructure(event, EventReader.TAG_DATE, labels, normResolver);
	}

	static String formatDateStructure(final FLEFRecord rec, final String fieldTag,
		final ReportLabels labels, final Function<String, String> normResolver){
		final String base = baseDate(rec, fieldTag, labels);
		if(base == null)
			return null;

		final List<String> qualifiers = new ArrayList<>();
		final String basis = approximateBasis(rec, fieldTag, labels, normResolver);
		if(basis != null) qualifiers.add(basis);
		final String margin = approximateMargin(rec, fieldTag, labels);
		if(margin != null) qualifiers.add(margin);
		final String calendar = calendarName(rec, fieldTag, labels);
		if(calendar != null) qualifiers.add(calendar);

		if(qualifiers.isEmpty())
			return base;
		return base + " (" + String.join(", ", qualifiers) + ")";
	}


	/* ======================================================================
	 *                          Base date
	 * ====================================================================== */

	private static String baseDate(final FLEFRecord rec, final String fieldTag,
		final ReportLabels labels){
		final String originalText = FLEFRecordHelper.getChildValue(rec,
			FLEFRecordHelper.composePath(fieldTag, DateReader.TAG_ASSISTANT_FINDING_IDAL_TEXT));
		if(originalText != null && !originalText.isBlank())
			return originalText.trim();
		return normalizedDate(rec, fieldTag, labels);
	}

	private static String normalizedDate(final FLEFRecord rec, final String fieldTag,
		final ReportLabels labels){
		final String point = singleDate(rec, FLEFRecordHelper.composePath(fieldTag, DateReader.TAG_VALUE_POINT), labels);
		if(point != null)
			return point;

		final String notBefore = singleDate(rec, FLEFRecordHelper.composePath(fieldTag, DateReader.TAG_VALUE_BOUNDED_NOT_BEFORE), labels);
		final String notAfter = singleDate(rec, FLEFRecordHelper.composePath(fieldTag, DateReader.TAG_VALUE_BOUNDED_NOT_AFTER), labels);
		if(notBefore != null && notAfter != null)
			return String.format(labels.dates().dateBetween(), notBefore, notAfter);
		if(notBefore != null)
			return String.format(labels.dates().dateAfter(), notBefore);
		if(notAfter != null)
			return String.format(labels.dates().dateBefore(), notAfter);

		final String from = singleDate(rec, FLEFRecordHelper.composePath(fieldTag, DateReader.TAG_VALUE_SPANNING_FROM), labels);
		final String to = singleDate(rec, FLEFRecordHelper.composePath(fieldTag, DateReader.TAG_VALUE_SPANNING_TO), labels);
		if(from != null && to != null)
			return String.format(labels.dates().dateFromTo(), from, to);
		if(from != null)
			return String.format(labels.dates().dateFrom(), from);
		if(to != null)
			return String.format(labels.dates().dateTo(), to);

		return null;
	}

	private static String singleDate(final FLEFRecord rec, final String base,
		final ReportLabels labels){
		// full_date
		final String full = FLEFRecordHelper.getChildValue(rec, FLEFRecordHelper.composePath(base, DateReader.TAG_VALUE_FULL_DATE));
		if(full != null && !full.isBlank()){
			//only the Gregorian calendar is rewritten: the other ones have their own notations
			final String calendar = FLEFRecordHelper.getChildValue(rec, FLEFRecordHelper.composePath(base, DateReader.TAG_CALENDAR));
			final boolean gregorian = (StringUtils.isEmpty(calendar) || DateReader.ENUM_CALENDAR_GREGORIAN.equals(normalizeCalendar(calendar)));
			return (gregorian
				? labels.dateFormat().format(full.trim(), labels.language().locale())
				: full.trim());
		}

		// decade
		final String decade = FLEFRecordHelper.getChildValue(rec, FLEFRecordHelper.composePath(base, DateReader.TAG_VALUE_DECADE));
		if(decade != null && !decade.isBlank())
			return String.format(labels.dates().dateDecade(), decade.trim());

		// century
		final String ordinal = FLEFRecordHelper.getChildValue(rec, FLEFRecordHelper.composePath(base, DateReader.TAG_VALUE_CENTURY_ORDINAL));
		if(ordinal != null && !ordinal.isBlank()){
			final String part = FLEFRecordHelper.getChildValue(rec, FLEFRecordHelper.composePath(base, DateReader.TAG_VALUE_CENTURY_PART));
			if(part != null && !part.isBlank())
				return String.format(labels.dates().dateCenturyWithPart(),
					labels.dates().centuryPart(part), ordinal.trim());
			return String.format(labels.dates().dateCentury(), ordinal.trim());
		}
		return null;
	}


	/* ======================================================================
	 *                          Qualifiers (all branches)
	 * ====================================================================== */

	/**
	 * Finds the first {@code approximate} node anywhere under the date
	 * structure rooted at {@code fieldTag}. This covers all branches:
	 * {@code point.full_date}, {@code point.decade}, {@code point.century},
	 * and every {@code SingleDate} inside {@code bounded} and {@code spanning}.
	 */
	private static String approximateBasis(final FLEFRecord rec, final String fieldTag,
		final ReportLabels labels, final Function<String, String> normResolver){
		final FLEFRecord approx = findApproximate(rec, fieldTag);
		if(approx == null)
			return null;

		final String basis = FLEFRecordHelper.getChildValue(approx, DateReader.TAG_BASIS);
		if(StringUtils.isEmpty(basis))
			return labels.dates().approxBasisUnspecified();

		return switch(basis.toLowerCase(Locale.ROOT)){
			case DateReader.ENUM_BASIS_STATED -> labels.dates().approxBasisStated();
			case DateReader.ENUM_BASIS_CALCULATED -> labels.dates().approxBasisCalculated();
			case DateReader.ENUM_BASIS_CONVENTIONAL -> {
				final List<String> norms = resolveNormTitles(approx, normResolver);
				yield (norms.isEmpty()
					? labels.dates().approxBasisConventional()
					: labels.dates().approxBasisConventionalPer(String.join(", ", norms)));
			}
			default -> labels.dates().approxBasisUnspecified();
		};
	}

	private static String approximateMargin(final FLEFRecord rec, final String fieldTag,
		final ReportLabels labels){
		final FLEFRecord approx = findApproximate(rec, fieldTag);
		if(approx == null)
			return null;
		return parseMargin(FLEFRecordHelper.getChildValue(approx, DateReader.TAG_MARGIN), labels);
	}

	/**
	 * Finds the first {@code calendar} node under the date structure. The
	 * branch the calendar belongs to does not matter, because every branch
	 * of the {@code SingleDate} oneof declares its own calendar and they are
	 * all equally informative.
	 */
	private static String calendarName(final FLEFRecord rec, final String fieldTag,
		final ReportLabels labels){
		final FLEFRecord dateField = FLEFRecordHelper.findChild(rec, fieldTag);
		if(dateField == null)
			return null;
		final FLEFRecord calendarNode = findFirstChildByTag(dateField, DateReader.TAG_CALENDAR);
		if(calendarNode == null)
			return null;
		final String code = calendarNode.getValue();
		if(StringUtils.isEmpty(code))
			return null;
		final String normalized = normalizeCalendar(code);
		if(DateReader.ENUM_CALENDAR_GREGORIAN.equals(normalized))
			return null;
		return labels.dates().calendarDisplay(normalized);
	}


	/* ======================================================================
	 *                          Tree helpers
	 * ====================================================================== */

	/**
	 * Finds the first {@code approximate} node anywhere in the subtree
	 * rooted at the date field. The traversal is depth-first and preserves
	 * document order, so the qualifier closest to the primary branch wins.
	 */
	private static FLEFRecord findApproximate(final FLEFRecord rec, final String fieldTag){
		final FLEFRecord field = FLEFRecordHelper.findChild(rec, fieldTag);
		return (field != null? findFirstChildByTag(field, DateReader.TAG_APPROXIMATE): null);
	}

	private static FLEFRecord findFirstChildByTag(final FLEFRecord rec, final String tag){
		for(final FLEFRecord child : rec.getChildren()){
			if(tag.equalsIgnoreCase(child.getTag()))
				return child;
			final FLEFRecord found = findFirstChildByTag(child, tag);
			if(found != null)
				return found;
		}
		return null;
	}

	private static List<String> resolveNormTitles(final FLEFRecord approx,
		final Function<String, String> normResolver){
		if(normResolver == null)
			return List.of();

		final List<String> out = new ArrayList<>();
		for(final FLEFRecord child : approx.getChildren()){
			if(!DateReader.TAG_CULTURAL_NORM.equalsIgnoreCase(child.getTag()))
				continue;
			final String id = child.getValue();
			if(StringUtils.isEmpty(id))
				continue;
			final String label = normResolver.apply(id);
			if(label != null && !label.isBlank())
				out.add(label);
		}
		return out;
	}


	/* ======================================================================
	 *                          Margin parsing
	 * ====================================================================== */

	private static String parseMargin(final String isoDuration, final ReportLabels labels){
		if(StringUtils.isEmpty(isoDuration))
			return null;
		final String s = isoDuration.trim();
		if(!s.startsWith("P"))
			return null;

		final List<String> parts = new ArrayList<>();
		int i = 1;
		while(i < s.length()){
			int j = i;
			while(j < s.length() && Character.isDigit(s.charAt(j)))
				j ++;
			if(j == i)
				break;

			final int value;
			try{
				value = Integer.parseInt(s.substring(i, j));
			}
			catch(final NumberFormatException ignored){
				return null;
			}
			if(j >= s.length())
				break;
			final char unit = s.charAt(j);
			i = j + 1;
			final String label = switch(unit){
				case 'Y' -> labels.marginYears(value);
				case 'M' -> labels.marginMonths(value);
				case 'W' -> labels.marginWeeks(value);
				case 'D' -> labels.marginDays(value);
				default -> null;
			};
			if(label != null) parts.add(label);
		}
		if(parts.isEmpty())
			return null;
		return String.format(labels.dates().dateMargin(), String.join(", ", parts));
	}


	/* ======================================================================
	 *                          Numeric readers
	 * ====================================================================== */

	private static Integer readFullDate(final FLEFRecord event, final String base){
		final String value = FLEFRecordHelper.getChildValue(event, FLEFRecordHelper.composePath(base, DateReader.TAG_VALUE_FULL_DATE));
		if(StringUtils.isEmpty(value))
			return null;
		final String calendar = FLEFRecordHelper.getChildValue(event, FLEFRecordHelper.composePath(base, DateReader.TAG_CALENDAR));
		return parseYear(calendar, value);
	}

	private static Integer readDecade(final FLEFRecord event, final String base){
		final String v = FLEFRecordHelper.getChildValue(event, FLEFRecordHelper.composePath(base, DateReader.TAG_VALUE_DECADE));
		if(StringUtils.isEmpty(v))
			return null;
		try{
			return Integer.parseInt(v.trim());
		}
		catch(final NumberFormatException ignored){
			return null;
		}
	}

	private static Integer readCentury(final FLEFRecord event, final String base){
		final String v = FLEFRecordHelper.getChildValue(event, FLEFRecordHelper.composePath(base, DateReader.TAG_VALUE_CENTURY_ORDINAL));
		if(StringUtils.isEmpty(v))
			return null;
		try{
			final int ordinal = Integer.parseInt(v.trim());
			//(there is no century 0: the one before the 1st is the 1st BC, and it is not told apart here)
			return (ordinal > 0? (ordinal - 1) * 100 + 50: null);
		}
		catch(final NumberFormatException ignored){
			return null;
		}
	}

	private static Integer parseYear(final String calendarCode, final String rawDate){
		if(StringUtils.isEmpty(rawDate))
			return null;
		try{
			final CalendarType calendarType = (calendarCode != null? CalendarType.valueOf(normalizeCalendar(calendarCode).toUpperCase(Locale.ROOT)): CalendarType.GREGORIAN);
			final long dateJdn = calendarType.parseToJdn(rawDate);
			final LocalDate prolepticDate = CalendarType.jdnToProlepticGregorianLocalDate(dateJdn);
			return prolepticDate.getYear();
		}
		catch(final RuntimeException e){
			//a date that cannot be converted has no year
			LOGGER.debug("The date {} cannot be converted: {}", rawDate, e.toString());
		}
		return null;
	}

	private static LocalDate parseExactDate(final String calendarCode, final String rawDate){
		if(StringUtils.isEmpty(rawDate))
			return null;
		try{
			final CalendarType calendarType = (calendarCode != null? CalendarType.valueOf(normalizeCalendar(calendarCode).toUpperCase(Locale.ROOT)): CalendarType.GREGORIAN);
			final CalendarMetadata metadata = calendarType.getMetadata(rawDate);
			if(!metadata.isComplete())
				return null;

			final long dateJdn = calendarType.parseToJdn(rawDate);
			final LocalDate prolepticDate = CalendarType.jdnToProlepticGregorianLocalDate(dateJdn);
			return prolepticDate;
		}
		catch(final RuntimeException e){
			LOGGER.debug("The date {} cannot be converted: {}", rawDate, e.toString());
			return null;
		}
	}

	private static String normalizeCalendar(final String calendarCode){
		if(StringUtils.isEmpty(calendarCode))
			return DEFAULT_CALENDAR;
		String c = calendarCode.trim();
		if(c.startsWith("@#") && c.endsWith("@"))
			c = c.substring(2, c.length() - 1);
		else if(c.startsWith("@#"))
			c = c.substring(2);
		return c.toLowerCase(Locale.ROOT);
	}

}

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
package io.github.mtrevisan.familylegacy.search.strategies;

import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredAssertion;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.search.SearchMatcher;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import io.github.mtrevisan.familylegacy.search.TextSearchHelper;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


public class SearchHelper{

	private SearchHelper(){}


	public static String joinNonNull(final String delimiter, final String first, final String second){
		if(first != null && second != null)
			return first + delimiter + second;
		return (first != null? first: second);
	}


	static void precomputeLifeBounds(final Map<String, Integer> birthYears, final Map<String, Integer> deathYears,
			final FLEFModel model){
		birthYears.clear();
		deathYears.clear();

		final Map<String, List<FLEFRecord>> births = new HashMap<>();
		final Map<String, List<FLEFRecord>> deaths = new HashMap<>();
		final List<FLEFRecord> participations = model.getRecordsByType(EventParticipationReader.TYPE);
		for(final FLEFRecord participation : participations){
			final String participantId = participation.extractReferencedId(EventParticipationReader.TAG_PARTICIPANT, IndividualReader.TYPE);
			if(participantId == null)
				continue;

			//only the one the event is about is born or dies in it: not a mother, an informant, a witness
			if(!EventParticipationReader.isPrincipalRole(FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE)))
				continue;

			final String eventId = FLEFRecordHelper.getChildValue(participation, EventReader.TYPE);
			if(eventId == null)
				continue;

			final FLEFRecord event = model.getRecordById(eventId);
			if(event == null)
				continue;

			final String type = EventReader.extractType(event);
			if(type == null)
				continue;

			if(EventReader.isTypeBirth(type))
				births.computeIfAbsent(participantId, k -> new ArrayList<>(1))
					.add(event);
			else if(EventReader.isTypeDeath(type))
				deaths.computeIfAbsent(participantId, k -> new ArrayList<>(1))
					.add(event);
		}

		//"the" birth and "the" death are the preferred ones (the protocol rules)
		for(final Map.Entry<String, List<FLEFRecord>> entry : births.entrySet()){
			final FLEFRecord event = PreferredAssertion.select(entry.getValue(), model);
			final FLEFRecord dateRecord = (event != null? FLEFRecordHelper.findChild(event, EventReader.TAG_DATE): null);
			if(dateRecord != null){
				final Integer[] range = SearchHelper.extractYearRangeFromDateStructure(dateRecord);
				if(range != null && range[0] != Integer.MIN_VALUE)
					birthYears.put(entry.getKey(), range[0]);
			}
		}
		for(final Map.Entry<String, List<FLEFRecord>> entry : deaths.entrySet()){
			final FLEFRecord event = PreferredAssertion.select(entry.getValue(), model);
			final FLEFRecord dateRecord = (event != null? FLEFRecordHelper.findChild(event, EventReader.TAG_DATE): null);
			if(dateRecord != null){
				final Integer[] range = SearchHelper.extractYearRangeFromDateStructure(dateRecord);
				if(range != null && range[1] != Integer.MAX_VALUE)
					deathYears.put(entry.getKey(), range[1]);
			}
		}
	}


	/**
	 * Text match for a filter field, using the same admission mode as the
	 * main query. Delegates to {@link io.github.mtrevisan.familylegacy.search.SearchMatcher}, which owns the
	 * scoring and the per-mode admission rules.
	 * <p>
	 * A blank query always passes, so an empty filter field does not
	 * exclude the record.
	 *
	 * @param target the text to search in; may be {@code null}
	 * @param query  the query typed in the filter field; may be {@code null} or blank
	 * @return {@code true} when the target admits the query
	 */
	public static boolean matches(final String target, final String query, final Set<SearchMode> modes){
		if(StringUtils.isBlank(query))
			return true;

		return SearchMatcher.score(query, target, modes)
			.passes();
	}

	public static boolean matches(final String target, final String query, final Set<SearchMode> modes,
			final double fuzzyThreshold){
		if(StringUtils.isEmpty(target) || StringUtils.isEmpty(query))
			return true;

		return TextSearchHelper.matchesText(target, query, modes, fuzzyThreshold);
	}

	public static boolean matchesPlaceName(final FLEFRecord place, final String name, final Set<SearchMode> modes,
			final double fuzzyThreshold){
		if(StringUtils.isEmpty(name))
			return true;

		final List<String> names = PlaceReader.extractNames(place);
		boolean matched = false;
		for(final String nameValue : names)
			if(TextSearchHelper.matchesText(nameValue, name, modes, fuzzyThreshold)){
				matched = true;

				break;
			}
		return matched;
	}

	/** @return whether at least one of the names admits the query (a blank query always does) */
	public static boolean matchesAnyName(final List<String> names, final String query, final Set<SearchMode> modes,
			final double fuzzyThreshold){
		if(StringUtils.isEmpty(query))
			return true;

		for(final String candidate : names)
			if(TextSearchHelper.matchesText(candidate, query, modes, fuzzyThreshold))
				return true;
		return false;
	}

	public static boolean matchesDate(final FLEFRecord event, final String date, final String calendar){
		if(StringUtils.isEmpty(date))
			return true;

		final Integer year = SearchHelper.extractYear(date, calendar);
		if(year == null)
			return false;

		//the year (not a JDN) must be inside the years the event may stand for
		final FLEFRecord dateRecord = FLEFRecordHelper.findChild(event, EventReader.TAG_DATE);
		return SearchHelper.isDateInRange(dateRecord, null, null, year, year);
	}

	/**
	 * Matches the text against the complete name of the place of the event ("Borgo, Treviso, Veneto"), so that an event can be
	 * found by the name of any of the places that contain its place. An event with no place does not match.
	 */
	public static boolean matchesEventPlace(final FLEFRecord event, final String targetPlace, final FLEFModel model,
			final Set<SearchMode> modes, final double fuzzyThreshold){
		if(StringUtils.isEmpty(targetPlace))
			return true;

		final String place = EventSummary.placeName(event, model);
		return (place != null && TextSearchHelper.matchesText(place, targetPlace, modes, fuzzyThreshold));
	}

	public static boolean matchesPlace(final FLEFRecord event, final String targetPlace, final FLEFModel model,
			final Set<SearchMode> modes, final double fuzzyThreshold){
		if(StringUtils.isEmpty(targetPlace))
			return true;

		final FLEFRecord placeCitation = FLEFRecordHelper.findChild(event, PlaceReader.TYPE);
		if(placeCitation == null || placeCitation.getTheOnlyChild() == null)
			return true;

		final String placeId = placeCitation.getTheOnlyChild().getValue();
		final FLEFRecord placeRecord = model.getRecordById(placeId);
		final String place = RecordDisplay.describe(placeRecord, model);
		return TextSearchHelper.matchesText(place, targetPlace, modes, fuzzyThreshold);
	}

	static boolean isDateInRange(final FLEFRecord dateRecord, final Integer birthYear, final Integer deathYear,
			final Integer fromYear, final Integer toYear){
		if(dateRecord == null)
			return false;

		// Extract lower and upper year boundaries of the event date structure
		final Integer[] eventYearRange = extractYearRangeFromDateStructure(dateRecord);
		if(eventYearRange == null)
			return false;

		int eventMinYear = eventYearRange[0];
		int eventMaxYear = eventYearRange[1];
		// Clamp unbounded lower limit to birth year
		if(eventMinYear == Integer.MIN_VALUE && birthYear != null)
			eventMinYear = birthYear;
		// Clamp unbounded upper limit to death year
		if(eventMaxYear == Integer.MAX_VALUE && deathYear != null)
			eventMaxYear = deathYear;

		// Evaluate dateFrom filter boundary
		if(fromYear != null && (eventMaxYear == Integer.MAX_VALUE || eventMaxYear < fromYear))
			return false;

		// Evaluate dateTo filter boundary
		if(toYear != null && (eventMinYear == Integer.MIN_VALUE || eventMinYear > toYear))
			return false;

		return true;
	}

	/**
	 * Extracts [minYear, maxYear] from a DateStructure record protocol.
	 * Returns null if no valid year boundary could be determined.
	 */
	public static Integer[] extractYearRangeFromDateStructure(final FLEFRecord dateRecord){
		//the days the date can be, whatever the calendar it was written in, as years of the proleptic Gregorian calendar (the one of the filter)
		final TemporalSpan span = DateNormalizer.tryNormalize(dateRecord);
		if(span != null){
			final int min = (span.isOpenStarted()? Integer.MIN_VALUE: gregorianYear(span.minJdn()));
			final int max = (span.isOpenEnded()? Integer.MAX_VALUE: gregorianYear(span.maxJdn()));
			return (min != Integer.MIN_VALUE || max != Integer.MAX_VALUE? new Integer[]{min, max}: null);
		}

		final FLEFRecord valueRecord = FLEFRecordHelper.findChild(dateRecord, DateReader.TAG_VALUE);
		final FLEFRecord target = (valueRecord != null? valueRecord: dateRecord);

		// 1. SingleDate point
		final FLEFRecord pointRecord = FLEFRecordHelper.findChild(target, DateReader.TAG_POINT);
		if(pointRecord != null)
			return extractYearRangeFromSingleDate(pointRecord);

		// 2. BoundedDate (not_before / not_after)
		final FLEFRecord boundedRecord = FLEFRecordHelper.findChild(target, DateReader.TAG_BOUNDED);
		if(boundedRecord != null){
			final FLEFRecord notBefore = FLEFRecordHelper.findChild(boundedRecord, DateReader.TAG_NOT_BEFORE);
			final FLEFRecord notAfter = FLEFRecordHelper.findChild(boundedRecord, DateReader.TAG_NOT_AFTER);
			return extractYearRangeFromBoundPair(notBefore, notAfter);
		}

		// 3. SpanningDate (from / to)
		final FLEFRecord spanningRecord = FLEFRecordHelper.findChild(target, DateReader.TAG_SPANNING);
		if(spanningRecord != null){
			final FLEFRecord fromRecord = FLEFRecordHelper.findChild(spanningRecord, DateReader.TAG_FROM);
			final FLEFRecord toRecord = FLEFRecordHelper.findChild(spanningRecord, DateReader.TAG_TO);
			return extractYearRangeFromBoundPair(fromRecord, toRecord);
		}

		// Direct SingleDate fallback
		return extractYearRangeFromSingleDate(target);
	}

	private static Integer[] extractYearRangeFromBoundPair(final FLEFRecord lowerRecord, final FLEFRecord upperRecord){
		final Integer[] minRange = (lowerRecord != null? extractYearRangeFromSingleDate(lowerRecord): null);
		final Integer[] maxRange = (upperRecord != null? extractYearRangeFromSingleDate(upperRecord): null);

		final int min = (minRange != null? minRange[0]: Integer.MIN_VALUE);
		final int max = (maxRange != null? maxRange[1]: Integer.MAX_VALUE);

		return (min != Integer.MIN_VALUE || max != Integer.MAX_VALUE? new Integer[]{min, max}: null);
	}

	/**
	 * Extracts [minYear, maxYear] from a SingleDate struct (reading calendar from root struct
	 * and variants from the nested value container).
	 */
	private static Integer[] extractYearRangeFromSingleDate(final FLEFRecord singleDateRecord){
		if(singleDateRecord == null)
			return null;

		final String calendar = FLEFRecordHelper.getChildValue(singleDateRecord, DateReader.TAG_CALENDAR);
		final FLEFRecord valueContainer = FLEFRecordHelper.findChild(singleDateRecord, DateReader.TAG_VALUE);
		final FLEFRecord targetValue = (valueContainer != null? valueContainer: singleDateRecord);

		// Variant A: full_date
		final FLEFRecord fullDateRecord = FLEFRecordHelper.findChild(targetValue, DateReader.TAG_FULL_DATE);
		if(fullDateRecord != null){
			final String date = fullDateRecord.getValue();
			final Integer year = extractYear(date, calendar);
			return (year != null? new Integer[]{year, year}: null);
		}

		// Variant B: decade
		final FLEFRecord decadeRecord = FLEFRecordHelper.findChild(targetValue, DateReader.TAG_DECADE);
		if(decadeRecord != null){
			final String startYearStr = decadeRecord.getValue();
			if(StringUtils.isNumeric(startYearStr)){
				final int startYear = Integer.parseInt(startYearStr);
				return new Integer[]{startYear, startYear + 9};
			}
		}

		// Variant C: century
		final FLEFRecord centuryRecord = FLEFRecordHelper.findChild(targetValue, DateReader.TAG_CENTURY);
		if(centuryRecord != null){
			final String ordinalStr = FLEFRecordHelper.getChildValue(centuryRecord, DateReader.TAG_ORDINAL);
			if(StringUtils.isNumeric(ordinalStr)){
				final int ordinal = Integer.parseInt(ordinalStr);
				final int startYear = (ordinal - 1) * 100 + 1;
				final int endYear = ordinal * 100;
				final String part = FLEFRecordHelper.getChildValue(centuryRecord, DateReader.TAG_PART);

				return calculateCenturyPartRange(startYear, endYear, part);
			}
		}

		return null;
	}

	/**
	 * Resolves century subdivisions (CenturyPart enum) into specific year boundaries.
	 */
	private static Integer[] calculateCenturyPartRange(final int startYear, final int endYear, final String part){
		if(StringUtils.isEmpty(part))
			return new Integer[]{startYear, endYear};

		return switch(part.toLowerCase(Locale.ROOT)){
			case DateReader.ENUM_PART_FIRST_QUARTER -> new Integer[]{startYear, startYear + 24};
			case DateReader.ENUM_PART_SECOND_QUARTER -> new Integer[]{startYear + 25, startYear + 49};
			case DateReader.ENUM_PART_THIRD_QUARTER -> new Integer[]{startYear + 50, startYear + 74};
			case DateReader.ENUM_PART_FOURTH_QUARTER -> new Integer[]{startYear + 75, endYear};
			case DateReader.ENUM_PART_FIRST_HALF -> new Integer[]{startYear, startYear + 49};
			case DateReader.ENUM_PART_SECOND_HALF -> new Integer[]{startYear + 50, endYear};
			case DateReader.ENUM_PART_EARLY -> new Integer[]{startYear, startYear + 32};
			case DateReader.ENUM_PART_MID -> new Integer[]{startYear + 33, startYear + 66};
			case DateReader.ENUM_PART_LATE -> new Integer[]{startYear + 67, endYear};
			default -> new Integer[]{startYear, endYear};
		};
	}

	private static int gregorianYear(final long jdn){
		return CalendarType.jdnToProlepticGregorianLocalDate(jdn).getYear();
	}

	public static Integer extractYear(final String dateStr, final String calendarStr){
		if(StringUtils.isEmpty(dateStr))
			return null;

		try{
			//an empty or unknown calendar is the same as none
			final CalendarType calendarType = (StringUtils.isNotBlank(calendarStr)
				? CalendarType.valueOf(calendarStr.strip().toUpperCase(Locale.ROOT))
				: CalendarType.GREGORIAN);
			final long dateJdn = calendarType.parseToJdn(dateStr);
			final LocalDate prolepticDate = CalendarType.jdnToProlepticGregorianLocalDate(dateJdn);
			return prolepticDate.getYear();
		}
		catch(final IllegalArgumentException ignored){
			return null;
		}
	}

}

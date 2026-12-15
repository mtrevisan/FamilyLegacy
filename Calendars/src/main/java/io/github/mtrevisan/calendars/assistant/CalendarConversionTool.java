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
package io.github.mtrevisan.calendars.assistant;

import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.calendars.chinese.ChineseCalendarAstronomicalEngine;
import io.github.mtrevisan.calendars.gregorian.CalendarReform;
import io.github.mtrevisan.calendars.islamic.IslamicCalendarAstronomicalEngine;
import io.github.mtrevisan.calendars.islamic.IslamicCalendarParser;

import java.time.Month;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;


/** Converts a date of any supported calendar into the Julian and the Gregorian ones. */
public final class CalendarConversionTool{

	/** The calendars whose year starts on a day other than 1 January. */
	private static final Set<CalendarType> YEAR_START_STYLES = Set.of(CalendarType.VENETAN, CalendarType.FLORENTINE,
		CalendarType.PISAN, CalendarType.NATIVITY, CalendarType.BYZANTINE_STYLE, CalendarType.EASTER_STYLE);


	private CalendarConversionTool(){}


	/**
	 * Converts a date.
	 *
	 * @param calendarCode the code of the calendar of the date
	 * @param rawDate      the date, in the notation of the calendar
	 * @return the candidates, the calendar most likely in force at the date first
	 * @throws IllegalArgumentException if the date cannot be parsed
	 */
	public static List<DateSuggestion> convert(final String calendarCode, final String rawDate){
		final CalendarType type = CalendarType.fromCode(calendarCode);
		return convert(type, rawDate, type.parseToJdn(rawDate));
	}

	private static List<DateSuggestion> convert(final CalendarType type, final String rawDate, final long jdn){
		final String calendarCode = type.getCode();
		final Message.Calendar calendar = Message.calendar(type.getCode());

		final List<Message> steps = new ArrayList<>();
		steps.add(Message.of("date_assistant.step.read", rawDate, calendar, jdn));
		final List<Message> assumptions = new ArrayList<>();
		if(YEAR_START_STYLES.contains(type))
			assumptions.add(Message.of("date_assistant.assumption.year_start_style", calendar));
		final int islamicYear = approximateIslamicYear(calendarCode, rawDate);
		if(islamicYear != 0)
			assumptions.add(Message.of("date_assistant.assumption.islamic_approximate", islamicYear));
		if(type == CalendarType.CHINESE && ChineseCalendarAstronomicalEngine.isApproximate(jdn))
			assumptions.add(Message.of("date_assistant.assumption.chinese_pre_shixian"));
		return fromJdn(jdn, Message.of("date_assistant.meaning.date", calendar, rawDate), assumptions, steps);
	}

	/**
	 * @param calendarCode	the code of the calendar of the date
	 * @param rawDate	the date, in the notation of the calendar
	 * @return	the Islamic year of the date if it is outside the official Umm al-Qura table (1300-1600 AH, where the months are
	 * 	computed and can be a day or two off), 0 if the date is in another calendar, is not readable or is inside the table
	 */
	public static int approximateIslamicYear(final String calendarCode, final String rawDate){
		if(CalendarType.findByCode(calendarCode).orElse(null) != CalendarType.ISLAMIC)
			return 0;

		try{
			final int year = IslamicCalendarParser.parse(rawDate).year();
			return (IslamicCalendarAstronomicalEngine.isApproximate(year)? year: 0);
		}
		catch(final RuntimeException ignored){
			return 0;
		}
	}

	/**
	 * Converts a date, and tells how a source that began the year on 25 March would write it (the old style / new style dual date,
	 * for the days from 1 January to 24 March before the adoption of the Gregorian calendar in Great Britain).
	 *
	 * @param calendarCode the code of the calendar of the date
	 * @param rawDate      the date, in the notation of the calendar
	 * @return the candidates of {@link #convert(String, String)}, then the dual date if there is one (informative: it cannot be applied)
	 * @throws IllegalArgumentException if the date cannot be parsed
	 */
	public static List<DateSuggestion> convertWithDualDating(final String calendarCode, final String rawDate){
		final CalendarType type = CalendarType.fromCode(calendarCode);
		final long jdn = type.parseToJdn(rawDate);
		final List<DateSuggestion> result = new ArrayList<>(convert(type, rawDate, jdn));
		final DateSuggestion dual = dualDate(jdn);
		if(dual != null)
			result.add(dual);
		return result;
	}

	/**
	 * The Julian and Gregorian dates of a day.
	 *
	 * @param jdn         the Julian Day Number
	 * @param meaning     the interpreted meaning to show
	 * @param assumptions the assumptions made so far
	 * @param steps       the steps done so far
	 * @return the candidates, the calendar in force in Rome at the date first
	 */
	static List<DateSuggestion> fromJdn(final long jdn, final Message meaning, final List<Message> assumptions,
			final List<Message> steps){
		final boolean julianFirst = CivilDates.JULIAN.equals(CivilDates.calendarInForce(jdn, CalendarReform.ROME));

		final DateSuggestion julian = candidate(Message.of("date_assistant.title.julian"), jdn, meaning, assumptions, steps, CivilDates.JULIAN,
			(julianFirst? null: Message.of("date_assistant.note.julian_obsolete")));
		final DateSuggestion gregorian = candidate(Message.of("date_assistant.title.gregorian"), jdn, meaning, assumptions, steps,
			CivilDates.GREGORIAN, Message.of(julianFirst? "date_assistant.note.gregorian_proleptic": "date_assistant.note.gregorian_adoption"));
		return (julianFirst? List.of(julian, gregorian): List.of(gregorian, julian));
	}

	/** The first Julian year written with a double year: the Gregorian reform of 1582 made the difference of the usages visible. */
	private static final int FIRST_DUAL_DATING_YEAR = 1583;

	/**
	 * The old style / new style writing of a day from 1 January to 24 March, before the year started on 1 January everywhere:
	 * where the year began on 25 March, a source gives the previous year.
	 *
	 * @return the suggestion, or {@code null} if the day is not in that period
	 */
	private static DateSuggestion dualDate(final long jdn){
		if(jdn >= CalendarReform.BRITAIN.firstGregorianJdn())
			return null;

		final int[] fields = CivilDates.julianFields(jdn);
		final boolean beforeLadyDay = (fields[1] < 3 || (fields[1] == 3 && fields[2] < 25));
		//the double year is a writing of the period when the countries differed on the start of the year, after the first reforms
		if(fields[0] < FIRST_DUAL_DATING_YEAR || !beforeLadyDay)
			return null;

		final String year = (fields[0] - 1) + "/" + String.format(Locale.ROOT, "%02d",Math.floorMod(fields[0], 100));
		final Message written = Message.of("date_assistant.title.dual_dating", fields[2], Month.of(fields[1]), year);
		return new DateSuggestion(written, Message.of("date_assistant.meaning.dual_dating", fields[2], Month.of(fields[1]),
			fields[0] - 1, fields[0]), List.of(Message.of("date_assistant.assumption.dual_dating")), CivilDates.JULIAN,
			List.of(Message.of("date_assistant.step.dual_dating", jdn, fields[0] - 1, fields[0])), null);
	}

	private static DateSuggestion candidate(final Message title, final long jdn, final Message meaning,
			final List<Message> assumptions, final List<Message> steps, final String calendarCode, final Message note){
		final String date = CivilDates.format(jdn, calendarCode);

		final List<Message> allAssumptions = new ArrayList<>(assumptions);
		if(note != null)
			allAssumptions.add(note);
		final List<Message> allSteps = new ArrayList<>(steps);
		allSteps.add(Message.of("date_assistant.step.written", jdn, Message.calendar(calendarCode), date, CivilDates.dayOfWeek(jdn)));
		return new DateSuggestion(title, meaning, allAssumptions, calendarCode, allSteps, date);
	}

}

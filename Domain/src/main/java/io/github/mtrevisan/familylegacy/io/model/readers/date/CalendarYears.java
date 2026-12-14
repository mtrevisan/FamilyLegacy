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
import org.apache.commons.lang3.StringUtils;

import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * The year, and the anniversaries, of a date in <em>its own</em> calendar. A Julian Day Number alone does not tell them (the Julian day of
 * 25 December 1599 is the Gregorian 4 January 1600; the Persian year 1378 begins in the Gregorian 1999), and the calendars have no
 * conversion from the JDN back to their fields, only from their text to the JDN: the year is found in the text itself, as the number that
 * moves the date by one year when it is changed by one.
 */
public final class CalendarYears{

	private static final Pattern NUMBER = Pattern.compile("\\d{1,9}");
	/** The least and the most days that a year of any calendar (a lunar one, a leap one) has, with some margin for the doubtful ones. */
	private static final long MIN_YEAR_DAYS = 280;
	private static final long MAX_YEAR_DAYS = 430;
	private static final double AVERAGE_YEAR_DAYS = 365.2425;
	/** The most days that a month of any calendar has (the Mayan one has none: the months are 20 days, and the year of Haab has 5 more). */
	private static final int MAX_MONTH_DAYS = 31;


	private CalendarYears(){}


	/**
	 * @param calendar	The code of the calendar of the date.
	 * @param raw	The date as it is written in the notation of the calendar.
	 * @param jdn	The Julian Day Number of the date.
	 * @return	The year of the date in its calendar, {@code null} if it cannot be told (a calendar without a parser, a notation without a
	 * 	number that is the year): whoever shows it must then show the text as it is, not a year of another calendar.
	 */
	public static Integer yearOf(final String calendar, final String raw, final long jdn){
		final int[] run = yearRun(calendar, raw, jdn);
		return (run != null? run[2]: null);
	}

	/**
	 * @param calendar	The code of the calendar of the date.
	 * @param raw	The year as it is written in the notation of the calendar.
	 * @param jdn	The Julian Day Number of the first day of the year.
	 * @return	The last day of the year, the day before the next one starts; {@code null} if the year of the date cannot be told.
	 */
	public static Long yearEnd(final String calendar, final String raw, final long jdn){
		final Long next = anniversary(calendar, raw, jdn, 1);
		return (next != null? next - 1: null);
	}

	/**
	 * The last day of the month of a date written with the month and the year only: the largest day number that the calendar accepts for
	 * that month (a day beyond the end of the month is rejected), found by writing the day before the month ({@code 30 Adar 5784}) or after
	 * it ({@code 1850-03-30}).
	 *
	 * @param calendar	The code of the calendar of the date.
	 * @param raw	The month as it is written (month and year, no day).
	 * @param jdn	The Julian Day Number of the first day of the month.
	 * @return	The last day of the month, {@code null} if the notation of the calendar takes the day in neither place.
	 */
	public static Long monthEnd(final String calendar, final String raw, final long jdn){
		final CalendarType type = CalendarType.findByCode(calendar != null? calendar: CalendarType.GREGORIAN.getCode())
			.orElse(null);
		if(type == null || raw == null)
			return null;

		final String text = raw.strip();
		for(final boolean dayFirst : new boolean[]{true, false}){
			if(dayOf(type, text, 1, dayFirst) != jdn)
				continue;

			long last = jdn;
			for(int day = 2; day <= MAX_MONTH_DAYS; day ++){
				if(dayOf(type, text, day, dayFirst) != jdn + day - 1)
					break;
				last = jdn + day - 1;
			}
			return last;
		}
		return null;
	}

	/** @return	The Julian Day Number of the day of the month, {@code Long.MIN_VALUE} if the calendar does not read it. */
	private static long dayOf(final CalendarType type, final String month, final int day, final boolean dayFirst){
		try{
			return type.parseToJdn(dayFirst
				? day + StringUtils.SPACE + month
				: month + "-" + StringUtils.leftPad(Integer.toString(day), 2, '0'));
		}
		catch(final RuntimeException ignored){
			return Long.MIN_VALUE;
		}
	}

	/**
	 * The date of the day that is {@code years} years after, in the calendar of the date (the same day of the same month; a day that the
	 * month does not have, like the 29th of February in a year that is not a leap one, is the last one the month has).
	 *
	 * @return	The Julian Day Number, {@code null} if the year of the date cannot be told.
	 */
	public static Long anniversary(final String calendar, final String raw, final long jdn, final int years){
		if(years == 0)
			return jdn;

		final int[] run = yearRun(calendar, raw, jdn);
		return (run != null? shifted(calendar, raw, run, years): null);
	}

	/**
	 * @param date	The date of birth (a full date, a month or a year: the first day it can be).
	 * @param atMin	The first day of the moment the age is asked at.
	 * @param atMax	The last day of the moment (the same as the first one, if it is exact).
	 * @return	The years completed at the moment, the least (born the last day it can be, asked the first day) and the most (born the first,
	 * 	asked the last); the first is not under 0, and {@code null} if the moment is before any day of the birth.
	 */
	public static int[] age(final NormalizedDate date, final long atMin, final long atMax){
		final long birthFirst = date.jdn();
		final long birthLast = date.lastJdn();
		if(atMax < birthFirst)
			return null;

		final int[] run = (date.rawText() != null? yearRun(date.calendar(), date.rawText(), birthFirst): null);
		final int most = completed(date, run, birthFirst, 0L, false, atMax);
		//the last day the birth can be: the day of the year before the next year starts, for a year; a span of days shifted for the others
		final long span = birthLast - birthFirst;
		final int least = (atMin < birthFirst? 0: Math.max(0, completed(date, run, birthFirst, span, true, atMin)));
		return new int[]{Math.min(least, most), most};
	}

	/** @return	The completed years at {@code at}, of a birth the first day of which is {@code birth} and that goes on for {@code span} days. */
	private static int completed(final NormalizedDate date, final int[] run, final long birth, final long span, final boolean last,
			final long at){
		if(run == null || date.rawText() == null){
			//no way to know the fields of its calendar: the anniversaries are the Gregorian ones
			return (int)ChronoUnit.YEARS.between(CalendarType.jdnToProlepticGregorianLocalDate(birth + span),
				CalendarType.jdnToProlepticGregorianLocalDate(at));
		}

		int years = (int)Math.max(0, Math.floor((at - birth - span) / AVERAGE_YEAR_DAYS));
		while(end(date, run, birth, span, last, years + 1) <= at)
			years ++;
		while(years > 0 && end(date, run, birth, span, last, years) > at)
			years --;
		return years;
	}

	/** @return	The last day of the birth, {@code years} years later (when the anniversaries are all over). */
	private static long end(final NormalizedDate date, final int[] run, final long birth, final long span, final boolean last,
			final int years){
		final Long first = (years == 0? Long.valueOf(birth): shifted(date.calendar(), date.rawText(), run, years));
		if(first == null)
			return Long.MAX_VALUE;
		if(!last)
			return first;
		if(date.precision() == DatePrecision.YEAR){
			//a year goes to the day before the next one starts
			final Long next = shifted(date.calendar(), date.rawText(), run, years + 1);
			return (next != null? next - 1: first + span);
		}
		return first + span;
	}

	private static Long shifted(final String calendar, final String raw, final int[] run, final int years){
		final CalendarType type = CalendarType.findByCode(calendar)
			.orElse(null);
		if(type == null)
			return null;

		final String text = withYear(raw, run, run[2] + years);
		try{
			return type.parseToJdn(text);
		}
		catch(final RuntimeException ignored){
			//the day is not in that year (the 29th of February, the sixth day of the intercalary month): the last day the month has
			final Matcher matcher = NUMBER.matcher(raw);
			while(matcher.find()){
				if(matcher.start() == run[0])
					continue;

				final int value = Integer.parseInt(matcher.group());
				for(int day = value - 1; day > 0 && day >= value - 3; day --)
					try{
						//(the day keeps its width, so that the place of the year does not move)
						return type.parseToJdn(withYear(replace(raw, matcher.start(), matcher.end(), pad(day, matcher.end() - matcher.start())),
							run, run[2] + years));
					}
					catch(final RuntimeException ignoredAgain){
						//a day before
					}
			}
			return null;
		}
	}

	/** @return	{start, end, value} of the number of the text that is the year, {@code null} if there is none. */
	private static int[] yearRun(final String calendar, final String raw, final long jdn){
		if(StringUtils.isBlank(raw))
			return null;

		final CalendarType type = CalendarType.findByCode(calendar)
			.orElse(null);
		if(type == null)
			return null;

		int[] best = null;
		double bestDistance = Double.MAX_VALUE;
		final Matcher matcher = NUMBER.matcher(raw);
		while(matcher.find()){
			final int[] candidate = {matcher.start(), matcher.end(), Integer.parseInt(matcher.group())};
			try{
				final long next = type.parseToJdn(withYear(raw, candidate, candidate[2] + 1));
				final long distance = next - jdn;
				if(distance >= MIN_YEAR_DAYS && distance <= MAX_YEAR_DAYS && Math.abs(distance - AVERAGE_YEAR_DAYS) < bestDistance){
					bestDistance = Math.abs(distance - AVERAGE_YEAR_DAYS);
					best = candidate;
				}
			}
			catch(final RuntimeException ignored){
				//not the year: the date of the number that is next is not a date
			}
		}
		return best;
	}

	private static String withYear(final String raw, final int[] run, final int year){
		return replace(raw, run[0], run[1], pad(year, run[1] - run[0]));
	}

	private static String replace(final String raw, final int start, final int end, final String value){
		return raw.substring(0, start) + value + raw.substring(end);
	}

	/** @return	The number with as many digits as the one it takes the place of had (a "0044" stays four digits). */
	private static String pad(final int value, final int width){
		return StringUtils.leftPad(Integer.toString(value), width, '0');
	}

}

package io.github.mtrevisan.calendars;

import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;


/**
 * The beginning of the Tamil and Malayalam solar months against the official Rashtriya Panchang (Positional Astronomy Centre, India
 * Meteorological Department, Kolkata, https://packolkata.imd.gov.in/rashtriya-panchang-english.php): the table "Beginning of months
 * of different Regional Calendars" of the English editions for 1945 SE (2023-24), 1946 SE (2024-25), and 1948 SE (2026-27), read on
 * 2026-12-14. The edition for 1947 SE (2025-26) has no such table in the text. Each row: year, month, Gregorian year, month, day.
 * <p>
 * The 36 Tamil months agree. Of the 36 Malayalam ones 33 agree, and 3 are a day off, all with a sankranti late in the day: the
 * Panchang gives Mesha on 14 April 2023 and 13 April 2024, and Simha on 18 August 2023, while the engine applies the rule of the
 * Kerala almanacs (the month starts the next day if the sankranti is after three-fifths of the daytime, see
 * https://keralacalendar.in/how-we-calculate/) and gives 15 April 2023, 14 April 2024 (the Vishu of Wikipedia) and 17 August 2023.
 * The Panchang uses a rule of its own for Kerala; the three are pinned here, not corrected.
 * </p>
 */
class RashtriyaPanchangTest{

	private static final String[] TAMIL_MONTHS = {"Chithirai", "Vaikasi", "Aani", "Aadi", "Aavani", "Purattasi", "Aippasi", "Karthigai",
		"Margazhi", "Thai", "Maasi", "Panguni"};
	private static final String[] MALAYALAM_MONTHS = {"Chingam", "Kanni", "Thulam", "Vrischikam", "Dhanu", "Makaram", "Kumbham", "Meenam",
		"Medam", "Edavam", "Mithunam", "Karkidakam"};

	private static final List<String> MALAYALAM_KNOWN_DIFFERENCES = List.of("Medam 1198: 1 day(s)", "Chingam 1199: -1 day(s)",
		"Medam 1199: 1 day(s)");

	private static final int[][] TAMIL = {
		{1945, 1, 2023, 4, 14},
			{1945, 2, 2023, 5, 15},
			{1945, 3, 2023, 6, 15},
			{1945, 4, 2023, 7, 17},
			{1945, 5, 2023, 8, 17},
			{1945, 6, 2023, 9, 17},
			{1945, 7, 2023, 10, 18},
			{1945, 8, 2023, 11, 17},
			{1945, 9, 2023, 12, 16},
			{1945, 10, 2024, 1, 15},
			{1945, 11, 2024, 2, 13},
			{1945, 12, 2024, 3, 14},
			{1946, 1, 2024, 4, 14},
			{1946, 2, 2024, 5, 14},
			{1946, 3, 2024, 6, 15},
			{1946, 4, 2024, 7, 16},
			{1946, 5, 2024, 8, 17},
			{1946, 6, 2024, 9, 17},
			{1946, 7, 2024, 10, 17},
			{1946, 8, 2024, 11, 16},
			{1946, 9, 2024, 12, 16},
			{1946, 10, 2025, 1, 14},
			{1946, 11, 2025, 2, 13},
			{1946, 12, 2025, 3, 15},
			{1948, 1, 2026, 4, 14},
			{1948, 2, 2026, 5, 15},
			{1948, 3, 2026, 6, 15},
			{1948, 4, 2026, 7, 17},
			{1948, 5, 2026, 8, 17},
			{1948, 6, 2026, 9, 17},
			{1948, 7, 2026, 10, 18},
			{1948, 8, 2026, 11, 17},
			{1948, 9, 2026, 12, 16},
			{1948, 10, 2027, 1, 15},
			{1948, 11, 2027, 2, 13},
			{1948, 12, 2027, 3, 15}};
	private static final int[][] MALAYALAM = {
		{1198, 9, 2023, 4, 14},
			{1198, 10, 2023, 5, 15},
			{1198, 11, 2023, 6, 16},
			{1198, 12, 2023, 7, 17},
			{1199, 1, 2023, 8, 18},
			{1199, 2, 2023, 9, 18},
			{1199, 3, 2023, 10, 18},
			{1199, 4, 2023, 11, 17},
			{1199, 5, 2023, 12, 17},
			{1199, 6, 2024, 1, 15},
			{1199, 7, 2024, 2, 14},
			{1199, 8, 2024, 3, 14},
			{1199, 9, 2024, 4, 13},
			{1199, 10, 2024, 5, 15},
			{1199, 11, 2024, 6, 15},
			{1199, 12, 2024, 7, 16},
			{1200, 1, 2024, 8, 17},
			{1200, 2, 2024, 9, 17},
			{1200, 3, 2024, 10, 17},
			{1200, 4, 2024, 11, 16},
			{1200, 5, 2024, 12, 16},
			{1200, 6, 2025, 1, 14},
			{1200, 7, 2025, 2, 13},
			{1200, 8, 2025, 3, 15},
			{1201, 9, 2026, 4, 14},
			{1201, 10, 2026, 5, 15},
			{1201, 11, 2026, 6, 15},
			{1201, 12, 2026, 7, 17},
			{1202, 1, 2026, 8, 17},
			{1202, 2, 2026, 9, 17},
			{1202, 3, 2026, 10, 18},
			{1202, 4, 2026, 11, 17},
			{1202, 5, 2026, 12, 16},
			{1202, 6, 2027, 1, 15},
			{1202, 7, 2027, 2, 13},
			{1202, 8, 2027, 3, 15}};


	@Test
	void tamilMonthsStartWhereThePanchangSaysTheyDo(){
		check(CalendarType.TAMIL, TAMIL_MONTHS, TAMIL, List.of());
	}

	@Test
	void malayalamMonthsStartWhereThePanchangSaysTheyDo(){
		check(CalendarType.MALAYALAM, MALAYALAM_MONTHS, MALAYALAM, MALAYALAM_KNOWN_DIFFERENCES);
	}

	private static void check(final CalendarType type, final String[] names, final int[][] rows,
			final List<String> known){
		final List<String> differences = new ArrayList<>();
		for(final int[] row : rows){
			final long expected = GregorianCalendarStrategy.toJdn(row[2], row[3], row[4]);
			final long actual = type.parseToJdn("1 " + names[row[1] - 1] + " " + row[0]);
			if(actual != expected)
				differences.add(names[row[1] - 1] + " " + row[0] + ": " + (actual - expected) + " day(s)");
		}
		Assertions.assertEquals(known, differences);
	}

}

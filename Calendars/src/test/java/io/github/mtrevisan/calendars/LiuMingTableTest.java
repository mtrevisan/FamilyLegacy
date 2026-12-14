package io.github.mtrevisan.calendars;

import io.github.mtrevisan.calendars.chinese.ChineseCalendarAstronomicalEngine;
import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;
import io.github.mtrevisan.calendars.gregorian.JulianCalendarStrategy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;


/**
 * The month starts of the Ming (Datong) calendar for the lunar years 1369-1644 against the table of Yuk Tung Liu
 * (https://github.com/ytliu0/ChineseCalendar, {@code src/calendarData.js}, GPL-3.0; the file {@code liu-ming-months.txt} is a copy
 * of its rows for those years). The engine computes the new moons with the Shoushi method of the Datong calendar
 * ({@code DatongNewMoon}) and agrees on 3409 of 3413 months, leap months included. The four differences are the conjunctions that Liu
 * could not decide with the imperial calendars (N1370 m2, N1378 m8, N1495 m7, N1497 m10, see {@link ChineseSinicaMingTableTest}):
 * his table has the day of the printed books, the engine the one of his equation D1.
 */
class LiuMingTableTest{

	/** The differences, as "year month engine-table" (in days). */
	private static final List<String> KNOWN_DIFFERENCES = List.of("1370 m2 1", "1378 m8 -1", "1495 m7 1", "1497 m10 -1");


	@Test
	void monthStartsAgreeExceptForTheKnownDifferences() throws IOException{
		final List<String> differences = new ArrayList<>();
		try(final InputStream in = LiuMingTableTest.class.getResourceAsStream("/liu-ming-months.txt")){
			Assertions.assertNotNull(in);
			final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String line;
			while((line = reader.readLine()) != null){
				if(line.isBlank() || line.startsWith("#"))
					continue;

				final String[] fields = line.trim().split(" ");
				final int year = Integer.parseInt(fields[0]);
				final long january1 = (year <= 1582? JulianCalendarStrategy.toJdn(year, 1, 1): GregorianCalendarStrategy.toJdn(year, 1, 1));
				for(int month = 1; month <= 12; month ++){
					final long expected = january1 + Integer.parseInt(fields[month]) - 1;
					final long actual = ChineseCalendarAstronomicalEngine.toJdn(year, month, false, 1);
					if(actual != expected)
						differences.add(year + " m" + month + " " + (actual - expected));
				}
				final int leapMonth = Integer.parseInt(fields[14]);
				if(leapMonth > 0){
					final long expected = january1 + Integer.parseInt(fields[13]) - 1;
					try{
						final long actual = ChineseCalendarAstronomicalEngine.toJdn(year, leapMonth, true, 1);
						if(actual != expected)
							differences.add(year + " leap" + leapMonth + " " + (actual - expected));
					}
					catch(final IllegalArgumentException ignored){
						differences.add(year + " leap" + leapMonth + " missing");
					}
				}
			}
		}

		Assertions.assertEquals(KNOWN_DIFFERENCES, differences);
	}

}

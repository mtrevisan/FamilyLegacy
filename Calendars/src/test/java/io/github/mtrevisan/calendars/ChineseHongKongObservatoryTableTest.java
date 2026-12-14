package io.github.mtrevisan.calendars;

import io.github.mtrevisan.calendars.chinese.ChineseCalendarAstronomicalEngine;
import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;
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
 * The first day of every month of the Chinese calendar from 1901 to 2100 against the Gregorian-Lunar Calendar Conversion Tables of
 * the Hong Kong Observatory (https://www.hko.gov.hk/en/gts/time/calendar/, one file per year, downloaded on 2026-12-14).
 * <p>
 * The resource {@code hko-lunar-months.txt} has a line for each month: the lunar year, the month number, 1 if it is the leap month,
 * and the Gregorian year, month and day of its first day (a leap month is a month of the table with the number of the previous
 * one).
 * </p>
 * <p>
 * 2471 months of 2473 agree. The two that do not are known and explained, and listed in {@link #KNOWN_DIFFERENCES}:
 * </p>
 * <ul>
 *   <li>1906, 4th month: the new moon is at 16:06 UT on 23 April, that is 23:52 in Beijing mean time (116°25′E, used here before 1929)
 *   but 00:06 on 24 April at UTC+8, that the table seems to use also before 1929;</li>
 *   <li>2057, 9th month: the new moon is at 16:00:09 UT, that is 9 seconds after the midnight of UTC+8: the table puts it before,
 *   the uncertainty of ΔT in 2057 is about 5 seconds.</li>
 * </ul>
 */
class ChineseHongKongObservatoryTableTest{

	/** The months that differ from the table, with the difference in days (computed minus table). */
	private static final List<String> KNOWN_DIFFERENCES = List.of("1906 4 0 1906 4 24 -> -1 day(s)",
		"2057 9 0 2057 9 28 -> 1 day(s)");

	@Test
	void everyMonthStartOfTheTableIsReproduced() throws IOException{
		final List<String> differences = new ArrayList<>();
		int months = 0;
		try(final InputStream in = ChineseHongKongObservatoryTableTest.class.getResourceAsStream("/hko-lunar-months.txt")){
			Assertions.assertNotNull(in);
			final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String line;
			while((line = reader.readLine()) != null){
				if(line.isBlank())
					continue;

				final String[] fields = line.trim().split(" ");
				final int year = Integer.parseInt(fields[0]);
				final int month = Integer.parseInt(fields[1]);
				final boolean leap = "1".equals(fields[2]);
				final long expected = GregorianCalendarStrategy.toJdn(Integer.parseInt(fields[3]), Integer.parseInt(fields[4]),
					Integer.parseInt(fields[5]));
				months ++;

				try{
					final long actual = ChineseCalendarAstronomicalEngine.toJdn(year, month, leap, 1);
					if(actual != expected)
						differences.add(line + " -> " + (actual - expected) + " day(s)");
				}
				catch(final IllegalArgumentException e){
					differences.add(line + " -> " + e.getMessage());
				}
			}
		}

		Assertions.assertTrue(months > 2400, "months read: " + months);
		Assertions.assertEquals(KNOWN_DIFFERENCES, differences, differences.size() + " of " + months + " months differ");
	}

}

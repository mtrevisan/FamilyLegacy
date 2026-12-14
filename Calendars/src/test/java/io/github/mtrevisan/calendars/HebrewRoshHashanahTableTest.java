package io.github.mtrevisan.calendars;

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
 * The new year (1 Tishrei) of the Hebrew years 5661 to 5860 (1900 to 2099) against the converter of Hebcal
 * (https://www.hebcal.com/converter, queried on 2026-12-14, one request per year). The new year is where the postponements
 * (molad zaken, GaTaRaD, BeTUTaKPaT, and the Sunday, Wednesday and Friday rule) show, so 200 of them cover each rule many times; the
 * length of every year follows from two consecutive ones.
 * <p>
 * The resource {@code hebcal-rosh-hashanah.txt} has a line for each year: the Hebrew year, and the Gregorian year, month and day.
 * </p>
 */
class HebrewRoshHashanahTableTest{

	@Test
	void everyNewYearOfTheTableIsReproduced() throws IOException{
		final List<String> differences = new ArrayList<>();
		int years = 0;
		try(final InputStream in = HebrewRoshHashanahTableTest.class.getResourceAsStream("/hebcal-rosh-hashanah.txt")){
			Assertions.assertNotNull(in);
			final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String line;
			while((line = reader.readLine()) != null){
				if(line.isBlank())
					continue;

				final String[] fields = line.trim().split(" ");
				final long expected = GregorianCalendarStrategy.toJdn(Integer.parseInt(fields[1]), Integer.parseInt(fields[2]),
					Integer.parseInt(fields[3]));
				final long actual = CalendarType.HEBREW.parseToJdn("1 Tishrei " + fields[0]);
				years ++;
				if(actual != expected)
					differences.add(line + " -> " + (actual - expected) + " day(s)");
			}
		}

		Assertions.assertEquals(200, years);
		Assertions.assertEquals(List.of(), differences);
	}

}

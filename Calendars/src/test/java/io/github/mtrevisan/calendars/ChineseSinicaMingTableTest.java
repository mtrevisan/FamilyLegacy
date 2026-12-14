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
 * Compares the engine with the first day of the months of the Ming dynasty (1488-1572 and 1621-1627) given by the converter of the
 * Academia Sinica (https://sinocal.sinica.edu.tw/, batch conversion, run by hand on 2026-12-14; dates before 15 October 1582 are
 * Julian).
 * <p>
 * The Ming used the Datong calendar. The engine reproduces its leap months with the mean principal terms and its new moons with the
 * Shoushi method ({@code DatongNewMoon}, see {@link ChineseCalendarAstronomicalEngine}). Of the 1104 months 1102 agree; the two that
 * start one day apart, 7 of 1495 and 10 of 1497, are among the 11 conjunctions where the printed books (the table of the Academia
 * Sinica is one of them) and the equation D1 of Y. T. Liu disagree and no imperial calendar survives to decide: the engine gives the
 * D1 date, the table the one of the books.
 */
class ChineseSinicaMingTableTest{

	private static final int MONTHS = 1104;
	/** The months that start one day apart from the table: the conjunctions of the books that the equation D1 contradicts. */
	private static final int ONE_DAY_DIFFERENCES = 2;


	@Test
	void monthStartsAgree() throws IOException{
		int months = 0;
		int oneDay = 0;
		final List<String> larger = new ArrayList<>();
		try(final InputStream in = ChineseSinicaMingTableTest.class.getResourceAsStream("/sinica-ming-months.txt")){
			Assertions.assertNotNull(in);
			final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String line;
			while((line = reader.readLine()) != null){
				if(line.isBlank())
					continue;

				final String[] fields = line.trim().split(" ");
				final int year = Integer.parseInt(fields[2]);
				final int month = Integer.parseInt(fields[3]);
				final int day = Integer.parseInt(fields[4]);
				final long expected = (year > 1582 || year == 1582 && (month > 10 || month == 10 && day >= 15)
					? GregorianCalendarStrategy.toJdn(year, month, day): JulianCalendarStrategy.toJdn(year, month, day));
				months ++;

				final long difference = Math.abs(ChineseCalendarAstronomicalEngine.toJdn(Integer.parseInt(fields[0]),
					Integer.parseInt(fields[1]), false, 1) - expected);
				if(difference == 1)
					oneDay ++;
				else if(difference > 1)
					larger.add(line + " -> " + difference + " day(s)");
			}
		}

		Assertions.assertEquals(MONTHS, months);
		Assertions.assertEquals(List.of(), larger);
		Assertions.assertEquals(ONE_DAY_DIFFERENCES, oneDay, "months one day apart");
	}

	/**
	 * The printed books (Hsueh, the source of the Academia Sinica, as the others) put these conjunctions one day off the one of the
	 * Datong formula, and the surviving imperial calendars side with the formula
	 * (https://ytliu0.github.io/ChineseCalendar/MingCalendar.html, Table 2; Julian dates before 1582): the engine gives them.
	 */
	@Test
	void theEngineKeepsTheDatongDatesWhereTheBooksAreWrong(){
		Assertions.assertEquals(JulianCalendarStrategy.toJdn(1462, 11, 21), ChineseCalendarAstronomicalEngine.toJdn(1462, 11, false, 1));
		Assertions.assertEquals(JulianCalendarStrategy.toJdn(1581, 10, 27), ChineseCalendarAstronomicalEngine.toJdn(1581, 10, false, 1));
		Assertions.assertEquals(GregorianCalendarStrategy.toJdn(1588, 3, 27), ChineseCalendarAstronomicalEngine.toJdn(1588, 3, false, 1));
		Assertions.assertEquals(GregorianCalendarStrategy.toJdn(1588, 4, 26), ChineseCalendarAstronomicalEngine.toJdn(1588, 4, false, 1));
		Assertions.assertEquals(GregorianCalendarStrategy.toJdn(1589, 1, 16), ChineseCalendarAstronomicalEngine.toJdn(1588, 12, false, 1));
		Assertions.assertEquals(GregorianCalendarStrategy.toJdn(1600, 2, 15), ChineseCalendarAstronomicalEngine.toJdn(1600, 1, false, 1));
		Assertions.assertEquals(GregorianCalendarStrategy.toJdn(1609, 2, 5), ChineseCalendarAstronomicalEngine.toJdn(1609, 1, false, 1));
	}

	@Test
	void everyYearAroundTheDatongRangeIsConsistent(){
		for(int year = 1366; year <= 1647; year ++){
			final long first = ChineseCalendarAstronomicalEngine.toJdn(year, 1, false, 1);
			final long next = ChineseCalendarAstronomicalEngine.toJdn(year + 1, 1, false, 1);
			Assertions.assertTrue(next - first >= 353 && next - first <= 385, "length of the year " + year + ": " + (next - first));
			long previous = first - 30;
			for(int month = 1; month <= 12; month ++){
				final long start = ChineseCalendarAstronomicalEngine.toJdn(year, month, false, 1);
				Assertions.assertTrue(start - previous >= 29 && start - previous <= 60, "month " + month + " of " + year);
				previous = start;
			}
		}
	}

}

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
package io.github.mtrevisan.calendars;

import io.github.mtrevisan.calendars.gregorian.CalendarReform;
import io.github.mtrevisan.calendars.gregorian.CalendarReforms;
import io.github.mtrevisan.calendars.islamic.IslamicCalendarAstronomicalEngine;
import io.github.mtrevisan.calendars.liturgical.Computus;
import io.github.mtrevisan.calendars.mayan.MayanCalendarParser;
import io.github.mtrevisan.calendars.swedish.SwedishCalendarStrategy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


class CalendarsReviewFixesTest{

	@Test
	void swedishPublicToJdnRejectsTheDatesThatDoNotExist(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> SwedishCalendarStrategy.toJdn(1753, 2, 20));
		Assertions.assertThrows(IllegalArgumentException.class, () -> SwedishCalendarStrategy.toJdn(1700, 2, 29));
		Assertions.assertThrows(IllegalArgumentException.class, () -> SwedishCalendarStrategy.toJdn(1701, 2, 30));
		//the existing neighbours are fine
		Assertions.assertEquals(CalendarType.JULIAN.parseToJdn("29 February 1712"), SwedishCalendarStrategy.toJdn(1712, 2, 30));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 March 1753"), SwedishCalendarStrategy.toJdn(1753, 3, 1));
	}

	@Test
	void theBuddhistYearStartsOnFirstAprilUntil1940(){
		//the April year holds before 1889 too: January belongs to the following Gregorian year, with no gap in 1889
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 January 1858"), CalendarType.BUDDHIST.parseToJdn("1 มกราคม 2400"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 April 1888"), CalendarType.BUDDHIST.parseToJdn("2431"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 January 1889"), CalendarType.BUDDHIST.parseToJdn("1 มกราคม 2431"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("31 March 1889"), CalendarType.BUDDHIST.parseToJdn("31 มีนาคม 2431"));
		//2432 BE (RS 108) starts on 1 April 1889
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 April 1889"), CalendarType.BUDDHIST.parseToJdn("2432"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 January 1890"), CalendarType.BUDDHIST.parseToJdn("1 มกราคม 2432"));
		//BE = RS + 2324 (Thai Wikipedia): RS 108 = 2432 BE, RS 131 = 2455 BE
		Assertions.assertEquals(CalendarType.BUDDHIST.parseToJdn("2432"), CalendarType.BUDDHIST.parseToJdn("ร.ศ. 108"));
		Assertions.assertEquals(CalendarType.BUDDHIST.parseToJdn("2455"), CalendarType.BUDDHIST.parseToJdn("ร.ศ. 131"));
	}

	@Test
	void salzburgFollowsTheCitedListAndGlarusIsNotInvented(){
		//10 -> 21 February 1583, as in the cited Wikipedia list (the same days as Liège)
		final CalendarReform salzburg = CalendarReforms.resolve("Austria/Salzburg").orElseThrow();
		Assertions.assertEquals(1583, salzburg.lastJulianYear());
		Assertions.assertEquals(2, salzburg.lastJulianMonth());
		Assertions.assertEquals(10, salzburg.lastJulianDay());
		Assertions.assertEquals(21, salzburg.firstGregorianDay());
		Assertions.assertTrue(CalendarReforms.resolve("Switzerland/Glarus/Catholic").isEmpty());
		Assertions.assertTrue(CalendarReforms.resolve("Switzerland/Glarus/Protestant").isEmpty());
	}

	@Test
	void theMayanColourTokensAreNotSolarStations(){
		for(final String token : new String[]{"ek", "kan", "chac", "sac", "yax"})
			Assertions.assertFalse(MayanCalendarParser.knownNames().contains(token), token);
		Assertions.assertTrue(MayanCalendarParser.knownNames().containsAll(java.util.List.of("xaman", "nohol", "likin", "chikin")));
	}

	@Test
	void aYearMissingInTheTableOfAJurisdictionGivesTheUsualEaster(){
		//Sweden has no 1825 in its table (only Finland, that kept the astronomical Easter longer, has it): the usual Easter
		final CalendarReform sweden = CalendarReforms.resolve("Sweden").orElseThrow();
		Assertions.assertEquals(Computus.easterJdn(1825, sweden), Computus.easterJdn(1825, sweden, "Sweden"));
		final CalendarReform finland = CalendarReforms.resolve("Finland").orElseThrow();
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("10 April 1825"), Computus.easterJdn(1825, finland, "Finland"));
		//a year that the table does not have, for a jurisdiction below the one of the table
		Assertions.assertEquals(Computus.easterJdn(1760, sweden), Computus.easterJdn(1760, sweden, "Sweden/Stockholm"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("29 March 1744"), Computus.easterJdn(1744, sweden, "Sweden/Stockholm"));
	}

	@Test
	void protestantLandsKeptTheAstronomicalEasterIn1724And1744(){
		//(R. van Gent, https://webspace.science.uu.nl/~gent0113/easter/easter_text3b.htm: Germany and Denmark in 1724 and 1744,
		//Switzerland in 1724 only; the Dutch almanacs always gave the Gregorian Easter)
		final CalendarReform reform = CalendarReforms.resolve("Germany/Protestant").orElseThrow();

		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("9 April 1724"), Computus.easterJdn(1724, reform, "Germany/Protestant"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("29 March 1744"), Computus.easterJdn(1744, reform, "Denmark"));
		//the other years, and the other lands, follow the Gregorian rule
		//the Netherlands, Protestant or not, had the Gregorian Easter
		for(final String province : new String[]{"Netherlands/Utrecht", "Netherlands/Holland", "Netherlands/Zeeland", "Netherlands/Brabant"}){
			final CalendarReform provinceReform = CalendarReforms.resolve(province).orElseThrow();
			Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("16 April 1724"), Computus.easterJdn(1724, provinceReform, province), province);
			Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("5 April 1744"), Computus.easterJdn(1744, provinceReform, province), province);
		}
		//the Protestant Swiss cantons had the astronomical Easter in 1724 only
		final CalendarReform swiss = CalendarReforms.resolve("Switzerland/Protestant").orElseThrow();
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("9 April 1724"), Computus.easterJdn(1724, swiss, "Switzerland/Protestant"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("5 April 1744"), Computus.easterJdn(1744, swiss, "Switzerland/Protestant"));
		Assertions.assertEquals(Computus.easterJdn(1725, reform), Computus.easterJdn(1725, reform, "Germany/Protestant"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("16 April 1724"), Computus.easterJdn(1724, reform, "Italy"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("16 April 1724"), Computus.easterJdn(1724, reform, null));
	}

	@Test
	void easterInTheYearOfAReformBeforeEasterIsGregorian(){
		//reformed in January 1584: Easter 1584 was already Gregorian (1 April), not Julian (29 April Gregorian)
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 April 1584"),
			Computus.easterJdn(1584, CalendarReforms.resolve("Bohemia").orElseThrow()));
		//reformed in March 1655: Easter 1655 was 28 March Gregorian
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("28 March 1655"),
			Computus.easterJdn(1655, CalendarReforms.resolve("Switzerland/Valais").orElseThrow()));
		//reformed in October 1582, after Easter: still Julian (15 April 1582 Julian = 25 April Gregorian)
		Assertions.assertEquals(Computus.julianEasterJdn(1582), Computus.easterJdn(1582, CalendarReform.ROME));
		//reformed in December 1700 (Frisia): Easter 1700 still Julian
		Assertions.assertEquals(Computus.julianEasterJdn(1700), Computus.easterJdn(1700, CalendarReform.NETHERLANDS_FRISIA));
	}

	@Test
	void negativeYearsAreRejectedWhereTheCalendarHasNone(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.BAHAI.parseToJdn("1 Baha -5"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.BERBER.parseToJdn("1 Yennayer -50"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("21 March 2014"), CalendarType.BAHAI.parseToJdn("1 Bahá 171"));
	}

	@Test
	void bahaiYearZeroAndDayZeroAreRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.BAHAI.parseToJdn("1 Baha 0"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.BAHAI.parseToJdn("0 Baha 171"));
	}

	@Test
	void persianYearZeroIsRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.PERSIAN.parseToJdn("1 Farvardin 0"));
	}

	@Test
	void theThaiSpringOfAnAprilYearFallsInTheNextGregorianYear(){
		//2482 BE started on 1 April 1939: its spring (March) is in 1940
		final long spring = CalendarType.BUDDHIST.parseToJdn("วสันต์ 2482");

		Assertions.assertTrue(spring >= CalendarType.GREGORIAN.parseToJdn("1 March 1940")
			&& spring <= CalendarType.GREGORIAN.parseToJdn("31 March 1940"), "" + spring);
	}

	@Test
	void theMayanCalendarRoundIsCheckedAgainstTheLongCount(){
		final long expected = CalendarType.MAYAN.parseToJdn("13.0.0.0.0");

		Assertions.assertEquals(expected, CalendarType.MAYAN.parseToJdn("13.0.0.0.0 4 Ahau 3 Kankin"));
		Assertions.assertEquals(expected, CalendarType.MAYAN.parseToJdn("13.0.0.0.0 4 Ajaw 3 K'ank'in"));
		Assertions.assertEquals(CalendarType.MAYAN.parseToJdn("13.0.13.17.13"), CalendarType.MAYAN.parseToJdn("13.0.13.17.13 6 B'en 6 Yax"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.MAYAN.parseToJdn("13.0.0.0.0 5 Ahau 3 Kankin"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.MAYAN.parseToJdn("13.0.0.0.0 4 Ahau 4 Kankin"));
	}

	@Test
	void theChineseWinterMonthIsTheEleventhMonth(){
		Assertions.assertEquals(CalendarType.CHINESE.parseToJdn("2024年十一月初一"), CalendarType.CHINESE.parseToJdn("2024年冬月初一"));
	}

	@Test
	void theIslamicDayZeroSaysTheRange(){
		final IllegalArgumentException exception = Assertions.assertThrows(IllegalArgumentException.class,
			() -> CalendarType.ISLAMIC.parseToJdn("0 Ramadan 1445"));

		Assertions.assertTrue(exception.getMessage().contains("between 1 and 30"), exception.getMessage());
	}

	@Test
	void swedenEasterBetween1700And1739(){
		final CalendarReform sweden = CalendarReforms.resolve("Sweden").orElseThrow();

		//the Swedish calendar one day ahead of the Julian one: 1 April 1700 and 21 April 1701 (van Gent)
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("11 April 1700"), Computus.easterJdn(1700, sweden, "Sweden"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("1 May 1701"), Computus.easterJdn(1701, sweden, "Sweden"));
		//one week earlier: 2 April 1705 and 26 March 1711 in the Swedish calendar
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("12 April 1705"), Computus.easterJdn(1705, sweden, "Sweden"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("5 April 1711"), Computus.easterJdn(1711, sweden, "Finland"));
		//from 1712 the Julian Easter
		Assertions.assertEquals(Computus.julianEasterJdn(1720), Computus.easterJdn(1720, sweden, "Sweden"));
	}

	@Test
	void swedenKeptTheEasterOfTheSwedishCalendarFrom1740(){
		final CalendarReform sweden = CalendarReforms.resolve("Sweden").orElseThrow();

		//14 March 1742 and 18 March 1750 in the Julian calendar
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("25 March 1742"), Computus.easterJdn(1742, sweden, "Sweden"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("29 March 1750"), Computus.easterJdn(1750, sweden, "Sweden"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("29 March 1744"), Computus.easterJdn(1744, sweden, "Finland"));
	}

	@Test
	void swedenAndFinlandKeptTheAstronomicalEaster(){
		final CalendarReform sweden = CalendarReforms.resolve("Sweden").orElseThrow();

		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("25 April 1802"), Computus.easterJdn(1802, sweden, "Sweden"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("29 March 1818"), Computus.easterJdn(1818, sweden, "Finland"));
		//1825: shifted only in Finland
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("10 April 1825"), Computus.easterJdn(1825, sweden, "Finland"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("3 April 1825"), Computus.easterJdn(1825, sweden, "Sweden"));
		//without the jurisdiction, the Gregorian one
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("18 April 1802"), Computus.easterJdn(1802, sweden, null));
	}

	@Test
	void orthodoxChurchesKeepTheJulianComputusAfterTheCivilReform(){
		for(final String land : new String[]{"Russia", "Bulgaria", "Romania", "Greece"}){
			final CalendarReform reform = CalendarReforms.resolve(land).orElseThrow();
			Assertions.assertTrue(reform.isCivilOnly(), land);
			Assertions.assertEquals(Computus.julianEasterJdn(1930), Computus.easterJdn(1930, reform), land);
		}
		//1924: Gregorian Easter 20 April, Orthodox Easter 27 April
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("27 April 1924"),
			Computus.easterJdn(1924, CalendarReforms.resolve("Greece").orElseThrow()));
		Assertions.assertFalse(CalendarReform.ROME.isCivilOnly());
		Assertions.assertFalse(CalendarReforms.resolve("Germany/Protestant").orElseThrow().isCivilOnly());

		//Christmas of the Russian church is 25 December Julian (7 January Gregorian); that of the Greek church, Gregorian
		final CalendarReform russia = CalendarReforms.resolve("Russia").orElseThrow();
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("7 January 1931"),
			io.github.mtrevisan.calendars.liturgical.LiturgicalCalendarStrategy.forReform(russia).parseToJdn("Christmas 1930"));
		final CalendarReform greece = CalendarReforms.resolve("Greece").orElseThrow();
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("25 December 1930"),
			io.github.mtrevisan.calendars.liturgical.LiturgicalCalendarStrategy.forReform(greece).parseToJdn("Christmas 1930"));
	}

	@Test
	void aDayWrittenAsAWordIsNotTakenForTheRegnalYear(){
		final long expected = CalendarType.PONTIFICAL.parseToJdn("pontificatus domini Pii papae quinti anno tertio, die 5 martii");

		Assertions.assertEquals(expected, CalendarType.PONTIFICAL.parseToJdn("pontificatus Pii papae quinti anno tertio, die quinta martii"));
		Assertions.assertEquals(expected, CalendarType.PONTIFICAL.parseToJdn("die quinta martii, pontificatus Pii papae quinti anno tertio"));
	}

	@Test
	void theArticleLiIsNotTakenForARegnalYear(){
		Assertions.assertEquals(CalendarType.PONTIFICAL.parseToJdn("5 marzo 1570, anno quinto del pontificato di Pio V"),
			CalendarType.PONTIFICAL.parseToJdn("li 5 marzo 1570, anno quinto del pontificato di Pio V"));
	}

	@Test
	void venetanMonthsWithoutTheAccentAreAccepted(){
		Assertions.assertEquals(CalendarType.VENETAN.parseToJdn("5 zenèr 1500"), CalendarType.VENETAN.parseToJdn("5 zener 1500"));
		Assertions.assertEquals(CalendarType.VENETAN.parseToJdn("5 setènbre 1500"), CalendarType.VENETAN.parseToJdn("5 setenbre 1500"));
	}

	@Test
	void theClassicalLeapYearCandidateMustFollowThePreviousReferenceDay(){
		//1500 is a Julian leap year: a.d. XVII Kal. Mart. is the 14th (arithmetic); the 13th would be the Ides themselves
		final List<String> days = io.github.mtrevisan.calendars.assistant.RomanDateTool.interpret("a.d. XVII Kal. Mart.", 1500)
			.stream()
			.filter(s -> "julian".equals(s.calendarCode()))
			.map(io.github.mtrevisan.calendars.assistant.DateSuggestion::normalizedDate)
			.toList();

		Assertions.assertEquals(List.of("14 February 1500"), days);
	}

	@Test
	void islamicDatesOutsideTheOfficialTableAreFlaggedApproximate(){
		Assertions.assertTrue(IslamicCalendarAstronomicalEngine.isApproximate(1299));
		Assertions.assertFalse(IslamicCalendarAstronomicalEngine.isApproximate(1445));
		Assertions.assertTrue(IslamicCalendarAstronomicalEngine.isApproximate(1601));
	}

	@Test
	void theNepaliErrorGivesTheRangeInBothEras(){
		final IllegalArgumentException exception = Assertions.assertThrows(IllegalArgumentException.class,
			() -> CalendarType.NEPALI.parseToJdn("1 Baisakh 1950"));

		Assertions.assertTrue(exception.getMessage().contains("CE"), exception.getMessage());
	}

	@Test
	void theChineseTimeZoneChangesAtLocalMidnight(){
		//1 January 1929: the day when UTC+8 replaces the Beijing mean time; a new moon in the last 4 hours of 31 December 1928 is
		//still computed with the old offset. The conversions of the days around the change stay consecutive
		final long before = CalendarType.CHINESE.parseToJdn("1928年 腊月 初一");
		final long after = CalendarType.CHINESE.parseToJdn("1929年 正月 初一");

		Assertions.assertTrue(after > before && after - before <= 60);
	}

}

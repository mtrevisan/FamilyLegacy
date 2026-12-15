package io.github.mtrevisan.calendars;

import io.github.mtrevisan.calendars.astronomy.CalendarSeason;
import io.github.mtrevisan.calendars.gregorian.CalendarReform;
import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;
import io.github.mtrevisan.calendars.gregorian.SeasonalDates;
import io.github.mtrevisan.calendars.text.Ordinals;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Locale;


/** Regressions found by the review of the parsers of the group A (Gregorian, text, year start). */
class ParsersGroupAReviewTest{

	@Test
	void negativeYearsAreRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.GREGORIAN.parseToJdn("5 March -44"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.JULIAN.parseToJdn("-0044-03-05"));
		// the hyphen between the components and the "BC" era are still fine
		Assertions.assertDoesNotThrow(() -> CalendarType.GREGORIAN.parseToJdn("2000-01-22"));
		Assertions.assertDoesNotThrow(() -> CalendarType.JULIAN.parseToJdn("5 March 44 BC"));
	}

	@Test
	void frenchDottedAbbreviations(){
		final long expected = CalendarType.GREGORIAN.parseToJdn("5 January 1700");
		Assertions.assertEquals(expected, CalendarType.GREGORIAN.parseToJdn("5 janv. 1700"));
		Assertions.assertEquals(expected, CalendarType.GREGORIAN.parseToJdn("5 janv. 1700 (fr)"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("5 December 1700"), CalendarType.GREGORIAN.parseToJdn("5 déc. 1700"));
		Assertions.assertEquals(CalendarType.GREGORIAN.parseToJdn("5 July 1700"), CalendarType.GREGORIAN.parseToJdn("5 juil. 1700"));
	}

	@Test
	void seasonOnOrAfterNeverReturnsADayBeforeTheStart(){
		final long start = GregorianCalendarStrategy.toJdn(2021, 3, 21);
		final long event;
		try{
			event = SeasonalDates.onOrAfter("test", start, CalendarSeason.SEASON_SPRING);
		}
		catch(final UnsupportedOperationException ignored){
			Assumptions.abort("The Ephemeris plugin is not installed");
			return;
		}
		Assertions.assertTrue(event >= start);
		// the equinox of 2021 was on 20 March: the next one is in 2022
		Assertions.assertEquals(GregorianCalendarStrategy.toJdn(2022, 3, 20), event);
	}

	@Test
	void romanNumeralNinety(){
		Assertions.assertEquals(90, Ordinals.parseRoman("xc"));
		Assertions.assertEquals(90, Ordinals.parse("xc"));
		Assertions.assertEquals(40, Ordinals.parseRoman("xl"));
	}

	@Test
	void reformRejectsTheMonthsOutOfRange(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarReform.ROME.toJdn(1500, 13, 5));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarReform.ROME.toJdn(1500, 0, 5));
	}

	@Test
	void skippedDaysMessageRollsTheMonth(){
		final IllegalArgumentException friesland = Assertions.assertThrows(IllegalArgumentException.class,
			() -> CalendarReform.NETHERLANDS_FRISIA.toJdn(1701, 1, 5));
		Assertions.assertTrue(friesland.getMessage().contains("from 1/1/1701 to 11/1/1701"), friesland.getMessage());

		final IllegalArgumentException protestant = Assertions.assertThrows(IllegalArgumentException.class,
			() -> CalendarReform.GERMANY_PROTESTANT.toJdn(1700, 2, 25));
		Assertions.assertTrue(protestant.getMessage().contains("from 19/2/1700 to 29/2/1700"), protestant.getMessage());

		final IllegalArgumentException rome = Assertions.assertThrows(IllegalArgumentException.class,
			() -> CalendarReform.ROME.toJdn(1582, 10, 10));
		Assertions.assertTrue(rome.getMessage().contains("from 5/10/1582 to 14/10/1582"), rome.getMessage());
	}

	@Test
	void longRunOfSpacesBeforeAParenthesisIsLinear(){
		final String date = "x" + " ".repeat(40_000) + ")";
		Assertions.assertTimeoutPreemptively(Duration.ofSeconds(2),
			() -> Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.GREGORIAN.parseToJdn(date)));
	}

	@Test
	void easterStyleToleratesNull(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.EASTER_STYLE.parseToJdn(null));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.EASTER_STYLE.getMetadata(null));
		Assertions.assertEquals(List.of(), CalendarType.EASTER_STYLE.getInterpretations(null, Locale.ENGLISH));
	}


	@Test
	void isoDateWithAYearUnderOneThousandIsYearFirst(){
		final long expected = CalendarType.JULIAN.parseToJdn("22 January 800");
		Assertions.assertEquals(expected, CalendarType.JULIAN.parseToJdn("800-01-22"));
		Assertions.assertEquals(expected, CalendarType.JULIAN.parseToJdn("0800-01-22"));
	}


	@Test
	void doubleYearBeforeChristIsRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.GREGORIAN.parseToJdn("5 March 44/3 BC"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.JULIAN.parseToJdn("5 February 44/43 BC"));
		//after Christ it is a valid double year
		Assertions.assertDoesNotThrow(() -> CalendarType.JULIAN.parseToJdn("5 February 1704/5"));
	}

	@Test
	void numbersOverNineDigitsAreRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.GREGORIAN.parseToJdn("5 March 1234567890"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.GREGORIAN.parseToJdn("1234567890 March 2000"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.GREGORIAN.parseToJdn("12345678901234567890"));
		//nine digits still fit
		Assertions.assertDoesNotThrow(() -> CalendarType.GREGORIAN.parseToJdn("5 March 123456789"));
	}

}

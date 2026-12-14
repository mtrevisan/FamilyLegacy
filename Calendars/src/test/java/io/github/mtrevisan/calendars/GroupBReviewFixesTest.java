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

import io.github.mtrevisan.calendars.astronomy.EphemerisEngineFactory;
import io.github.mtrevisan.calendars.islamic.IslamicCalendarAstronomicalEngine;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.chrono.HijrahDate;


/**
 * The fixes of the review of the strategies of group B (Islamic, Hebrew, Persian, Indian, Nepali, Mayan, Parsi, ...).
 */
class GroupBReviewFixesTest{

	@Test
	void yearZeroIsRejectedUniformly(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.ISLAMIC.parseToJdn("1 Muharram 0"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.INDIAN.parseToJdn("1 Chaitra 0"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.PARSI.parseToJdn("1 Farvardin 0"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.PERSIAN.parseToJdn("1 Farvardin 0"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.ISLAMIC.getMetadata("1 Muharram 0"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.PARSI.getMetadata("1 Farvardin 0"));
	}

	@Test
	void nepaliRejectsTwoMonthNamesAndMonthZero(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.NEPALI.parseToJdn("Baisakh 2080 Magh"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.NEPALI.parseToJdn("2080/00/15"));
		Assertions.assertEquals(CalendarType.NEPALI.parseToJdn("15 Baisakh 2080"), CalendarType.NEPALI.parseToJdn("2080/01/15"));
	}

	@Test
	void vikramSamvatMonthWithoutPakshaStartsOnShuklaFirst(){
		Assertions.assertEquals(CalendarType.VIKRAM_SAMVAT.parseToJdn("VS 2081 Chaitra Shukla 1"),
			CalendarType.VIKRAM_SAMVAT.parseToJdn("VS 2081 Chaitra"));
		Assertions.assertEquals(CalendarType.VIKRAM_SAMVAT.parseToJdn("VS 2081"), CalendarType.VIKRAM_SAMVAT.parseToJdn("VS 2081 Chaitra"));
	}

	@Test
	void persianYearsAreContinuousAcrossTheEndOfTheTable(){
		int previousLeap = -1;
		for(int year = 3100; year < 3300; year ++){
			final long length = CalendarType.PERSIAN.parseToJdn("1 Farvardin " + (year + 1)) - CalendarType.PERSIAN.parseToJdn("1 Farvardin " + year);
			Assertions.assertTrue(length == 365L || length == 366L, "length of the year " + year + ": " + length);
			if(length == 366L){
				if(previousLeap != -1)
					Assertions.assertTrue(year - previousLeap == 4 || year - previousLeap == 5, "leap years " + previousLeap + ", " + year);
				previousLeap = year;
			}
		}
	}

	@Test
	void hebrewAdarIDoesNotExistInACommonYear(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.HEBREW.parseToJdn("1 Adar I 5783"));
		Assertions.assertDoesNotThrow(() -> CalendarType.HEBREW.parseToJdn("1 Adar 5783"));
		Assertions.assertDoesNotThrow(() -> CalendarType.HEBREW.parseToJdn("1 Adar I 5784"));
		Assertions.assertEquals(CalendarType.HEBREW.parseToJdn("1 Adar II 5784"), CalendarType.HEBREW.parseToJdn("1 Adar 5784"));
	}

	@Test
	void mayanMetadataOfNothingThrows(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.MAYAN.getMetadata(null));
	}

	@Test
	void seleucidSeasonsHaveNaturalNames(){
		Assertions.assertEquals(CalendarType.SELEUCID.parseToJdn("tishrin-season 2335"), CalendarType.SELEUCID.parseToJdn("autumn 2335"));
		Assertions.assertEquals(CalendarType.SELEUCID.parseToJdn("kanun-season 2335"), CalendarType.SELEUCID.parseToJdn("winter 2335"));
		Assertions.assertEquals(CalendarType.SELEUCID.parseToJdn("nisan-season 2335"), CalendarType.SELEUCID.parseToJdn("spring 2335"));
		Assertions.assertEquals(CalendarType.SELEUCID.parseToJdn("tammuz-season 2335"), CalendarType.SELEUCID.parseToJdn("summer 2335"));
	}

	@Test
	void computedIslamicMonthsFollowTheTableUntil1450(){
		Assumptions.assumeTrue(EphemerisEngineFactory.getEngine().isAvailable(), "The Ephemeris plugin is not installed");

		//the criteria reproduce the official table from 1420 to 1450 AH but for 2 months in 372 (the table moves away afterwards)
		int different = 0;
		for(int year = 1420; year <= 1450; year ++)
			for(int month = 1; month <= 12; month ++){
				final long published = LocalDate.from(HijrahDate.of(year, month, 1)).toEpochDay() + 2440588L;
				if(IslamicCalendarAstronomicalEngine.computedMonthStartJdn(year, month) != published)
					different ++;
			}
		Assertions.assertTrue(different <= 4, "months different from the table: " + different);
	}

}

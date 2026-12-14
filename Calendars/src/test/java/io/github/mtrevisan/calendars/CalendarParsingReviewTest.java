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

import io.github.mtrevisan.calendars.buddhist.BuddhistCalendarParser;
import io.github.mtrevisan.calendars.chinese.ChineseCalendarParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The fixes of the review of the calendar strategies (group C): parsing of the Venetan, Chinese and East Asian calendars. */
class CalendarParsingReviewTest{

	@Test
	void venetanMoreVenetoFollowsTheYear(){
		Assertions.assertEquals(CalendarType.VENETAN.parseToJdn("1 marzo 1500"), CalendarType.VENETAN.parseToJdn("1 marzo 1500 mv"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.VENETAN.parseToJdn("marzo mv 1500"));
	}

	@Test
	void venetanAbbreviationsThatAreMonthAndSeason(){
		//with a day they are months
		Assertions.assertEquals(CalendarType.VENETAN.parseToJdn("5 oto 1500"), CalendarType.VENETAN.parseToJdn("5 otu 1500"));
		Assertions.assertEquals(CalendarType.VENETAN.parseToJdn("5 feb 1500"), CalendarType.VENETAN.parseToJdn("5 fre 1500"));
		//without a day, seasons
		Assertions.assertEquals(CalendarType.VENETAN.parseToJdn("autun 1500"), CalendarType.VENETAN.parseToJdn("fre 1500"));
	}

	@Test
	void vietnameseDayWithoutMarker(){
		final long expected = CalendarType.GREGORIAN.parseToJdn("29 September 2023");
		Assertions.assertEquals(expected, CalendarType.VIETNAMESE.parseToJdn("15 tháng 8 năm 2023"));
		Assertions.assertEquals(expected, CalendarType.VIETNAMESE.parseToJdn("15 tháng 8, 2023"));
		Assertions.assertEquals(expected, CalendarType.VIETNAMESE.parseToJdn("tháng 8 15 năm 2023"));
	}

	@Test
	void explicitZeroIsRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.VIETNAMESE.parseToJdn("ngày 0 tháng 1 năm 2023"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.KOREAN.parseToJdn("2024 1 0"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.JAPANESE.parseToJdn("令和5年0月0日"));
	}

	@Test
	void chineseDays(){
		final long expected = CalendarType.CHINESE.parseToJdn("2024年 八月 十五日");
		Assertions.assertEquals(expected, CalendarType.CHINESE.parseToJdn("2024年 八月 十五"));
		Assertions.assertEquals(expected, CalendarType.CHINESE.parseToJdn("2024年 八月 15"));
		Assertions.assertEquals(expected, CalendarType.CHINESE.parseToJdn("2024年 8月 15日"));
		Assertions.assertEquals(CalendarType.CHINESE.parseToJdn("2024年 八月 二十五日"), CalendarType.CHINESE.parseToJdn("2024年 八月 廿五日"));
		Assertions.assertEquals(CalendarType.CHINESE.parseToJdn("2024年 八月 初五"), CalendarType.CHINESE.parseToJdn("2024年 八月 初五日"));
		for(final String day : new String[]{"十五abc", "十十", "二十五五", "三十一", "初十一", "0"})
			Assertions.assertThrows(IllegalArgumentException.class, () -> CalendarType.CHINESE.parseToJdn("2024年 八月 " + day), day);
	}

	@Test
	void chineseLunarPrefixAndSeasonAfterTheYear(){
		Assertions.assertEquals(CalendarType.CHINESE.parseToJdn("2025年 正月 初一"), CalendarType.CHINESE.parseToJdn("夏历2025年 正月 初一"));
		Assertions.assertEquals(CalendarType.CHINESE.parseToJdn("立春 2025年"), CalendarType.CHINESE.parseToJdn("2025年 立春"));
	}

	@Test
	void nullAndBlankInput(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> ChineseCalendarParser.parse(null));
		Assertions.assertThrows(IllegalArgumentException.class, () -> BuddhistCalendarParser.parse(null));
	}

	@Test
	void traditionalSpellings(){
		Assertions.assertEquals(CalendarType.JAPANESE.parseToJdn("寛永元年"), CalendarType.JAPANESE.parseToJdn("寬永元年"));
		Assertions.assertEquals(CalendarType.JAPANESE.parseToJdn("元禄3年1月1日"), CalendarType.JAPANESE.parseToJdn("元祿3年1月1日"));
		Assertions.assertEquals(CalendarType.MINGUO.parseToJdn("民前1年1月1日"), CalendarType.MINGUO.parseToJdn("民國前1年1月1日"));
		Assertions.assertEquals(CalendarType.MINGUO.parseToJdn("民前1年1月1日"), CalendarType.MINGUO.parseToJdn("民国前1年1月1日"));
	}

	@Test
	void russianGenitiveMonths(){
		Assertions.assertEquals(CalendarType.SOVIET_ETERNAL.parseToJdn("5 май 1930"), CalendarType.SOVIET_ETERNAL.parseToJdn("5 мая 1930"));
	}

}

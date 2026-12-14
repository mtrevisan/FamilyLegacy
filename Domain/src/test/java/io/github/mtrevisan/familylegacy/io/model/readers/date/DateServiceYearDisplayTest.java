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

import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The year shown for a date: a range of years of something that happens in an instant is {@code middle±radius}. */
class DateServiceYearDisplayTest{

	private static FLEFRecord limit(final String tag, final String year){
		return FLEFRecord.createChildWithTag(tag)
			.addChild(FLEFRecord.createChildWithTag(DateReader.TAG_VALUE)
				.addChild(FLEFRecord.createChildWithTagAndValue(DateReader.TAG_FULL_DATE, year)));
	}

	private static FLEFRecord value(final String kind, final String firstTag, final String first, final String secondTag, final String second){
		return FLEFRecord.createChildWithTag(DateReader.TAG_VALUE)
			.addChild(FLEFRecord.createChildWithTag(kind)
				.addChild(limit(firstTag, first))
				.addChild(limit(secondTag, second)));
	}


	@Test
	void betweenIsMiddlePlusMinusRadius(){
		final FLEFRecord date = value(DateReader.TAG_BOUNDED, DateReader.TAG_NOT_BEFORE, "1528", DateReader.TAG_NOT_AFTER, "1538");

		Assertions.assertEquals("1533±5", DateService.getYearDisplayText(date));
	}

	@Test
	void fromToOfAnInstantIsMiddlePlusMinusRadius(){
		final FLEFRecord date = value(DateReader.TAG_SPANNING, DateReader.TAG_FROM, "1528", DateReader.TAG_TO, "1538");

		Assertions.assertEquals("1533±5", DateService.getYearDisplayText(date, true));
	}

	private static FLEFRecord approximate(final FLEFRecord limit, final String basis, final String margin){
		final FLEFRecord approx = FLEFRecord.createChildWithTag(DateReader.TAG_APPROXIMATE);
		if(basis != null)
			approx.addChild(FLEFRecord.createChildWithTagAndValue(DateReader.TAG_BASIS, basis));
		if(margin != null)
			approx.addChild(FLEFRecord.createChildWithTagAndValue(DateReader.TAG_MARGIN, margin));
		limit.addChild(approx);
		return limit;
	}

	@Test
	void theApproximationOfAPointIsTold(){
		final FLEFRecord point = FLEFRecord.createChildWithTag(DateReader.TAG_POINT);
		point.addChild(FLEFRecord.createChildWithTag(DateReader.TAG_VALUE)
			.addChild(FLEFRecord.createChildWithTagAndValue(DateReader.TAG_FULL_DATE, "1850")));
		approximate(point, DateReader.ENUM_BASIS_CALCULATED, "P2Y6M");
		final FLEFRecord date = FLEFRecord.createChildWithTag(DateReader.TAG_VALUE).addChild(point);

		Assertions.assertEquals("1850 [approx., calculated, ±2 years, 6 months]", DateService.getDateDisplayText(date));
	}

	@Test
	void theApproximationOfALimitIsToldToo(){
		final FLEFRecord notBefore = approximate(limit(DateReader.TAG_NOT_BEFORE, "1528"), null, "P1Y");
		final FLEFRecord notAfter = limit(DateReader.TAG_NOT_AFTER, "1538");
		final FLEFRecord date = FLEFRecord.createChildWithTag(DateReader.TAG_VALUE)
			.addChild(FLEFRecord.createChildWithTag(DateReader.TAG_BOUNDED).addChild(notBefore).addChild(notAfter));

		Assertions.assertEquals("between 1528 [approx., ±1 year] and 1538", DateService.getDateDisplayText(date));
	}

	@Test
	void fromToOfSomethingThatLastsIsARange(){
		final FLEFRecord date = value(DateReader.TAG_SPANNING, DateReader.TAG_FROM, "1528", DateReader.TAG_TO, "1538");

		Assertions.assertEquals("1528-1538", DateService.getYearDisplayText(date));
	}

}

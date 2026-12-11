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
package io.github.mtrevisan.ephemeris.helpers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class StringHelperTest{

	@Test
	void negativeDegreesBelowOneKeepTheSign(){
		Assertions.assertEquals("-0° 30' 0\"", StringHelper.degreeToDegMinSecString(-0.5, 3));
		Assertions.assertEquals("-1° 30' 0\"", StringHelper.degreeToDegMinSecString(-1.5, 3));
	}

	@Test
	void secondsAreCarriedInsteadOfShowingSixty(){
		Assertions.assertEquals("11° 0' 0\"", StringHelper.degreeToDegMinSecString(10.99999999999, 2));
		Assertions.assertEquals("10° 59' 59.99\"", StringHelper.degreeToDegMinSecString(10. + 59. / 60. + 59.99 / 3600., 2));
	}

	@Test
	void plainValues(){
		Assertions.assertEquals("12° 34' 56.5\"", StringHelper.degreeToDegMinSecString(12. + 34. / 60. + 56.5 / 3600., 1));
		Assertions.assertEquals("0° 0' 0\"", StringHelper.degreeToDegMinSecString(0., 2));
	}

	@Test
	void hoursMinutesSeconds(){
		//90 degrees are 6 hours
		Assertions.assertEquals("6h 0m 0s", StringHelper.degreeToHMSString(90., 3));
		Assertions.assertEquals("1h 30m 0s", StringHelper.degreeToHMSString(22.5, 3));
		//a second carried into the minutes, and the minutes into the hours
		Assertions.assertEquals("7h 0m 0s", StringHelper.degreeToHMSString(105. - 1.e-12, 2));
	}

	@Test
	void negativeHoursKeepTheSign(){
		Assertions.assertEquals("-0h 30m 0s", StringHelper.degreeToHMSString(-7.5, 2));
	}

}

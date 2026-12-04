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
package io.github.mtrevisan.familylegacy.ui.components.lists;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The times of a range are empty or well-formed, and the start is not after the end. */
class TimeRangeDialogValidationTest{

	@Test
	void emptyRangeIsAccepted(){
		Assertions.assertNull(TimeRangeDialog.validate("", ""));
		Assertions.assertNull(TimeRangeDialog.validate(null, "  "));
	}

	@Test
	void singleLimitIsAccepted(){
		Assertions.assertNull(TimeRangeDialog.validate("1:30", ""));
		Assertions.assertNull(TimeRangeDialog.validate("", "00:01:30"));
	}

	@Test
	void parsesTheFormats(){
		Assertions.assertEquals(90., TimeRangeDialog.parseSeconds("90"), 1e-9);
		Assertions.assertEquals(90., TimeRangeDialog.parseSeconds("1:30"), 1e-9);
		Assertions.assertEquals(5025.5, TimeRangeDialog.parseSeconds("01:23:45.5"), 1e-9);
		Assertions.assertEquals(0.25, TimeRangeDialog.parseSeconds("0.25"), 1e-9);
	}

	@Test
	void rejectsMalformedTimes(){
		Assertions.assertEquals(TimeRangeDialog.Problem.INVALID_START, TimeRangeDialog.validate("abc", ""));
		Assertions.assertEquals(TimeRangeDialog.Problem.INVALID_END, TimeRangeDialog.validate("", "1:2:3:4"));
		Assertions.assertEquals(TimeRangeDialog.Problem.INVALID_START, TimeRangeDialog.validate("-5", "10"));
		Assertions.assertEquals(TimeRangeDialog.Problem.INVALID_START, TimeRangeDialog.validate("1:75", "10:00"));
		Assertions.assertEquals(TimeRangeDialog.Problem.INVALID_END, TimeRangeDialog.validate("0", "1:75:00"));
		Assertions.assertEquals(TimeRangeDialog.Problem.INVALID_END, TimeRangeDialog.validate("0", "10."));
	}

	@Test
	void startMustNotBeAfterEnd(){
		Assertions.assertEquals(TimeRangeDialog.Problem.START_AFTER_END, TimeRangeDialog.validate("2:00", "1:59"));
		Assertions.assertEquals(TimeRangeDialog.Problem.START_AFTER_END, TimeRangeDialog.validate("100", "1:39"));
		Assertions.assertNull(TimeRangeDialog.validate("1:00", "60"));
		Assertions.assertNull(TimeRangeDialog.validate("0:59.5", "1:00"));
	}

}

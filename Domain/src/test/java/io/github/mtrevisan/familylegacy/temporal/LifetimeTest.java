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

package io.github.mtrevisan.familylegacy.temporal;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;


class LifetimeTest{

	private static final long UNIX_EPOCH_JDN = 2440588L;


	private static long jdn(final int year, final int month, final int day){
		return LocalDate.of(year, month, day).toEpochDay() + UNIX_EPOCH_JDN;
	}


	@Test
	void theAgeOnTheBirthdayIsTheCompletedYears(){
		final Lifetime lifetime = new Lifetime(jdn(1900, 3, 1), jdn(1990, 1, 1), false, false, null, null);

		Assertions.assertEquals(19, lifetime.ageAt(jdn(1920, 2, 29)));
		Assertions.assertEquals(20, lifetime.ageAt(jdn(1920, 3, 1)));
		Assertions.assertEquals(0, lifetime.ageAt(jdn(1900, 3, 1)));
	}

}

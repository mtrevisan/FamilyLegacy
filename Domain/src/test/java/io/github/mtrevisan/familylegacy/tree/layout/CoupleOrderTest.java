/**
 * Copyright (c) 2020-2022 Mauro Trevisan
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
package io.github.mtrevisan.familylegacy.tree.layout;

import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** In a couple the man is on the left and the woman on the right, and a person whose sex is not known never swaps with the other one. */
class CoupleOrderTest{

	@Test
	void theManIsOnTheLeftAndTheWomanOnTheRightWhoeverTheViewIsAbout(){
		Assertions.assertFalse(CoupleGrouper.firstGoesRight(SexType.MALE, SexType.FEMALE));
		Assertions.assertTrue(CoupleGrouper.firstGoesRight(SexType.FEMALE, SexType.MALE));
	}

	@Test
	void anUnknownSexTakesTheSideTheOtherOneLeaves(){
		//with a man: on the right, from either point of view
		Assertions.assertTrue(CoupleGrouper.firstGoesRight(SexType.UNKNOWN, SexType.MALE));
		Assertions.assertFalse(CoupleGrouper.firstGoesRight(SexType.MALE, SexType.UNKNOWN));
		//with a woman: on the left, from either point of view
		Assertions.assertFalse(CoupleGrouper.firstGoesRight(SexType.UNKNOWN, SexType.FEMALE));
		Assertions.assertTrue(CoupleGrouper.firstGoesRight(SexType.FEMALE, SexType.UNKNOWN));
	}

	@Test
	void theSameSexOrNoSexKeepsTheNaturalOrder(){
		Assertions.assertFalse(CoupleGrouper.firstGoesRight(SexType.MALE, SexType.MALE));
		Assertions.assertFalse(CoupleGrouper.firstGoesRight(SexType.FEMALE, SexType.FEMALE));
		Assertions.assertFalse(CoupleGrouper.firstGoesRight(SexType.UNKNOWN, SexType.UNKNOWN));
	}

}

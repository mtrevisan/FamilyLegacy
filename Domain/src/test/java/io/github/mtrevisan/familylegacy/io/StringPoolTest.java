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
package io.github.mtrevisan.familylegacy.io;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The table that gives the same instance to the words read many times. */
class StringPoolTest{

	@Test
	void theSameWordGivesTheSameInstance(){
		final StringPool pool = new StringPool(64);
		final String text = "name value name";

		final String first = pool.exact(text, 0, 4);
		final String second = pool.exact(text, 11, 15);

		Assertions.assertEquals("name", first);
		Assertions.assertSame(first, second);
	}

	@Test
	void lowercaseFoldsTheCaseToOneInstance(){
		final StringPool pool = new StringPool(64);
		final String text = "Birth BIRTH birth";

		final String a = pool.lowercase(text, 0, 5);
		final String b = pool.lowercase(text, 6, 11);
		final String c = pool.lowercase(text, 12, 17);

		Assertions.assertEquals("birth", a);
		Assertions.assertEquals("birth", b);
		Assertions.assertSame(b, c);
		Assertions.assertSame(a, c);
	}

	@Test
	void aNonAsciiWordIsLowercasedToo(){
		final StringPool pool = new StringPool(64);

		Assertions.assertEquals("été", pool.lowercase("ÉTÉ", 0, 3));
		Assertions.assertSame(pool.lowercase("Été", 0, 3), pool.lowercase("ÉTÉ", 0, 3));
	}

	@Test
	void aSubrangeIsTakenWithoutTheRestOfTheText(){
		final StringPool pool = new StringPool(64);

		Assertions.assertEquals("cd", pool.exact("abcdef", 2, 4));
		Assertions.assertEquals("", pool.exact("abcdef", 3, 3));
	}

	@Test
	void aWordThatCollidesReplacesTheOneOfTheSlotButStaysCorrect(){
		//one slot only: every word collides
		final StringPool pool = new StringPool(1);
		final String text = "alpha beta alpha";

		final String alpha1 = pool.exact(text, 0, 5);
		final String beta = pool.exact(text, 6, 10);
		final String alpha2 = pool.exact(text, 11, 16);

		Assertions.assertEquals("alpha", alpha1);
		Assertions.assertEquals("beta", beta);
		Assertions.assertEquals("alpha", alpha2);
		//the memory is bounded: the second "alpha" is a new instance, because "beta" evicted the first
		Assertions.assertNotSame(alpha1, alpha2);
	}

	@Test
	void wordsOfDifferentLengthWithTheSamePrefixAreNotConfused(){
		final StringPool pool = new StringPool(1);
		final String text = "ab abc";

		Assertions.assertEquals("ab", pool.exact(text, 0, 2));
		Assertions.assertEquals("abc", pool.exact(text, 3, 6));
		Assertions.assertEquals("ab", pool.exact(text, 0, 2));
	}

}

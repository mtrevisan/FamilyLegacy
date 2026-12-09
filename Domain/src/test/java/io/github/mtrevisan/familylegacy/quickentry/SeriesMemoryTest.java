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
package io.github.mtrevisan.familylegacy.quickentry;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class SeriesMemoryTest{

	@Test
	void aNameTypedAgainMeansTheSamePersonIgnoringCaseAccentsAndSpaces(){
		final SeriesMemory memory = new SeriesMemory();
		memory.remember("Pietro  Rossi", "I1");

		Assertions.assertEquals("I1", memory.recall("pietro rossi"));
		Assertions.assertEquals("I1", memory.recall("PIETRO ROSSÌ"));
		Assertions.assertNull(memory.recall("Pietro Bianchi"));
		Assertions.assertEquals(1, memory.size());
	}

	@Test
	void nothingIsRememberedWithoutANameOrAnIndividual(){
		final SeriesMemory memory = new SeriesMemory();
		memory.remember(null, "I1");
		memory.remember("  ", "I1");
		memory.remember("Pietro Rossi", null);

		Assertions.assertEquals(0, memory.size());
		Assertions.assertNull(memory.recall(null));
		Assertions.assertNull(memory.recall(""));
	}

	@Test
	void aLaterChoiceReplacesTheEarlierOne(){
		final SeriesMemory memory = new SeriesMemory();
		memory.remember("Pietro Rossi", "I1");
		memory.remember("Pietro Rossi", "I2");

		Assertions.assertEquals("I2", memory.recall("Pietro Rossi"));
	}

	@Test
	void anIndividualCanBeForgottenAndSoCanEverybody(){
		final SeriesMemory memory = new SeriesMemory();
		memory.remember("Pietro Rossi", "I1");
		memory.remember("Maria Bianchi", "I1");
		memory.remember("Luigi Verdi", "I2");

		memory.forget("I1");
		Assertions.assertNull(memory.recall("Pietro Rossi"));
		Assertions.assertNull(memory.recall("Maria Bianchi"));
		Assertions.assertEquals("I2", memory.recall("Luigi Verdi"));

		memory.clear();
		Assertions.assertEquals(0, memory.size());
	}

}

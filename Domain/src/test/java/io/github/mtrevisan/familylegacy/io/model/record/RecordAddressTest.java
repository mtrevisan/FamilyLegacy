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
package io.github.mtrevisan.familylegacy.io.model.record;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;


/** The address of a record: how it is written, read back and found again. */
class RecordAddressTest{

	@Test
	void anAddressIsReadWhateverWayItIsWritten(){
		final Optional<RecordAddress> expected = Optional.of(RecordAddress.of("I12"));

		Assertions.assertEquals(expected, RecordAddress.parse("flef:I12"));
		Assertions.assertEquals(expected, RecordAddress.parse("I12"));
		Assertions.assertEquals(expected, RecordAddress.parse("  <flef:I12>  "));
		Assertions.assertEquals(expected, RecordAddress.parse("[Giovanni](flef:I12)"));
		Assertions.assertEquals("flef:I12", RecordAddress.of("I12").uri());
		Assertions.assertEquals("[Giovanni](flef:I12)", RecordAddress.of("I12").link("Giovanni"));
	}

	@Test
	void whatIsNotAnAddressIsNotOne(){
		Assertions.assertEquals(Optional.empty(), RecordAddress.parse(null));
		Assertions.assertEquals(Optional.empty(), RecordAddress.parse("  "));
		Assertions.assertEquals(Optional.empty(), RecordAddress.parse("flef:confidential"));
		Assertions.assertEquals(Optional.empty(), RecordAddress.parse("two words"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> RecordAddress.of("confidential"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> RecordAddress.of(" "));
	}

	@Test
	void theAddressesOfATextAreFoundOnceEachInOrder(){
		final String text = "See [Giovanni](flef:I1) and [Maria](flef:I2), again flef:I1, a [secret](flef:confidential) and flef:S3.";

		Assertions.assertEquals(List.of(RecordAddress.of("I1"), RecordAddress.of("I2"), RecordAddress.of("S3")),
			RecordAddress.findAll(text));
		Assertions.assertEquals(List.of(), RecordAddress.findAll("nothing here"));
		Assertions.assertEquals(List.of(), RecordAddress.findAll(null));
	}

	@Test
	void anAddressIsNeverTrustedToPointAtARecord(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("I1", "INDIVIDUAL"));

		Assertions.assertTrue(RecordAddress.of("I1").exists(model));
		Assertions.assertEquals("I1", RecordAddress.of("I1").resolve(model).getId());
		Assertions.assertFalse(RecordAddress.of("I2").exists(model));
		Assertions.assertNull(RecordAddress.of("I2").resolve(model));
		Assertions.assertNull(RecordAddress.of("I1").resolve(null));
		Assertions.assertEquals(RecordAddress.of("I1"), RecordAddress.of(model.getRecordById("I1")));
	}

}

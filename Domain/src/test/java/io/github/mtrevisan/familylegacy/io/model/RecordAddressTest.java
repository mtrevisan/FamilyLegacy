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
package io.github.mtrevisan.familylegacy.io.model;

import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The address of a record is {@code flef:<Id>}: it is written, read back from what the user types, and found in a text. */
class RecordAddressTest{

	private static FLEFModel model(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("I12", IndividualReader.TYPE));
		model.addRecord(FLEFRecord.createMainRecord("RL3", "RELATIONSHIP"));
		return model;
	}


	@Test
	void theAddressIsTheIdentifierWithThePrefixOfTheLinks(){
		Assertions.assertEquals("flef:I12", RecordAddress.of("I12"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> RecordAddress.of("I 12"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> RecordAddress.of(null));
	}

	@Test
	void whatTheUserTypesIsReadInEveryForm(){
		Assertions.assertEquals("I12", RecordAddress.parse("flef:I12"));
		Assertions.assertEquals("I12", RecordAddress.parse("  flef:I12  "));
		Assertions.assertEquals("I12", RecordAddress.parse("I12"));
		Assertions.assertEquals("I12", RecordAddress.parse("FLEF:I12"));
		Assertions.assertEquals("I12", RecordAddress.parse("[Giovanni](flef:I12)"));
		Assertions.assertEquals("RL3", RecordAddress.parse("[a link](flef:RL3)"));
	}

	@Test
	void whatIsNotAnAddressIsNotRead(){
		Assertions.assertNull(RecordAddress.parse(null));
		Assertions.assertNull(RecordAddress.parse("  "));
		Assertions.assertNull(RecordAddress.parse("flef:"));
		Assertions.assertNull(RecordAddress.parse("flef:confidential"));
		Assertions.assertNull(RecordAddress.parse("[hidden](flef:confidential)"));
		Assertions.assertNull(RecordAddress.parse("I12 and I13"));
		Assertions.assertNull(RecordAddress.parse("12"));
		Assertions.assertNull(RecordAddress.parse("https://example.com"));
	}

	@Test
	void anAddressIsResolvedToTheRecordOfTheFile(){
		final FLEFModel model = model();

		Assertions.assertSame(model.getRecordById("I12"), RecordAddress.resolve(model, "flef:I12"));
		Assertions.assertSame(model.getRecordById("I12"), RecordAddress.resolve(model, "i12"));
		Assertions.assertSame(model.getRecordById("RL3"), RecordAddress.resolve(model, "[x](flef:RL3)"));
		Assertions.assertNull(RecordAddress.resolve(model, "I99"));
		Assertions.assertNull(RecordAddress.resolve(model, "not an address"));
		Assertions.assertNull(RecordAddress.resolve(null, "I12"));
	}

	@Test
	void theLinksOfATextAreFoundOnceEachInTheOrderTheyAreWritten(){
		Assertions.assertEquals(List.of("I3", "I1", "G7"),
			RecordAddress.links("I am [me](flef:I3), [hidden](flef:confidential), [Anna](flef:I1), [Anna again](flef:I1) and flef:G7."));
		Assertions.assertEquals(List.of(), RecordAddress.links("no link here"));
		Assertions.assertEquals(List.of(), RecordAddress.links(null));
	}

}

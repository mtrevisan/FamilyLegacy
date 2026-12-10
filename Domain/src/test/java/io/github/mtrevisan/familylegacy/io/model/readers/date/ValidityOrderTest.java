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

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class ValidityOrderTest{

	private static FLEFRecord relationship(final String from, final String to){
		final FLEFModel model = new FLEFParser().parse("""
			relationship R1 {
				type spouse
				valid_from {
					value {
						point {
							value {
								full_date %s
							}
							calendar gregorian
						}
					}
				}
				valid_to {
					value {
						point {
							value {
								full_date %s
							}
							calendar gregorian
						}
					}
				}
			}
			""".formatted(from, to));
		return model.getRecordById("R1");
	}

	@Test
	void anEndBeforeTheStartIsReversedAndSwapped(){
		final FLEFRecord relationship = relationship("1 JAN 1900", "1 JAN 1890");

		Assertions.assertTrue(ValidityOrder.isReversed(FLEFRecordHelper.findChild(relationship, "valid_from"),
			FLEFRecordHelper.findChild(relationship, "valid_to")));
		Assertions.assertTrue(ValidityOrder.swapIfReversed(relationship, "valid_from", "valid_to"));
		Assertions.assertEquals("1 JAN 1890", FLEFRecordHelper.getChildValue(relationship, "valid_from.value.point.value.full_date"));
		Assertions.assertEquals("1 JAN 1900", FLEFRecordHelper.getChildValue(relationship, "valid_to.value.point.value.full_date"));
		Assertions.assertFalse(ValidityOrder.swapIfReversed(relationship, "valid_from", "valid_to"));
	}

	@Test
	void datesInOrderOrMissingAreLeftAlone(){
		final FLEFRecord ordered = relationship("1 JAN 1890", "1 JAN 1900");
		Assertions.assertFalse(ValidityOrder.swapIfReversed(ordered, "valid_from", "valid_to"));
		Assertions.assertFalse(ValidityOrder.isReversed(null, FLEFRecordHelper.findChild(ordered, "valid_to")));
		Assertions.assertFalse(ValidityOrder.swapIfReversed(FLEFRecord.createEmpty(), "valid_from", "valid_to"));
	}

}

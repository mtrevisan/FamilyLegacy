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
package io.github.mtrevisan.familylegacy.io.grammar;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The enum tokens read in another case are written in lowercase; the free text is not touched. */
class EnumCaseNormalizerTest{

	private static FLEFModel parse(){
		return new FLEFParser().parse("""
			individual I1 {
				name {
					type BIRTH
					part {
						type GIVEN
						value Anna Maria
					}
				}
			}
			""");
	}

	@Test
	void enumTokensAreLowercasedAndFreeTextIsKept(){
		final FLEFModel model = parse();

		final int changed = EnumCaseNormalizer.normalize(model, MergeGrammar.instance());

		final var name = model.getRecordById("I1").getTheOnlyChild("name");
		Assertions.assertEquals(2, changed);
		Assertions.assertEquals("birth", FLEFRecordHelper.getChildValue(name, "type"));
		Assertions.assertEquals("given", FLEFRecordHelper.getChildValue(name, "part.type"));
		Assertions.assertEquals("Anna Maria", FLEFRecordHelper.getChildValue(name, "part.value"));
	}

	@Test
	void aSecondRunChangesNothing(){
		final FLEFModel model = parse();
		EnumCaseNormalizer.normalize(model, MergeGrammar.instance());

		Assertions.assertEquals(0, EnumCaseNormalizer.normalize(model, MergeGrammar.instance()));
	}

	@Test
	void withoutGrammarNothingIsDone(){
		Assertions.assertEquals(0, EnumCaseNormalizer.normalize(parse(), null));
	}

}

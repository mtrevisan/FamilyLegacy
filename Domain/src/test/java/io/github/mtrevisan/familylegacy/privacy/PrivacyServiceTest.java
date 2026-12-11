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
package io.github.mtrevisan.familylegacy.privacy;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;


class PrivacyServiceTest{

	@BeforeAll
	static void loadGrammar() throws IOException{
		try(final InputStream is = PrivacyServiceTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	private static FLEFModel model(){
		return new FLEFParser().parse("""
			header {
				date 2026-01-01T00:00:00Z
			}
			individual I1 {
				privacy.level public
				audit.creation.date 2026-01-01T00:00:00Z
			}
			""");
	}


	@Test
	void resolverIsKeptWhileTheModelDoesNotChange(){
		final FLEFModel model = model();

		Assertions.assertSame(PrivacyService.resolver(model), PrivacyService.resolver(model));
	}

	@Test
	void resolverIsRebuiltAfterAnEditThatKeepsTheRecordCount(){
		final FLEFModel model = model();
		final FLEFRecord individual = model.getRecordById("I1");
		final PrivacyResolver before = PrivacyService.resolver(model);
		Assertions.assertEquals(PrivacyLevel.PUBLIC, before.effectiveLevel(individual));
		final int count = model.getRecordCount();

		FLEFRecordHelper.updateChildValue(individual, "privacy.level", "confidential");

		Assertions.assertEquals(count, model.getRecordCount());
		final PrivacyResolver after = PrivacyService.resolver(model);
		Assertions.assertNotSame(before, after);
		Assertions.assertEquals(PrivacyLevel.CONFIDENTIAL, after.effectiveLevel(individual));
	}

}

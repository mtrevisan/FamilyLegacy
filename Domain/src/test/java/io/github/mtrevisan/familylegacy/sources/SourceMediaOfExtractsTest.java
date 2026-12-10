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
package io.github.mtrevisan.familylegacy.sources;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;


/** A media cannot be taken away from a source while one of its extracts has a media part on it. */
class SourceMediaOfExtractsTest{

	private static final String AUDIT = "\taudit.creation.date 2020-01-01T00:00:00Z\n";


	@Test
	void theExtractsThatCiteAMediaOutsideTheKeptOnesAreListed(){
		final FLEFModel model = new FLEFParser().parse("source S1 {\n\ttitle.value One\n\tmedia M1\n\tmedia M2\n" + AUDIT + "}\n"
			+ "source S2 {\n\ttitle.value Two\n\tmedia M3\n" + AUDIT + "}\n"
			+ "extract X1 {\n\tsource S1\n\tmedia_part.media M1\n" + AUDIT + "}\n"
			+ "extract X2 {\n\tsource S1\n\tmedia_part.media M2\n\ttext t\n" + AUDIT + "}\n"
			+ "extract X3 {\n\tsource S1\n\ttext only text\n" + AUDIT + "}\n"
			+ "extract X4 {\n\tsource S2\n\tmedia_part.media M3\n" + AUDIT + "}\n");

		Assertions.assertEquals(List.of("X1"), SourceHelper.extractsCitingOtherMedia(model, "S1", Set.of("M2")));
		Assertions.assertEquals(List.of("X1", "X2"), SourceHelper.extractsCitingOtherMedia(model, "S1", Set.of()));
		Assertions.assertTrue(SourceHelper.extractsCitingOtherMedia(model, "S1", Set.of("M1", "M2")).isEmpty());
		Assertions.assertTrue(SourceHelper.extractsCitingOtherMedia(model, "S9", Set.of()).isEmpty());
	}

}

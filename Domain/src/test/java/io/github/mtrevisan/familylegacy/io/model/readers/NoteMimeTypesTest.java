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
package io.github.mtrevisan.familylegacy.io.model.readers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The media types of a note: the three of the protocol, plain text by default. */
class NoteMimeTypesTest{

	@Test
	void aNoteHasOneOfThreeMediaTypesThePlainOneFirst(){
		Assertions.assertEquals(List.of("text/plain", "text/markdown", "text/html"), NoteReader.MIME_TYPES);
	}

	@Test
	void noValueIsPlainText(){
		Assertions.assertEquals("text/plain", NoteReader.normalizeMime(null));
		Assertions.assertEquals("text/plain", NoteReader.normalizeMime(""));
		Assertions.assertEquals("text/plain", NoteReader.normalizeMime("   "));
	}

	@Test
	void theThreeTypesAreThemselves(){
		for(final String type : NoteReader.MIME_TYPES)
			Assertions.assertEquals(type, NoteReader.normalizeMime(type));
	}

	@Test
	void aTypeThatIsNotOneOfTheThreeIsTheOneItMeans(){
		Assertions.assertEquals("text/markdown", NoteReader.normalizeMime("text_markdown"));
		Assertions.assertEquals("text/markdown", NoteReader.normalizeMime("Text/Markdown; charset=utf-8"));
		Assertions.assertEquals("text/html", NoteReader.normalizeMime("text_html"));
		Assertions.assertEquals("text/html", NoteReader.normalizeMime("application/xhtml+xml"));
		Assertions.assertEquals("text/plain", NoteReader.normalizeMime("text_plain"));
		Assertions.assertEquals("text/plain", NoteReader.normalizeMime("text/rtf"));
	}

}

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
package io.github.mtrevisan.familylegacy.exporter.gramps;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class GrampsExportEscapingTest{

	@Test
	void anAttributeValueEscapesTheMarkupAndTheWhitespaceThatTheParserWouldChange(){
		Assertions.assertEquals("a&amp;b&lt;c&gt;&quot;d", GrampsExport.esc("a&b<c>\"d"));
		Assertions.assertEquals("a&#10;b&#9;c&#13;d", GrampsExport.esc("a\nb\tc\rd"));
		Assertions.assertEquals("", GrampsExport.esc(null));
	}

	@Test
	void anElementTextKeepsTheLineBreaksAndTabs(){
		Assertions.assertEquals("a\nb\tc", GrampsExport.escText("a\nb\tc"));
		Assertions.assertEquals("a&#13;b", GrampsExport.escText("a\rb"));
		Assertions.assertEquals("&lt;a&gt; &amp; &quot;b&quot;", GrampsExport.escText("<a> & \"b\""));
		Assertions.assertEquals("", GrampsExport.escText(null));
	}

	@Test
	void theCharactersThatXmlCannotHoldAreDropped(){
		Assertions.assertEquals("ab", GrampsExport.escText("a\u0001b\u0000"));
		Assertions.assertEquals("ab", GrampsExport.escText("a\uFFFEb\uFFFF"));
		//a lone surrogate goes, a valid pair is a code point and stays
		Assertions.assertEquals("ab", GrampsExport.escText("a\uD800b"));
		final String emoji = new String(Character.toChars(0x1F600));
		Assertions.assertEquals("a" + emoji + "b", GrampsExport.escText("a" + emoji + "b"));
	}

}

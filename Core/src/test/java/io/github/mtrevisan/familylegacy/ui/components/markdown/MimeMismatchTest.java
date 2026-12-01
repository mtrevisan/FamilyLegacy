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
package io.github.mtrevisan.familylegacy.ui.components.markdown;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class MimeMismatchTest{

	@Test
	void htmlDeclaredMarkdownIsReported(){
		Assertions.assertEquals(MimeMismatch.Kind.HTML_IN_MARKDOWN, MimeMismatch.check("text/markdown", "<p>Hello <b>world</b></p>"));
		Assertions.assertEquals(MimeMismatch.Kind.HTML_IN_MARKDOWN, MimeMismatch.check("text_markdown", "line<br/>line"));
	}

	@Test
	void markdownDeclaredHtmlIsReported(){
		Assertions.assertEquals(MimeMismatch.Kind.MARKDOWN_IN_HTML, MimeMismatch.check("text/html", "# Title\n\nsome **bold** text"));
		Assertions.assertEquals(MimeMismatch.Kind.MARKDOWN_IN_HTML, MimeMismatch.check("text/html", "- one\n- two"));
		Assertions.assertEquals(MimeMismatch.Kind.MARKDOWN_IN_HTML, MimeMismatch.check("text/html", "see [Ann](flef:I1)"));
	}

	@Test
	void aTextThatFitsIsNotReported(){
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check("text/markdown", "# Title\n\nsome **bold** text"));
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check("text/html", "<p>Hello</p>"));
	}

	@Test
	void markdownThatHoldsHtmlIsLeftAlone(){
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check("text/markdown", "# Title\n\nline<br>line"));
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check("text/html", "<p>**not** a mark</p>\n- x"));
	}

	@Test
	void plainTextAndNoTypeAreNeverReported(){
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check("text/plain", "<p>x</p> # y"));
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check(null, "<p>x</p>"));
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check("", "# x"));
	}

	@Test
	void anOrdinaryTextWithAnglesIsNotHtml(){
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check("text/markdown", "born <1850 and died >1900, a < b"));
		Assertions.assertEquals(MimeMismatch.Kind.NONE, MimeMismatch.check("text/html", "a plain sentence - with a dash"));
	}

}

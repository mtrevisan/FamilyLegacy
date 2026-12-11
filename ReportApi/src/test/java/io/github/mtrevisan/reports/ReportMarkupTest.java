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
package io.github.mtrevisan.reports;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


class ReportMarkupTest{

	@Test
	void linkWithoutTargetFunctionIsOnlyItsText(){
		Assertions.assertEquals("see Mario", ReportMarkup.inline("see [Mario](@I1@)", null));
		Assertions.assertEquals("see Mario", ReportMarkup.inline("see [Mario](@I1@)", id -> null));
	}

	@Test
	void linkTargetIsEscaped(){
		Assertions.assertEquals("<a href=\"p.html?a=1&amp;b=2&quot;#I1\">Mario</a>",
			ReportMarkup.inline("[Mario](@I1@)", id -> "p.html?a=1&b=2\"#" + id));
	}

	@Test
	void birthAsteriskIsNotItalic(){
		Assertions.assertEquals("*1850 Padova, *1852 Roma", ReportMarkup.inline("*1850 Padova, *1852 Roma", null));
		Assertions.assertEquals("(*1850-*1900)", ReportMarkup.inline("(*1850-*1900)", null));
		Assertions.assertEquals("*1850", ReportMarkup.inline("*1850", null));
	}

	@Test
	void spansFollowTheSameRulesAsTheMarkup(){
		Assertions.assertEquals(List.of(new ReportMarkup.Span("a ", false, false, false, null),
				new ReportMarkup.Span("b", true, false, false, null),
				new ReportMarkup.Span(" ", false, false, false, null),
				new ReportMarkup.Span("c", false, true, false, null),
				new ReportMarkup.Span(" ", false, false, false, null),
				new ReportMarkup.Span("d", false, false, true, null)),
			ReportMarkup.spans("a **b** *c* `d`"));
		//a lone asterisk is a literal
		Assertions.assertEquals(List.of(new ReportMarkup.Span("*1850 Padova, *1852 Roma", false, false, false, null)),
			ReportMarkup.spans("*1850 Padova, *1852 Roma"));
		//what is inside a code span is not Markdown
		Assertions.assertEquals(List.of(new ReportMarkup.Span("**x**", false, false, true, null)), ReportMarkup.spans("`**x**`"));
		Assertions.assertTrue(ReportMarkup.spans(null).isEmpty());
	}

	@Test
	void spansCarryTheLinkOfARecord(){
		Assertions.assertEquals(List.of(new ReportMarkup.Span("see ", false, false, false, null),
				new ReportMarkup.Span("Mario", false, false, false, "I1")),
			ReportMarkup.spans("see [Mario](@I1@)"));
	}

	@Test
	void italicAndBold(){
		Assertions.assertEquals("a <i>b</i> c", ReportMarkup.inline("a *b* c", null));
		Assertions.assertEquals("a <b>b</b> c", ReportMarkup.inline("a **b** c", null));
		Assertions.assertEquals("<i>x</i>.", ReportMarkup.inline("*x*.", null));
		Assertions.assertEquals("2*3*4", ReportMarkup.inline("2*3*4", null));
	}

	@Test
	void codeSpanIsNotMarkdown(){
		Assertions.assertEquals("<code>a*b*c</code> and <i>d</i>", ReportMarkup.inline("`a*b*c` and *d*", null));
		Assertions.assertEquals("<code>&lt;x&gt;</code>", ReportMarkup.inline("`<x>`", null));
	}

	@Test
	void plainKeepsLiteralAsterisks(){
		Assertions.assertEquals("*1850 Mario", ReportMarkup.plain("*1850 Mario"));
		Assertions.assertEquals("Mario Rossi code", ReportMarkup.plain("**Mario** *Rossi* `code`"));
		Assertions.assertEquals("Mario", ReportMarkup.plain("[Mario](@I1@)"));
		Assertions.assertEquals("", ReportMarkup.plain(null));
	}

	@Test
	void recordIds(){
		Assertions.assertEquals(List.of("I1", "F2"), ReportMarkup.recordIds("A [I1] and [F2] and [I1]"));
		Assertions.assertEquals("Mario Rossi", ReportMarkup.withoutRecordIds("Mario Rossi [I12]"));
		Assertions.assertEquals("Mario and Anna", ReportMarkup.withoutRecordIds("Mario [I1] and Anna [F2]"));
	}

	@Test
	void escapeDropsInvalidXmlCharacters(){
		Assertions.assertEquals("a&amp;b&lt;&gt;&quot;", ReportMarkup.escape("a&b<>\"\u0001"));
		Assertions.assertEquals("", ReportMarkup.escape(null));
	}


	@Test
	void underscoresAreEmphasisButNotInsideAWord(){
		Assertions.assertEquals("<i>x</i> and <b>y</b>", ReportMarkup.inline("_x_ and __y__", null));
		Assertions.assertEquals("snake_case_name and 2 _ 3 _ 4", ReportMarkup.inline("snake_case_name and 2 _ 3 _ 4", null));
	}

	@Test
	void boldAndItalicTogether(){
		//(a run is wrapped once: the italic outside the bold)
		Assertions.assertEquals("<i><b>x</b></i>", ReportMarkup.inline("***x***", null));
		Assertions.assertEquals("<i><b>x</b></i>", ReportMarkup.inline("___x___", null));
	}

	@Test
	void strikethroughHighlightSuperscriptAndSubscript(){
		Assertions.assertEquals("a <s>b</s> c", ReportMarkup.inline("a ~~b~~ c", null));
		Assertions.assertEquals("a <mark>b</mark> c", ReportMarkup.inline("a ==b== c", null));
		Assertions.assertEquals("x<sup>2</sup> and H<sub>2</sub>O", ReportMarkup.inline("x^2^ and H~2~O", null));
		//(a lone mark is a literal, as the circa of a date)
		Assertions.assertEquals("~1850 and ~1860", ReportMarkup.inline("~1850 and ~1860", null));
		Assertions.assertEquals("a ~~ b", ReportMarkup.inline("a ~~ b", null));
	}

	@Test
	void marksCanBeNested(){
		Assertions.assertEquals("<s><b>x</b></s>", ReportMarkup.inline("~~**x**~~", null));
		Assertions.assertEquals("<i><b>x</b></i><b> y</b>", ReportMarkup.inline("**_x_ y**", null));
	}

	@Test
	void linksToAnAddress(){
		Assertions.assertEquals("<a href=\"https://x.org/a?b=1&amp;c=2\">a site</a>", ReportMarkup.inline("[a site](https://x.org/a?b=1&c=2)", null));
		Assertions.assertEquals("see <a href=\"https://x.org\">https://x.org</a>.", ReportMarkup.inline("see <https://x.org>.", null));
		Assertions.assertEquals("see <a href=\"https://x.org/p\">https://x.org/p</a>, then", ReportMarkup.inline("see https://x.org/p, then", null));
		//(an address inside the text of a link is not a second link)
		Assertions.assertEquals("<a href=\"https://y.org\">https://x.org</a>", ReportMarkup.inline("[https://x.org](https://y.org)", null));
	}

	@Test
	void aBreakOfTheLine(){
		Assertions.assertEquals("one<br/>two", ReportMarkup.inline("one" + ReportMarkup.LINE_BREAK + "two", null));
		Assertions.assertEquals("one two", ReportMarkup.plain("one" + ReportMarkup.LINE_BREAK + "two"));
		final List<ReportMarkup.Span> spans = ReportMarkup.spans("one" + ReportMarkup.LINE_BREAK + "two");
		Assertions.assertEquals(3, spans.size());
		Assertions.assertTrue(spans.get(1).lineBreak());
	}

	@Test
	void spansCarryTheNewStyles(){
		final List<ReportMarkup.Span> spans = ReportMarkup.spans("a ~~b~~ ==c== ^d^ ~e~ [f](https://x.org)");
		Assertions.assertTrue(spans.stream().anyMatch(span -> span.text().equals("b") && span.strike()));
		Assertions.assertTrue(spans.stream().anyMatch(span -> span.text().equals("c") && span.highlight()));
		Assertions.assertTrue(spans.stream().anyMatch(span -> span.text().equals("d") && span.superscript()));
		Assertions.assertTrue(spans.stream().anyMatch(span -> span.text().equals("e") && span.subscript()));
		Assertions.assertTrue(spans.stream().anyMatch(span -> span.text().equals("f") && "https://x.org".equals(span.url())));
	}

	@Test
	void paragraphsAreSplitAtTheEmptyLinesAndStripped(){
		Assertions.assertEquals(List.of("a", "b c", "d"), ReportMarkup.paragraphs("a\n\n b c \n\n\n\n\n\nd\n\n"));
		Assertions.assertEquals(List.of(), ReportMarkup.paragraphs(null));
		Assertions.assertEquals(List.of(), ReportMarkup.paragraphs("  \n\n "));
	}

	@Test
	void plainDropsTheNewMarks(){
		Assertions.assertEquals("a b c d e f", ReportMarkup.plain("a ~~b~~ ==c== ^d^ ~e~ [f](https://x.org)"));
	}

}

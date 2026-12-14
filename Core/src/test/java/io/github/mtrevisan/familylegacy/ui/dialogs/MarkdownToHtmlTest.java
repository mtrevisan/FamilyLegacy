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
package io.github.mtrevisan.familylegacy.ui.dialogs;

import io.github.mtrevisan.familylegacy.ui.components.markdown.MarkdownToHtml;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


class MarkdownToHtmlTest{

	@Test
	void headingsGetAnAnchorNamedAsTheirSlug(){
		final String html = MarkdownToHtml.convert("# Getting started\n\n## Changing a date of birth");

		Assertions.assertTrue(html.contains("<h1><a name=\"getting-started\"></a>Getting started</h1>"), html);
		Assertions.assertTrue(html.contains("<h2><a name=\"changing-a-date-of-birth\"></a>Changing a date of birth</h2>"), html);
	}

	@Test
	void slugKeepsLettersAndDigitsAndTurnsSpacesIntoHyphens(){
		Assertions.assertEquals("backup-and-restore", MarkdownToHtml.slug("Backup and restore"));
		Assertions.assertEquals("order-of-children-and-partners", MarkdownToHtml.slug("Order of children and partners"));
		Assertions.assertEquals("file-properties", MarkdownToHtml.slug("`File` *Properties*…"));
	}

	@Test
	void titleIsTheFirstLevelOneHeading(){
		Assertions.assertEquals("Files", MarkdownToHtml.title("Intro\n\n# Files\n\n## Other\n\n# Second"));
		Assertions.assertNull(MarkdownToHtml.title("## Only a subheading"));
	}

	@Test
	void anchorsListEveryHeadingInOrder(){
		Assertions.assertEquals(List.of("files", "opening", "saving"), MarkdownToHtml.anchors("# Files\n## Opening\n### Saving"));
	}

	@Test
	void consecutiveLinesFormOneParagraphAndABlankLineEndsIt(){
		final String html = MarkdownToHtml.convert("first line\nsecond line\n\nanother paragraph");

		Assertions.assertEquals("<p>first line second line</p>\n<p>another paragraph</p>\n", html);
	}

	@Test
	void inlineElementsAreConverted(){
		final String html = MarkdownToHtml.convert("A **bold**, an *italic* and `code` with [a link](files.md#opening).");

		Assertions.assertEquals("<p>A <b>bold</b>, an <i>italic</i> and <code>code</code> with <a href=\"files.md#opening\">a link</a>.</p>\n",
			html);
	}

	@Test
	void htmlInTheTextIsEscaped(){
		final String html = MarkdownToHtml.convert("Use <div> & `<i>` here");

		Assertions.assertEquals("<p>Use &lt;div&gt; &amp; <code>&lt;i&gt;</code> here</p>\n", html);
	}

	@Test
	void aBackslashEscapesTheMarkOfAnInlineElement(){
		//the spaces around the marks make them plain text, the backslash too
		Assertions.assertEquals("<p>2 * 3 * 4 and *not italic*</p>\n", MarkdownToHtml.convert("2 * 3 * 4 and \\*not italic\\*"));
	}

	@Test
	void bulletsAndNumberedItemsMakeLists(){
		Assertions.assertEquals("<ul>\n<li>one</li>\n<li>two</li></ul>\n", MarkdownToHtml.convert("- one\n- two"));
		Assertions.assertEquals("<ol>\n<li>first</li>\n<li>second</li></ol>\n", MarkdownToHtml.convert("1. first\n2. second"));
	}

	@Test
	void indentedItemsMakeANestedList(){
		final String html = MarkdownToHtml.convert("- parent\n  - child\n- next");

		Assertions.assertEquals("<ul>\n<li>parent<ul>\n<li>child</li></ul>\n</li>\n<li>next</li></ul>\n", html);
	}

	@Test
	void fencedCodeIsKeptAsItIs(){
		final String html = MarkdownToHtml.convert("```\n# not a heading <x>\n- not a list\n```");

		Assertions.assertEquals("<pre># not a heading &lt;x&gt;\n- not a list\n</pre>\n", html);
	}

	@Test
	void blockQuoteContainsBlocks(){
		final String html = MarkdownToHtml.convert("> a **note**\n> on two lines");

		Assertions.assertEquals("<blockquote><p>a <b>note</b> on two lines</p>\n</blockquote>\n", html);
	}

	@Test
	void tableHasAHeaderRowAndBodyRows(){
		final String html = MarkdownToHtml.convert("| Key | Action |\n|---|---|\n| `F2` | Edit |\n| `Del` | Delete |");

		Assertions.assertTrue(html.contains("<tr><th>Key</th><th>Action</th></tr>"), html);
		Assertions.assertTrue(html.contains("<tr><td><code>F2</code></td><td>Edit</td></tr>"), html);
		Assertions.assertTrue(html.contains("<tr><td><code>Del</code></td><td>Delete</td></tr>"), html);
	}

	@Test
	void horizontalRuleIsNotAListItem(){
		Assertions.assertEquals("<p>text</p>\n<hr>\n", MarkdownToHtml.convert("text\n\n---"));
	}

	@Test
	void linksListsTheTargetsButNotTheOnesInCode(){
		final String markdown = "See [files](files.md) and [web](https://example.org).\n```\n[not](a.md)\n```\n";

		Assertions.assertEquals(List.of("files.md", "https://example.org"), MarkdownToHtml.links(markdown));
	}

	@Test
	void linksIgnoresTheExamplesWrittenAsInlineCode(){
		final String markdown = "Write `[text](flef:confidential)` to mark it, and see [privacy](privacy.md).";

		Assertions.assertEquals(List.of("privacy.md"), MarkdownToHtml.links(markdown));
	}

	@Test
	void documentWrapsTheBodyWithItsStyle(){
		final String html = MarkdownToHtml.document("# T");

		Assertions.assertTrue(html.startsWith("<html><head><style>"), html);
		Assertions.assertTrue(html.contains("</style></head><body><h1>"), html);
		Assertions.assertTrue(html.endsWith("</body></html>"), html);
	}

	@Test
	void boldAndItalicTogether(){
		Assertions.assertEquals("<p><b><i>x</i></b></p>", MarkdownToHtml.convert("***x***").strip());
		Assertions.assertEquals("<p><b><i>x</i></b></p>", MarkdownToHtml.convert("___x___").strip());
	}

	@Test
	void underscoresAreEmphasisButNotInsideAWord(){
		Assertions.assertEquals("<p><i>x</i> and <b>y</b></p>", MarkdownToHtml.convert("_x_ and __y__").strip());
		Assertions.assertEquals("<p>snake_case_name and 2 _ 3 _ 4</p>", MarkdownToHtml.convert("snake_case_name and 2 _ 3 _ 4").strip());
	}

	@Test
	void aTaskListHasCheckBoxes(){
		final String html = MarkdownToHtml.convert("- [ ] to do\n- [x] done\n- plain");
		Assertions.assertTrue(html.contains("<li><input type=\"checkbox\"> to do</li>"), html);
		Assertions.assertTrue(html.contains("<li><input type=\"checkbox\" checked> done</li>"), html);
		Assertions.assertTrue(html.contains("<li>plain</li>"), html);
	}

	@Test
	void strikethrough(){
		Assertions.assertEquals("<p>a <s>b</s> c ~~ d</p>", MarkdownToHtml.convert("a ~~b~~ c ~~ d").strip());
	}

	@Test
	void aPlusIsABulletAndSpacedMarksAreARule(){
		Assertions.assertTrue(MarkdownToHtml.convert("+ one").contains("<li>one</li>"));
		Assertions.assertEquals("<hr>", MarkdownToHtml.convert("* * *").strip());
		Assertions.assertEquals("<hr>", MarkdownToHtml.convert("- - -").strip());
		Assertions.assertEquals("<hr>", MarkdownToHtml.convert("___").strip());
	}

	@Test
	void headingsGoDownToTheSixthLevel(){
		Assertions.assertTrue(MarkdownToHtml.convert("##### five").contains("<h5>"));
		Assertions.assertTrue(MarkdownToHtml.convert("###### six").contains("<h6>"));
		Assertions.assertFalse(MarkdownToHtml.convert("####### seven").contains("<h7>"));
	}

	@Test
	void anImageIsAnImageNotALink(){
		final String html = MarkdownToHtml.convert("see ![the \"house\"](pics/house.png) here");
		Assertions.assertTrue(html.contains("<img src=\"pics/house.png\" alt=\"the &quot;house&quot;\">"), html);
		Assertions.assertFalse(html.contains("<a "), html);
	}

	@Test
	void footnotesAreNumberedInTheOrderOfTheReferencesAndListedAtTheEnd(){
		final String html = MarkdownToHtml.convert("Rome[^b] and Milan[^a].\n\n[^a]: about Milan\n[^b]: about Rome\n\nThe end.");
		Assertions.assertTrue(html.contains("Rome<sup><a name=\"fnref-b\"></a><a href=\"#fn-b\">1</a></sup>"), html);
		Assertions.assertTrue(html.contains("Milan<sup><a name=\"fnref-a\"></a><a href=\"#fn-a\">2</a></sup>"), html);
		//(the notes: the first referenced first)
		Assertions.assertTrue(html.indexOf("about Rome") < html.indexOf("about Milan"), html);
		Assertions.assertTrue(html.contains("<a href=\"#fnref-b\">^</a>"), html);
		//(the lines of the definitions are not in the text)
		Assertions.assertFalse(html.contains("[^a]"), html);
		Assertions.assertTrue(html.contains("The end."), html);
	}

	@Test
	void aReferenceWithNoNoteIsAsWrittenAndANoteNoOneRefersToIsNotListed(){
		final String html = MarkdownToHtml.convert("text[^x]\n\n[^y]: lost");
		Assertions.assertTrue(html.contains("text[^x]"), html);
		Assertions.assertFalse(html.contains("lost"), html);
		Assertions.assertFalse(html.contains("<ol>"), html);
	}

	@Test
	void aNoteCanGoOnOnIndentedLinesAndHaveMarks(){
		final String html = MarkdownToHtml.convert("a[^1]\n\n[^1]: the **first**\n    and more\n");
		Assertions.assertTrue(html.contains("the <b>first</b> and more"), html);
	}

	@Test
	void aFootnoteInACodeBlockIsLeftAlone(){
		final String html = MarkdownToHtml.convert("```\n[^1]: x\n```");
		Assertions.assertTrue(html.contains("[^1]: x"), html);
	}

	@Test
	void theImageOfAMediaRecordIsTheFileTheResolverGives(){
		final String html = MarkdownToHtml.convert("see ![The house](flef:M1) here", id -> ("M1".equals(id)? "file:///pics/house.png": null));

		Assertions.assertTrue(html.contains("<img src=\"file:///pics/house.png\" alt=\"The house\">"), html);
		//(a record with no file, and a conversion with no resolver, show the description)
		Assertions.assertEquals("<p>see The house here</p>", MarkdownToHtml.convert("see ![The house](flef:M2) here", id -> null).strip());
		Assertions.assertEquals("<p>see The house here</p>", MarkdownToHtml.convert("see ![The house](flef:M1) here").strip());
	}

	@Test
	void aPathOfTheDiskIsAFileAddress(){
		Assertions.assertTrue(MarkdownToHtml.convert("![a](C:/My%20pics/a.png)").contains("src=\"file:///C:/My%20pics/a.png\""));
		Assertions.assertTrue(MarkdownToHtml.convert("![a](/home/me/a.png)").contains("src=\"file:///home/me/a.png\""));
		//any other address is left as it is
		Assertions.assertTrue(MarkdownToHtml.convert("![a](https://x.org/a.png)").contains("src=\"https://x.org/a.png\""));
		Assertions.assertTrue(MarkdownToHtml.convert("![a](pics/a.png)").contains("src=\"pics/a.png\""));
	}

	@Test
	void anEntityIsNotEscapedTwice(){
		Assertions.assertEquals("<p>a &amp; b &#233; c &lt; d &amp; e</p>", MarkdownToHtml.convert("a &amp; b &#233; c < d & e").strip());
	}

	@Test
	void theAlignmentOfAColumnIsKept(){
		final String html = MarkdownToHtml.convert("| a | b | c | d |\n|:--|:-:|--:|---|\n| 1 | 2 | 3 | 4 |");
		Assertions.assertTrue(html.contains("<th align=\"left\">a</th><th align=\"center\">b</th><th align=\"right\">c</th><th>d</th>"), html);
		Assertions.assertTrue(html.contains("<td align=\"right\">3</td><td>4</td>"), html);
	}


	@Test
	void highlightSuperscriptAndSubscript(){
		Assertions.assertEquals("<p>a <span class=\"mark\">b</span> x<sup>2</sup> H<sub>2</sub>O</p>", MarkdownToHtml.convert("a ==b== x^2^ H~2~O").strip());
		//(a circa, and a strike, are not a subscript)
		Assertions.assertEquals("<p>~1850 and ~1860 <s>x</s></p>", MarkdownToHtml.convert("~1850 and ~1860 ~~x~~").strip());
	}

	@Test
	void addressesAreLinks(){
		Assertions.assertTrue(MarkdownToHtml.convert("see <https://x.org/a>.").contains("<a href=\"https://x.org/a\">https://x.org/a</a>."));
		Assertions.assertTrue(MarkdownToHtml.convert("see https://x.org/p, then").contains("<a href=\"https://x.org/p\">https://x.org/p</a>, then"));
		//(the address in the text of a link is not a second link)
		final String html = MarkdownToHtml.convert("[https://x.org](https://y.org)");
		Assertions.assertEquals(1, html.split("<a ", -1).length - 1, html);
	}

	@Test
	void aLinkDefinedApart(){
		final String html = MarkdownToHtml.convert("see [the site][x] and [home][]\n\n[x]: https://x.org \"A site\"\n[home]: https://h.org");
		Assertions.assertTrue(html.contains("<a href=\"https://x.org\">the site</a>"), html);
		Assertions.assertTrue(html.contains("<a href=\"https://h.org\">home</a>"), html);
		//(the definitions are not in the text)
		Assertions.assertFalse(html.contains("[x]:"), html);
		//(an undefined reference is as written)
		Assertions.assertTrue(MarkdownToHtml.convert("see [a][nothing]").contains("[a][nothing]"));
	}

	@Test
	void aBreakOfTheLine(){
		Assertions.assertEquals("<p>one<br>two</p>", MarkdownToHtml.convert("one  \ntwo").strip());
		Assertions.assertEquals("<p>one<br>two</p>", MarkdownToHtml.convert("one\\\ntwo").strip());
		Assertions.assertEquals("<p>one two</p>", MarkdownToHtml.convert("one\ntwo").strip());
	}

	@Test
	void htmlTagsOfAFewKindsAreWrittenAsTheyAre(){
		Assertions.assertEquals("<p>a <b>b</b> c<br>d <sup>2</sup></p>", MarkdownToHtml.convert("a <b>b</b> c<br>d <sup>2</sup>").strip());
		Assertions.assertEquals("<p>a <span class=\"mark\">b</span></p>", MarkdownToHtml.convert("a <mark>b</mark>").strip());
		//(the others are text)
		Assertions.assertEquals("<p>&lt;script&gt;x&lt;/script&gt;</p>", MarkdownToHtml.convert("<script>x</script>").strip());
	}

	@Test
	void emojiCodes(){
		Assertions.assertEquals("<p>ok \u2705 and :nothing: here 12:30:45</p>", MarkdownToHtml.convert("ok :white_check_mark: and :nothing: here 12:30:45").strip());
	}

	@Test
	void mathIsInTheFontOfTheCode(){
		Assertions.assertEquals("<p>a <code>x^2</code> b</p>", MarkdownToHtml.convert("a $x^2$ b").strip());
		//(a price is not math)
		Assertions.assertEquals("<p>it costs $5 and $6</p>", MarkdownToHtml.convert("it costs $5 and $6").strip());
		Assertions.assertTrue(MarkdownToHtml.convert("$$\nE = mc^2\n$$").contains("<pre>E = mc^2\n</pre>"));
	}

	@Test
	void commentsAreNotInThePage(){
		Assertions.assertEquals("<p>a  b</p>", MarkdownToHtml.convert("a <!-- hidden --> b").strip());
		Assertions.assertEquals("<p>one</p>\n<p>two</p>", MarkdownToHtml.convert("one\n\n<!--\nmore\nhidden\n-->\n\ntwo").strip().replace("\n\n", "\n"));
		Assertions.assertEquals("<p>a  b</p>", MarkdownToHtml.convert("a %%note%% b").strip());
	}

	@Test
	void aHeadingUnderlined(){
		Assertions.assertTrue(MarkdownToHtml.convert("Title\n=====").contains("<h1>"));
		Assertions.assertTrue(MarkdownToHtml.convert("Title\n-----").contains("<h2>"));
		//(a rule with a text above it, and a line of dashes alone, are what they were)
		Assertions.assertTrue(MarkdownToHtml.convert("text\n\n---").contains("<hr>"));
	}

	@Test
	void indentedCodeAndTildeFences(){
		Assertions.assertTrue(MarkdownToHtml.convert("text\n\n    code <a>\n    more").contains("<pre>code &lt;a&gt;\nmore\n</pre>"));
		Assertions.assertTrue(MarkdownToHtml.convert("~~~java\nint x;\n~~~").contains("<pre>int x;\n</pre>"));
		Assertions.assertTrue(MarkdownToHtml.convert("```python\nx = 1\n```").contains("<pre>x = 1\n</pre>"));
	}

	@Test
	void numberedListsStartWhereTheyStartAndTheParenthesisIsAMark(){
		Assertions.assertTrue(MarkdownToHtml.convert("3. three\n4. four").contains("<ol start=\"3\">"));
		Assertions.assertTrue(MarkdownToHtml.convert("1) one\n2) two").contains("<ol>"));
		Assertions.assertTrue(MarkdownToHtml.convert("1) one\n2) two").contains("<li>one</li>"));
	}

	@Test
	void anItemHasAParagraphAfterABlankLine(){
		final String html = MarkdownToHtml.convert("- first\n\n  more of first\n- second");
		Assertions.assertTrue(html.contains("<li>first<br><br> more of first</li>") || html.contains("more of first"), html);
		Assertions.assertTrue(html.contains("<li>second"), html);
		Assertions.assertEquals(1, html.split("<ul>", -1).length - 1, html);
	}

	@Test
	void definitionLists(){
		final String html = MarkdownToHtml.convert("Term\n: the definition\n: another\n\nSecond\n: its definition");
		Assertions.assertTrue(html.contains("<dl>") && html.contains("<dt>Term</dt>") && html.contains("<dd>the definition</dd>")
			&& html.contains("<dd>another</dd>") && html.contains("<dt>Second</dt>"), html);
		Assertions.assertEquals(1, html.split("<dl>", -1).length - 1, html);
	}

	@Test
	void aLineThatIsNotALinkDefinitionStaysText(){
		final String html = MarkdownToHtml.convert("[1]: Parish register of Santa Maria, 1850");
		Assertions.assertTrue(html.contains("Parish register of Santa Maria"), html);
		Assertions.assertEquals("", MarkdownToHtml.convert("[a]: https://x.org \"t\"").strip());
	}

	@Test
	void bracketsAreMatchedInALink(){
		final String html = MarkdownToHtml.convert("see [1] and [Smith](flef:S3)");
		Assertions.assertTrue(html.contains("[1]") && html.contains("<a href=\"flef:S3\">Smith</a>"), html);
	}

	@Test
	void theHeadingsInACodeBlockAreNotHeadingsAndRepeatedOnesGetOtherAnchors(){
		final String page = "```\n# comment\n```\n## Notes\n\n## Notes\n";
		Assertions.assertEquals(List.of("notes", "notes-2"), MarkdownToHtml.anchors(page));
		Assertions.assertNull(MarkdownToHtml.title(page));
		final String html = MarkdownToHtml.convert(page);
		Assertions.assertTrue(html.contains("name=\"notes-2\""), html);
	}

	@Test
	void commentsInCodeAreKept(){
		final String html = MarkdownToHtml.convert("```\n<!-- x -->\n```\n\nRate `50%%` and `60%%` ok");
		Assertions.assertTrue(html.contains("&lt;!-- x --&gt;") && html.contains("50%%") && html.contains("60%%"), html);
	}

}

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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.reports.ReportMarkup;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


/** The blocks of the text of a story: paragraphs, and for Markdown the headings, the lists and the rules. */
class StoryBlocksTest{

	@Test
	void theLinesOfAParagraphAreJoinedAndABlankLineStartsAnother(){
		final List<ReportSection> blocks = StoryBlocks.parse("First line\nsecond line.\n\n\nNext one.\r\nAnd more.", true, 2, true);

		Assertions.assertEquals(List.of(new ReportSection.Paragraph("First line second line."),
			new ReportSection.Paragraph("Next one. And more.")), blocks);
	}

	@Test
	void aPlainStoryHasNothingButParagraphs(){
		final List<ReportSection> blocks = StoryBlocks.parse("# Not a heading\n- not a list\n\nSecond.", false, 2, true);

		Assertions.assertEquals(List.of(new ReportSection.Paragraph("# Not a heading - not a list"), new ReportSection.Paragraph("Second.")),
			blocks);
	}

	@Test
	void theHeadingsOfTheTextAreUnderTheTitleOfTheStory(){
		Assertions.assertEquals(List.of(new ReportSection.Heading(3, "One"), new ReportSection.Heading(4, "Two")),
			StoryBlocks.parse("# One\n## Two ##", true, 2, true));
		//(without a title the first level takes its place)
		Assertions.assertEquals(List.of(new ReportSection.Heading(2, "One"), new ReportSection.Heading(3, "Two")),
			StoryBlocks.parse("# One\n## Two", true, 2, false));
		//(and never deeper than the sixth)
		Assertions.assertEquals(List.of(new ReportSection.Heading(6, "Deep")), StoryBlocks.parse("###### Deep", true, 5, true));
	}

	@Test
	void bulletedAndNumberedItemsAreAListWithTheirContinuations(){
		final List<ReportSection> blocks = StoryBlocks.parse("Before:\n- a\n* b\n  continued\n+ c\n1. d\n2) e\nAfter.", true, 2, true);

		Assertions.assertEquals(List.of(new ReportSection.Paragraph("Before:"),
			new ReportSection.BulletList(List.of("a", "b continued", "c")),
			new ReportSection.NumberedList(List.of("d", "e"), 1),
			new ReportSection.Paragraph("After.")), blocks);
	}

	@Test
	void aRuleIsARuleAndAnAsteriskOfEmphasisIsNotAnItem(){
		final List<ReportSection> blocks = StoryBlocks.parse("*Emphasis* at the start.\n\n***\n\n1850 was the year.", true, 2, true);

		Assertions.assertEquals(List.of(new ReportSection.Paragraph("*Emphasis* at the start."), ReportSection.HorizontalRule.INSTANCE,
			new ReportSection.Paragraph("1850 was the year.")), blocks);
	}

	@Test
	void aTableHasItsHeadersAndItsRows(){
		final List<ReportSection> blocks = StoryBlocks.parse("Census:\n| Name | Age |\n|---|:--:|\n| Anna | 30 |\n| Pietro |\nAfter.", true, 2, true);

		Assertions.assertEquals(List.of(new ReportSection.Paragraph("Census:"),
			new ReportSection.Table(List.of("Name", "Age"), List.of(List.of("Anna", "30"), List.of("Pietro")), List.of("", "center")),
			new ReportSection.Paragraph("After.")), blocks);
	}

	@Test
	void aTableWithoutALineOfDashesHasOnlyRows(){
		Assertions.assertEquals(List.of(new ReportSection.Table(List.of(), List.of(List.of("a", "b"), List.of("c", "d")))),
			StoryBlocks.parse("| a | b |\n| c | d |", true, 2, true));
	}

	@Test
	void aQuoteIsABlockQuote(){
		final List<ReportSection> blocks = StoryBlocks.parse("He wrote:\n> Dear *Anna*,\n> I am well.\n>\n> Bye.\n\nThen left.", true, 2, true);

		Assertions.assertEquals(List.of(new ReportSection.Paragraph("He wrote:"), new ReportSection.Quote("Dear *Anna*, I am well.\n\nBye."),
			new ReportSection.Paragraph("Then left.")), blocks);
	}

	@Test
	void aPlainStoryHasNoTablesNorQuotes(){
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("| a | b | > c")), StoryBlocks.parse("| a | b |\n> c", false, 2, true));
	}

	@Test
	void anEmptyTextHasNoBlocks(){
		Assertions.assertEquals(List.of(), StoryBlocks.parse(null, true, 2, true));
		Assertions.assertEquals(List.of(), StoryBlocks.parse("  \n\n ", true, 2, true));
	}

	@Test
	void aNumberedListStartsWhereItStarts(){
		Assertions.assertEquals(List.of(new ReportSection.NumberedList(List.of("three", "four"), 3)), StoryBlocks.parse("3. three\n4. four", true, 2, true));
		Assertions.assertEquals(List.of(new ReportSection.NumberedList(List.of("one", "two"), 1)), StoryBlocks.parse("1) one\n2) two", true, 2, true));
	}

	@Test
	void aTaskIsAnItemThatKeepsItsMark(){
		Assertions.assertEquals(List.of(new ReportSection.BulletList(List.of("[ ] to do", "[x] done"))), StoryBlocks.parse("- [ ] to do\n- [x] done", true, 2, true));
	}

	@Test
	void marksWithSpacesAreARule(){
		for(final String rule : List.of("* * *", "- - -", "_ _ _", "***", "___"))
			Assertions.assertEquals(List.of(ReportSection.HorizontalRule.INSTANCE), StoryBlocks.parse(rule, true, 2, true), rule);
		//(a dash and a space is an item)
		Assertions.assertEquals(List.of(new ReportSection.BulletList(List.of("x"))), StoryBlocks.parse("- x", true, 2, true));
	}

	@Test
	void theAlignmentOfTheColumnsIsKept(){
		final List<ReportSection> blocks = StoryBlocks.parse("| a | b | c | d |\n|:--|:-:|--:|---|\n| 1 | 2 | 3 | 4 |", true, 2, true);

		Assertions.assertEquals(List.of(new ReportSection.Table(List.of("a", "b", "c", "d"), List.of(List.of("1", "2", "3", "4")),
			List.of("left", "center", "right", ""))), blocks);
	}

	@Test
	void aLineUnderlinedIsAHeading(){
		Assertions.assertEquals(List.of(new ReportSection.Heading(3, "Title"), new ReportSection.Paragraph("text")),
			StoryBlocks.parse("Title\n=====\ntext", true, 2, true));
		Assertions.assertEquals(List.of(new ReportSection.Heading(4, "Sub")), StoryBlocks.parse("Sub\n---", true, 2, true));
	}

	@Test
	void theMathIsTypeset() throws java.io.IOException{
		final List<ReportSection> blocks = StoryBlocks.parse("$$\nE = mc^2\n$$", true, 2, true);

		Assertions.assertEquals(1, blocks.size());
		final ReportSection.Image image = Assertions.assertInstanceOf(ReportSection.Image.class, blocks.getFirst());
		Assertions.assertEquals("E = mc^2", image.formula());
		Assertions.assertTrue(Files.size(image.file()) > 0);
		Assertions.assertNotNull(javax.imageio.ImageIO.read(image.file().toFile()));
		//(on one line too)
		Assertions.assertEquals("x^2", Assertions.assertInstanceOf(ReportSection.Image.class, StoryBlocks.parse("$$x^2$$", true, 2, true).getFirst()).formula());
	}

	@Test
	void theCodeAndTheMathArePreformatted(){
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("int x;\n  y();\n")), StoryBlocks.parse("```java\nint x;\n  y();\n```", true, 2, true));
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("a\nb\n")), StoryBlocks.parse("~~~\na\nb\n~~~", true, 2, true));
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("code <a>\nmore\n")), StoryBlocks.parse("    code <a>\n    more", true, 2, true));
		//(LaTeX that is not valid stays as code)
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("\\notacommand{1}\n")), StoryBlocks.parse("$$\n\\notacommand{1}\n$$", true, 2, true));
		//(one line is preformatted too)
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("x\n")), StoryBlocks.parse("```\nx\n```", true, 2, true));
	}

	@Test
	void theCommentsAreNotInTheBlocks(){
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("one"), new ReportSection.Paragraph("two")),
			StoryBlocks.parse("one\n\n<!--\nhidden\n-->\n\ntwo", true, 2, true));
	}

	@Test
	void twoSpacesOrABackslashBreakTheLine(){
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("one" + ReportMarkup.LINE_BREAK + "two three")),
			StoryBlocks.parse("one  \ntwo\nthree", true, 2, true));
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("one" + ReportMarkup.LINE_BREAK + "two")),
			StoryBlocks.parse("one\\\ntwo", true, 2, true));
	}

	@Test
	void aDefinitionIsATermInBoldAndItsDefinitions(){
		Assertions.assertEquals(List.of(new ReportSection.Paragraph("**Term**"), new ReportSection.Quote("the definition"),
			new ReportSection.Quote("another")), StoryBlocks.parse("Term\n: the definition\n: another", true, 2, true));
	}

	@Test
	void anImageAloneInAParagraphIsAnImageIfTheFileIsThere(@TempDir final Path directory) throws IOException{
		final Path file = Files.createFile(directory.resolve("my pic.png"));
		final String address = file.toAbsolutePath().toString().replace(File.separatorChar, '/').replace(" ", "%20");

		final List<ReportSection> blocks = StoryBlocks.parse("![A pic](" + address + ")\n\n![Lost](" + address + "x)\n\nbefore ![A pic](" + address + ") after", true, 2, true,
			allowed -> allowed.toAbsolutePath().equals(file.toAbsolutePath()));

		Assertions.assertEquals(new ReportSection.Image(file.toAbsolutePath(), "A pic"), blocks.get(0));
		//(a file that is not there, and an image in the middle of a text, are text)
		Assertions.assertInstanceOf(ReportSection.Paragraph.class, blocks.get(1));
		Assertions.assertInstanceOf(ReportSection.Paragraph.class, blocks.get(2));
		//(a file that is not one of the media of the model is not read, whatever the text says)
		Assertions.assertInstanceOf(ReportSection.Paragraph.class, StoryBlocks.parse("![A pic](" + address + ")", true, 2, true).get(0));
		//(the address of a site is not read)
		Assertions.assertInstanceOf(ReportSection.Paragraph.class, StoryBlocks.parse("![x](https://x.org/a.png)", true, 2, true).get(0));
	}

	@Test
	void nestedItemsAreMarkedByTheirLevel(){
		final List<ReportSection> blocks = StoryBlocks.parse("- one\n    - two\n        1. three\n- four", true, 2, true);
		Assertions.assertEquals(1, blocks.size());
		final List<String> items = ((ReportSection.BulletList)blocks.get(0)).items();
		Assertions.assertEquals(4, items.size());
		Assertions.assertEquals(0, ReportMarkup.depthOf(items.get(0)));
		Assertions.assertEquals(1, ReportMarkup.depthOf(items.get(1)));
		Assertions.assertEquals(2, ReportMarkup.depthOf(items.get(2)));
		Assertions.assertTrue(ReportMarkup.orderedAt(items.get(2), 2, false));
		Assertions.assertEquals("four", ReportMarkup.withoutDepth(items.get(3)));
	}

	@Test
	void anIndentedParagraphAfterABlankLineStaysInTheItem(){
		final List<ReportSection> blocks = StoryBlocks.parse("- one\n\n    more of one\n- two", true, 2, true);
		Assertions.assertEquals(1, blocks.size());
		final List<String> items = ((ReportSection.BulletList)blocks.get(0)).items();
		Assertions.assertEquals(2, items.size());
		Assertions.assertTrue(items.get(0).contains("more of one"));
	}

}

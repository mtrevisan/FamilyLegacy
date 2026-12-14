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


class MarkdownFormatterTest{

	/** Applies the edit and returns the text with the selection shown between [[ and ]]. */
	private static String show(final String text, final MarkdownFormatter.Edit edit){
		Assertions.assertNotNull(edit);
		final String result = edit.applyTo(text);
		return result.substring(0, edit.selectionStart()) + "[[" + result.substring(edit.selectionStart(), edit.selectionEnd()) + "]]"
			+ result.substring(edit.selectionEnd());
	}


	@Test
	void boldWrapsTheSelectionAndTakesItAway(){
		Assertions.assertEquals("a **[[bc]]** d", show("a bc d", MarkdownFormatter.toggleWrap("a bc d", 2, 4, "**")));
		//selection inside the markers
		Assertions.assertEquals("a [[bc]] d", show("a **bc** d", MarkdownFormatter.toggleWrap("a **bc** d", 4, 6, "**")));
		//selection with the markers
		Assertions.assertEquals("a [[bc]] d", show("a **bc** d", MarkdownFormatter.toggleWrap("a **bc** d", 2, 8, "**")));
	}

	@Test
	void strikethroughWrapsAndTakesAway(){
		Assertions.assertEquals("a ~~[[bc]]~~ d", show("a bc d", MarkdownFormatter.toggleWrap("a bc d", 2, 4, "~~")));
		Assertions.assertEquals("a [[bc]] d", show("a ~~bc~~ d", MarkdownFormatter.toggleWrap("a ~~bc~~ d", 4, 6, "~~")));
		Assertions.assertEquals("a [[bc]] d", show("a ~~bc~~ d", MarkdownFormatter.toggleWrap("a ~~bc~~ d", 2, 8, "~~")));
		//(with no selection the caret goes between the marks)
		Assertions.assertEquals("a ~~[[]]~~b", show("a b", MarkdownFormatter.toggleWrap("a b", 2, 2, "~~")));
	}

	@Test
	void boldWithNoSelectionWritesTheMarkersAndPutsTheCaretBetween(){
		final MarkdownFormatter.Edit edit = MarkdownFormatter.toggleWrap("a b", 2, 2, "**");
		Assertions.assertEquals("a ****b", edit.applyTo("a b"));
		Assertions.assertEquals(4, edit.selectionStart());
		Assertions.assertEquals(4, edit.selectionEnd());
	}

	@Test
	void italicIsNotConfusedWithBold(){
		//an italic marker next to a bold text adds an italic, it does not take half of the bold away
		Assertions.assertEquals("*[[**bc**]]*", show("**bc**", MarkdownFormatter.toggleWrap("**bc**", 0, 6, "*")));
		Assertions.assertEquals("***[[bc]]***", show("**bc**", MarkdownFormatter.toggleWrap("**bc**", 2, 4, "*")));
		Assertions.assertEquals("[[bc]]", show("*bc*", MarkdownFormatter.toggleWrap("*bc*", 0, 4, "*")));
	}

	@Test
	void codeIsInlineOrFenced(){
		Assertions.assertEquals("`[[x]]`", show("x", MarkdownFormatter.toggleCode("x", 0, 1)));
		Assertions.assertEquals("```\n[[a\nb]]\n```", show("a\nb", MarkdownFormatter.toggleCode("a\nb", 0, 3)));
		//from the middle of a line: whole lines are fenced, and a fenced block is taken back
		Assertions.assertEquals("```\nxa\nb\n```", MarkdownFormatter.toggleCode("xa\nb", 1, 4).applyTo("xa\nb"));
		Assertions.assertEquals("a\nb", MarkdownFormatter.toggleCode("```\na\nb\n```", 0, 11).applyTo("```\na\nb\n```"));
	}


	@Test
	void linkSelectsTheUrl(){
		final MarkdownFormatter.Edit edit = MarkdownFormatter.link("Ann", 0, 3);
		Assertions.assertEquals("[Ann](url)", edit.applyTo("Ann"));
		Assertions.assertEquals("url", edit.applyTo("Ann").substring(edit.selectionStart(), edit.selectionEnd()));
	}

	@Test
	void linkOfAnAddressSelectsTheText(){
		final String text = "see https://x.org now";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.link(text, 4, 17);
		Assertions.assertEquals("see [text](https://x.org) now", edit.applyTo(text));
		Assertions.assertEquals("text", edit.applyTo(text).substring(edit.selectionStart(), edit.selectionEnd()));
	}

	@Test
	void linkWithNothingSelectedOffersAText(){
		final MarkdownFormatter.Edit edit = MarkdownFormatter.link("", 0, 0);
		Assertions.assertEquals("[text](url)", edit.applyTo(""));
		//(the text of the link is what is written first)
		Assertions.assertEquals("text", edit.applyTo("").substring(edit.selectionStart(), edit.selectionEnd()));
	}

	@Test
	void recordLinkLeavesTheCaretAfterTheColon(){
		final MarkdownFormatter.Edit edit = MarkdownFormatter.recordLink("Ann", 0, 3, "flef:");
		Assertions.assertEquals("[Ann](flef:", edit.applyTo("Ann"));
		Assertions.assertEquals(11, edit.selectionStart());
		Assertions.assertEquals(11, edit.selectionEnd());
	}

	@Test
	void headingSetsChangesAndTakesAway(){
		//(a selection stays selected)
		Assertions.assertEquals("[[## Title]]", show("Title", MarkdownFormatter.toggleHeading("Title", 0, 5, 2)));
		Assertions.assertEquals("[[# Title]]", show("## Title", MarkdownFormatter.toggleHeading("## Title", 0, 8, 1)));
		Assertions.assertEquals("[[Title]]", show("## Title", MarkdownFormatter.toggleHeading("## Title", 0, 8, 2)));
	}

	@Test
	void withNoSelectionTheCaretStaysWhereItWasInTheLine(){
		//the caret does not select the line: the user goes on writing from where he or she was
		Assertions.assertEquals("## [[]]Title", show("Title", MarkdownFormatter.toggleHeading("Title", 0, 0, 2)));
		Assertions.assertEquals("## Ti[[]]tle", show("Title", MarkdownFormatter.toggleHeading("Title", 2, 2, 2)));
		Assertions.assertEquals("# [[]]Title", show("## Title", MarkdownFormatter.toggleHeading("## Title", 3, 3, 1)));
		Assertions.assertEquals("[[]]Title", show("## Title", MarkdownFormatter.toggleHeading("## Title", 3, 3, 2)));
		Assertions.assertEquals("> [[]]", show("", MarkdownFormatter.toggleLines("", 0, 0, MarkdownFormatter.LineKind.QUOTE)));
		Assertions.assertEquals("1. on[[]]e", show("one", MarkdownFormatter.toggleLines("one", 2, 2, MarkdownFormatter.LineKind.NUMBERED)));
		Assertions.assertEquals("- one\n  - tw[[]]o", show("- one\n- two", MarkdownFormatter.shiftList("- one\n- two", 10, 10, true)));
	}

	@Test
	void headingOnManyLinesSkipsTheBlankOnes(){
		final String text = "one\n\ntwo";
		Assertions.assertEquals("[[# one\n\n# two]]", show(text, MarkdownFormatter.toggleHeading(text, 0, text.length(), 1)));
	}

	@Test
	void bulletsAreToggledOnEveryLine(){
		final String text = "one\ntwo\nthree";
		final String bullets = "- one\n- two\n- three";
		Assertions.assertEquals("[[" + bullets + "]]", show(text, MarkdownFormatter.toggleLines(text, 0, text.length(), MarkdownFormatter.LineKind.BULLET)));
		Assertions.assertEquals("[[" + text + "]]", show(bullets, MarkdownFormatter.toggleLines(bullets, 0, bullets.length(), MarkdownFormatter.LineKind.BULLET)));
	}

	@Test
	void taskItemsAreToggledAndConvertedFromBullets(){
		final String text = "one\ntwo";
		final String tasks = "- [ ] one\n- [ ] two";
		Assertions.assertEquals("[["+tasks+"]]", show(text, MarkdownFormatter.toggleLines(text, 0, text.length(), MarkdownFormatter.LineKind.TASK)));
		Assertions.assertEquals("[["+text+"]]", show(tasks, MarkdownFormatter.toggleLines(tasks, 0, tasks.length(), MarkdownFormatter.LineKind.TASK)));
		//a bullet item becomes a task (not "- [ ] - one"), and a done task is a task too
		final String bullets = "- one\n- [x] two";
		Assertions.assertEquals("[["+tasks+"]]", show(bullets, MarkdownFormatter.toggleLines(bullets, 0, bullets.length(), MarkdownFormatter.LineKind.TASK)));
		Assertions.assertEquals("[[- one\n- two]]", show("- [ ] one\n- [x] two",
			MarkdownFormatter.toggleLines("- [ ] one\n- [x] two", 0, 17, MarkdownFormatter.LineKind.BULLET)));
		Assertions.assertEquals("- [ ] [[]]", show("", MarkdownFormatter.toggleLines("", 0, 0, MarkdownFormatter.LineKind.TASK)));
	}

	@Test
	void aRuleIsSetApartByBlankLinesAndTheCaretGoesBelowIt(){
		//after a text: a blank line, the rule, the caret on the next line
		Assertions.assertEquals("one\n\n---\n[[]]", show("one", MarkdownFormatter.rule("one", 3, 3)));
		//the line of the end of the selection, wherever the caret is in it
		Assertions.assertEquals("one\n\n---\n[[]]\ntwo", show("one\ntwo", MarkdownFormatter.rule("one\ntwo", 1, 1)));
		//on an empty line
		Assertions.assertEquals("---\n[[]]", show("", MarkdownFormatter.rule("", 0, 0)));
	}

	@Test
	void aRuleOnABlankLineUnderATextHasABlankLineBeforeIt(){
		final String text = "one\n";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.rule(text, 4, 4);
		Assertions.assertEquals("one\n\n---\n", edit.applyTo(text));
		//a blank line already between the text and the rule is not doubled
		final String spaced = "one\n\ntwo";
		Assertions.assertEquals("one\n\n---\n\ntwo", MarkdownFormatter.rule(spaced, 4, 4).applyTo(spaced));
	}

	@Test
	void aTableHasTheHeadersTheDashesAndTheBodyLines(){
		final MarkdownFormatter.Edit edit = MarkdownFormatter.table("one", 3, 3, 3, 2);
		Assertions.assertEquals("one\n\n| Header 1 | Header 2 |\n| --- | --- |\n|   |   |\n|   |   |\n", edit.applyTo("one"));
	}

	@Test
	void aTableSelectsTheFirstHeader(){
		final String text = "one";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.table(text, 3, 3, 2, 3);
		Assertions.assertEquals("Header 1", edit.applyTo(text).substring(edit.selectionStart(), edit.selectionEnd()));
	}

	@Test
	void aTableOfTheHeadersAlone(){
		Assertions.assertEquals("| Header 1 |\n| --- |\n", MarkdownFormatter.table("", 0, 0, 1, 1).applyTo(""));
	}

	@Test
	void aTableIsSetApartFromTheTextBelow(){
		final String text = "one\ntwo";
		//the line of the caret is the first: the text below stays under a blank line
		Assertions.assertEquals("one\n\n| Header 1 |\n| --- |\n\ntwo", MarkdownFormatter.table(text, 1, 1, 1, 1).applyTo(text));
	}

	@Test
	void aFootnoteWritesTheReferenceHereAndTheNoteAtTheEnd(){
		final String text = "Born in Rome in 1850.\nDied later.";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.footnote(text, 21, 21);
		Assertions.assertEquals("Born in Rome in 1850.[^1]\nDied later.\n\n[^1]: ", edit.applyTo(text));
		//(the caret is after the note, to write it)
		Assertions.assertEquals(edit.applyTo(text).length(), edit.selectionStart());
		Assertions.assertEquals(edit.selectionStart(), edit.selectionEnd());
	}

	@Test
	void aFootnoteTakesTheNextNumberAndGoesUnderTheNotes(){
		final String text = "One[^1] two[^2] three.\n\n[^1]: first\n[^2]: second\n";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.footnote(text, 22, 22);
		Assertions.assertEquals("One[^1] two[^2] three.[^3]\n\n[^1]: first\n[^2]: second\n[^3]: ", edit.applyTo(text));
	}

	@Test
	void aFootnoteGoesAfterTheSelection(){
		final String text = "the house";
		Assertions.assertEquals("the house[^1]\n\n[^1]: ", MarkdownFormatter.footnote(text, 4, 9).applyTo(text));
		Assertions.assertEquals("[^1]\n\n[^1]: ", MarkdownFormatter.footnote("", 0, 0).applyTo(""));
	}

	@Test
	void aCitationIsALinkToTheRecordOfTheSourceWithItsTitle(){
		final MarkdownFormatter.Edit edit = MarkdownFormatter.citation("Born in Rome.", 13, 13, "S12", "Parish register");
		Assertions.assertEquals("Born in Rome.[Parish register](flef:S12)", edit.applyTo("Born in Rome."));
		//(the caret is after it, to go on writing)
		Assertions.assertEquals(edit.applyTo("Born in Rome.").length(), edit.selectionStart());
		Assertions.assertEquals(edit.selectionStart(), edit.selectionEnd());
	}

	@Test
	void theSelectionOfACitationIsTheTextOfTheLink(){
		final String text = "Born in Rome, page 5.";
		Assertions.assertEquals("Born in Rome, [page 5](flef:S12).", MarkdownFormatter.citation(text, 14, 20, "S12", "Parish register").applyTo(text));
	}

	@Test
	void anImageUsesTheSelectionAsItsDescription(){
		final String text = "the house";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.image(text, 4, 9, "house", "pics/house.png");
		Assertions.assertEquals("the ![house](pics/house.png)", edit.applyTo(text));
		//(the caret goes after the image, to go on writing)
		Assertions.assertEquals(edit.selectionStart(), edit.selectionEnd());
		Assertions.assertEquals(28, edit.selectionStart());
	}

	@Test
	void anImageWithNothingSelectedSelectsItsDescription(){
		final MarkdownFormatter.Edit edit = MarkdownFormatter.image("", 0, 0, "house", "pics/house.png");
		Assertions.assertEquals("![house](pics/house.png)", edit.applyTo(""));
		Assertions.assertEquals("house", edit.applyTo("").substring(edit.selectionStart(), edit.selectionEnd()));
	}

	@Test
	void theAddressOfAnImageIsAMarkdownAddress(){
		Assertions.assertEquals("C:/My%20pics/a%281%29.png", MarkdownFormatter.imageAddress("C:\\My pics\\a(1).png"));
		Assertions.assertEquals("/home/me/a.png", MarkdownFormatter.imageAddress("/home/me/a.png"));
	}

	@Test
	void aRuleDoesNotTouchTheSelection(){
		final String text = "one two";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.rule(text, 0, 3);
		Assertions.assertEquals("one two\n\n---\n", edit.applyTo(text));
	}

	@Test
	void enterOnATaskGoesOnWithAnUncheckedTask(){
		final String text = "- [x] done";
		Assertions.assertEquals("- [x] done\n- [ ] ", MarkdownFormatter.continueList(text, text.length()).applyTo(text));
		//an empty task ends the list
		final String empty = "- [ ] a\n- [ ] ";
		Assertions.assertEquals("- [ ] a\n", MarkdownFormatter.continueList(empty, empty.length()).applyTo(empty));
	}

	@Test
	void anEmptyLineBecomesAnItem(){
		Assertions.assertEquals("- [[]]", show("", MarkdownFormatter.toggleLines("", 0, 0, MarkdownFormatter.LineKind.BULLET)));
	}

	@Test
	void numberedListsCountTheLinesAndReplaceBullets(){
		final String text = "- one\ntwo\n- three";
		Assertions.assertEquals("[[1. one\n2. two\n3. three]]",
			show(text, MarkdownFormatter.toggleLines(text, 0, text.length(), MarkdownFormatter.LineKind.NUMBERED)));
	}

	@Test
	void aSelectionThatEndsAtTheStartOfALineDoesNotTouchThatLine(){
		final String text = "one\ntwo\nthree";
		//one and two selected, with the end at the start of three
		Assertions.assertEquals("> one\n> two\nthree",
			MarkdownFormatter.toggleLines(text, 0, 8, MarkdownFormatter.LineKind.QUOTE).applyTo(text));
	}

	@Test
	void indentationOfALineIsKept(){
		final String text = "  one";
		Assertions.assertEquals("  - one", MarkdownFormatter.toggleLines(text, 0, 0, MarkdownFormatter.LineKind.BULLET).applyTo(text));
	}

	@Test
	void enterGoesOnWithABullet(){
		final String text = "- one";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.continueList(text, text.length());
		Assertions.assertEquals("- one\n- ", edit.applyTo(text));
		Assertions.assertEquals(8, edit.selectionStart());
	}

	@Test
	void enterGoesOnWithTheNextNumberAndTheIndentation(){
		final String text = "a\n  3. one";
		Assertions.assertEquals("a\n  3. one\n  4. ", MarkdownFormatter.continueList(text, text.length()).applyTo(text));
	}

	@Test
	void enterOnAnEmptyItemEndsTheList(){
		final String text = "- one\n- ";
		final MarkdownFormatter.Edit edit = MarkdownFormatter.continueList(text, text.length());
		Assertions.assertEquals("- one\n", edit.applyTo(text));
		Assertions.assertEquals(6, edit.selectionStart());
	}

	@Test
	void enterOnAQuoteGoesOnWithAQuote(){
		final String text = "> wise";
		Assertions.assertEquals("> wise\n> ", MarkdownFormatter.continueList(text, text.length()).applyTo(text));
	}

	@Test
	void enterOutsideAListDoesNothing(){
		Assertions.assertNull(MarkdownFormatter.continueList("plain", 5));
		//(a dash is not a bullet without the space after it)
		Assertions.assertNull(MarkdownFormatter.continueList("-5", 2));
	}

	@Test
	void enterInTheMiddleOfAnItemSplitsIt(){
		final String text = "- onetwo";
		Assertions.assertEquals("- one\n- two", MarkdownFormatter.continueList(text, 5).applyTo(text));
	}

	@Test
	void tabIndentsAndShiftTabOutdentsAListItem(){
		final String text = "- one\n- two";
		Assertions.assertEquals("- one\n  - two", MarkdownFormatter.shiftList(text, 8, 8, true).applyTo(text));
		final String indented = "- one\n  - two";
		Assertions.assertEquals(text, MarkdownFormatter.shiftList(indented, 10, 10, false).applyTo(indented));
		//nothing to outdent
		Assertions.assertNull(MarkdownFormatter.shiftList(text, 0, 0, false));
		//not a list: the Tab is the one of the text area
		Assertions.assertNull(MarkdownFormatter.shiftList("plain", 0, 0, true));
	}

}

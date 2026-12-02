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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import io.github.mtrevisan.familylegacy.reports.renderers.HtmlReportRenderer;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportMarkup;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;


/** The footnotes of the notes ({@code text[^1]} and {@code [^1]: the note}): the numbers in the text, the notes at the end of the report. */
class ReportFootnotesTest{

	private static FLEFModel model(final String... notes){
		final FLEFModel model = new FLEFModel();
		final FLEFRecord individual = FLEFRecord.createMainRecord("I1", IndividualReader.TYPE);
		for(final String note : notes)
			individual.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NOTE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, note))
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_MIME, "text/markdown")));
		model.addRecord(individual);
		return model;
	}

	private static ReportDocument build(final FLEFModel model){
		final ReportConfig config = ReportConfig.uniform(false, ReportLanguage.ENGLISH, PrivacyPolicy.SHOW_ALL)
			.withLivingPrivacy(LivingPrivacy.SHOW)
			.with(ReportOption.NOTES, true);
		return ReportBuilder.build(ReportType.INDIVIDUAL, model, model.getRecordById("I1"), config, ReportProgressListener.NOOP);
	}

	private static String texts(final ReportDocument document){
		final StringBuilder text = new StringBuilder();
		for(final ReportSection section : document.withFootnotesListed().sections())
			if(section instanceof ReportSection.Paragraph(String paragraph))
				text.append(paragraph).append('\n');
		return text.toString();
	}


	private static ReportSection.Footnotes footnotesOf(final ReportDocument document){
		return (ReportSection.Footnotes)document.sections().stream()
			.filter(ReportSection.Footnotes.class::isInstance)
			.findFirst()
			.orElseThrow();
	}

	@Test
	void theReferencesAreNumbersAndTheNotesAreAtTheEnd(){
		final ReportDocument document = build(model("Born in Treviso[^a] and died in Rome[^b].\n\n[^a]: the first\n[^b]: the second\n    that goes on"));

		final String text = texts(document);
		Assertions.assertTrue(text.contains("Born in Treviso^[1](@FN1@)^ and died in Rome^[2](@FN2@)^."), text);
		//(the lines of the definitions are not in the text)
		Assertions.assertFalse(text.contains("[^a]"), text);
		//(the notes: after the report, each with the link back)
		Assertions.assertEquals(List.of("the first", "the second that goes on"), footnotesOf(document).notes());
		final List<ReportSection> sections = document.withFootnotesListed().sections();
		Assertions.assertEquals(new ReportSection.Heading(1, "Footnotes"), sections.get(sections.size() - 5));
		Assertions.assertEquals(new ReportSection.Anchor("FN1"), sections.get(sections.size() - 4));
		Assertions.assertEquals(new ReportSection.Paragraph("^[1](@FR1@)^ the first"), sections.get(sections.size() - 3));
		Assertions.assertEquals(new ReportSection.Anchor("FN2"), sections.get(sections.size() - 2));
		Assertions.assertEquals(new ReportSection.Paragraph("^[2](@FR2@)^ the second that goes on"), sections.getLast());
	}

	@Test
	void thePlaceOfAReferenceIsAnAnchorBeforeItsParagraph(){
		final List<ReportSection> sections = build(model("Text[^1].\n\n[^1]: a note")).sections();

		int anchor = -1;
		for(int i = 0; i < sections.size(); i ++)
			if(sections.get(i).equals(new ReportSection.Anchor("FR1")))
				anchor = i;
		Assertions.assertTrue(anchor >= 0, sections.toString());
		Assertions.assertTrue(((ReportSection.Paragraph)sections.get(anchor + 1)).text().contains("^[1](@FN1@)^"));
	}

	@Test
	void aLabelReferencedTwiceIsOneNoteAndTwoNotesHaveTheirNumbers(){
		final ReportDocument document = build(model("One[^x] two[^x].\n\n[^x]: same", "Other[^x].\n\n[^x]: another"));

		final String text = texts(document);
		Assertions.assertTrue(text.contains("One^[1](@FN1@)^ two^[1](@FN1@)^."), text);
		//(the label is the one of its text: another note has another note under the same label)
		Assertions.assertTrue(text.contains("Other^[2](@FN2@)^."), text);
		Assertions.assertTrue(text.contains("^[1](@FR1@)^ same") && text.contains("^[2](@FR2@)^ another"), text);
	}

	@Test
	void aReferenceWithNoNoteIsAsWrittenAndATextWithNoNoteIsLeftAlone(){
		final ReportDocument document = build(model("Text[^nothing] here."));

		Assertions.assertTrue(texts(document).contains("Text[^nothing] here."), texts(document));
		Assertions.assertTrue(document.sections().stream()
			.noneMatch(section -> section instanceof ReportSection.Footnotes));
	}

	@Test
	void theNumbersAreRaisedAndLinkedInTheHtml(@TempDir final Path directory) throws IOException{
		final Path html = directory.resolve("report.html");
		new HtmlReportRenderer().render(build(model("Born[^1].\n\n[^1]: the note")), html);

		final String page = Files.readString(html, StandardCharsets.UTF_8);
		Assertions.assertTrue(page.contains("<a href=\"#FN1\"><sup>1</sup></a>"), page);
		Assertions.assertTrue(page.contains("<a id=\"FN1\"></a>"), page);
		Assertions.assertTrue(page.contains("<a id=\"FR1\"></a>"), page);
		Assertions.assertTrue(page.contains("<a href=\"#FR1\"><sup>1</sup></a> the note"), page);
	}

	@Test
	void aSuperscriptHoldsALink(){
		final String marked = ReportMarkup.inline("x^[1](@FN1@)^ y", id -> "p.html#" + id);

		Assertions.assertEquals("x<a href=\"p.html#FN1\"><sup>1</sup></a> y", marked);
		Assertions.assertTrue(ReportMarkup.spans("x^[1](@FN1@)^").stream().anyMatch(span -> span.superscript() && "FN1".equals(span.link())));
	}

	@Test
	void aBookHasOneSectionOfFootnotesAfterItsChapters(){
		final FLEFModel model = model("Born[^1].\n\n[^1]: the note");
		final ReportConfig config = ReportConfig.uniform(false, ReportLanguage.ENGLISH, PrivacyPolicy.SHOW_ALL)
			.withLivingPrivacy(LivingPrivacy.SHOW)
			.with(ReportOption.NOTES, true);
		final List<BookEntry> entries = new ArrayList<>();
		entries.add(new BookEntry(ReportType.INDIVIDUAL, "I1", config));
		entries.add(new BookEntry(ReportType.INDIVIDUAL, "I1", config));

		final ReportDocument book = BookBuilder.build(model, new BookDefinition("My Book", "", "", ReportLanguage.ENGLISH, false, false, "", "",
			Set.of(), entries), ReportProgressListener.NOOP);

		final long sections = book.sections().stream()
			.filter(section -> section instanceof ReportSection.Footnotes)
			.count();
		Assertions.assertEquals(1, sections);
		//(the two chapters have their own number: the same note is two notes)
		Assertions.assertTrue(texts(book).contains("^[1](@FR1@)^ the note") && texts(book).contains("^[2](@FR2@)^ the note"), texts(book));
	}

}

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
import io.github.mtrevisan.familylegacy.io.model.readers.PrivacyReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import io.github.mtrevisan.familylegacy.reports.renderers.HtmlReportRenderer;
import io.github.mtrevisan.familylegacy.reports.renderers.MarkdownReportRenderer;
import io.github.mtrevisan.reports.ReportChapter;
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
import java.util.Map;
import java.util.Set;


/** The bibliography at the end of a report: the sources that the notes link to ({@code [text](flef:S12)}). */
class CitedBibliographyTest{

	private static FLEFRecord source(final String id, final String title, final String author){
		final FLEFRecord source = FLEFRecord.createMainRecord(id, SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_TITLE_VALUE, title)));
		if(author != null)
			source.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_AUTHOR, author));
		return source;
	}

	/** @return	The source with a date of the year (the date of the source is a point). */
	private static FLEFRecord withYear(final FLEFRecord source, final String fullDate){
		return source.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_DATE)
			.addChild(FLEFRecord.createChildWithTag("value")
				.addChild(FLEFRecord.createChildWithTag("point")
					.addChild(FLEFRecord.createChildWithTag("value")
						.addChild(FLEFRecord.createChildWithTagAndValue("full_date", fullDate)))
					.addChild(FLEFRecord.createChildWithTagAndValue("calendar", "gregorian")))));
	}

	private static ReportDocument buildAuthorYear(final FLEFModel model){
		return ReportBuilder.build(ReportType.INDIVIDUAL, model, model.getRecordById("I1"),
			config(PrivacyPolicy.SHOW_ALL).with(ReportOption.CITATION_STYLE, CitationStyle.AUTHOR_YEAR), ReportProgressListener.NOOP);
	}

	private static FLEFModel model(final String noteText){
		final FLEFModel model = new FLEFModel();
		model.addRecord(source("S1", "Parish register of Treviso", "Diocese of Treviso"));
		model.addRecord(source("S2", "Census of 1871", null));
		model.addRecord(FLEFRecord.createMainRecord("I1", IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NOTE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, noteText))
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_MIME, "text/markdown"))));
		return model;
	}

	private static ReportConfig config(final PrivacyPolicy policy){
		return ReportConfig.uniform(false, ReportLanguage.ENGLISH, policy)
			.withLivingPrivacy(LivingPrivacy.SHOW)
			.with(ReportOption.NOTES, true);
	}

	private static ReportDocument build(final FLEFModel model, final ReportType type, final PrivacyPolicy policy){
		return ReportBuilder.build(type, model, model.getRecordById("I1"), config(policy), ReportProgressListener.NOOP);
	}

	/** @return	The entries (the headings of the last level) that follow the heading "Bibliography", empty if there is none. */
	private static List<String> bibliography(final ReportDocument document){
		final List<ReportSection> sections = document.sections();
		for(int i = 0; i < sections.size(); i ++)
			if(sections.get(i) instanceof ReportSection.Heading(int level, String text) && "Bibliography".equals(text)){
				final List<String> entries = new ArrayList<>();
				for(int j = i + 1; j < sections.size(); j ++)
					if(sections.get(j) instanceof ReportSection.Heading(int entryLevel, String entry))
						entries.add(entry);
				return entries;
			}
		return List.of();
	}

	/** @return	The text of the paragraphs of the report that come before its bibliography. */
	private static String texts(final ReportDocument document){
		final StringBuilder text = new StringBuilder();
		for(final ReportSection section : document.sections()){
			if(section instanceof ReportSection.Heading(int level, String heading) && "Bibliography".equals(heading))
				break;
			if(section instanceof ReportSection.Paragraph(String paragraph))
				text.append(paragraph).append('\n');
		}
		return text.toString();
	}


	@Test
	void theSourcesTheNotesLinkToAreListedAtTheEndOfTheReport(){
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");

		final ReportDocument document = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL);

		final List<String> entries = bibliography(document);
		Assertions.assertEquals(1, entries.size(), entries.toString());
		Assertions.assertEquals("[1] Diocese of Treviso. *Parish register of Treviso*. [B1]", entries.getFirst());
		//(each entry carries the anchor of its number, and says whose notes cite the source)
		final List<ReportSection> sections = document.sections();
		Assertions.assertInstanceOf(ReportSection.Heading.class, sections.get(sections.size() - 2));
		Assertions.assertInstanceOf(ReportSection.Paragraph.class, sections.getLast());
	}

	@Test
	void aCitationHasTheNumberOfItsEntryAfterItAsALinkToTheEntry(){
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");

		final String text = texts(build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL));

		Assertions.assertTrue(text.contains("(the register [[1](@B1@)])."), text);
	}

	@Test
	void theSourcesAreNumberedInTheOrderTheyAreCitedAndASourceKeepsItsNumber(){
		final FLEFModel model = model("A [census](flef:S2), a [register](flef:S1) and again the [census](flef:S2).");

		final ReportDocument document = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL);

		final List<String> entries = bibliography(document);
		Assertions.assertEquals(2, entries.size(), entries.toString());
		Assertions.assertTrue(entries.get(0).startsWith("[1] ") && entries.get(0).contains("Census of 1871"), entries.toString());
		Assertions.assertTrue(entries.get(1).startsWith("[2] ") && entries.get(1).contains("Parish register of Treviso"), entries.toString());
		Assertions.assertTrue(texts(document).contains("A census [[1](@B1@)], a register [[2](@B2@)] and again the census [[1](@B1@)]."),
			texts(document));
	}

	@Test
	void theNumberInTheTextIsALinkToTheEntryInTheHtmlAndTheMarkdown(@TempDir final Path directory) throws IOException{
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");
		final ReportDocument document = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL);

		final Path html = directory.resolve("report.html");
		new HtmlReportRenderer().render(document, html);
		final String page = Files.readString(html, StandardCharsets.UTF_8);
		Assertions.assertTrue(page.contains("[<a href=\"#B1\">1</a>]"), page);
		Assertions.assertTrue(page.contains("<a id=\"B1\"></a>"), page);

		final Path markdown = directory.resolve("report.md");
		new MarkdownReportRenderer().render(document, markdown);
		final String text = Files.readString(markdown, StandardCharsets.UTF_8);
		Assertions.assertTrue(text.contains("[[1](#B1)]"), text);
		Assertions.assertTrue(text.contains("<a id=\"B1\"></a>"), text);
	}

	@Test
	void theNumberIsALinkAlsoInTheRenderersThatShareTheMarkup(){
		//(the EPUB, the site, the Word and the PDF take the links from ReportMarkup, that takes no bracket inside the text of a link)
		final String marked = ReportMarkup.inline("Born (the register " + CitedBibliography.markerOf(CitationStyle.NUMBERED, 1, model("x").getRecordById("S1"), new ReportLabels(ReportLanguage.ENGLISH)) + ").", id -> "chapter-002.html#" + id);

		Assertions.assertTrue(marked.contains("<a href=\"chapter-002.html#B1\">"), marked);
		Assertions.assertTrue(marked.contains("1</a>]"), marked);
		Assertions.assertFalse(marked.contains("(@"), marked);
	}

	@Test
	void anEntryNamesTheRecordsWhoseNotesCiteTheSource(){
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");

		final ReportDocument document = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL);

		final ReportSection last = document.sections().getLast();
		final String text = ((ReportSection.Paragraph)last).text();
		Assertions.assertTrue(text.startsWith("*Cited in:* "), text);
		Assertions.assertTrue(text.contains("I1"), text);
		//(the report has no section of the record with its identifier: no link to it, but to the place of its text)
		Assertions.assertFalse(text.contains("(@I1@)"), text);
		Assertions.assertTrue(text.contains("([1](@C1@))"), text);
	}

	@Test
	void theEntryLinksToTheSectionOfTheRecordsThatHaveOneAndNamesTheOthers(){
		final FLEFModel model = model("x");
		final ReportLabels labels = new ReportLabels(ReportLanguage.ENGLISH);
		try(final CitedSources.Scope cited = new CitedSources.Scope()){
			final CitedSources.Owner outer = CitedSources.enter("I1", () -> "Anna Rossi");
			CitedSources.cite("S1");
			CitedSources.leave(outer);
			final CitedSources.Owner second = CitedSources.enter("I2", () -> "Luca Bianchi");
			CitedSources.cite("S1");
			//(cited again by the same record: not twice)
			CitedSources.cite("S1");
			CitedSources.leave(second);

			final List<ReportSection> sections = CitedBibliography.sectionsOf(cited, model, labels, Set.of("I1"), CitationStyle.NUMBERED);

			Assertions.assertEquals("*Cited in:* [Anna Rossi](@I1@), Luca Bianchi", ((ReportSection.Paragraph)sections.getLast()).text());

			//(and the places of the texts that cite it, an anchor for each, numbered for the record)
			CitedSources.enter("I2", () -> "Luca Bianchi");
			final String firstPlace = CitedSources.anchorFor("S1");
			final String secondPlace = CitedSources.anchorFor("S1");
			Assertions.assertEquals("C1", firstPlace);
			Assertions.assertEquals("C2", secondPlace);
			final List<ReportSection> placed = CitedBibliography.sectionsOf(cited, model, labels, Set.of("I1"), CitationStyle.NUMBERED);
			Assertions.assertEquals("*Cited in:* [Anna Rossi](@I1@), Luca Bianchi ([1](@C1@), [2](@C2@))", ((ReportSection.Paragraph)placed.getLast()).text());
		}
	}

	@Test
	void anAnchorIsBeforeTheParagraphThatCitesTheSource(){
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");

		final List<ReportSection> sections = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL).sections();

		int anchor = -1;
		for(int i = 0; i < sections.size(); i ++)
			if(sections.get(i) instanceof ReportSection.Anchor(String id) && "C1".equals(id))
				anchor = i;
		Assertions.assertTrue(anchor >= 0, sections.toString());
		Assertions.assertInstanceOf(ReportSection.Paragraph.class, sections.get(anchor + 1));
		Assertions.assertTrue(((ReportSection.Paragraph)sections.get(anchor + 1)).text().contains("[[1](@B1@)]"));
	}

	@Test
	void eachParagraphThatCitesTheSourceHasItsOwnPlace(){
		final FLEFModel model = model("First [register](flef:S1).\n\nSecond [register](flef:S1) and again [it](flef:S1).");

		final ReportDocument document = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL);

		final List<ReportSection> sections = document.sections();
		final long anchors = sections.stream()
			.filter(section -> section instanceof ReportSection.Anchor)
			.count();
		//(two paragraphs: two places, not three: the second cites twice)
		Assertions.assertEquals(2, anchors, sections.toString());
		final String entry = ((ReportSection.Paragraph)sections.getLast()).text();
		Assertions.assertTrue(entry.contains("([1](@C1@), [2](@C2@))"), entry);
	}

	@Test
	void theLinksToThePlacesWorkInTheHtmlAndTheMarkdown(@TempDir final Path directory) throws IOException{
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");
		final ReportDocument document = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL);

		final Path html = directory.resolve("report.html");
		new HtmlReportRenderer().render(document, html);
		final String page = Files.readString(html, StandardCharsets.UTF_8);
		Assertions.assertTrue(page.contains("<a id=\"C1\"></a>"), page);
		Assertions.assertTrue(page.contains("<a href=\"#C1\">1</a>"), page);

		final Path markdown = directory.resolve("report.md");
		new MarkdownReportRenderer().render(document, markdown);
		final String text = Files.readString(markdown, StandardCharsets.UTF_8);
		Assertions.assertTrue(text.contains("<a id=\"C1\"></a>"), text);
		Assertions.assertTrue(text.contains("[1](#C1)"), text);
	}

	@Test
	void theChaptersKnowThePlacesToo(){
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");
		final ReportDocument document = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL);

		final List<ReportChapter> chapters = ReportChapter.split(document);
		final Map<String, Integer> anchors = ReportChapter.anchors(chapters);

		//(the EPUB and the site resolve a link through it: the place of the text and the entry of the bibliography)
		Assertions.assertTrue(anchors.containsKey("C1"), anchors.toString());
		Assertions.assertTrue(anchors.containsKey("B1"), anchors.toString());
	}

	@Test
	void theAnchorsAreTheRecordsThatTheHeadingsCarry(){
		final Set<String> anchors = CitedBibliography.anchorsOf(List.of(new ReportSection.Heading(2, "Giovanni Rossi [I12]"),
			new ReportSection.Heading(1, "Places"), new ReportSection.Paragraph("[I99]"), new ReportSection.Heading(2, "A [X3] and [E4]")));

		Assertions.assertEquals(Set.of("I12", "X3", "E4"), anchors);
	}

	@Test
	void inTheAuthorAndYearStyleTheCitationIsTheAuthorAndTheYear(){
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");
		withYear(model.getRecordById("S1"), "1850-03-12");

		final ReportDocument document = buildAuthorYear(model);

		Assertions.assertTrue(texts(document).contains("(the register ([Diocese of Treviso 1850](@B1@)))."), texts(document));
		final List<String> entries = bibliography(document);
		Assertions.assertEquals("Diocese of Treviso. 1850. *Parish register of Treviso*. [B1]", entries.getFirst());
	}

	@Test
	void aSourceWithoutYearOrAuthorIsCitedByItsTitleAndNoDate(){
		final FLEFModel model = model("A [census](flef:S2).");

		final ReportDocument document = buildAuthorYear(model);

		Assertions.assertTrue(texts(document).contains("[Census of 1871 n.d.](@B1@)"), texts(document));
		//(the title is the author: it is not said twice)
		Assertions.assertEquals("Census of 1871. n.d. [B1]", bibliography(document).getFirst());
	}

	@Test
	void theEntriesAreInAlphabeticalOrderWhateverTheOrderOfTheCitations(){
		final FLEFModel model = model("First the [register](flef:S1), then the [census](flef:S2).");
		withYear(model.getRecordById("S1"), "1850-03-12");

		final List<String> entries = bibliography(buildAuthorYear(model));

		Assertions.assertEquals(2, entries.size(), entries.toString());
		//(Census of 1871 before Diocese of Treviso, though the register was cited first; the anchors are still the numbers of the citations)
		Assertions.assertTrue(entries.get(0).startsWith("Census of 1871.") && entries.get(0).endsWith("[B2]"), entries.toString());
		Assertions.assertTrue(entries.get(1).startsWith("Diocese of Treviso. 1850.") && entries.get(1).endsWith("[B1]"), entries.toString());
	}

	@Test
	void twoSourcesOfTheSameAuthorAndYearAreToldApartByALetter(){
		final FLEFModel model = model("The [register](flef:S1) and the [baptisms](flef:S4).");
		withYear(model.getRecordById("S1"), "1850-03-12");
		model.addRecord(withYear(source("S4", "Baptisms of Treviso", "Diocese of Treviso"), "1850-07-01"));

		final ReportDocument document = buildAuthorYear(model);

		//(the letters follow the order of the titles: Baptisms before Parish register)
		final String text = texts(document);
		Assertions.assertTrue(text.contains("[Diocese of Treviso 1850b](@B1@)"), text);
		Assertions.assertTrue(text.contains("[Diocese of Treviso 1850a](@B2@)"), text);
		final List<String> entries = bibliography(document);
		Assertions.assertTrue(entries.get(0).startsWith("Diocese of Treviso. 1850a. *Baptisms of Treviso*."), entries.toString());
		Assertions.assertTrue(entries.get(1).startsWith("Diocese of Treviso. 1850b. *Parish register of Treviso*."), entries.toString());
	}

	@Test
	void theLinkOfAnAuthorAndYearCitationIsALinkToTheEntry(@TempDir final Path directory) throws IOException{
		final FLEFModel model = model("Born in Treviso ([the register](flef:S1)).");
		withYear(model.getRecordById("S1"), "1850-03-12");

		final Path html = directory.resolve("report.html");
		new HtmlReportRenderer().render(buildAuthorYear(model), html);

		final String page = Files.readString(html, StandardCharsets.UTF_8);
		Assertions.assertTrue(page.contains("(<a href=\"#B1\">Diocese of Treviso 1850</a>)"), page);
	}

	@Test
	void theNumberedStyleIsTheDefault(){
		Assertions.assertEquals(CitationStyle.NUMBERED, ReportConfig.defaults().citationStyle());
	}

	@Test
	void theSourcesAreNumberedInTheOrderOfThePagesNotOfTheOrderTheTextsWereWritten(){
		try(final CitedSources.Scope cited = new CitedSources.Scope()){
			//(written first: the register; but on the pages the census comes first)
			CitedSources.cite("S1");
			CitedSources.cite("S2");
			final List<ReportSection> sections = List.of(
				new ReportSection.Paragraph("Census [[1](@B2@)] and again [[2](@B1@)]"),
				new ReportSection.BulletList(List.of("a [[1](@B2@)]")),
				new ReportSection.Paragraph("Register [[1](@B1@)]"));
			//(the text says [x](@B2@): the census, the second written)
			final List<ReportSection> ordered = CitedBibliography.renumbered(sections, cited, CitationStyle.NUMBERED);

			Assertions.assertEquals(List.of("S2", "S1"), cited.ids());
			Assertions.assertEquals(new ReportSection.Paragraph("Census [[1](@B1@)] and again [[2](@B2@)]"), ordered.get(0));
			Assertions.assertEquals(new ReportSection.BulletList(List.of("a [[1](@B1@)]")), ordered.get(1));
			Assertions.assertEquals(new ReportSection.Paragraph("Register [[2](@B2@)]"), ordered.get(2));
		}
	}

	@Test
	void sourcesInTheOrderAreLeftAlone(){
		try(final CitedSources.Scope cited = new CitedSources.Scope()){
			CitedSources.cite("S1");
			CitedSources.cite("S2");
			final List<ReportSection> sections = List.of(new ReportSection.Paragraph("a [[1](@B1@)] b [[2](@B2@)]"));

			Assertions.assertSame(sections, CitedBibliography.renumbered(sections, cited, CitationStyle.NUMBERED));
			Assertions.assertEquals(List.of("S1", "S2"), cited.ids());
		}
	}

	@Test
	void inTheAuthorAndYearStyleTheAnchorsFollowTheOrderAndTheLabelsStay(){
		try(final CitedSources.Scope cited = new CitedSources.Scope()){
			CitedSources.cite("S1");
			CitedSources.cite("S2");
			final List<ReportSection> sections = List.of(new ReportSection.Paragraph("b ([Census n.d.](@B2@)) a ([Register n.d.](@B1@))"));

			final List<ReportSection> ordered = CitedBibliography.renumbered(sections, cited, CitationStyle.AUTHOR_YEAR);

			Assertions.assertEquals(new ReportSection.Paragraph("b ([Census n.d.](@B1@)) a ([Register n.d.](@B2@))"), ordered.getFirst());
			Assertions.assertEquals(List.of("S2", "S1"), cited.ids());
		}
	}

	@Test
	void aReportWhoseTextsCiteNoSourceHasNoBibliography(){
		final FLEFModel model = model("Brother of [Anna](flef:I1), no source.");

		final ReportDocument document = build(model, ReportType.INDIVIDUAL, PrivacyPolicy.SHOW_ALL);

		Assertions.assertTrue(bibliography(document).isEmpty());
		Assertions.assertFalse(document.sections().stream()
			.anyMatch(section -> section instanceof ReportSection.Heading(int level, String text) && "Bibliography".equals(text)));
	}

	@Test
	void aSourceThatThePrivacyPolicyHidesIsNotListed(){
		final FLEFModel model = model("A [register](flef:S1) and a [census](flef:S2).");
		model.getRecordById("S1")
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_PRIVACY)
				.addChild(FLEFRecord.createChildWithTagAndValue(PrivacyReader.TAG_LEVEL, PrivacyReader.ENUM_LEVEL_CONFIDENTIAL)));

		final List<String> entries = bibliography(build(model, ReportType.INDIVIDUAL, PrivacyPolicy.HIDE_CONFIDENTIAL));

		Assertions.assertEquals(1, entries.size(), entries.toString());
		Assertions.assertTrue(entries.getFirst().startsWith("[1] ") && entries.getFirst().contains("Census of 1871"), entries.toString());
	}

	@Test
	void theBibliographiesDoNotListTheSourcesTwice(){
		final FLEFModel model = model("A [register](flef:S1).");

		final ReportDocument document = build(model, ReportType.BIBLIOGRAPHY, PrivacyPolicy.SHOW_ALL);

		Assertions.assertTrue(bibliography(document).isEmpty());
	}

	@Test
	void aBookHasOneBibliographyAfterItsChapters(){
		final FLEFModel model = model("A [register](flef:S1).");
		final ReportConfig config = config(PrivacyPolicy.SHOW_ALL);
		final List<BookEntry> entries = new ArrayList<>();
		entries.add(new BookEntry(ReportType.INDIVIDUAL, "I1", config));
		entries.add(new BookEntry(ReportType.INDIVIDUAL, "I1", config));

		final ReportDocument book = BookBuilder.build(model, new BookDefinition("My Book", "", "", ReportLanguage.ENGLISH, false, false, "", "",
			Set.of(), entries), ReportProgressListener.NOOP);

		final long headings = book.sections().stream()
			.filter(section -> section instanceof ReportSection.Heading(int level, String text) && "Bibliography".equals(text))
			.count();
		Assertions.assertEquals(1, headings);
		Assertions.assertEquals(1, bibliography(book).size());
		Assertions.assertTrue(bibliography(book).getFirst().contains("Parish register of Treviso"));
	}

	@Test
	void anEntryHasWhatTheSourceHas(){
		final FLEFRecord source = source("S3", "Letters", null)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_PUBLISHER, "Private archive"));
		Assertions.assertEquals("*Letters*. Private archive.", CitedBibliography.entryOf(source));
		Assertions.assertEquals("*S9*.", CitedBibliography.entryOf(FLEFRecord.createMainRecord("S9", SourceReader.TYPE)));
	}

}

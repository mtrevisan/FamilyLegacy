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

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;


/** The "Stories Book" report: one chapter for each story, in the order of the events it speaks of, with the facts it is based on. */
class StoriesBookTest{

	private static final String AUDIT = "\taudit.creation.date 2026-01-01T00:00:00Z\n";
	private static final String HEADER = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		""";


	@BeforeAll
	static void loadGrammar() throws IOException{
		try(final InputStream is = StoriesBookTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	private static String story(final String title, final String text){
		return "\tnote {\n\t\ttitle " + title + "\n\t\tkind story\n\t\ttext " + text + "\n\t\tmime text/markdown\n" + AUDIT.replace("\t", "\t\t") + "\t}\n";
	}

	private static String event(final String id, final String type, final String date){
		return "event " + id + " {\n\ttype " + type + "\n\tdate.value.point {\n\t\tvalue.full_date " + date + "\n\t\tcalendar gregorian\n\t}\n"
			+ AUDIT + "}\n";
	}

	private static FLEFModel model(){
		return new FLEFParser().parse(HEADER
			+ "individual I1 {\n" + AUDIT + story("Late years", "Anna lived [far away](flef:E2).") + "}\n"
			+ "individual I2 {\n" + AUDIT + story("Early years", "Bruno was born [here](flef:E1).") + "}\n"
			+ "individual I3 {\n" + AUDIT + story("Undated", "Nothing is known.") + "}\n"
			+ event("E1", "birth", "1850-01-01") + event("E2", "death", "1920-06-01"));
	}

	private static List<String> headings(final ReportDocument document){
		final List<String> headings = new ArrayList<>();
		for(final ReportSection section : document.sections())
			if(section instanceof final ReportSection.Heading heading)
				headings.add(heading.level() + ":" + heading.text());
		return headings;
	}

	private static ReportDocument book(final FLEFModel model){
		return new StoriesBookGenerator(model, ReportConfig.uniform(false, ReportLanguage.ENGLISH, PrivacyPolicy.SHOW_ALL)
			.withLivingPrivacy(LivingPrivacy.SHOW)).generate();
	}


	@Test
	void theStoriesAreChaptersInTheOrderOfTheEventsTheySpeakOf(){
		final List<String> headings = headings(book(model()));

		final int early = headings.indexOf("1:Early years");
		final int late = headings.indexOf("1:Late years");
		final int undated = headings.indexOf("1:Undated");
		Assertions.assertTrue(early > 0 && early < late && late < undated, headings.toString());
	}

	@Test
	void eachStoryTellsTheFactsItIsBasedOn(){
		final List<String> headings = headings(book(model()));

		//(the story with no link is based on nothing, so it has no such list)
		Assertions.assertEquals(2, headings.stream().filter(heading -> heading.equals("2:Based on")).count(), headings.toString());
		Assertions.assertTrue(book(model()).sections().toString().contains("1850"), book(model()).sections().toString());
	}

	@Test
	void theIndexSaysInWhichStoriesAnIndividualIs(){
		final List<String> headings = headings(book(model()));

		Assertions.assertTrue(headings.stream().anyMatch(heading -> heading.startsWith("1:Index of")), headings.toString());
		Assertions.assertTrue(book(model()).sections().toString().contains("Early years"));
	}

	@Test
	void aFileWithNoStoryHasAnEmptyBook(){
		final ReportDocument document = book(new FLEFParser().parse(HEADER + "individual I1 {\n" + AUDIT + "}\n"));

		Assertions.assertTrue(document.sections().toString().contains("no story"), document.sections().toString());
	}

	private static List<String> chapters(final FLEFModel model, final String subjectId){
		return new StoriesBookGenerator(model, model.getRecordById(subjectId), ReportConfig.uniform(false, ReportLanguage.ENGLISH,
				PrivacyPolicy.SHOW_ALL).withLivingPrivacy(LivingPrivacy.SHOW))
			.generate().sections().stream()
			.filter(section -> section instanceof ReportSection.Heading heading && heading.level() == 1)
			.map(section -> ((ReportSection.Heading)section).text())
			.filter(text -> !text.startsWith("Index of") && !text.equals("Stories"))
			.toList();
	}

	@Test
	void aSubjectKeepsOnlyTheStoriesWrittenInItOrLinkingToIt(){
		final FLEFModel model = model();

		Assertions.assertEquals(List.of("Undated"), chapters(model, "I3"));
		//(a story that links to an event is about the event)
		Assertions.assertEquals(List.of("Early years"), chapters(model, "E1"));
		Assertions.assertEquals(List.of("Late years"), chapters(model, "E2"));
	}

	@Test
	void aSubjectTellsWhatTheBookIsAbout(){
		final String text = new StoriesBookGenerator(model(), model().getRecordById("I3"), ReportConfig.uniform(false, ReportLanguage.ENGLISH,
			PrivacyPolicy.SHOW_ALL).withLivingPrivacy(LivingPrivacy.SHOW)).generate().sections().toString();

		Assertions.assertTrue(text.contains("Stories about"), text);
	}

	@Test
	void theSubjectOfTheBookIsOptionalAndKeptInABookEntry(){
		Assertions.assertTrue(ReportType.STORIES_BOOK.isSubjectOptional());
		Assertions.assertFalse(ReportType.STORIES_BOOK.isGlobal());
		Assertions.assertEquals("I3", new BookEntry(ReportType.STORIES_BOOK, "I3", ReportConfig.defaults()).subjectId());
	}

	private static FLEFModel modelWithFacts(){
		return new FLEFParser().parse(HEADER
			+ "individual I1 {\n" + AUDIT + story("Own story", "Anna was [born](flef:E3).") + "}\n"
			+ "individual I4 {\n" + AUDIT + "}\n"
			+ "individual I5 {\n" + AUDIT + "}\n"
			+ event("E1", "birth", "1800-01-01") + event("E2", "death", "1860-01-01") + event("E3", "birth", "1790-01-01")
			+ "event_participation EP1 {\n\tevent E1\n\tparticipant.individual I4\n\trole principal\n" + AUDIT + "}\n"
			+ "event_participation EP2 {\n\tevent E2\n\tparticipant.individual I4\n\trole principal\n" + AUDIT + "}\n"
			+ "event_participation EP3 {\n\tevent E3\n\tparticipant.individual I1\n\trole principal\n" + AUDIT + "}\n");
	}

	private static ReportConfig generated(final boolean on){
		return ReportConfig.uniform(false, ReportLanguage.ENGLISH, PrivacyPolicy.SHOW_ALL).withLivingPrivacy(LivingPrivacy.SHOW)
			.with(ReportOption.GENERATED_STORIES, on);
	}

	@Test
	void anIndividualWithFactsAndNoStoryGetsOneWrittenOnTheSpot(){
		final FLEFModel model = modelWithFacts();

		final ReportDocument document = new StoriesBookGenerator(model, generated(true)).generate();

		final List<String> headings = headings(document);
		//(I4 has facts and no story; I1 has a story of its own, that is not replaced; I5 has nothing to tell)
		Assertions.assertTrue(headings.contains("1:I4"), headings.toString());
		Assertions.assertTrue(headings.contains("1:Own story"), headings.toString());
		Assertions.assertFalse(headings.contains("1:I1"), headings.toString());
		Assertions.assertFalse(headings.contains("1:I5"), headings.toString());
		Assertions.assertTrue(document.sections().toString().contains("Written from the facts"), document.sections().toString());
		Assertions.assertTrue(document.sections().toString().contains("1800"), document.sections().toString());
		//(in the order of the events: the story of I1 links to a birth of 1790)
		Assertions.assertTrue(headings.indexOf("1:Own story") < headings.indexOf("1:I4"), headings.toString());
	}

	@Test
	void theGeneratedStoriesCanBeLeftOut(){
		final List<String> headings = headings(new StoriesBookGenerator(modelWithFacts(), generated(false)).generate());

		Assertions.assertFalse(headings.contains("1:I4"), headings.toString());
		Assertions.assertTrue(headings.contains("1:Own story"), headings.toString());
	}

	@Test
	void aSubjectThatIsAnIndividualGetsItsGeneratedStory(){
		final FLEFModel model = modelWithFacts();

		final List<String> headings = headings(new StoriesBookGenerator(model, model.getRecordById("I4"), generated(true)).generate());

		Assertions.assertTrue(headings.contains("1:I4"), headings.toString());
		Assertions.assertFalse(headings.contains("1:Own story"), headings.toString());
	}

	private static FLEFModel modelWithGroupAndPlace(){
		return new FLEFParser().parse(HEADER
			+ "individual I1 {\n" + AUDIT + "}\n"
			+ "group G1 {\n\tname.value Rossi\n" + AUDIT + "}\n"
			+ "place P1 {\n\tname.value Treviso\n\ttype city\n" + AUDIT + "}\n"
			+ "place P2 {\n\tname.value Nowhere\n\ttype city\n" + AUDIT + "}\n"
			+ event("E1", "birth", "1850-01-01").replace(AUDIT, "\tplace.place P1\n" + AUDIT)
			+ event("E2", "marriage", "1870-05-01").replace(AUDIT, "\tplace.place P1\n" + AUDIT)
			+ "event_participation EP1 {\n\tevent E1\n\tparticipant.individual I1\n\trole principal\n" + AUDIT + "}\n"
			+ "event_participation EP2 {\n\tevent E2\n\tparticipant.group G1\n\trole principal\n" + AUDIT + "}\n");
	}

	@Test
	void aGroupAndAPlaceGetTheirStoryWrittenOnTheSpot(){
		final FLEFModel model = modelWithGroupAndPlace();

		final ReportDocument document = new StoriesBookGenerator(model, generated(true)).generate();

		final List<String> headings = headings(document);
		Assertions.assertTrue(headings.stream().anyMatch(heading -> heading.startsWith("1:Rossi") || heading.equals("1:G1")), headings.toString());
		Assertions.assertTrue(headings.contains("1:Treviso") || headings.contains("1:P1"), headings.toString());
		//(a place where nothing happened has nothing to tell)
		Assertions.assertFalse(headings.contains("1:Nowhere") || headings.contains("1:P2"), headings.toString());
		Assertions.assertTrue(document.sections().toString().contains("1870"), document.sections().toString());
	}

	@Test
	void aSubjectThatIsAPlaceGetsItsGeneratedStory(){
		final FLEFModel model = modelWithGroupAndPlace();

		final List<String> headings = headings(new StoriesBookGenerator(model, model.getRecordById("P1"), generated(true)).generate());

		Assertions.assertTrue(headings.contains("1:Treviso") || headings.contains("1:P1"), headings.toString());
		Assertions.assertTrue(headings.stream().noneMatch(heading -> heading.startsWith("1:Rossi") || heading.equals("1:G1")), headings.toString());
	}

}

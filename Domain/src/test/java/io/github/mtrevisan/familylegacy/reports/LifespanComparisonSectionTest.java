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
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;


/** The lifespan comparison as a section of a report: who lived when, and who at the same time. */
class LifespanComparisonSectionTest{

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
		try(final InputStream is = LifespanComparisonSectionTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	private static String individual(final String id){
		return "individual " + id + " {\n" + AUDIT + "}\n";
	}

	private static String event(final String id, final String type, final String date){
		return "event " + id + " {\n\ttype " + type + "\n\tdate.value.point {\n\t\tvalue.full_date " + date + "\n\t\tcalendar gregorian\n\t}\n"
			+ AUDIT + "}\n";
	}

	private static String participation(final String id, final String eventId, final String individualId){
		return "event_participation " + id + " {\n\tevent " + eventId + "\n\tparticipant.individual " + individualId + "\n\trole principal\n"
			+ AUDIT + "}\n";
	}

	/** An individual born in the first year and dead in the second (any of them can be {@code null}). */
	private static String life(final String id, final String born, final String died){
		return individual(id)
			+ (born != null? event("B" + id, "birth", born) + participation("BP" + id, "B" + id, id): "")
			+ (died != null? event("D" + id, "death", died) + participation("DP" + id, "D" + id, id): "");
	}

	private static List<ReportSection> sections(final FLEFModel model, final boolean enabled, final String... ids){
		final ReportConfig config = ReportConfig.defaults()
			.withLivingPrivacy(LivingPrivacy.SHOW)
			.with(ReportOption.LIFESPAN_COMPARISON, enabled);
		final ReportContext ctx = ReportContext.build(model, model.getRecordById(ids[0]), config);
		return new LifespanComparisonSection(ctx, List.of(ids)).build();
	}


	@Test
	void theLivesAreInATableTheEarliestBornFirstWithTheYearsAndTheContemporaries(){
		final FLEFModel model = new FLEFParser().parse(HEADER + life("I2", "1880-01-01", "1950-01-01")
			+ life("I1", "1850-01-01", "1920-06-01") + life("I3", "1960-01-01", "2000-01-01"));

		final List<ReportSection> sections = sections(model, true, "I1", "I2", "I3");

		Assertions.assertEquals(2, sections.size(), sections.toString());
		final ReportSection.Table table = (ReportSection.Table)sections.get(1);
		Assertions.assertEquals(List.of("Person", "Born", "Died", "Years lived", "Contemporaries"), table.headers());
		Assertions.assertEquals(3, table.rows().size());
		Assertions.assertTrue(table.rows().get(0).getFirst().contains("I1"), table.rows().toString());
		Assertions.assertTrue(table.rows().get(1).getFirst().contains("I2"), table.rows().toString());
		Assertions.assertTrue(table.rows().get(2).getFirst().contains("I3"), table.rows().toString());
		Assertions.assertEquals("70", table.rows().get(0).get(3));
		//I1 and I2 overlap, I3 lived after both
		Assertions.assertEquals("1", table.rows().get(0).get(4));
		Assertions.assertEquals("1", table.rows().get(1).get(4));
		Assertions.assertEquals("0", table.rows().get(2).get(4));
	}

	@Test
	void aLifeWithNoDeathIsAtLeastThatLong(){
		final FLEFModel model = new FLEFParser().parse(HEADER + life("I1", "1850-01-01", "1920-01-01") + life("I2", "1880-01-01", null)
			+ event("E1", "marriage", "1900-01-01") + participation("EP1", "E1", "I2"));

		final ReportSection.Table table = (ReportSection.Table)sections(model, true, "I1", "I2").get(1);

		final List<String> second = table.rows().get(1);
		Assertions.assertEquals("?", second.get(2));
		Assertions.assertEquals("≥ 20", second.get(3));
	}

	@Test
	void nothingIsWrittenWhenOffOrForFewerThanTwoLives(){
		final FLEFModel model = new FLEFParser().parse(HEADER + life("I1", "1850-01-01", "1920-01-01") + life("I2", null, null));

		Assertions.assertTrue(sections(model, false, "I1", "I2").isEmpty());
		//the second has no date: only one life is known
		Assertions.assertTrue(sections(model, true, "I1", "I2").isEmpty());
	}

	@Test
	void theOptionIsOfTheReportsOfSeveralPersonsAndOfTheGroups(){
		final FLEFModel model = new FLEFParser().parse(HEADER + life("I1", "1850-01-01", "1920-01-01"));

		for(final ReportType type : List.of(ReportType.ANCESTOR, ReportType.DESCENDANT, ReportType.FAMILY_BOOK))
			Assertions.assertEquals(OptionState.EDITABLE,
				ReportBuilder.optionState(type, model.getRecordById("I1"), ReportOption.LIFESPAN_COMPARISON), type.name());
		Assertions.assertEquals(OptionState.EDITABLE, ReportBuilder.optionState(ReportType.GROUP, null, ReportOption.LIFESPAN_COMPARISON));
		Assertions.assertEquals(OptionState.HIDDEN,
			ReportBuilder.optionState(ReportType.INDIVIDUAL, model.getRecordById("I1"), ReportOption.LIFESPAN_COMPARISON));
		Assertions.assertEquals(OptionState.HIDDEN,
			ReportBuilder.optionState(ReportType.BIBLIOGRAPHY, model.getRecordById("I1"), ReportOption.LIFESPAN_COMPARISON));
	}

}

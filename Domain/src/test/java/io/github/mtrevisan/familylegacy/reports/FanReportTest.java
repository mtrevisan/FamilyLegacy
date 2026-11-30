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
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;


/** The "FAN network" report: the people who appear with a person in the same events. */
class FanReportTest{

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
		try(final InputStream is = FanReportTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	private static String individual(final String id){
		return "individual " + id + " {\n" + AUDIT + "}\n"
			+ "event D" + id + " {\n\ttype death\n" + AUDIT + "}\n"
			+ participation("DP" + id, "D" + id, id, "principal");
	}

	private static String event(final String id, final String year){
		return "event " + id + " {\n\ttype death\n\tdate.value.point {\n\t\tvalue.full_date " + year + "\n\t\tcalendar gregorian\n\t}\n"
			+ AUDIT + "}\n";
	}

	private static String participation(final String id, final String eventId, final String individualId, final String role){
		return "event_participation " + id + " {\n\tevent " + eventId + "\n\tparticipant.individual " + individualId + "\n\trole " + role
			+ "\n" + AUDIT + "}\n";
	}

	private static FLEFModel model(final String... records){
		return new FLEFParser().parse(HEADER + String.join("", records));
	}

	private static ReportDocument report(final FLEFModel model, final String rootId){
		return new FanReportGenerator(model, model.getRecordById(rootId),
			ReportConfig.defaults().withLivingPrivacy(LivingPrivacy.SHOW)).generate();
	}

	private static List<ReportSection.Table> tables(final ReportDocument document){
		return document.sections().stream()
			.filter(ReportSection.Table.class::isInstance)
			.map(ReportSection.Table.class::cast)
			.toList();
	}


	@Test
	void thePeopleAroundTheSubjectAreInATableTheStrongestFirst(){
		final FLEFModel model = model(individual("I1"), individual("I2"), individual("I3"),
			event("E1", "1890"), event("E2", "1910"),
			participation("EP1", "E1", "I1", "principal"), participation("EP2", "E1", "I2", "witness"),
			participation("EP3", "E1", "I3", "witness"),
			participation("EP4", "E2", "I1", "principal"), participation("EP5", "E2", "I2", "witness"));

		final ReportDocument document = report(model, "I1");

		Assertions.assertEquals("FAN network", document.title());
		final List<ReportSection.Table> tables = tables(document);
		Assertions.assertEquals(1, tables.size(), document.sections().toString());
		final ReportSection.Table table = tables.getFirst();
		Assertions.assertEquals(List.of("Name", "Kinship", "Roles (subject / person)", "Events", "Period", "Place", "Strength"),
			table.headers());
		Assertions.assertEquals(2, table.rows().size());
		final List<String> first = table.rows().getFirst();
		Assertions.assertTrue(first.getFirst().contains("I2"), first.toString());
		Assertions.assertEquals("principal ×2 / witness ×2", first.get(2));
		Assertions.assertEquals("2", first.get(3));
		Assertions.assertEquals("1890-1910", first.get(4));
		Assertions.assertTrue(table.rows().get(1).getFirst().contains("I3"), table.rows().toString());
	}

	@Test
	void aSubjectWithNobodyAroundSaysSo(){
		final ReportDocument document = report(model(individual("I1")), "I1");

		Assertions.assertTrue(tables(document).isEmpty());
		Assertions.assertTrue(document.sections().stream()
			.anyMatch(section -> section instanceof final ReportSection.Paragraph paragraph
				&& paragraph.text().startsWith("Nobody appears with the subject")), document.sections().toString());
	}

	@Test
	void theReportIsAboutAPersonAndHasFewOptions(){
		final FLEFModel model = model(individual("I1"));
		Assertions.assertFalse(ReportType.FAN.isGlobal());
		Assertions.assertEquals(OptionState.EDITABLE,
			ReportBuilder.optionState(ReportType.FAN, model.getRecordById("I1"), ReportOption.HEADER));
		Assertions.assertEquals(OptionState.HIDDEN,
			ReportBuilder.optionState(ReportType.FAN, model.getRecordById("I1"), ReportOption.NOTES));
		Assertions.assertEquals("FAN network", ReportType.FAN.getTitle());
	}

}

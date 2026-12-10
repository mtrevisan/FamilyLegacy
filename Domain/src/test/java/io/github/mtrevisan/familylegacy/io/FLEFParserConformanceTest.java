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
package io.github.mtrevisan.familylegacy.io;

import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;


/** The warnings of the parser, the text blocks as Java text blocks, and the tolerances of the reader. */
class FLEFParserConformanceTest{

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
		try(final InputStream is = FLEFParserConformanceTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	private static String roundTrip(final String value){
		final FLEFModel model = new FLEFModel();
		final FLEFRecord note = FLEFRecord.createMainRecord("N1", "note");
		note.addChild(FLEFRecord.createChildWithTagAndValue("text", value));
		model.addRecord(note);

		final FLEFWriter writer = FLEFWriter.createCompact();
		final String written = writer.writeToString(model);
		final FLEFModel read = new FLEFParser().parse(HEADER + written);
		return FLEFRecordHelper.getChildValue(read.getRecordById("N1"), "text");
	}

	@Test
	void textBlockValuesSurviveTheRoundTrip(){
		final String[] values = {
			"C:\\new\\table", "back\\", "say \"hi\"", "a \"\"\" b", "\"\"\"", "ends with quote\"", "\"\"\"\"\"\"\"", " leading", "trailing ",
			"\ttab", "tab\t", "  ", "two\nlines", "two\n  indented\nlines ", "last line indented\n   x", "x\n\ny\n", "ends {", "{ starts",
			"\\n is not a newline", "a\\\nb", "line one  \nline two", "\\s", "'single'"
		};
		for(final String value : values)
			Assertions.assertEquals(value, roundTrip(value), "value: " + value);
	}

	@Test
	void textBlockEscapesAreTranslatedAsInJava(){
		final String text = HEADER + "note N1 {\n\ttext \"\"\"\n\t\ta\\tb\\\\c\\\"d\\s\n\t\tcont\\\n\t\tinued \\101\n\t\t\"\"\"\n}\n";
		final FLEFModel model = new FLEFParser().parse(text);

		Assertions.assertEquals("a\tb\\c\"d \ncontinued A\n", FLEFRecordHelper.getChildValue(model.getRecordById("N1"), "text"));
	}

	@Test
	void aSingleLineValueIsVerbatim(){
		final FLEFModel model = new FLEFParser().parse(HEADER + "note N1 {\n\ttext C:\\new\\table \\s\n}\n");

		Assertions.assertEquals("C:\\new\\table \\s", FLEFRecordHelper.getChildValue(model.getRecordById("N1"), "text"));
	}

	@Test
	void uppercaseIsReadAndLowercaseIsWritten(){
		final FLEFModel model = new FLEFParser().parse(HEADER + "INDIVIDUAL I1 {\n\tNAME {\n\t\tPART {\n\t\t\tTYPE GIVEN\n\t\t\tVALUE Anna\n"
			+ "\t\t}\n\t}\n}\n");

		final FLEFRecord individual = model.getRecordById("I1");
		Assertions.assertEquals("individual", individual.getTag());
		Assertions.assertEquals("Anna", FLEFRecordHelper.getChildValue(individual, "name.part.value"));

		final String written = FLEFWriter.createCompact().writeToString(model);
		Assertions.assertTrue(written.contains("individual I1 {"), written);
		Assertions.assertTrue(written.contains("name.part") || written.contains("part"), written);
		Assertions.assertFalse(written.contains("INDIVIDUAL") || written.contains("NAME") || written.contains("PART")
			|| written.contains("VALUE") || written.contains("TYPE"), written);
		//(the case of a token read as uppercase is kept as read)
		Assertions.assertTrue(FLEFRecordHelper.getChildValue(individual, "name.part.type").equalsIgnoreCase("given"));
	}

	@Test
	void aSecondHeaderIsReported(){
		final FLEFParser parser = new FLEFParser();
		parser.parse(HEADER + HEADER);

		Assertions.assertEquals(1, parser.getWarnings().size(), parser.getWarnings().toString());
		Assertions.assertFalse(parser.isHeaderMissing());
	}

	@Test
	void aHeaderThatIsNotFirstIsReported(){
		final FLEFParser parser = new FLEFParser();
		parser.parse("note N1 {\n\ttext a\n}\n" + HEADER);

		Assertions.assertEquals(1, parser.getWarnings().size(), parser.getWarnings().toString());
	}

	@Test
	void aMissingHeaderIsReported(){
		final FLEFParser parser = new FLEFParser();
		parser.parse("note N1 {\n\ttext a\n}\n");

		Assertions.assertTrue(parser.isHeaderMissing());
		Assertions.assertEquals(1, parser.getWarnings().size());
	}

	@Test
	void aCleanFileHasNoWarnings(){
		final FLEFParser parser = new FLEFParser();
		parser.parse(HEADER + "note N1 {\n\ttext a\n}\n");

		Assertions.assertTrue(parser.getWarnings().isEmpty(), parser.getWarnings().toString());
		Assertions.assertTrue(parser.getDuplicateIds().isEmpty());
		Assertions.assertTrue(parser.getCaseClashIds().isEmpty());
	}

	@Test
	void anEmptyValueIsReported(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(HEADER + "note N1 {\n\ttext\n\tkind general\n}\nnote N2 {\n\ttext   \n}\n");

		Assertions.assertEquals(2, parser.getWarnings().size(), parser.getWarnings().toString());
		Assertions.assertNull(FLEFRecordHelper.getChildValue(model.getRecordById("N1"), "text"));
	}

	@Test
	void textAfterAClosingBraceIsReported(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(HEADER + "note N1 {\n\tname {\n\t\ttext a\n\t} kind general\n}\n");

		Assertions.assertEquals(1, parser.getWarnings().size(), parser.getWarnings().toString());
		Assertions.assertNotNull(model.getRecordById("N1"));
	}

	@Test
	void textAfterTheOpeningTripleQuotesIsReported(){
		final FLEFParser parser = new FLEFParser();
		parser.parse(HEADER + "note N1 {\n\ttext \"\"\"abc\n\t\"\"\"\n}\n");

		Assertions.assertEquals(1, parser.getWarnings().size(), parser.getWarnings().toString());
	}

	@Test
	void duplicateIdsAndIdsThatDifferInCaseAreReported(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(HEADER + "note N1 {\n\ttext a\n}\nnote N1 {\n\ttext b\n}\nnote n2 {\n\ttext c\n}\n"
			+ "note N2 {\n\ttext d\n}\n");

		Assertions.assertEquals(List.of("N1"), parser.getDuplicateIds());
		Assertions.assertEquals(List.of("n2 / N2"), parser.getCaseClashIds());
		Assertions.assertEquals(3, model.getRecordCount());
	}

	@Test
	void commentLinesAreSkippedButNotInsideValues(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(HEADER + "# a comment\n// another\nnote N1 {\n\t# inside\n\ttext #hashtag //x\n"
			+ "\t// again\n\tkind general\n}\nnote N2 {\n\ttext \"\"\"\n\t# not a comment\n\t// neither\n\t\"\"\"\n}\n");

		Assertions.assertTrue(parser.getWarnings().isEmpty(), parser.getWarnings().toString());
		Assertions.assertEquals("#hashtag //x", FLEFRecordHelper.getChildValue(model.getRecordById("N1"), "text"));
		Assertions.assertEquals("# not a comment\n// neither\n", FLEFRecordHelper.getChildValue(model.getRecordById("N2"), "text"));
	}

	@Test
	void migrationsAreReported(){
		final FLEFParser parser = new FLEFParser();
		parser.parse(HEADER + "note N1 {\n\ttext a\n}\n");

		Assertions.assertFalse(parser.isMigrated());
	}

}

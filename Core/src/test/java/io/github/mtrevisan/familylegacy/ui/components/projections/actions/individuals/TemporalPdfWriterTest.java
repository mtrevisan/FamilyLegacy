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
package io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals;

import io.github.mtrevisan.familylegacy.groups.LifespanComparisonBuilder;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.temporal.TemporalDrawing;
import io.github.mtrevisan.familylegacy.temporal.TemporalProjectionModel;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;


/** The timeline drawn straight into a PDF page. */
class TemporalPdfWriterTest{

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


	private static String life(final String id, final String born, final String died){
		return "individual " + id + " {\n" + AUDIT + "}\n"
			+ event("B" + id, "birth", born) + participation("BP" + id, "B" + id, id)
			+ event("D" + id, "death", died) + participation("DP" + id, "D" + id, id);
	}

	private static String event(final String id, final String type, final String date){
		return "event " + id + " {\n\ttype " + type + "\n\tdate.value.point {\n\t\tvalue.full_date " + date + "\n\t\tcalendar gregorian\n\t}\n"
			+ AUDIT + "}\n";
	}

	private static String participation(final String id, final String eventId, final String individualId){
		return "event_participation " + id + " {\n\tevent " + eventId + "\n\tparticipant.individual " + individualId + "\n\trole principal\n"
			+ AUDIT + "}\n";
	}

	private static byte[] pdf(final TemporalProjectionModel model) throws IOException{
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		TemporalPdfWriter.write(model, TemporalDrawing.DEFAULT_WIDTH, out);
		return out.toByteArray();
	}


	@Test
	void theLivesAreDrawnOnASinglePageWithTheNamesAndTheYears() throws IOException{
		final FLEFModel file = new FLEFParser().parse(HEADER + life("I1", "1850-01-01", "1920-06-01") + life("I2", "1880-01-01", "1950-01-01"));
		final TemporalProjectionModel model = LifespanComparisonBuilder.build(file, List.of("I1", "I2"),
			LifespanComparisonBuilder.Options.defaults());

		try(final PDDocument document = Loader.loadPDF(pdf(model))){
			Assertions.assertEquals(1, document.getNumberOfPages());
			Assertions.assertEquals(TemporalDrawing.DEFAULT_WIDTH, document.getPage(0).getMediaBox().getWidth(), 0.5f);
			final String text = new PDFTextStripper().getText(document);
			Assertions.assertTrue(text.contains("I1") && text.contains("I2"), text);
			Assertions.assertTrue(text.contains("1900") || text.contains("1850"), "the axis has years: " + text);
		}
	}

	@Test
	void anEmptyModelIsAnEmptyPage() throws IOException{
		try(final PDDocument document = Loader.loadPDF(pdf(TemporalProjectionModel.empty()))){
			Assertions.assertEquals(1, document.getNumberOfPages());
			Assertions.assertTrue(new PDFTextStripper().getText(document).isBlank());
		}
	}

	@Test
	void whatTheFontCannotWriteBecomesAQuestionMark() throws IOException{
		final PDFont font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

		Assertions.assertEquals("Café – 日", TemporalPdfWriter.encodable("Café – 日", font).replace("?", "日"));
		Assertions.assertEquals("a?b", TemporalPdfWriter.encodable("a日b", font));
	}

}

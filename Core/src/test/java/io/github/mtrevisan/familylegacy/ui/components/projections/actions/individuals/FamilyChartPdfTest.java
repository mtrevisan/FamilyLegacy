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

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.temporal.TemporalDrawing;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import io.github.mtrevisan.familylegacy.tree.chart.ChartOptions;
import io.github.mtrevisan.familylegacy.tree.chart.FamilyChart;
import io.github.mtrevisan.familylegacy.tree.chart.FamilyChartBuilder;
import io.github.mtrevisan.familylegacy.tree.chart.FamilyChartDrawing;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;


/** The family chart on a PDF: one page as large as the chart, or tiles of a paper. */
class FamilyChartPdfTest{

	private static TemporalDrawing.Drawing drawing(final int ancestors, final int descendants) throws Exception{
		final String content;
		try(final InputStream stream = FamilyChartPdfTest.class.getResourceAsStream("/tests/TGMZ.flef")){
			content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
		}
		final FLEFModel model = new FLEFParser().parse(content);
		final GenealogyRepository repository = new GenealogyRepository(RelationshipReader.BIOLOGICAL, model);
		final FamilyChart chart = FamilyChartBuilder.build(repository, new ChartOptions("I1", ancestors, descendants,
			ChartOptions.Collaterals.SIBLINGS, true, false));
		Assertions.assertTrue(chart.persons().size() > 3, "the file has a family around I1");
		return FamilyChartDrawing.of(chart);
	}

	@Test
	void aSinglePageHoldsTheWholeChartWithTheNamesAsText() throws Exception{
		final TemporalDrawing.Drawing drawing = drawing(4, 2);
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		TemporalPdfWriter.write(drawing, TemporalPdfWriter.Paper.SINGLE_PAGE, false, out);

		try(final PDDocument document = Loader.loadPDF(out.toByteArray())){
			Assertions.assertEquals(1, document.getNumberOfPages());
			Assertions.assertFalse(new PDFTextStripper().getText(document).isBlank(), "the names are text");
			final String picture = System.getProperty("familylegacy.chartpng");
			if(picture != null)
				ImageIO.write(new PDFRenderer(document).renderImage(0, 0.6f), "png", new File(picture));
		}
	}

	@Test
	void theLettersOutsideTheWesternAlphabetAreEmbeddedNotQuestionMarks() throws Exception{
		final TemporalDrawing.Drawing drawing = new TemporalDrawing.Drawing(300, 60, java.util.List.of(
			new TemporalDrawing.Text(10, 30, 14, "#000000", false, false, "\u03a9\u03bc\u03ad\u03b3\u03b1 \u041a\u0438\u0440\u0438\u043b\u043b")));
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		TemporalPdfWriter.write(drawing, TemporalPdfWriter.Paper.SINGLE_PAGE, false, out);

		try(final PDDocument document = Loader.loadPDF(out.toByteArray())){
			final String text = new PDFTextStripper().getText(document);
			Assertions.assertTrue(text.contains("\u041a\u0438\u0440\u0438\u043b\u043b") && !text.contains("?"), text);
		}
	}

	@Test
	void theFontChosenIsUsedAndAnUnknownOneFallsBackToTheAutomaticOne() throws Exception{
		for(final String font : new String[]{"Arial", "No Such Font"}){
			final ByteArrayOutputStream out = new ByteArrayOutputStream();
			TemporalPdfWriter.write(drawing(2, 1), TemporalPdfWriter.Paper.SINGLE_PAGE, false, out, percent -> {}, font);

			try(final PDDocument document = Loader.loadPDF(out.toByteArray())){
				Assertions.assertFalse(new PDFTextStripper().getText(document).isBlank(), font);
			}
		}
	}

	@Test
	void theSameChartIsAnSvg() throws Exception{
		final String svg = io.github.mtrevisan.familylegacy.temporal.TemporalSvgWriter.write(drawing(4, 2));

		Assertions.assertTrue(svg.contains("<text"));
	}

	@Test
	void aBigChartIsCutInTilesOfThePaper() throws Exception{
		final TemporalDrawing.Drawing drawing = drawing(6, 3);
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		TemporalPdfWriter.write(drawing, TemporalPdfWriter.Paper.A4, true, out);

		final int columns = TemporalPdfWriter.tiles(drawing.width(), 842.f - 56.f);
		final int rows = TemporalPdfWriter.tiles(drawing.height(), 595.f - 56.f);
		try(final PDDocument document = Loader.loadPDF(out.toByteArray())){
			Assertions.assertEquals(columns * rows, document.getNumberOfPages());
			Assertions.assertTrue(document.getNumberOfPages() > 1, "the chart is " + drawing.width() + " x " + drawing.height());
			Assertions.assertEquals(842.f, document.getPage(0).getMediaBox().getWidth(), 0.01f);
		}
	}

}

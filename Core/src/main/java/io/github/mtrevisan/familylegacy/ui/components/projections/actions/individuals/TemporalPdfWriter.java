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

import io.github.mtrevisan.familylegacy.temporal.TemporalDrawing;
import io.github.mtrevisan.familylegacy.temporal.TemporalProjectionModel;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.function.IntConsumer;


/**
 * Writes a {@link TemporalProjectionModel} as a PDF document of a single page: the {@link TemporalDrawing} of the model drawn directly as
 * vector graphics (lines, rectangles and text), not printed from an SVG. One pixel of the drawing is one point of the page, so the page is
 * as large as the drawing; a viewer fits it to the screen or the paper.
 * <p>
 * The text is in a standard font of the PDF format, which has the Western characters only: any other character is written as a question
 * mark.
 * </p>
 */
public final class TemporalPdfWriter{

	/** The largest side of a page that the PDF viewers accept, in points. */
	private static final float MAX_PAGE_SIDE = 14_400.f;
	private static final String REPLACEMENT = "?";


	private TemporalPdfWriter(){}


	/**
	 * @param model	The model to draw.
	 * @param width	The width of the drawing in pixels (at least 480).
	 * @param out	Where the PDF is written; it is not closed.
	 * @throws IOException	If the document cannot be written.
	 */
	public static void write(final TemporalProjectionModel model, final int width, final OutputStream out) throws IOException{
		writeSinglePage(TemporalDrawing.of(model, width), out, null);
	}

	/** The paper a drawing is written on: the whole drawing on one page as large as it, or tiles of a standard size. */
	public enum Paper{

		/** One page as large as the drawing. */
		SINGLE_PAGE(0.f, 0.f),
		A4(595.f, 842.f),
		A3(842.f, 1_191.f),
		A2(1_191.f, 1_684.f),
		LETTER(612.f, 792.f);


		private final float width;
		private final float height;


		Paper(final float width, final float height){
			this.width = width;
			this.height = height;
		}

	}


	/** The margin around the printed part of a tile, where the marks and the number of the tile are. */
	private static final float TILE_MARGIN = 28.f;
	/** How much of a tile is repeated on the next one, so the pieces can be put together. */
	private static final float TILE_OVERLAP = 24.f;


	/**
	 * Writes a drawing on pages of a paper. A drawing that does not fit is cut in tiles at its true size, left to right and top to bottom,
	 * each tile repeating a strip (see {@link #TILE_OVERLAP}) of the previous one, with the marks of the corners and the position of the
	 * tile (row-column) in the margin.
	 *
	 * @param drawing	The drawing.
	 * @param paper	The paper.
	 * @param landscape	Whether the pages are wider than tall.
	 * @param out	Where the PDF is written; it is not closed.
	 * @throws IOException	If the document cannot be written.
	 */
	public static void write(final TemporalDrawing.Drawing drawing, final Paper paper, final boolean landscape, final OutputStream out)
			throws IOException{
		write(drawing, paper, landscape, out, percent -> {}, null);
	}

	/**
	 * The same, telling how far it is (0 to 100) after each page.
	 */
	public static void write(final TemporalDrawing.Drawing drawing, final Paper paper, final boolean landscape, final OutputStream out,
			final IntConsumer progress) throws IOException{
		write(drawing, paper, landscape, out, progress, null);
	}

	/**
	 * The same, with the font the user chose.
	 *
	 * @param font	The family of the font ({@code null} for the automatic one).
	 */
	public static void write(final TemporalDrawing.Drawing drawing, final Paper paper, final boolean landscape, final OutputStream out,
			final IntConsumer progress, final String font) throws IOException{
		if(paper == Paper.SINGLE_PAGE){
			writeSinglePage(drawing, out, font);
			return;
		}

		final float pageWidth = (landscape? paper.height: paper.width);
		final float pageHeight = (landscape? paper.width: paper.height);
		final float printableWidth = pageWidth - 2.f * TILE_MARGIN;
		final float printableHeight = pageHeight - 2.f * TILE_MARGIN;
		final int columns = tiles(drawing.width(), printableWidth);
		final int rows = tiles(drawing.height(), printableHeight);
		try(final PDDocument document = new PDDocument()){
			final PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
			final ChartFonts fonts = new ChartFonts(document, font);
			for(int row = 0; row < rows; row ++)
				for(int column = 0; column < columns; column ++){
					progress.accept((row * columns + column) * 100 / (rows * columns));
					final PDPage page = new PDPage(new PDRectangle(pageWidth, pageHeight));
					document.addPage(page);
					final float originX = column * (printableWidth - TILE_OVERLAP);
					final float originY = row * (printableHeight - TILE_OVERLAP);
					try(final PDPageContentStream content = new PDPageContentStream(document, page)){
						content.saveGraphicsState();
						content.addRect(TILE_MARGIN, TILE_MARGIN, printableWidth, printableHeight);
						content.clip();
						//the point of the drawing at (originX, originY) goes to the top left corner of the printed part
						content.transform(new Matrix(1, 0, 0, -1, TILE_MARGIN - originX, pageHeight - TILE_MARGIN + originY));
						//(only what touches the tile: a big chart has many tiles)
						for(final TemporalDrawing.Shape shape : drawing.shapes())
							if(touches(shape, originX, originY, originX + printableWidth, originY + printableHeight))
								draw(content, shape, fonts);
						content.restoreGraphicsState();
						marks(content, regular, pageWidth, pageHeight, row + 1, column + 1, rows, columns);
					}
				}
			document.save(out);
		}
	}

	/** @return	Whether the shape may be inside the rectangle (the text is measured by an estimate, on the safe side). */
	static boolean touches(final TemporalDrawing.Shape shape, final double x0, final double y0, final double x1, final double y1){
		return switch(shape){
			case final TemporalDrawing.Line line -> Math.max(line.x1(), line.x2()) >= x0 && Math.min(line.x1(), line.x2()) <= x1
				&& Math.max(line.y1(), line.y2()) >= y0 && Math.min(line.y1(), line.y2()) <= y1;
			case final TemporalDrawing.Rect rect -> rect.x() + rect.width() >= x0 && rect.x() <= x1 && rect.y() + rect.height() >= y0
				&& rect.y() <= y1;
			case final TemporalDrawing.Text text -> {
				final double width = text.text().length() * text.size();
				final double left = (text.middle()? text.x() - width / 2.: text.x());
				yield left + width >= x0 && left <= x1 && text.y() + text.size() >= y0 && text.y() - text.size() <= y1;
			}
			case final TemporalDrawing.Group group -> group.shapes().stream().anyMatch(part -> touches(part, x0, y0, x1, y1));
		};
	}

	/** @return	How many tiles, each repeating {@link #TILE_OVERLAP} of the previous one, cover the length. */
	static int tiles(final double length, final float printable){
		if(length <= printable)
			return 1;

		return 1 + (int)Math.ceil((length - printable) / (printable - TILE_OVERLAP));
	}

	private static void marks(final PDPageContentStream content, final PDFont font, final float pageWidth, final float pageHeight,
			final int row, final int column, final int rows, final int columns) throws IOException{
		content.setStrokingColor(Color.GRAY);
		content.setLineWidth(0.5f);
		final float m = TILE_MARGIN;
		final float tick = 10.f;
		for(final float x : new float[]{m, pageWidth - m})
			for(final float y : new float[]{m, pageHeight - m}){
				content.moveTo(x - tick, y);
				content.lineTo(x + tick, y);
				content.moveTo(x, y - tick);
				content.lineTo(x, y + tick);
			}
		content.stroke();
		content.setNonStrokingColor(Color.GRAY);
		content.beginText();
		content.setFont(font, 8.f);
		content.newLineAtOffset(m, 10.f);
		content.showText("r" + row + "-c" + column + "  (" + rows + " x " + columns + ")");
		content.endText();
	}

	private static void writeSinglePage(final TemporalDrawing.Drawing drawing, final OutputStream out, final String font) throws IOException{
		try(final PDDocument document = new PDDocument()){
			//(a drawing taller than a page can be is scaled down to fit)
			final float scale = Math.min(1.f, MAX_PAGE_SIDE / Math.max(drawing.width(), drawing.height()));
			final PDPage page = new PDPage(new PDRectangle(drawing.width() * scale, drawing.height() * scale));
			document.addPage(page);

			final ChartFonts fonts = new ChartFonts(document, font);
			try(final PDPageContentStream content = new PDPageContentStream(document, page)){
				//the origin of a page is at the bottom left, the one of the drawing at the top left
				content.transform(new Matrix(scale, 0, 0, -scale, 0, drawing.height() * scale));
				for(final TemporalDrawing.Shape shape : drawing.shapes())
					draw(content, shape, fonts);
			}
			document.save(out);
		}
	}


	private static void draw(final PDPageContentStream content, final TemporalDrawing.Shape shape, final ChartFonts fonts)
			throws IOException{
		switch(shape){
			case final TemporalDrawing.Line line -> {
				content.setStrokingColor(colorOf(line.stroke()));
				content.setLineWidth(1.f);
				content.moveTo((float)line.x1(), (float)line.y1());
				content.lineTo((float)line.x2(), (float)line.y2());
				content.stroke();
			}
			case final TemporalDrawing.Rect rect -> drawRect(content, rect);
			case final TemporalDrawing.Text text -> drawText(content, text, fonts);
			case final TemporalDrawing.Group group -> {
				for(final TemporalDrawing.Shape part : group.shapes())
					draw(content, part, fonts);
			}
		}
	}

	private static void drawRect(final PDPageContentStream content, final TemporalDrawing.Rect rect) throws IOException{
		content.saveGraphicsState();
		final PDExtendedGraphicsState state = new PDExtendedGraphicsState();
		state.setNonStrokingAlphaConstant((float)rect.fillOpacity());
		content.setGraphicsStateParameters(state);
		content.setNonStrokingColor(colorOf(rect.fill()));
		path(content, rect);
		content.fill();
		content.restoreGraphicsState();

		if(rect.stroke() != null){
			content.saveGraphicsState();
			content.setStrokingColor(colorOf(rect.stroke()));
			content.setLineWidth(1.f);
			if(rect.dashed())
				content.setLineDashPattern(new float[]{3.f, 2.f}, 0.f);
			path(content, rect);
			content.stroke();
			content.restoreGraphicsState();
		}
	}

	/** The outline of a rectangle, with the corners rounded if it asks. */
	private static void path(final PDPageContentStream content, final TemporalDrawing.Rect rect) throws IOException{
		final float x = (float)rect.x();
		final float y = (float)rect.y();
		final float w = (float)rect.width();
		final float h = (float)rect.height();
		final float r = (float)Math.min(rect.radius(), Math.min(w, h) / 2.);
		if(r <= 0.f){
			content.addRect(x, y, w, h);
			return;
		}

		//a quarter of a circle by a Bezier curve
		final float k = r * 0.5523f;
		content.moveTo(x + r, y);
		content.lineTo(x + w - r, y);
		content.curveTo(x + w - r + k, y, x + w, y + r - k, x + w, y + r);
		content.lineTo(x + w, y + h - r);
		content.curveTo(x + w, y + h - r + k, x + w - r + k, y + h, x + w - r, y + h);
		content.lineTo(x + r, y + h);
		content.curveTo(x + r - k, y + h, x, y + h - r + k, x, y + h - r);
		content.lineTo(x, y + r);
		content.curveTo(x, y + r - k, x + r - k, y, x + r, y);
		content.closePath();
	}

	private static void drawText(final PDPageContentStream content, final TemporalDrawing.Text text, final ChartFonts fonts) throws IOException{
		final List<ChartFonts.Run> runs = fonts.runs(text.text(), text.italic());
		if(runs.isEmpty())
			return;

		float x = (float)text.x();
		if(text.middle())
			x -= ChartFonts.width(runs) / 1000.f * text.size() / 2.f;
		content.setNonStrokingColor(colorOf(text.fill()));
		for(final ChartFonts.Run run : runs){
			content.beginText();
			content.setFont(run.font(), text.size());
			//the page is flipped: the text is turned back, so that it is not upside down
			content.setTextMatrix(new Matrix(1, 0, 0, -1, x, (float)text.y()));
			content.showText(run.text());
			content.endText();
			x += run.font().getStringWidth(run.text()) / 1000.f * text.size();
		}
	}

	/** @return	The text with a question mark in place of what the font cannot write. */
	static String encodable(final String text, final PDFont font){
		final StringBuilder sb = new StringBuilder(text.length());
		//(the figure dash of the lifespans is not in the font, the en dash is)
		text.replace('\u2012', '\u2013')
			.codePoints()
			.forEach(codePoint -> {
				final String character = new String(Character.toChars(codePoint));
				try{
					font.encode(character);
					sb.append(character);
				}
				catch(final IOException | IllegalArgumentException e){
					sb.append(REPLACEMENT);
				}
			});
		return sb.toString();
	}

	private static Color colorOf(final String hex){
		return Color.decode(hex);
	}

}

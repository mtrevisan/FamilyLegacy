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

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;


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
		final TemporalDrawing.Drawing drawing = TemporalDrawing.of(model, width);

		try(final PDDocument document = new PDDocument()){
			//(a drawing taller than a page can be is scaled down to fit)
			final float scale = Math.min(1.f, MAX_PAGE_SIDE / Math.max(drawing.width(), drawing.height()));
			final PDPage page = new PDPage(new PDRectangle(drawing.width() * scale, drawing.height() * scale));
			document.addPage(page);

			final PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
			final PDFont italic = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);
			try(final PDPageContentStream content = new PDPageContentStream(document, page)){
				//the origin of a page is at the bottom left, the one of the drawing at the top left
				content.transform(new org.apache.pdfbox.util.Matrix(scale, 0, 0, -scale, 0, drawing.height() * scale));
				for(final TemporalDrawing.Shape shape : drawing.shapes())
					draw(content, shape, regular, italic);
			}
			document.save(out);
		}
	}


	private static void draw(final PDPageContentStream content, final TemporalDrawing.Shape shape, final PDFont regular, final PDFont italic)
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
			case final TemporalDrawing.Text text -> drawText(content, text, (text.italic()? italic: regular));
			case final TemporalDrawing.Group group -> {
				for(final TemporalDrawing.Shape part : group.shapes())
					draw(content, part, regular, italic);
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

	private static void drawText(final PDPageContentStream content, final TemporalDrawing.Text text, final PDFont font) throws IOException{
		final String value = encodable(text.text(), font);
		if(value.isEmpty())
			return;

		float x = (float)text.x();
		if(text.middle())
			x -= font.getStringWidth(value) / 1000.f * text.size() / 2.f;
		content.setNonStrokingColor(colorOf(text.fill()));
		content.beginText();
		content.setFont(font, text.size());
		//the page is flipped: the text is turned back, so that it is not upside down
		content.setTextMatrix(new org.apache.pdfbox.util.Matrix(1, 0, 0, -1, x, (float)text.y()));
		content.showText(value);
		content.endText();
	}

	/** @return	The text with a question mark in place of what the font cannot write. */
	static String encodable(final String text, final PDFont font){
		final StringBuilder sb = new StringBuilder(text.length());
		text.codePoints()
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

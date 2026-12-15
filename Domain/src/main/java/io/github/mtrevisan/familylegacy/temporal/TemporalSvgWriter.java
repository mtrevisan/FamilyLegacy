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
package io.github.mtrevisan.familylegacy.temporal;

import java.util.Locale;


/**
 * Writes a {@link TemporalProjectionModel} as an SVG document: the {@link TemporalDrawing} of the model, which is the same rows, tracks,
 * bars and background bands that the temporal timelines show on the screen.
 * <p>
 * The SVG has no script and no external reference, so that it opens in a browser, a vector editor or a document, and prints to a PDF from
 * any of them. Each bar has a {@code <title>}, the tooltip of its label and dates.
 */
public final class TemporalSvgWriter{

	private TemporalSvgWriter(){}


	/**
	 * @param model	The model to draw.
	 * @return	The SVG document, 1200 pixels wide.
	 */
	public static String write(final TemporalProjectionModel model){
		return write(model, TemporalDrawing.DEFAULT_WIDTH);
	}

	/**
	 * @param model	The model to draw.
	 * @param width	The width of the document in pixels (at least 480).
	 * @return	The SVG document: an empty one, with no rows, if the model is empty.
	 */
	public static String write(final TemporalProjectionModel model, final int width){
		final TemporalDrawing.Drawing drawing = TemporalDrawing.of(model, width);
		return write(drawing);
	}

	/**
	 * @param drawing	The drawing to write.
	 * @return	The SVG document.
	 */
	public static String write(final TemporalDrawing.Drawing drawing){
		final StringBuilder svg = new StringBuilder(8192)
			.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
			.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(drawing.width()).append("\" height=\"")
			.append(drawing.height()).append("\" viewBox=\"0 0 ").append(drawing.width()).append(' ').append(drawing.height())
			.append("\" font-family=\"Tahoma, Verdana, sans-serif\">\n")
			.append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>\n");
		for(final TemporalDrawing.Shape shape : drawing.shapes())
			write(svg, shape);
		return svg.append("</svg>\n")
			.toString();
	}


	private static void write(final StringBuilder svg, final TemporalDrawing.Shape shape){
		switch(shape){
			case final TemporalDrawing.Line line -> svg.append("<line x1=\"").append(f(line.x1())).append("\" y1=\"").append(f(line.y1()))
				.append("\" x2=\"").append(f(line.x2())).append("\" y2=\"").append(f(line.y2())).append("\" stroke=\"").append(line.stroke())
				.append("\"/>\n");
			case final TemporalDrawing.Rect rect -> {
				svg.append("<rect x=\"").append(f(rect.x())).append("\" y=\"").append(f(rect.y())).append("\" width=\"").append(f(rect.width()))
					.append("\" height=\"").append(f(rect.height())).append('"');
				if(rect.radius() > 0)
					svg.append(" rx=\"").append(f(rect.radius())).append('"');
				svg.append(" fill=\"").append(rect.fill()).append('"');
				if(rect.fillOpacity() < 1)
					svg.append(" fill-opacity=\"").append(f(rect.fillOpacity(), 2)).append('"');
				if(rect.dashed())
					svg.append(" stroke-dasharray=\"3 2\"");
				if(rect.stroke() != null)
					svg.append(" stroke=\"").append(rect.stroke()).append('"');
				svg.append("/>\n");
			}
			case final TemporalDrawing.Text text -> {
				svg.append("<text x=\"").append(f(text.x())).append("\" y=\"").append(f(text.y())).append("\" font-size=\"").append(text.size())
					.append('"');
				if(text.italic())
					svg.append(" font-style=\"italic\"");
				if(text.middle())
					svg.append(" text-anchor=\"middle\"");
				svg.append(" fill=\"").append(text.fill()).append("\">").append(escape(text.text())).append("</text>\n");
			}
			case final TemporalDrawing.Group group -> {
				svg.append("<g><title>").append(escape(group.title())).append("</title>\n");
				for(final TemporalDrawing.Shape part : group.shapes())
					write(svg, part);
				svg.append("</g>\n");
			}
		}
	}

	private static String escape(final String text){
		final StringBuilder sb = new StringBuilder(text.length() + 8);
		for(int i = 0; i < text.length(); i ++){
			final char c = text.charAt(i);
			switch(c){
				case '&' -> sb.append("&amp;");
				case '<' -> sb.append("&lt;");
				case '>' -> sb.append("&gt;");
				case '"' -> sb.append("&quot;");
				case '\'' -> sb.append("&apos;");
				default -> {
					//the characters that XML 1.0 does not allow are dropped (a surrogate is allowed only as the pair of a character above U+FFFF)
					if(Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))){
						sb.append(c).append(text.charAt(i + 1));
						i ++;
					}
					else if(!Character.isSurrogate(c) && c != '\uFFFE' && c != '\uFFFF' && (c >= 0x20 || c == '\t' || c == '\n' || c == '\r'))
						sb.append(c);
				}
			}
		}
		return sb.toString();
	}

	private static String f(final double value){
		return f(value, 1);
	}

	private static String f(final double value, final int decimals){
		return String.format(Locale.ROOT, "%." + decimals + "f", value);
	}

}

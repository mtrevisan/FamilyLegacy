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
package io.github.mtrevisan.familylegacy.reports.renderers;

import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportMarkup;
import io.github.mtrevisan.reports.ReportRenderer;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * Renders a {@link ReportDocument} as a self-contained HTML5 file.
 *
 * <p>Anchor generation: when a heading of level 2 or higher contains a
 * record reference such as {@code [I12]} or {@code [E3]}, an HTML anchor
 * {@code <a id="I12"></a>} is emitted before the heading, so that internal
 * links of the form {@code [Giovanni Rossi](@I12@)} resolve once converted
 * to {@code <a href="#I12">Giovanni Rossi</a>}.</p>
 *
 * <p>Internal links: the protocol convention {@code [text](@id@)} is
 * converted to a standard HTML anchor. Inline Markdown
 * ({@code **bold**}, {@code *italic*}, {@code `code`}) is also supported.</p>
 *
 * <p>Image paths are made relative to the output directory, so the HTML can
 * be opened directly from disk without a web server.</p>
 */
public final class HtmlReportRenderer implements ReportRenderer{

	@Override
	public String id(){
		return "html";
	}

	@Override
	public String displayName(){
		return "HTML";
	}

	@Override
	public String extension(){
		return ".html";
	}

	private static final Pattern INLINE_CODE = Pattern.compile("`([^`]+?)`");
	private static final Pattern ITALIC = Pattern.compile("(?<!\\*)\\*(?!\\*)([^*]+?)(?<!\\*)\\*(?!\\*)");
	private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
	private static final Pattern BOLD_ITALIC = Pattern.compile("\\*\\*\\*(.+?)\\*\\*\\*");
	private static final Pattern STRIKE = Pattern.compile("~~(?=\\S)(.+?)(?<=\\S)~~");
	/** The underscores are emphasis only at the edge of a word ({@code snake_case_name} is not). */
	private static final Pattern BOLD_UNDERSCORE = Pattern.compile("(?<![_\\p{L}\\p{N}])__(?=\\S)(.+?)(?<=\\S)__(?![_\\p{L}\\p{N}])");
	private static final Pattern ITALIC_UNDERSCORE = Pattern.compile("(?<![_\\p{L}\\p{N}])_(?!_)(?=\\S)([^_]+?)(?<=\\S)_(?![_\\p{L}\\p{N}])");
	private static final String STYLE =
		"body{font-family:Georgia,serif;max-width:48em;margin:2em auto;line-height:1.5;}"
			+ "h1,h2,h3{border-bottom:1px solid #ccc;padding-bottom:.2em;}"
			+ "h1,h2,h3,h4,h5,h6{clear:both;}"
			+ "table{border-collapse:collapse;width:100%;margin:.5em 0;}"
			+ "td,th{border:1px solid #ccc;padding:2px 6px;text-align:left;}"
			+ "pre{white-space:pre-wrap;font-family:ui-monospace,monospace;}"
			+ "figure{margin:1em 0;}figcaption{font-size:.85em;color:#555;}"
			+ "a{color:#1f3864;text-decoration:none;}a:hover{text-decoration:underline;}";

	/** Matches a record reference such as {@code [I12]} inside heading text. */
	private static final Pattern RECORD_ID_PATTERN = Pattern.compile("\\[([A-Za-z]+\\d+)\\]");

	/** Matches the protocol's internal-link syntax {@code [text](@id@)}. */
	private static final Pattern INTERNAL_LINK_PATTERN = Pattern.compile(
		"\\[((?:[^\\[\\]]|\\[[^\\]]*\\])+?)\\]\\(@([A-Za-z]+\\d+)@\\)");


	@Override
	public void render(final ReportDocument document, final Path target) throws IOException{
		final ReportDocument doc = document.withFootnotesListed();
		try(BufferedWriter w = Files.newBufferedWriter(target, StandardCharsets.UTF_8)){
			writeDocument(w, doc, target.getParent());
		}
	}


	/* ======================================================================
	 *                          Document
	 * ====================================================================== */

	private static void writeDocument(final BufferedWriter w, final ReportDocument doc,
		final Path baseDir) throws IOException{
		w.write("<!DOCTYPE html><html lang=\"" + html(doc.language()) + "\"" + (doc.isRightToLeft()? " dir=\"rtl\"": "")
			+ "><head><meta charset=\"utf-8\">");
		w.write("<title>");
		w.write(html(doc.title()));
		w.write("</title>");
		w.write("<style>");
		w.write(STYLE);
		w.write("</style></head><body>");

		w.write("<h1>");
		w.write(html(doc.title()));
		w.write("</h1>");
		if(doc.subtitle() != null && !doc.subtitle().isBlank()){
			w.write("<p><em>");
			w.write(html(doc.subtitle()));
			w.write("</em></p>");
		}

		//the table of contents lists the chapters (the headings of the first level), each reached by an anchor of its own
		final List<ReportSection.Heading> allChapters = doc.sections().stream()
			.filter(s -> s instanceof ReportSection.Heading h && h.level() == 1)
			.map(ReportSection.Heading.class::cast)
			.toList();
		final List<ReportSection.Heading> chapters = ReportFormatters.contentsOf(allChapters);
		final boolean contents = (chapters.size() > 1);
		//(the anchors are of the chapters listed only: the others are the identity of the heading)
		final Map<ReportSection.Heading, Integer> anchors = new IdentityHashMap<>();
		for(int i = 0; i < chapters.size(); i ++)
			anchors.put(chapters.get(i), i + 1);
		if(contents){
			w.write("<nav><p><strong>");
			w.write(html(doc.contentsTitle()));
			w.write("</strong></p><ul>");
			for(int i = 0; i < chapters.size(); i ++){
				w.write("<li><a href=\"#toc-" + (i + 1) + "\">");
				w.write(html(chapters.get(i).text()));
				w.write("</a></li>");
			}
			w.write("</ul></nav>");
		}

		for(final ReportSection s : doc.sections()){
			if(contents && s instanceof ReportSection.Heading h && anchors.containsKey(h))
				w.write("<a id=\"toc-" + anchors.get(h) + "\"></a>");
			writeSection(w, s, baseDir);
		}

		w.write("</body></html>");
	}


	private static void writeSection(final BufferedWriter w, final ReportSection s,
		final Path baseDir) throws IOException{
		if(s instanceof ReportSection.Heading h)
			writeHeading(w, h);
		else if(s instanceof ReportSection.Paragraph p)
			writeParagraph(w, p);
		else if(s instanceof ReportSection.Spacer)
			w.write("<br>");
		else if(s instanceof ReportSection.BulletList b)
			writeBulletList(w, b);
		else if(s instanceof ReportSection.NumberedList n)
			writeNumberedList(w, n);
		else if(s instanceof ReportSection.Quote q)
			writeQuote(w, q);
		else if(s instanceof ReportSection.Table t)
			writeTable(w, t);
		else if(s instanceof ReportSection.Image img)
			writeImage(w, img, baseDir);
		else if(s instanceof ReportSection.HorizontalRule)
			w.write("<hr>");
		else if(s instanceof ReportSection.PageBreak)
			w.write("<div style=\"page-break-after:always\"></div>");
		else if(s instanceof ReportSection.Anchor(String id) && !id.isEmpty())
			w.write("<a id=\"" + html(id) + "\"></a>");
	}


	/* ======================================================================
	 *                          Headings
	 * ====================================================================== */

	private static void writeHeading(final BufferedWriter w, final ReportSection.Heading h)
		throws IOException{
		final int level = Math.clamp(h.level() + 1, 1, 6);

		// Anchor emission: for level >= 2 headings, extract any [Xxx] record
		// references from the heading text and emit one anchor per ID.
		if(h.level() >= 1){
			final List<String> ids = extractRecordIds(h.text());
			for(final String id : ids){
				w.write("<a id=\"");
				w.write(html(id));
				w.write("\"></a>");
			}
		}

		w.write("<h" + level + '>');
		w.write(inline(h.text()));
		w.write("</h" + level + '>');
	}


	/* ======================================================================
	 *                          Paragraphs / bullets
	 * ====================================================================== */

	private static void writeParagraph(final BufferedWriter w, final ReportSection.Paragraph p)
		throws IOException{
		// Descendants trees carry alignment with spaces and newlines: emit
		// them in a preformatted block so the layout is preserved.
		if(p.text().contains(StringUtils.LF)){
			w.write("<pre>");
			w.write(html(p.text()));
			w.write("</pre>");
		}
		else{
			w.write("<p>");
			w.write(inline(p.text()));
			w.write("</p>");
		}
	}


	private static void writeBulletList(final BufferedWriter w, final ReportSection.BulletList b)
		throws IOException{
		w.write(ReportMarkup.listMarkup(b.items(), false, 1, HtmlReportRenderer::item));
	}

	private static void writeNumberedList(final BufferedWriter w, final ReportSection.NumberedList n) throws IOException{
		w.write(ReportMarkup.listMarkup(n.items(), true, n.start(), HtmlReportRenderer::item));
	}

	private static void writeQuote(final BufferedWriter w, final ReportSection.Quote q) throws IOException{
		w.write("<blockquote>");
		for(final String paragraph : StringUtils.splitByWholeSeparator(Strings.CS.replace(q.text(), "\r\n", "\n"), "\n\n"))
			if(!paragraph.isBlank()){
				w.write("<p>");
				w.write(inline(paragraph.strip()));
				w.write("</p>");
			}
		w.write("</blockquote>");
	}

	/** @return	The text of an item of a list as markup: a task has a check box (that cannot be changed) before its text. */
	private static String item(final String item){
		final ReportMarkup.Task task = ReportMarkup.taskOf(item);
		if(task == ReportMarkup.Task.NONE)
			return inline(item);

		return "<input type=\"checkbox\" disabled" + (task == ReportMarkup.Task.DONE? " checked": "") + "> " + inline(ReportMarkup.withoutTask(item));
	}

	/** @return	The attribute that aligns a column ({@code style="text-align:right"}), empty if the column has no alignment. */
	private static String alignment(final ReportSection.Table t, final int column){
		final String alignment = t.alignment(column);
		return (alignment.isEmpty()? "": " style=\"text-align:" + alignment + "\"");
	}


	/* ======================================================================
	 *                          Tables
	 * ====================================================================== */

	private static void writeTable(final BufferedWriter w, final ReportSection.Table t)
		throws IOException{
		if(t.headers().isEmpty())
			return;

		final int cols = t.headers().size();

		w.write("<table><thead><tr>");
		for(int i = 0; i < t.headers().size(); i ++){
			w.write("<th" + alignment(t, i) + ">");
			w.write(inline(t.headers().get(i)));
			w.write("</th>");
		}
		w.write("</tr></thead><tbody>");

		for(final var row : t.rows()){
			w.write("<tr>");
			for(int i = 0; i < cols; i ++){
				final String cell = (i < row.size()? row.get(i): StringUtils.EMPTY);
				w.write("<td" + alignment(t, i) + ">");
				w.write(inline(cell));
				w.write("</td>");
			}
			w.write("</tr>");
		}
		w.write("</tbody></table>");
	}


	/* ======================================================================
	 *                          Images
	 * ====================================================================== */

	private static void writeImage(final BufferedWriter w, final ReportSection.Image img,
		final Path baseDir) throws IOException{
		final Path file = img.file();
		String href = file.toString().replace('\\', '/');
		if(baseDir != null){
			try{
				href = baseDir.relativize(file.toAbsolutePath()).toString().replace('\\', '/');
			}
			catch(final IllegalArgumentException ignored){
				// Different filesystem roots: keep the absolute path.
			}
		}

		final String style = img.alignment().style();
		w.write(style != null? "<figure style=\"" + style + "\"><img src=\"": "<figure><img src=\"");
		w.write(html(ReportFormatters.linkTarget(href)));
		w.write("\" alt=\"");
		final boolean hasCaption = (img.caption() != null && !img.caption().isBlank());
		w.write(html(hasCaption? img.caption(): img.formula()));
		w.write("\" style=\"max-width:100%\">");
		if(hasCaption){
			w.write("<figcaption>");
			w.write(html(img.caption()));
			w.write("</figcaption>");
		}
		w.write("</figure>");
	}


	/* ======================================================================
	 *                          Inline processing
	 * ====================================================================== */

	/** HTML-escapes the input. */
	private static String html(final String s){
		if(s == null)
			return StringUtils.EMPTY;

		return s.replace("&", "&amp;")
			.replace("<", "&lt;")
			.replace(">", "&gt;")
			.replace("\"", "&quot;");
	}

	/**
	 * Converts the inline Markdown of a text to HTML (see {@link ReportMarkup}): bold, italic, code, strikethrough, highlight, superscript,
	 * subscript, the links to an address and the protocol's internal link {@code [text](@id@)}, that becomes {@code <a href="#id">text</a>}; the
	 * text is escaped.
	 */
	private static String inline(final String s){
		return ReportMarkup.inline(s, id -> "#" + id);
	}

	private static String emphasis(final String text){
		// ***bold italic***, then **bold**
		final String both = BOLD_ITALIC.matcher(text).replaceAll("<b><i>$1</i></b>");
		final String bold = BOLD.matcher(both).replaceAll("<b>$1</b>");
		// *italic* — single asterisk not adjacent to another asterisk
		final String italic = ITALIC.matcher(bold).replaceAll("<i>$1</i>");
		// __bold__, _italic_ and ~~strikethrough~~
		final String underscored = ITALIC_UNDERSCORE.matcher(BOLD_UNDERSCORE.matcher(italic).replaceAll("<b>$1</b>")).replaceAll("<i>$1</i>");
		return STRIKE.matcher(underscored).replaceAll("<s>$1</s>");
	}


	/* ======================================================================
	 *                          Anchor helpers
	 * ====================================================================== */

	/**
	 * Extracts every record reference of the form {@code [XxxN]} from the
	 * given text, preserving order and removing duplicates.
	 */
	private static List<String> extractRecordIds(final String text){
		final List<String> out = new ArrayList<>();
		if(text == null)
			return out;
		final Matcher m = RECORD_ID_PATTERN.matcher(text);
		while(m.find()){
			final String id = m.group(1);
			if(!out.contains(id))
				out.add(id);
		}
		return out;
	}

}

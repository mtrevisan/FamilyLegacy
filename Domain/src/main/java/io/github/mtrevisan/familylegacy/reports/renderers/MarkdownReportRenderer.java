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
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * Renders a {@link ReportDocument} as GitHub-Flavored Markdown.
 *
 * <p>Anchor generation: when a heading of level 2 or higher contains a
 * record reference such as {@code [I12]} or {@code [E3]}, an HTML anchor is
 * emitted on the line before the heading, so that internal links of the
 * form {@code [Giovanni Rossi](@I12@)} resolve correctly once converted to
 * {@code [Giovanni Rossi](#I12)}.</p>
 *
 * <p>Internal links: the protocol convention {@code [text](@id@)} is
 * converted to the standard Markdown anchor form {@code [text](#id)}.</p>
 *
 * <p>Image paths are rewritten relative to the report's output directory,
 * so the resulting document is portable as long as the referenced media
 * files are moved alongside it.</p>
 */
public final class MarkdownReportRenderer implements ReportRenderer{

	@Override
	public String id(){
		return "markdown";
	}

	@Override
	public String displayName(){
		return "Markdown";
	}

	@Override
	public String extension(){
		return ".md";
	}

	/** Matches a record reference such as {@code [I12]} inside heading text. */
	private static final Pattern RECORD_ID_PATTERN = Pattern.compile("\\[([A-Za-z]+\\d+)\\]");

	/** Matches the protocol's internal-link syntax {@code (@id@)}. */
	private static final Pattern INTERNAL_LINK_PATTERN = Pattern.compile("\\(@([A-Za-z]+\\d+)@\\)");
	/** The deepest level of a list that is told apart (the ones below it are at it). */
	private static final int MAX_NESTING = 8;
	/** A code span, that is left as it is. */
	private static final Pattern CODE_SPAN = Pattern.compile("`[^`]+?`");
	private static final Pattern HIGHLIGHT = Pattern.compile("==(?=\\S)(.+?)(?<=\\S)==");
	private static final Pattern SUPERSCRIPT = Pattern.compile("\\^([^\\^\\s]+?)\\^");
	private static final Pattern SUBSCRIPT = Pattern.compile("(?<!~)~(?!~)([^~\\s]+?)(?<!~)~(?!~)");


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
		w.write("# ");
		w.write(linkify(doc.title()));
		w.newLine();
		w.newLine();

		if(doc.subtitle() != null && !doc.subtitle().isBlank()){
			w.write('*');
			w.write(doc.subtitle());
			w.write('*');
			w.newLine();
			w.newLine();
		}

		//the table of contents lists the chapters (the headings of the first level)
		final List<ReportSection.Heading> headings = doc.sections().stream()
			.filter(ReportSection.Heading.class::isInstance)
			.map(ReportSection.Heading.class::cast)
			.toList();
		final List<ReportSection.Heading> chapters = ReportFormatters.contentsOf(headings.stream()
			.filter(h -> h.level() == 1)
			.toList());
		if(chapters.size() > 1){
			//(the title of the document, written above, is a heading too: it takes the first slug)
			final Map<ReportSection.Heading, String> slugs = new IdentityHashMap<>();
			final Map<String, Integer> used = new HashMap<>();
			slug(doc.title(), used);
			for(final ReportSection.Heading heading : headings)
				slugs.put(heading, slug(heading.text(), used));

			w.write("**");
			w.write(doc.contentsTitle());
			w.write("**");
			w.newLine();
			w.newLine();
			for(final ReportSection.Heading chapter : chapters){
				w.write("- [");
				w.write(chapter.text());
				w.write("](#" + slugs.get(chapter) + ")");
				w.newLine();
			}
			w.newLine();
		}

		for(final ReportSection s : doc.sections())
			writeSection(w, s, baseDir);
	}


	/**
	 * The anchor that Markdown viewers give to a heading: the text in lower case, without the punctuation, the spaces made hyphens;
	 * the second heading with the same text gets {@code -1}, the third {@code -2}, and so on.
	 */
	private static String slug(final String text, final Map<String, Integer> used){
		final StringBuilder sb = new StringBuilder();
		for(final char c : linkify(text).toLowerCase(Locale.ROOT).toCharArray())
			if(Character.isLetterOrDigit(c) || c == '-' || c == '_')
				sb.append(c);
			else if(c == ' ')
				sb.append('-');
		final String base = sb.toString();
		final int count = used.merge(base, 1, Integer::sum) - 1;
		return (count == 0? base: base + "-" + count);
	}


	private static void writeSection(final BufferedWriter w, final ReportSection s,
		final Path baseDir) throws IOException{
		if(s instanceof ReportSection.Heading h)
			writeHeading(w, h);
		else if(s instanceof ReportSection.Paragraph p)
			writeParagraph(w, p);
		else if(s instanceof ReportSection.Spacer)
			w.newLine();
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
			writeHorizontalRule(w);
		else if(s instanceof ReportSection.PageBreak)
			writePageBreak(w);
		else if(s instanceof ReportSection.Anchor(String id) && !id.isEmpty()){
			//(an anchor is inline HTML, as the ones before the headings: the section that follows goes on right under it)
			w.write("<a id=\"" + ReportMarkup.escape(id) + "\"></a>");
			w.newLine();
		}
	}


	/* ======================================================================
	 *                          Headings
	 * ====================================================================== */

	private static void writeHeading(final BufferedWriter w, final ReportSection.Heading h)
		throws IOException{
		//(a heading goes down to the sixth level: deeper ones are not headings for the viewers of Markdown)
		final int level = Math.clamp(h.level(), 1, 6);

		// Anchor emission: for level >= 2 headings, extract any [Xxx] record
		// references from the heading text and emit one HTML anchor per ID on
		// a separate line before the heading itself.
		if(level >= 1){
			final List<String> ids = extractRecordIds(h.text());
			for(final String id : ids){
				w.write("<a id=\"");
				w.write(ReportMarkup.escape(id));
				w.write("\"></a>");
			}
			if(!ids.isEmpty())
				w.newLine();
		}

		w.write("#".repeat(level));
		w.write(' ');
		w.write(linkify(h.text()));
		w.newLine();
		w.newLine();
	}


	/* ======================================================================
	 *                          Paragraphs / bullets
	 * ====================================================================== */

	private static void writeParagraph(final BufferedWriter w, final ReportSection.Paragraph p)
		throws IOException{
		w.write(linkify(p.text()));
		w.newLine();
		w.newLine();
	}


	private static void writeBulletList(final BufferedWriter w, final ReportSection.BulletList b)
		throws IOException{
		//(a task, "[ ] text", is a task of GitHub Markdown as it is)
		writeItems(w, b.items(), false, 1);
	}

	private static void writeNumberedList(final BufferedWriter w, final ReportSection.NumberedList n) throws IOException{
		writeItems(w, n.items(), true, n.start());
	}

	/** The items of a list, a nested one indented by four spaces for each level, a numbered one counting from its first item. */
	private static void writeItems(final BufferedWriter w, final List<String> items, final boolean ordered, final int start) throws IOException{
		final int[] counters = new int[MAX_NESTING + 1];
		int previous = -1;
		for(final String item : items){
			final int depth = Math.min(MAX_NESTING, ReportMarkup.depthOf(item));
			//(a list that is opened counts from its start, the next item of a list from the one before)
			counters[depth] = (depth > previous? (depth == 0? start: 1): counters[depth] + 1);
			w.write("    ".repeat(depth));
			w.write(ReportMarkup.orderedAt(item, depth, ordered)? counters[depth] + ". ": "- ");
			w.write(linkify(ReportMarkup.withoutDepth(item)));
			w.newLine();
			previous = depth;
		}
		w.newLine();
	}

	private static void writeQuote(final BufferedWriter w, final ReportSection.Quote q) throws IOException{
		boolean first = true;
		for(final String paragraph : StringUtils.splitByWholeSeparator(Strings.CS.replace(q.text(), "\r\n", "\n"), "\n\n")){
			if(paragraph.isBlank())
				continue;

			if(!first){
				w.write(">");
				w.newLine();
			}
			for(final String line : StringUtils.splitPreserveAllTokens(paragraph.strip(), '\n')){
				w.write("> ");
				w.write(linkify(line));
				w.newLine();
			}
			first = false;
		}
		w.newLine();
	}


	/* ======================================================================
	 *                          Tables
	 * ====================================================================== */

	private static void writeTable(final BufferedWriter w, final ReportSection.Table t)
		throws IOException{
		final int cols = t.headers().size();
		if(cols == 0)
			return;

		// Header row
		w.write('|');
		for(final String h : t.headers()){
			w.write(' ');
			w.write(escapeCell(h));
			w.write(" |");
		}
		w.newLine();

		// Separator row
		w.write('|');
		for(int i = 0; i < cols; i ++)
			w.write(switch(t.alignment(i)){
				case "left" -> " :--- |";
				case "center" -> " :---: |";
				case "right" -> " ---: |";
				default -> " --- |";
			});
		w.newLine();

		// Body rows
		for(final List<String> row : t.rows()){
			w.write('|');
			for(int i = 0; i < cols; i ++){
				final String cell = (i < row.size()? row.get(i): StringUtils.EMPTY);
				w.write(' ');
				w.write(escapeCell(cell));
				w.write(" |");
			}
			w.newLine();
		}
		w.newLine();
	}

	/**
	 * Escapes a table cell so it does not break the pipe-table syntax.
	 * Pipes are backslash-escaped; embedded line breaks become spaces; the
	 * protocol's internal-link markers are converted to Markdown anchors.
	 */
	private static String escapeCell(final String s){
		if(s == null)
			return StringUtils.EMPTY;

		return linkify(s)
			.replace("|", "\\|")
			.replace(StringUtils.CR, StringUtils.EMPTY)
			.replace(StringUtils.LF, StringUtils.SPACE);
	}


	/* ======================================================================
	 *                          Images
	 * ====================================================================== */

	private static void writeImage(final BufferedWriter w, final ReportSection.Image img,
		final Path baseDir) throws IOException{
		//(a formula stays the source, as the Markdown of the story had it)
		if(!img.formula().isBlank()){
			w.write("$$");
			w.newLine();
			w.write(img.formula());
			w.newLine();
			w.write("$$");
			w.newLine();
			w.newLine();
			return;
		}

		final Path file = img.file();
		String href = file.toString().replace('\\', '/');

		// Prefer a path relative to the output directory so the Markdown
		// stays portable.
		if(baseDir != null){
			try{
				href = baseDir.relativize(file.toAbsolutePath()).toString().replace('\\', '/');
			}
			catch(final IllegalArgumentException ignored){
				// Different filesystem roots: keep the absolute path.
			}
		}

		w.write("![");
		w.write(img.caption() == null? StringUtils.EMPTY: img.caption());
		w.write("](");
		w.write(ReportFormatters.linkTarget(href));
		w.write(")");
		w.newLine();
		w.newLine();
	}


	/* ======================================================================
	 *                          Rules / breaks
	 * ====================================================================== */

	private static void writeHorizontalRule(final BufferedWriter w) throws IOException{
		w.write("---");
		w.newLine();
		w.newLine();
	}

	private static void writePageBreak(final BufferedWriter w) throws IOException{
		w.newLine();
		w.write("---");
		w.newLine();
		w.newLine();
	}


	/* ======================================================================
	 *                          Link / anchor helpers
	 * ====================================================================== */

	/**
	 * Converts the protocol's internal-link syntax {@code [text](@id@)} into
	 * the standard Markdown form {@code [text](#id)}. Everything else is
	 * left untouched, so any legitimate {@code @} in the text is preserved.
	 */
	private static String linkify(final String text){
		if(text == null)
			return StringUtils.EMPTY;

		String linked = text;
		if(text.contains("(@")){
			final Matcher m = INTERNAL_LINK_PATTERN.matcher(text);
			final StringBuilder sb = new StringBuilder();
			while(m.find())
				m.appendReplacement(sb, Matcher.quoteReplacement("(#" + m.group(1) + ")"));
			m.appendTail(sb);
			linked = sb.toString();
		}
		return extensions(linked);
	}

	/**
	 * The marks of the inline Markdown that GitHub Markdown does not have are written as the HTML it accepts: {@code ==highlight==} is
	 * {@code <mark>}, {@code ^superscript^} is {@code <sup>}, {@code ~subscript~} is {@code <sub>}, and the break of the line is {@code <br>}.
	 * What is in a code span is left as it is.
	 */
	private static String extensions(final String text){
		if(text.indexOf('=') < 0 && text.indexOf('^') < 0 && text.indexOf('~') < 0 && text.indexOf(ReportMarkup.LINE_BREAK) < 0)
			return text;

		final Matcher code = CODE_SPAN.matcher(text);
		final StringBuilder out = new StringBuilder(text.length() + 16);
		int start = 0;
		while(code.find()){
			out.append(extensionsOutsideCode(text.substring(start, code.start())))
				.append(code.group());
			start = code.end();
		}
		out.append(extensionsOutsideCode(text.substring(start)));
		return out.toString();
	}

	private static String extensionsOutsideCode(final String text){
		final String marked = HIGHLIGHT.matcher(text)
			.replaceAll("<mark>$1</mark>");
		final String raised = SUPERSCRIPT.matcher(marked)
			.replaceAll("<sup>$1</sup>");
		final String lowered = SUBSCRIPT.matcher(raised)
			.replaceAll("<sub>$1</sub>");
		return lowered.replace(String.valueOf(ReportMarkup.LINE_BREAK), "<br>");
	}

	/**
	 * Extracts every record reference of the form {@code [XxxN]} from the
	 * given text, preserving order and removing duplicates. The result is
	 * used to emit HTML anchors on section headings.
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

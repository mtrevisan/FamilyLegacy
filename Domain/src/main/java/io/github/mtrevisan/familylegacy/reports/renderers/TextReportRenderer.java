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

import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportMarkup;
import io.github.mtrevisan.reports.ReportRenderer;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;


public final class TextReportRenderer implements ReportRenderer{

	@Override
	public String id(){
		return "text";
	}

	@Override
	public String displayName(){
		return "Plain Text";
	}

	@Override
	public String extension(){
		return ".txt";
	}

	/** The deepest level of a list that is told apart (the ones below it are at it). */
	private static final int MAX_NESTING = 8;
	private static final Pattern LONE_ASTERISK = Pattern.compile("(?<!\\*)\\*(?!\\*)");
	@Override
	public void render(final ReportDocument document, final Path target) throws IOException{
		final ReportDocument doc = document.withFootnotesListed();
		try(BufferedWriter w = Files.newBufferedWriter(target, StandardCharsets.UTF_8)){
			w.write(stripInline(doc.title()));
			w.newLine();
			w.write("=".repeat(Math.min(80, doc.title().length())));
			w.newLine();
			w.newLine();
			for(final ReportSection s : doc.sections())
				writeSection(w, s);
		}
	}

	private static void writeSection(final BufferedWriter w, final ReportSection s) throws IOException{
		if(s instanceof ReportSection.Heading h){
			w.newLine();
			w.write(stripInline(h.text()));
			w.newLine();
			w.write("-".repeat(Math.min(80, h.text().length())));
			w.newLine();
			w.newLine();
		}
		else if(s instanceof ReportSection.Paragraph(String text)){
			w.write(stripInline(text));
			w.newLine();
		}
		else if(s instanceof ReportSection.Spacer){
			w.newLine();
		}
		else if(s instanceof ReportSection.BulletList(List<String> items))
			writeItems(w, items, false, 1);
		else if(s instanceof ReportSection.NumberedList(List<String> items, int start))
			writeItems(w, items, true, start);
		else if(s instanceof ReportSection.Quote(String text)){
			for(final String line : StringUtils.splitPreserveAllTokens(text, '\n'))
				if(!line.isBlank()){
					w.write("    | ");
					w.write(stripInline(line.strip()));
					w.newLine();
				}
		}
		else if(s instanceof ReportSection.Table(List<String> headers, List<List<String>> rows, List<String> alignments)){
			w.write(stripInline(String.join(" | ", headers)));
			w.newLine();
			w.write("-".repeat(60));
			w.newLine();
			for(final var row : rows){
				w.write(stripInline(String.join(" | ", row)));
				w.newLine();
			}
		}
		else if(s instanceof ReportSection.Image img){
			if(!img.formula().isBlank())
				w.write(img.formula());
			else{
				w.write("[image: ");
				w.write(img.file().toString());
				w.write("]");
			}
			w.newLine();
		}
		else if(s instanceof ReportSection.HorizontalRule){
			w.write("-".repeat(60));
			w.newLine();
		}
		else if(s instanceof ReportSection.PageBreak){
			w.newLine();
		}
	}

	/** The items of a list, a nested one indented by two spaces for each level, a numbered one counting from its first item. */
	private static void writeItems(final BufferedWriter w, final List<String> items, final boolean ordered, final int start) throws IOException{
		final int[] counters = new int[MAX_NESTING + 1];
		int previous = -1;
		for(final String item : items){
			final int depth = Math.min(MAX_NESTING, ReportMarkup.depthOf(item));
			counters[depth] = (depth > previous? (depth == 0? start: 1): counters[depth] + 1);
			w.write("  ".repeat(depth + 1));
			w.write(ReportMarkup.orderedAt(item, depth, ordered)? counters[depth] + ". ": "- ");
			w.write(stripInline(ReportMarkup.withoutDepth(item)));
			w.newLine();
			previous = depth;
		}
	}

	/** Takes the marks of the inline Markdown away (a text of several lines is preformatted: only the bold and the code marks are). */
	public static String stripInline(final String s){
		if(!s.contains(StringUtils.LF))
			return ReportMarkup.plain(s);

		return LONE_ASTERISK.matcher(s.replace("**", StringUtils.EMPTY)
			.replace("`", StringUtils.EMPTY))
			.replaceAll(StringUtils.EMPTY);
	}
}

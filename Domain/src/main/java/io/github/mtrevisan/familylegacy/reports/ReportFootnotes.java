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

import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


/**
 * The footnotes of the notes and of the stories of a report: {@code text[^label]} in a text and, in the same text, {@code [^label]: the note} (a
 * line, with the lines indented under it that go on). A reference becomes the number of its note, raised ({@code ^[1](@FN1@)^}: a link to the note),
 * and the notes are listed, numbered in the order of the references, in a section {@code Footnotes} at the end of the report (or of the book): each
 * is {@code ^[1](@FR1@)^ the note}, with the number that is a link back to the place of the reference. A report has no foot of a page, and the
 * formats are not all paged: the notes are at its end.
 */
final class ReportFootnotes{

	private static final String OPEN = "[^";
	private static final String DEFINITION_END = "]:";
	private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();


	private ReportFootnotes(){}


	/** What a report collects while it is written: the texts of its footnotes, in the order of the references. */
	static final class Scope implements AutoCloseable{

		private final Scope previous = CURRENT.get();
		private final List<String> notes = new ArrayList<>();


		Scope(){
			CURRENT.set(this);
		}


		/** @return	The texts of the footnotes, the first one is number 1. */
		List<String> notes(){
			return notes;
		}

		@Override
		public void close(){
			if(previous == null)
				CURRENT.remove();
			else
				CURRENT.set(previous);
		}

	}


	/**
	 * Replaces the references of the footnotes of a text by the numbers, and keeps the notes for the section of the end.
	 *
	 * @param text	The text of a note or of a story, with its links already written as the report has them.
	 * @return	The text without the lines of the definitions, and with the references of the notes that are defined as numbers; the text as it is
	 * 	outside a report (there is no end where to write the notes), or if it has no definition.
	 */
	static String process(final String text){
		final Scope scope = CURRENT.get();
		if(scope == null || !text.contains(OPEN))
			return text;

		final Map<String, String> definitions = new HashMap<>();
		final List<String> rest = extract(StringUtils.splitPreserveAllTokens(text, '\n'), definitions);
		if(definitions.isEmpty())
			return text;

		//(a label referenced more than once is one note)
		final Map<String, Integer> numbers = new HashMap<>();
		final StringBuilder out = new StringBuilder(text.length());
		final String body = String.join("\n", rest);
		int i = 0;
		while(i < body.length()){
			final int open = body.indexOf(OPEN, i);
			final int close = (open >= 0? body.indexOf(']', open + OPEN.length()): -1);
			if(open < 0 || close < 0){
				out.append(body, i, body.length());
				break;
			}

			final String label = body.substring(open + OPEN.length(), close);
			out.append(body, i, open);
			if(definitions.containsKey(label)){
				final int number = numbers.computeIfAbsent(label, key -> {
					scope.notes.add(definitions.get(key));
					return scope.notes.size();
				});
				out.append("^[").append(number).append("](@").append(anchorOf(number)).append("@)^");
			}
			else
				out.append(body, open, close + 1);
			i = close + 1;
		}
		return out.toString();
	}

	/** @return	The lines that are not the definition of a note (the definitions are put in the map, by label). */
	private static List<String> extract(final String[] lines, final Map<String, String> definitions){
		final List<String> rest = new ArrayList<>(lines.length);
		for(int i = 0; i < lines.length; i ++){
			final String line = lines[i];
			final int close = (line.startsWith(OPEN)? line.indexOf(DEFINITION_END): -1);
			if(close <= OPEN.length() || StringUtils.containsAny(line.substring(OPEN.length(), close), ' ', '[', ']')){
				rest.add(line);
				continue;
			}

			final StringBuilder note = new StringBuilder(line.substring(close + DEFINITION_END.length()).strip());
			while(i + 1 < lines.length && !lines[i + 1].isBlank() && (lines[i + 1].startsWith("    ") || lines[i + 1].startsWith("\t"))){
				i ++;
				note.append(' ').append(lines[i].strip());
			}
			definitions.putIfAbsent(line.substring(OPEN.length(), close), note.toString());
		}
		return rest;
	}

	/** @return	The anchor of the note of a number (the place where the note is): {@code FN3}. */
	static String anchorOf(final int number){
		return "FN" + number;
	}

	/** @return	The anchor of the place of a text where the note of a number is referenced: {@code FR3}. */
	static String referenceAnchorOf(final int number){
		return "FR" + number;
	}

	/**
	 * @param document	The report.
	 * @param scope	What its texts have of footnotes.
	 * @param labels	The labels, in the language of the report.
	 * @return	The report followed by its footnotes, or the report as it is if it has none.
	 */
	static ReportDocument appendTo(final ReportDocument document, final Scope scope, final ReportLabels labels){
		final List<ReportSection> section = sectionsOf(scope, labels);
		if(section.isEmpty())
			return document;

		final List<ReportSection> sections = new ArrayList<>(document.sections());
		sections.addAll(section);
		return new ReportDocument(document.title(), document.subtitle(), sections, document.language(), document.contentsTitle());
	}

	/** @return	The heading and the notes (each preceded by its anchor), none if there are no notes. */
	static List<ReportSection> sectionsOf(final Scope scope, final ReportLabels labels){
		if(scope.notes().isEmpty())
			return List.of();

		final List<ReportSection> sections = new ArrayList<>(scope.notes().size() * 2 + 1);
		sections.add(new ReportSection.Heading(1, labels.sections().footnotes()));
		for(int i = 0; i < scope.notes().size(); i ++){
			final int number = i + 1;
			sections.add(new ReportSection.Anchor(anchorOf(number)));
			sections.add(new ReportSection.Paragraph("^[" + number + "](@" + referenceAnchorOf(number) + "@)^ " + scope.notes().get(i)));
		}
		return sections;
	}

}

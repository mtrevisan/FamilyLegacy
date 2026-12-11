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
package io.github.mtrevisan.reports;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


/**
 * A block of a report. The texts are Markdown inline text; a {@code null} text (or cell, or item) is taken as an empty one.
 */
public sealed interface ReportSection{

	/**
	 * @param level	The level of the heading, {@code 1} the highest (a smaller value is taken as {@code 1}).
	 * @param text	The text.
	 */
	record Heading(int level, String text) implements ReportSection{
		public Heading{
			level = Math.max(1, level);
			text = nullToEmpty(text);
		}
	}

	/** @param text	The text; if it has new lines it is preformatted (its alignment is kept, and it has no Markdown). */
	record Paragraph(String text) implements ReportSection{
		public Paragraph{
			text = nullToEmpty(text);
		}
	}

	record Spacer() implements ReportSection{
		/** The only one needed, since it carries nothing. */
		public static final Spacer INSTANCE = new Spacer();
	}

	record BulletList(List<String> items) implements ReportSection{
		public BulletList{
			items = allOrEmpty(items);
		}
	}

	/**
	 * @param items	The items.
	 * @param start	The number of the first one (the next ones follow it).
	 */
	record NumberedList(List<String> items, int start) implements ReportSection{
		public NumberedList{
			items = allOrEmpty(items);
		}

		/** A list that starts from 1. */
		public NumberedList(final List<String> items){
			this(items, 1);
		}
	}

	/** @param text	The text of a block quote; the paragraphs of it are separated by blank lines. */
	record Quote(String text) implements ReportSection{
		public Quote{
			text = nullToEmpty(text);
		}
	}

	/**
	 * @param headers	The headers; can be empty.
	 * @param rows	The rows; a row shorter than the widest one is completed with empty cells.
	 * @param alignments	The alignment of each column: {@code left}, {@code center}, {@code right}, or empty (as the format does); can be shorter
	 * 	than the columns.
	 */
	record Table(List<String> headers, List<List<String>> rows, List<String> alignments) implements ReportSection{
		public Table{
			headers = allOrEmpty(headers);
			rows = (rows == null? List.of(): rows.stream()
				.map(ReportSection::allOrEmpty)
				.toList());
			alignments = allOrEmpty(alignments);
		}

		/** A table whose columns have the alignment the format gives them. */
		public Table(final List<String> headers, final List<List<String>> rows){
			this(headers, rows, List.of());
		}

		/** @return	The number of columns: the one of the widest between the headers and the rows. */
		public int columns(){
			int columns = headers.size();
			for(final List<String> row : rows)
				columns = Math.max(columns, row.size());
			return columns;
		}

		/** @return	The alignment of a column ({@code left}, {@code center} or {@code right}), empty if it has none. */
		public String alignment(final int column){
			return (column >= 0 && column < alignments.size()? alignments.get(column): "");
		}
	}

	/**
	 * @param file	The image file.
	 * @param caption	The caption; empty if {@code null}.
	 * @param alignment	Where the image is put; {@link ImageAlignment#DEFAULT} if {@code null}.
	 * @param formula	The source (LaTeX) of a formula whose typeset image this is; empty if the image is not a formula. The formats that cannot show
	 * 	the image write the source, the others use it as the alternative text.
	 */
	record Image(Path file, String caption, ImageAlignment alignment, String formula) implements ReportSection{
		public Image{
			Objects.requireNonNull(file, "The image file is required");
			caption = nullToEmpty(caption);
			alignment = (alignment != null? alignment: ImageAlignment.DEFAULT);
			formula = nullToEmpty(formula);
		}

		/** An image where the format puts it by default, or somewhere else. */
		public Image(final Path file, final String caption, final ImageAlignment alignment){
			this(file, caption, alignment, null);
		}

		/** An image where the format puts it by default. */
		public Image(final Path file, final String caption){
			this(file, caption, ImageAlignment.DEFAULT, null);
		}
	}

	/**
	 * The footnotes of a report: the texts of the notes, the first one is number 1. The text of a reference to a note is {@code ^[1](@FN1@)^}
	 * (a raised number that links to the note). A format with pages (PDF, Word) writes each note at the foot of the page of its reference and
	 * writes nothing at the place of this section; the other formats list the notes where the section is (see {@link #listed()}).
	 *
	 * @param heading	The heading of the list of the notes, for the formats that list them.
	 * @param notes	The texts of the notes (Markdown inline text).
	 */
	record Footnotes(String heading, List<String> notes) implements ReportSection{
		/** The prefix of the identifier of the place of a note ({@code FN3}). */
		public static final String NOTE_PREFIX = "FN";
		/** The prefix of the identifier of the place of a text where a note is referenced ({@code FR3}). */
		public static final String REFERENCE_PREFIX = "FR";

		public Footnotes{
			heading = nullToEmpty(heading);
			notes = allOrEmpty(notes);
		}

		/** @return	The sections that list the notes: the heading, then each note preceded by its anchor and with its number as a link back to the reference. */
		public List<ReportSection> listed(){
			if(notes.isEmpty())
				return List.of();

			final List<ReportSection> sections = new ArrayList<>(notes.size() * 2 + 1);
			sections.add(new Heading(1, heading));
			for(int i = 0; i < notes.size(); i ++){
				final int number = i + 1;
				sections.add(new Anchor(NOTE_PREFIX + number));
				sections.add(new Paragraph("^[" + number + "](@" + REFERENCE_PREFIX + number + "@)^ " + notes.get(i)));
			}
			return sections;
		}
	}

	/**
	 * A place of the report that a link points to ({@code [text](@id@)}): nothing is written for it, but the formats that have links make the
	 * place reachable by the identifier. (The headings that end with the identifier of a record are places too: this is for a place in a text.)
	 *
	 * @param id	The identifier: a letter or more and a number ({@code C12}), as the identifier of a record is.
	 */
	record Anchor(String id) implements ReportSection{
		public Anchor{
			id = nullToEmpty(id);
		}
	}

	record PageBreak() implements ReportSection{
		/** The only one needed, since it carries nothing. */
		public static final PageBreak INSTANCE = new PageBreak();
	}

	record HorizontalRule() implements ReportSection{
		/** The only one needed, since it carries nothing. */
		public static final HorizontalRule INSTANCE = new HorizontalRule();
	}


	private static String nullToEmpty(final String text){
		return (text == null? "": text);
	}

	private static List<String> allOrEmpty(final List<String> texts){
		if(texts == null)
			return List.of();

		return texts.stream()
			.map(ReportSection::nullToEmpty)
			.toList();
	}

}

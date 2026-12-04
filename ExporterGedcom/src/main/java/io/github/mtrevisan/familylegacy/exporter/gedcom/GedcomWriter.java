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
package io.github.mtrevisan.familylegacy.exporter.gedcom;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.io.IOException;
import java.io.Writer;


/**
 * Writes the lines of a GEDCOM file: {@code level [xref] tag [value]}. A value with line breaks continues on {@code CONT} lines and, in
 * GEDCOM 5.5.1, a long line continues on {@code CONC} lines (GEDCOM 7.0 has no limit on the length of a line and no {@code CONC}).
 */
final class GedcomWriter{

	/** The longest value that a line of GEDCOM 5.5.1 carries (the limit is 255 characters for the whole line). */
	private static final int MAX_VALUE = 230;
	private static final String TAG_CONT = "CONT";
	private static final String TAG_CONC = "CONC";


	private final Writer out;
	private final boolean version7;


	GedcomWriter(final Writer out, final boolean version7){
		this.out = out;
		this.version7 = version7;
	}


	/** Writes a line with no value. */
	void line(final int level, final String tag) throws IOException{
		raw(level, null, tag, null);
	}

	/** Writes a line with a text value (the text of a line that starts with an at sign is escaped). */
	void line(final int level, final String tag, final String value) throws IOException{
		if(value == null){
			raw(level, null, tag, null);
			return;
		}

		//an at sign is written twice: anywhere in GEDCOM 5.5.1, at the start of the value in GEDCOM 7.0
		final String text = (version7? (value.startsWith("@")? "@" + value: value): Strings.CS.replace(value, "@", "@@"));
		final String[] rows = StringUtils.splitPreserveAllTokens(Strings.CS.replace(Strings.CS.replace(text, "\r\n", "\n"), "\r", "\n"), '\n');
		for(int i = 0; i < rows.length; i ++){
			final String row = rows[i];
			if(i > 0){
				raw(level + 1, null, TAG_CONT, row.isEmpty()? null: firstChunk(row));
				continueLong(level, row);
				continue;
			}
			raw(level, null, tag, row.isEmpty()? null: firstChunk(row));
			continueLong(level, row);
		}
	}

	/** Writes a line whose value is a pointer to a record. */
	void pointer(final int level, final String tag, final String xref) throws IOException{
		raw(level, null, tag, "@" + xref + "@");
	}

	/** Writes the first line of a record: {@code 0 @xref@ TAG}. */
	void record(final String xref, final String tag) throws IOException{
		raw(0, xref, tag, null);
	}

	/** Writes a line with a tag and a value that has to be written as it is (a pointer, a keyword, a date). */
	void verbatim(final int level, final String tag, final String value) throws IOException{
		raw(level, null, tag, value);
	}

	private String firstChunk(final String row){
		return (version7 || row.length() <= MAX_VALUE? row: row.substring(0, MAX_VALUE));
	}

	private void continueLong(final int level, final String row) throws IOException{
		if(version7)
			return;

		for(int start = MAX_VALUE; start < row.length(); start += MAX_VALUE)
			raw(level + 1, null, TAG_CONC, row.substring(start, Math.min(row.length(), start + MAX_VALUE)));
	}

	private void raw(final int level, final String xref, final String tag, final String value) throws IOException{
		out.write(Integer.toString(level));
		if(xref != null)
			out.write(" @" + xref + "@");
		out.write(' ');
		out.write(tag);
		if(value != null){
			out.write(' ');
			out.write(value);
		}
		out.write("\r\n");
	}

}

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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringWriter;


class GedcomWriterTest{

	private static String write(final boolean version7, final int level, final String tag, final String value) throws IOException{
		final StringWriter out = new StringWriter();
		new GedcomWriter(out, version7).line(level, tag, value);
		return out.toString();
	}


	@Test
	void aSimpleValueIsOneLine() throws IOException{
		Assertions.assertEquals("1 NOTE hello\r\n", write(false, 1, "NOTE", "hello"));
		Assertions.assertEquals("1 NOTE\r\n", write(false, 1, "NOTE", null));
		//(an empty text has no row: nothing is written, the callers do not export empty values)
		Assertions.assertEquals("", write(false, 1, "NOTE", ""));
	}

	@Test
	void lineBreaksContinueOnContLines() throws IOException{
		Assertions.assertEquals("1 NOTE a\r\n2 CONT b\r\n2 CONT\r\n2 CONT c\r\n", write(false, 1, "NOTE", "a\nb\n\nc"));
		Assertions.assertEquals("1 NOTE a\r\n2 CONT b\r\n", write(false, 1, "NOTE", "a\r\nb"));
		Assertions.assertEquals("1 NOTE a\r\n2 CONT b\r\n", write(false, 1, "NOTE", "a\rb"));
		Assertions.assertEquals("1 NOTE a\r\n2 CONT b\r\n", write(true, 1, "NOTE", "a\nb"));
	}

	@Test
	void anAtSignIsDoubledAnywhereInGedcom551() throws IOException{
		Assertions.assertEquals("1 NOTE a@@b @@c\r\n", write(false, 1, "NOTE", "a@b @c"));
		Assertions.assertEquals("1 NOTE x\r\n2 CONT @@y\r\n", write(false, 1, "NOTE", "x\n@y"));
	}

	@Test
	void anAtSignIsDoubledOnlyAtTheStartOfARowInGedcom7() throws IOException{
		Assertions.assertEquals("1 NOTE a@b\r\n", write(true, 1, "NOTE", "a@b"));
		Assertions.assertEquals("1 NOTE @@a\r\n", write(true, 1, "NOTE", "@a"));
		Assertions.assertEquals("1 NOTE x\r\n2 CONT @@y\r\n", write(true, 1, "NOTE", "x\n@y"));
	}

	@Test
	void aLongRowIsSplitOnConcLinesInGedcom551() throws IOException{
		final String chunk = "x".repeat(230);
		Assertions.assertEquals("1 NOTE " + chunk + "\r\n2 CONC " + chunk + "\r\n2 CONC " + "x".repeat(40) + "\r\n",
			write(false, 1, "NOTE", "x".repeat(500)));
		//exactly the longest value: no continuation
		Assertions.assertEquals("1 NOTE " + chunk + "\r\n", write(false, 1, "NOTE", chunk));
	}

	@Test
	void aChunkIsNeverCutBetweenTheTwoAtSigns() throws IOException{
		final String head = "x".repeat(229);
		Assertions.assertEquals("1 NOTE " + head + "\r\n2 CONC @@y\r\n", write(false, 1, "NOTE", head + "@y"));
	}

	@Test
	void aChunkIsNeverCutInsideASurrogatePair() throws IOException{
		final String head = "x".repeat(229);
		final String emoji = new String(Character.toChars(0x1F600));
		Assertions.assertEquals("1 NOTE " + head + "\r\n2 CONC " + emoji + "\r\n", write(false, 1, "NOTE", head + emoji));
	}

	@Test
	void gedcom7HasNeitherLimitNorConc() throws IOException{
		final String text = "x".repeat(500);
		Assertions.assertEquals("1 NOTE " + text + "\r\n", write(true, 1, "NOTE", text));
	}

	@Test
	void pointersRecordsAndVerbatimValuesAreWrittenAsTheyAre() throws IOException{
		final StringWriter out = new StringWriter();
		final GedcomWriter writer = new GedcomWriter(out, false);
		writer.record("I1", "INDI");
		writer.pointer(1, "FAMS", "F1");
		writer.verbatim(1, "SEX", "M");
		writer.line(1, "BIRT");
		Assertions.assertEquals("0 @I1@ INDI\r\n1 FAMS @F1@\r\n1 SEX M\r\n1 BIRT\r\n", out.toString());
	}

}

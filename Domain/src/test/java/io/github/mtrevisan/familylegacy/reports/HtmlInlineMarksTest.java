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

import io.github.mtrevisan.familylegacy.reports.renderers.HtmlReportRenderer;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


/** The inline marks of the text in the HTML report: asterisks and underscores, both together, strikethrough. */
class HtmlInlineMarksTest{

	private static String render(final String text, final Path directory) throws IOException{
		final Path target = directory.resolve("report.html");
		new HtmlReportRenderer().render(new ReportDocument("Title", null, List.of(new ReportSection.Paragraph(text)), "en", "Contents"), target);
		return Files.readString(target, StandardCharsets.UTF_8);
	}


	@Test
	void boldItalicAndBothTogether(@TempDir final Path directory) throws IOException{
		final String html = render("**b** *i* ***both***", directory);
		Assertions.assertTrue(html.contains("<b>b</b> <i>i</i> <i><b>both</b></i>"), html);
	}

	@Test
	void underscoresAndStrikethrough(@TempDir final Path directory) throws IOException{
		final String html = render("__b__ _i_ ~~gone~~", directory);
		Assertions.assertTrue(html.contains("<b>b</b> <i>i</i> <s>gone</s>"), html);
	}

	@Test
	void anUnderscoreInsideAWordIsNotEmphasis(@TempDir final Path directory) throws IOException{
		final String html = render("snake_case_name and 2 _ 3 _ 4", directory);
		Assertions.assertTrue(html.contains("snake_case_name and 2 _ 3 _ 4"), html);
		Assertions.assertFalse(html.contains("<i>case</i>"), html);
	}

	@Test
	void markupCharactersOfANoteAreEscaped(@TempDir final Path directory) throws IOException{
		final String html = render("1 < 2 & 3 > 2, \"quoted\"", directory);
		Assertions.assertTrue(html.contains("1 &lt; 2 &amp; 3 &gt; 2, &quot;quoted&quot;"), html);
	}

	@Test
	void anAsteriskInTheMiddleOfAWordMakesItalicWithoutBreakingTheText(@TempDir final Path directory) throws IOException{
		final String html = render("a*b*c and 5 * 3 = 15", directory);
		Assertions.assertTrue(html.contains("5 * 3 = 15"), html);
		Assertions.assertFalse(html.contains("<b>"), html);
	}

}

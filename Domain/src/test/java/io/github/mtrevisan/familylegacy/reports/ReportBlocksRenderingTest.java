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
import io.github.mtrevisan.familylegacy.reports.renderers.MarkdownReportRenderer;
import io.github.mtrevisan.familylegacy.reports.renderers.TextReportRenderer;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportRenderer;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


/** The numbered lists, the block quotes, the tasks and the alignment of the columns, in the HTML, the Markdown and the text. */
class ReportBlocksRenderingTest{

	private static String render(final ReportRenderer renderer, final String name, final Path directory, final ReportSection... sections) throws IOException{
		final Path target = directory.resolve(name);
		renderer.render(new ReportDocument("Title", null, List.of(sections), "en", "Contents"), target);
		return Files.readString(target, StandardCharsets.UTF_8).replace("\r\n", "\n");
	}


	@Test
	void theHtmlHasTheNumberedListTheQuoteTheTaskAndTheAlignment(@TempDir final Path directory) throws IOException{
		final String html = render(new HtmlReportRenderer(), "r.html", directory,
			new ReportSection.NumberedList(List.of("a", "b"), 3),
			new ReportSection.Quote("one *two*\n\nthree"),
			new ReportSection.BulletList(List.of("[ ] to do", "[x] done")),
			new ReportSection.Table(List.of("a", "b"), List.of(List.of("1", "2")), List.of("", "right")));

		Assertions.assertTrue(html.contains("<ol start=\"3\"><li>a</li><li>b</li></ol>"), html);
		Assertions.assertTrue(html.contains("<blockquote><p>one <i>two</i></p><p>three</p></blockquote>"), html);
		Assertions.assertTrue(html.contains("<li><input type=\"checkbox\" disabled> to do</li>"), html);
		Assertions.assertTrue(html.contains("<li><input type=\"checkbox\" disabled checked> done</li>"), html);
		Assertions.assertTrue(html.contains("<th style=\"text-align:right\">b</th>"), html);
		Assertions.assertTrue(html.contains("<td style=\"text-align:right\">2</td>"), html);
	}

	@Test
	void theMarkdownHasThemToo(@TempDir final Path directory) throws IOException{
		final String text = render(new MarkdownReportRenderer(), "r.md", directory,
			new ReportSection.NumberedList(List.of("a", "b"), 3),
			new ReportSection.Quote("one\n\nthree"),
			new ReportSection.BulletList(List.of("[ ] to do", "[x] done")),
			new ReportSection.Table(List.of("a", "b", "c"), List.of(List.of("1", "2", "3")), List.of("left", "center", "right")));

		Assertions.assertTrue(text.contains("3. a\n4. b\n"), text);
		Assertions.assertTrue(text.contains("> one\n>\n> three\n"), text);
		Assertions.assertTrue(text.contains("- [ ] to do\n- [x] done\n"), text);
		Assertions.assertTrue(text.contains("| :--- | :---: | ---: |"), text);
	}

	@Test
	void theTextHasTheNumbersAndTheQuote(@TempDir final Path directory) throws IOException{
		final String text = render(new TextReportRenderer(), "r.txt", directory,
			new ReportSection.NumberedList(List.of("a", "b"), 3), new ReportSection.Quote("one *two*"));

		Assertions.assertTrue(text.contains("  3. a"), text);
		Assertions.assertTrue(text.contains("  4. b"), text);
		Assertions.assertTrue(text.contains("    | one two"), text);
	}

}

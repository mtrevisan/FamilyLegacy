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
package io.github.mtrevisan.reports.site;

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


class SiteReportRendererTest{

	@Test
	void slugKeepsAsciiLettersAndDigits(){
		Assertions.assertEquals("citta-di-roma-2", SiteReportRenderer.slug("Città  di Roma, 2"));
		Assertions.assertEquals("", SiteReportRenderer.slug("???"));
	}

	@Test
	void aTitleThatWindowsReadsAsADeviceDoesNotNameAFile(@TempDir final Path folder) throws IOException{
		final Path target = folder.resolve("report_site");
		new SiteReportRenderer().render(document("Con", "Com1"), target);

		Assertions.assertFalse(Files.exists(target.resolve("con.html")));
		Assertions.assertFalse(Files.exists(target.resolve("com1.html")));
		Assertions.assertTrue(Files.isRegularFile(target.resolve("chapter-001.html")));
		Assertions.assertTrue(Files.isRegularFile(target.resolve("chapter-002.html")));
	}

	@Test
	void anOldStagingFolderIsRemovedAndARecentOneIsNot(@TempDir final Path folder) throws IOException{
		final Path target = folder.resolve("report_site");
		final Path old = Files.createDirectories(target.resolve(".render-old"));
		Files.writeString(old.resolve("page.html"), "x");
		Files.setLastModifiedTime(old, java.nio.file.attribute.FileTime.from(java.time.Instant.now().minus(java.time.Duration.ofDays(3))));
		final Path recent = Files.createDirectories(target.resolve(".render-recent"));

		new SiteReportRenderer().render(document("First"), target);

		Assertions.assertFalse(Files.exists(old));
		Assertions.assertTrue(Files.isDirectory(recent));
	}

	@Test
	void pagesAreNamedAfterTheirTitleAndTheManifestListsEverythingWritten(@TempDir final Path folder) throws IOException{
		final Path target = folder.resolve("report_site");
		new SiteReportRenderer().render(document("First", "Second"), target);

		Assertions.assertTrue(Files.isRegularFile(target.resolve("index.html")));
		Assertions.assertTrue(Files.isRegularFile(target.resolve("first.html")));
		Assertions.assertTrue(Files.isRegularFile(target.resolve("second.html")));
		Assertions.assertTrue(Files.isRegularFile(target.resolve("style.css")));
		final List<String> manifest = Files.readAllLines(target.resolve(".site-manifest"), StandardCharsets.UTF_8);
		Assertions.assertEquals(List.of("first.html", "index.html", "second.html", "style.css"), manifest);
	}

	@Test
	void rerenderingReplacesOnlyTheFilesOfThePreviousRenderingAndLeavesStrangersAlone(@TempDir final Path folder) throws IOException{
		final Path target = folder.resolve("report_site");
		final SiteReportRenderer renderer = new SiteReportRenderer();
		renderer.render(document("First", "Second"), target);
		Files.writeString(target.resolve("mine.txt"), "keep");
		final String firstIndex = Files.readString(target.resolve("index.html"), StandardCharsets.UTF_8);

		renderer.render(document("First", "Third"), target);

		Assertions.assertTrue(Files.isRegularFile(target.resolve("first.html")));
		Assertions.assertTrue(Files.isRegularFile(target.resolve("third.html")));
		Assertions.assertFalse(Files.exists(target.resolve("second.html")));
		Assertions.assertEquals("keep", Files.readString(target.resolve("mine.txt")));
		Assertions.assertNotEquals(firstIndex, Files.readString(target.resolve("index.html"), StandardCharsets.UTF_8));
		Assertions.assertEquals(List.of("first.html", "index.html", "style.css", "third.html"),
			Files.readAllLines(target.resolve(".site-manifest"), StandardCharsets.UTF_8));
		//no staging folder is left behind
		try(final var files = Files.list(target)){
			Assertions.assertTrue(files.noneMatch(file -> file.getFileName().toString().startsWith(".render-")));
		}
	}

	@Test
	void imagesAreCopiedInOrderAndRemovedWhenNoLongerUsed(@TempDir final Path folder) throws IOException{
		final Path target = folder.resolve("report_site");
		final Path one = Files.write(folder.resolve("one.PNG"), new byte[]{1});
		final Path two = Files.write(folder.resolve("two.png"), new byte[]{2});
		final SiteReportRenderer renderer = new SiteReportRenderer();
		renderer.render(new ReportDocument("T", "", List.of(new ReportSection.Heading(1, "First"), new ReportSection.Image(one, "A"),
			new ReportSection.Image(two, "B"))), target);

		Assertions.assertArrayEquals(new byte[]{1}, Files.readAllBytes(target.resolve("images/image-1.png")));
		Assertions.assertArrayEquals(new byte[]{2}, Files.readAllBytes(target.resolve("images/image-2.png")));

		renderer.render(document("First"), target);

		Assertions.assertFalse(Files.exists(target.resolve("images")));
	}


	private static ReportDocument document(final String... chapters){
		final List<ReportSection> sections = new java.util.ArrayList<>();
		for(final String chapter : chapters){
			sections.add(new ReportSection.Heading(1, chapter));
			sections.add(new ReportSection.Paragraph("Text of " + chapter));
		}
		return new ReportDocument("Site", "", sections);
	}

}

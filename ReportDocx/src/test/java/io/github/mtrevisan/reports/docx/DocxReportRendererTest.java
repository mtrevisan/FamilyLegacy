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
package io.github.mtrevisan.reports.docx;

import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;


class DocxReportRendererTest{

	@Test
	void writesAValidDocxWithTheTextAndLeavesNoTemporaryFile(@TempDir final Path folder) throws IOException{
		final Path target = folder.resolve("report.docx");
		final ReportDocument doc = new ReportDocument("The Title", "", List.of(new ReportSection.Heading(1, "A chapter"),
			new ReportSection.Paragraph("Hello **world** of paragraphs")));

		new DocxReportRenderer().render(doc, target);

		final Set<String> names = new HashSet<>();
		String document = null;
		try(final ZipInputStream zip = new ZipInputStream(Files.newInputStream(target))){
			ZipEntry entry;
			while((entry = zip.getNextEntry()) != null){
				names.add(entry.getName());
				if("word/document.xml".equals(entry.getName()))
					document = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
			}
		}
		Assertions.assertTrue(names.contains("[Content_Types].xml"));
		Assertions.assertNotNull(document);
		Assertions.assertTrue(document.contains("The Title"));
		Assertions.assertTrue(document.contains("A chapter"));
		Assertions.assertTrue(document.contains("Hello "));
		Assertions.assertTrue(document.contains("world"));
		Assertions.assertTrue(document.contains(" of paragraphs"));
		try(final var files = Files.list(folder)){
			Assertions.assertEquals(List.of("report.docx"), files.map(file -> file.getFileName().toString()).toList());
		}
	}

	private static String render(final Path folder, final ReportDocument doc) throws IOException{
		final Path target = folder.resolve("report.docx");
		new DocxReportRenderer().render(doc, target);
		try(final ZipInputStream zip = new ZipInputStream(Files.newInputStream(target))){
			ZipEntry entry;
			while((entry = zip.getNextEntry()) != null)
				if("word/document.xml".equals(entry.getName()))
					return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
		}
		return null;
	}

	@Test
	void aNumberedItemHasATabAndNotARawOne(@TempDir final Path folder) throws IOException{
		final String document = render(folder, new ReportDocument("T", "", List.of(new ReportSection.NumberedList(List.of("one", "two"), 1))));

		Assertions.assertTrue(document.contains("<w:tab/>"));
		Assertions.assertFalse(document.contains("\t"));
	}

	@Test
	void aTableAndABulletListAreWritten(@TempDir final Path folder) throws IOException{
		final String document = render(folder, new ReportDocument("T", "", List.of(
			new ReportSection.Table(List.of("Name", "Age"), List.of(List.of("Anna", "30"), List.of("Pietro"))),
			new ReportSection.BulletList(List.of("first item", "second item")))));

		Assertions.assertTrue(document.contains("<w:tbl>"));
		Assertions.assertTrue(document.contains("Anna"));
		Assertions.assertTrue(document.contains("Pietro"));
		Assertions.assertTrue(document.contains("second item"));
	}

	@Test
	void aLinkIsAHyperlinkAndTheCharactersThatXmlCannotCarryAreDropped(@TempDir final Path folder) throws IOException{
		final String document = render(folder, new ReportDocument("T", "", List.of(
			new ReportSection.Paragraph("See [the site](https://example.org/a) and a\u0001b\ud800c"))));

		Assertions.assertTrue(document.contains("<w:hyperlink"));
		Assertions.assertTrue(document.contains("abc"));
	}

	@Test
	void aContentsAsksWordToUpdateItsFields(@TempDir final Path folder) throws IOException{
		final Path target = folder.resolve("report.docx");
		new DocxReportRenderer().render(new ReportDocument("T", "", List.of(new ReportSection.Heading(1, "One"),
			new ReportSection.Heading(1, "Two"))), target);

		String settings = null;
		try(final ZipInputStream zip = new ZipInputStream(Files.newInputStream(target))){
			ZipEntry entry;
			while((entry = zip.getNextEntry()) != null)
				if("word/settings.xml".equals(entry.getName()))
					settings = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
		}
		Assertions.assertNotNull(settings);
		Assertions.assertTrue(settings.contains("updateFields"));
	}

	@Test
	void anImageIsEmbeddedWithoutDecodingItAndAMissingOneLeavesAMessage(@TempDir final Path folder) throws IOException{
		final Path picture = folder.resolve("pic.png");
		javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(40, 20, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", picture.toFile());

		final String document = render(folder, new ReportDocument("T", "", List.of(new ReportSection.Image(picture, "A picture"),
			new ReportSection.Image(folder.resolve("missing.png"), "Lost"))));

		Assertions.assertTrue(document.contains("<w:drawing>"));
		Assertions.assertTrue(document.contains("image not available: missing.png"));
	}

	@Test
	void aRightToLeftDocumentHasBidirectionalParagraphs(@TempDir final Path folder) throws IOException{
		final String document = render(folder, new ReportDocument("T", "", List.of(new ReportSection.Paragraph("text")), "ar", "Contents"));

		Assertions.assertTrue(document.contains("<w:bidi"));
		Assertions.assertTrue(document.contains("<w:rtl"));
	}

	@Test
	void replacesAnExistingFile(@TempDir final Path folder) throws IOException{
		final Path target = Files.writeString(folder.resolve("report.docx"), "old");

		new DocxReportRenderer().render(new ReportDocument("T", "", List.of(new ReportSection.Paragraph("x"))), target);

		Assertions.assertTrue(Files.size(target) > 3);
		try(final ZipInputStream zip = new ZipInputStream(Files.newInputStream(target))){
			Assertions.assertNotNull(zip.getNextEntry());
		}
	}

	@Test
	void noTemporaryFileRemainsWhenTheTargetCannotBeReplaced(@TempDir final Path folder) throws IOException{
		//the target is a non-empty directory: the move fails
		final Path target = Files.createDirectory(folder.resolve("report.docx"));
		Files.writeString(target.resolve("inside.txt"), "x");

		Assertions.assertThrows(IOException.class, () -> new DocxReportRenderer().render(
			new ReportDocument("T", "", List.of(new ReportSection.Paragraph("x"))), target));

		try(final var files = Files.list(folder)){
			Assertions.assertEquals(List.of("report.docx"), files.map(file -> file.getFileName().toString()).toList());
		}
	}

}

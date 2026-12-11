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
package io.github.mtrevisan.reports.epub;

import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;


class EpubReportRendererTest{

	private static final String UUID_PREFIX = "<dc:identifier id=\"book-id\">urn:uuid:";


	@Test
	void identifierIsStableForTheSameReport(@TempDir final Path folder) throws IOException{
		final ReportDocument doc = document("Title", "Text");

		final String first = identifier(render(doc, folder.resolve("a.epub")));
		final String second = identifier(render(doc, folder.resolve("b.epub")));

		Assertions.assertEquals(first, second);
	}

	@Test
	void identifierChangesWithTitleTextAndLanguage(@TempDir final Path folder) throws IOException{
		final String base = identifier(render(document("Title", "Text"), folder.resolve("a.epub")));

		Assertions.assertNotEquals(base, identifier(render(document("Other", "Text"), folder.resolve("b.epub"))));
		Assertions.assertNotEquals(base, identifier(render(document("Title", "Different"), folder.resolve("c.epub"))));
		Assertions.assertNotEquals(base, identifier(render(new ReportDocument("Title", "", List.of(new ReportSection.Heading(1, "Chapter"),
			new ReportSection.Paragraph("Text")), "it", "Indice"), folder.resolve("d.epub"))));
	}

	@Test
	void identifierDependsOnTheContentOfTheImagesNotOnTheirNames(@TempDir final Path folder) throws IOException{
		final Path one = Files.write(folder.resolve("one.png"), new byte[]{1, 2, 3});
		final Path same = Files.write(folder.resolve("same.png"), new byte[]{1, 2, 3});
		final Path other = Files.write(folder.resolve("other.png"), new byte[]{9, 9});

		final String first = identifier(render(withImage(one), folder.resolve("a.epub")));
		final String second = identifier(render(withImage(same), folder.resolve("b.epub")));
		final String third = identifier(render(withImage(other), folder.resolve("c.epub")));

		Assertions.assertEquals(first, second);
		Assertions.assertNotEquals(first, third);
	}

	@Test
	void sameBytesAreOneImageInTheBook(@TempDir final Path folder) throws IOException{
		final Path one = Files.write(folder.resolve("one.png"), new byte[]{1, 2, 3});
		final Path same = Files.write(folder.resolve("same.png"), new byte[]{1, 2, 3});
		final Path script = Files.writeString(folder.resolve("bad.svg"), "<svg><script>x</script></svg>");
		final ReportDocument doc = new ReportDocument("Title", "", List.of(new ReportSection.Heading(1, "Chapter"),
			new ReportSection.Image(one, "A"), new ReportSection.Image(same, "B"), new ReportSection.Image(script, "C")));

		final Map<String, byte[]> entries = render(doc, folder.resolve("a.epub"));

		Assertions.assertTrue(entries.containsKey("OEBPS/images/image-1.png"));
		Assertions.assertFalse(entries.containsKey("OEBPS/images/image-2.png"));
		Assertions.assertFalse(entries.keySet().stream().anyMatch(name -> name.endsWith(".svg")));
		Assertions.assertTrue(text(entries, "OEBPS/content.opf").contains("href=\"images/image-1.png\" media-type=\"image/png\""));
	}

	@Test
	void mimetypeIsTheFirstEntryAndNoTemporaryFileRemains(@TempDir final Path folder) throws IOException{
		final Path target = folder.resolve("book.epub");

		render(document("Title", "Text"), target);

		try(final ZipInputStream zip = new ZipInputStream(Files.newInputStream(target))){
			Assertions.assertEquals("mimetype", zip.getNextEntry().getName());
			Assertions.assertEquals("application/epub+zip", new String(zip.readAllBytes(), StandardCharsets.US_ASCII));
		}
		try(final var files = Files.list(folder)){
			Assertions.assertEquals(List.of("book.epub"), files.map(file -> file.getFileName().toString()).toList());
		}
	}


	private static ReportDocument document(final String title, final String text){
		return new ReportDocument(title, "", List.of(new ReportSection.Heading(1, "Chapter"), new ReportSection.Paragraph(text)));
	}

	private static ReportDocument withImage(final Path image){
		return new ReportDocument("Title", "", List.of(new ReportSection.Heading(1, "Chapter"), new ReportSection.Image(image, "I")));
	}

	private static Map<String, byte[]> render(final ReportDocument doc, final Path target) throws IOException{
		new EpubReportRenderer().render(doc, target);
		final Map<String, byte[]> entries = new HashMap<>();
		try(final InputStream in = Files.newInputStream(target);
				final ZipInputStream zip = new ZipInputStream(in)){
			ZipEntry entry;
			while((entry = zip.getNextEntry()) != null){
				entries.put(entry.getName(), zip.readAllBytes());
			}
		}
		return entries;
	}

	private static String text(final Map<String, byte[]> entries, final String name){
		return new String(entries.get(name), StandardCharsets.UTF_8);
	}

	private static String identifier(final Map<String, byte[]> entries){
		final String opf = text(entries, "OEBPS/content.opf");
		final int start = opf.indexOf(UUID_PREFIX);
		Assertions.assertTrue(start >= 0);
		final int from = start + UUID_PREFIX.length();
		return opf.substring(from, opf.indexOf('<', from));
	}

}

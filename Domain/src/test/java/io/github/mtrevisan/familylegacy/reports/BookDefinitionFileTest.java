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

import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


class BookDefinitionFileTest{

	@TempDir
	Path directory;


	@Test
	void aBookSurvivesBeingSavedAndOpened() throws IOException{
		final ReportLanguage language = ReportLanguage.available().get(0);
		final ReportConfig tuned = ReportConfig.defaults().with(ReportOption.STORIES, StoryPlacement.INLINE);
		final BookDefinition book = new BookDefinition("A title; with = odd: chars", "Sub", "Line 1\nLine 2 è", language, false, true,
			"Preface", "First paragraph.\n\nSecond one.", Set.of(BookIndex.PLACES, BookIndex.SOURCES),
			List.of(new BookEntry(ReportType.INDIVIDUAL, "I1", tuned), new BookEntry(ReportType.BIBLIOGRAPHY, null, ReportConfig.defaults())));

		final Path file = directory.resolve("book.flbook");
		BookDefinitionFile.write(book, file);
		final BookDefinition read = BookDefinitionFile.read(file, ReportConfig.defaults());

		assertEquals(book.title(), read.title());
		assertEquals(book.subtitle(), read.subtitle());
		assertEquals(book.author(), read.author());
		assertEquals(book.language(), read.language());
		assertEquals(book.coverPage(), read.coverPage());
		assertEquals(book.titlePage(), read.titlePage());
		assertEquals(book.prefaceTitle(), read.prefaceTitle());
		assertEquals(book.prefaceText(), read.prefaceText());
		assertEquals(book.indexes(), read.indexes());
		assertEquals(2, read.entries().size());
		assertEquals(ReportType.INDIVIDUAL, read.entries().get(0).type());
		assertEquals("I1", read.entries().get(0).subjectId());
		assertEquals(StoryPlacement.INLINE, ReportOption.STORIES.valueIn(read.entries().get(0).config()));
		assertNull(read.entries().get(1).subjectId());
	}

	@Test
	void aTypeThatNoLongerExistsIsSkipped() throws IOException{
		final Path file = directory.resolve("old.flbook");
		Files.writeString(file, "language=" + ReportLanguage.available().get(0).locale().toLanguageTag()
			+ "\nentries=2\nentry.0.type=NO_SUCH_REPORT\nentry.1.type=BIBLIOGRAPHY\n");

		final BookDefinition read = BookDefinitionFile.read(file, ReportConfig.defaults());

		assertEquals(1, read.entries().size());
		assertEquals(ReportType.BIBLIOGRAPHY, read.entries().get(0).type());
		assertTrue(read.coverPage());
	}

}

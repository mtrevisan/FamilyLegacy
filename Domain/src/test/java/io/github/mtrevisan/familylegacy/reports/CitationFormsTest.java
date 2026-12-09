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

import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;


class CitationFormsTest{

	private static FLEFRecord source(final String kind, final String title, final String author, final String publisher){
		final FLEFRecord source = FLEFRecord.createMainRecord("S1", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_TITLE_VALUE, title)));
		if(kind != null)
			source.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_KIND, kind));
		if(author != null)
			source.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_AUTHOR, author));
		if(publisher != null)
			source.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_PUBLISHER, publisher));
		return source;
	}


	@Test
	void anOptionalPartIsWrittenOnlyIfItsFieldsAreKnown(){
		final String template = "[{author}, ]*{title}*[, {locator}].";

		Assertions.assertEquals("Rossi, *Book*, p. 3.", CitationForms.fill(template, Map.of("author", "Rossi", "title", "Book", "locator", "p. 3")));
		Assertions.assertEquals("*Book*.", CitationForms.fill(template, Map.of("title", "Book")));
		Assertions.assertEquals("*Book*, p. 3.", CitationForms.fill(template, Map.of("title", "Book", "locator", " p. 3 ")));
	}

	@Test
	void aPartInsideAPartDoesNotHideTheOuterOne(){
		final String template = "{title}[ ({place}[: {publisher}])]";

		Assertions.assertEquals("T (Rome: P)", CitationForms.fill(template, Map.of("title", "T", "place", "Rome", "publisher", "P")));
		Assertions.assertEquals("T (Rome)", CitationForms.fill(template, Map.of("title", "T", "place", "Rome")));
		Assertions.assertEquals("T", CitationForms.fill(template, Map.of("title", "T")));
	}

	@Test
	void theBookHasItsCommonForms(){
		final FLEFRecord book = source("book", "Il libro", "Rossi", null);
		final CitationForms forms = CitationForms.builtIn();

		Assertions.assertEquals("Rossi, *Il libro*, p. 5.", forms.render(book, CitationForms.Form.FOOTNOTE, "p. 5", null));
		Assertions.assertEquals("Rossi, *Il libro*, p. 5.", forms.render(book, CitationForms.Form.SHORT_FOOTNOTE, "p. 5", null));
		Assertions.assertEquals("Rossi. *Il libro*.", forms.render(book, CitationForms.Form.BIBLIOGRAPHY, "p. 5", null));
	}

	@Test
	void theKindsOfAFamilyShareTheTemplate(){
		final CitationForms forms = CitationForms.builtIn();

		Assertions.assertEquals("*Battesimi*, f. 4.", forms.render(source("church_register", "Battesimi", null, null), CitationForms.Form.FOOTNOTE,
			"f. 4", null));
		Assertions.assertEquals("*Nati*, f. 4.", forms.render(source("civil_registration", "Nati", null, null), CitationForms.Form.FOOTNOTE,
			"f. 4", null));
	}

	@Test
	void aSourceWithoutAKindKnownIsLeftToTheReports(){
		Assertions.assertNull(CitationForms.builtIn().render(source(null, "T", null, null), CitationForms.Form.FOOTNOTE, "p. 1", null));
		Assertions.assertNull(CitationForms.builtIn().render(source("oral", "T", null, null), CitationForms.Form.FOOTNOTE, "p. 1", null));
	}

	@Test
	void theMediaTypeTellsTheFamilyWhenThereIsNoKind(){
		final FLEFRecord web = source(null, "Page", null, null)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_MEDIA_TYPE, "electronic"));

		Assertions.assertEquals("\"Page\".", CitationForms.builtIn().render(web, CitationForms.Form.FOOTNOTE, null, null));
	}

	@Test
	void theUserReplacesTheCommonFormOfAKind(@TempDir final Path directory) throws IOException{
		final Path file = directory.resolve(CitationForms.FILE_NAME);
		Files.writeString(file, "cite.book.footnote={title} by {author}\ncite.oral.footnote=Told: {title}\n", StandardCharsets.UTF_8);
		final CitationForms forms = CitationForms.load(file);

		Assertions.assertEquals("Il libro by Rossi", forms.render(source("book", "Il libro", "Rossi", null), CitationForms.Form.FOOTNOTE, null,
			null));
		//(the form the user did not give is the common one)
		Assertions.assertEquals("Rossi. *Il libro*.", forms.render(source("book", "Il libro", "Rossi", null), CitationForms.Form.BIBLIOGRAPHY,
			null, null));
		//(a kind that had none)
		Assertions.assertEquals("Told: T", forms.render(source("oral", "T", null, null), CitationForms.Form.FOOTNOTE, null, null));
	}

}

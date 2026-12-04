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
package io.github.mtrevisan.familylegacy.gedcom;

import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMParser;
import io.github.mtrevisan.familylegacy.importer.gedcom.converters.GEDCOMToFLEFConverter;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentifierReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;


/** An abbreviation that is also the page the citations of the source give is a shelf mark, not a name. */
class GEDCOMShelfMarkAbbreviationTest{

	private static final String GEDCOM = """
		0 HEAD
		1 CHAR UTF-8
		0 @S1@ SOUR
		1 TITL Registro dei battesimi
		1 ABBR busta 48/2
		1 NOTE Busta 7/A
		1 NOTE a real note
		1 REPO @R1@
		0 @R1@ REPO
		1 NAME Archivio
		0 @S2@ SOUR
		1 TITL Parish register
		1 ABBR PR
		0 @I1@ INDI
		1 NAME Anna /Rossi/
		1 SOUR @S1@
		2 PAGE busta 48/2
		1 SOUR @S2@
		2 PAGE 12
		""";


	@Test
	void anAbbreviationEqualToAPageIsTheCallNumberOfTheSource() throws IOException{
		final FLEFModel model = new GEDCOMToFLEFConverter().convert(new GEDCOMParser().parse(new StringReader(GEDCOM)));

		final FLEFRecord shelved = model.getRecordById("S1");
		Assertions.assertEquals(List.of("Registro dei battesimi"), titles(shelved));
		final FLEFRecord repository = FLEFRecordHelper.findChildren(shelved, SourceReader.TAG_REPOSITORY).getFirst();
		final FLEFRecord identifier = FLEFRecordHelper.findChildren(repository, SourceReader.TAG_IDENTIFIER).getFirst();
		Assertions.assertEquals(IdentifierReader.ENUM_SCHEME_CALL_NUMBER, FLEFRecordHelper.getChildValue(identifier, "scheme"));
		Assertions.assertEquals("busta 48/2", FLEFRecordHelper.getChildValue(identifier, "value"));
	}

	@Test
	void aNoteThatIsABoxAndItsNumberIsACallNumber() throws IOException{
		final FLEFModel model = new GEDCOMToFLEFConverter().convert(new GEDCOMParser().parse(new StringReader(GEDCOM)));

		final FLEFRecord shelved = model.getRecordById("S1");
		final FLEFRecord repository = FLEFRecordHelper.findChildren(shelved, SourceReader.TAG_REPOSITORY).getFirst();
		Assertions.assertEquals(List.of("busta 48/2", "Busta 7/A"), IdentifierReader.extractValues(repository, IdentifierReader.ENUM_SCHEME_CALL_NUMBER));
		Assertions.assertEquals(1, FLEFRecordHelper.findChildren(shelved, "note").size());
	}

	@Test
	void anotherAbbreviationStaysATitle() throws IOException{
		final FLEFModel model = new GEDCOMToFLEFConverter().convert(new GEDCOMParser().parse(new StringReader(GEDCOM)));

		final FLEFRecord plain = model.getRecordById("S2");
		Assertions.assertEquals(List.of("Parish register", "PR"), titles(plain));
		Assertions.assertTrue(FLEFRecordHelper.findChildren(plain, SourceReader.TAG_IDENTIFIER).isEmpty());
	}


	private static List<String> titles(final FLEFRecord source){
		return FLEFRecordHelper.findChildren(source, SourceReader.TAG_TITLE).stream()
			.map(title -> FLEFRecordHelper.getChildValue(title, "value"))
			.toList();
	}

}

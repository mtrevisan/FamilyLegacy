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

import io.github.mtrevisan.familylegacy.importer.gramps.GrampsXMLToFLEFConverter;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentifierReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;


/** An abbreviation that is also the page the citations of the source give is the call number in the repository, not a name. */
class GrampsShelfMarkAbbreviationTest{

	private static final String XML = "<database><header><created date=\"2025-03-18\" version=\"6.0.0\"/></header>"
		+ "<citations><citation handle=\"_c1\" id=\"C1\" change=\"1\"><page>busta 48/2</page><sourceref hlink=\"_s1\"/></citation>"
		+ "<citation handle=\"_c2\" id=\"C2\" change=\"1\"><page>12</page><sourceref hlink=\"_s2\"/></citation></citations>"
		+ "<repositories><repository handle=\"_r\" id=\"R1\" change=\"1\"><rname>Archive</rname></repository></repositories>"
		+ "<sources><source handle=\"_s1\" id=\"S1\" change=\"1\"><stitle>Baptisms</stitle><sabbrev>busta 48/2</sabbrev><reporef hlink=\"_r\"/></source>"
		+ "<source handle=\"_s2\" id=\"S2\" change=\"1\"><stitle>Register</stitle><sabbrev>PR</sabbrev></source></sources></database>";


	private static FLEFModel convert() throws IOException{
		return GrampsXMLToFLEFConverter.convert(XML.getBytes(StandardCharsets.UTF_8), (percent, message) -> {});
	}

	private static List<String> titles(final FLEFRecord source){
		return FLEFRecordHelper.findChildren(source, SourceReader.TAG_TITLE).stream()
			.map(title -> FLEFRecordHelper.getChildValue(title, "value"))
			.toList();
	}


	@Test
	void anAbbreviationEqualToAPageIsTheCallNumberInTheRepository() throws IOException{
		final FLEFRecord source = convert().getRecordById("S1");

		Assertions.assertEquals(List.of("Baptisms"), titles(source));
		final FLEFRecord repository = FLEFRecordHelper.findChildren(source, SourceReader.TAG_REPOSITORY).getFirst();
		Assertions.assertEquals(List.of("busta 48/2"), IdentifierReader.extractValues(repository, IdentifierReader.ENUM_SCHEME_CALL_NUMBER));
	}

	@Test
	void anotherAbbreviationStaysATitle() throws IOException{
		Assertions.assertEquals(List.of("Register", "PR"), titles(convert().getRecordById("S2")));
	}

}

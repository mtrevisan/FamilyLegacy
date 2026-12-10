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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;


/** What every exporter receives (the model that the preparation gives) has no personal contact of the submitter, whatever the scope. */
class ExportPreparerSubmitterTest{

	private static final String AUDIT = "\taudit.creation.date 2026-01-01T00:00:00Z\n";


	@BeforeAll
	static void loadGrammar() throws IOException{
		try(final InputStream is = ExportPreparerSubmitterTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	private static FLEFModel model(){
		return new FLEFParser().parse("header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion 0.2.0\n\t}\n\tdate 2026-01-01T00:00:00Z\n"
			+ "\tsubmitter {\n\t\tcontact {\n\t\t\tvalue a@example.org\n\t\t}\n\t\tcontact {\n\t\t\tvalue b@example.org\n\t\t\tprivacy.level public\n\t\t}\n\t}\n}\n"
			+ "individual I1 {\n\tprivacy.level public\n" + AUDIT + "}\n");
	}

	private static int contacts(final FLEFRecord header){
		return FLEFRecordHelper.findChildren(FLEFRecordHelper.findChild(header, "submitter"), "contact").size();
	}


	@Test
	void theContactsOfTheSubmitterAreOmittedUnlessPublicInEveryScope(){
		for(final ExportScope scope : new ExportScope[]{ExportScope.WHOLE_TREE, ExportScope.PERSON_AND_RELATIVES}){
			final ExportOptions options = new ExportOptions(scope, "I1", null, null, PrivacyPolicy.HIDE_CONFIDENTIAL, true, SourceLevel.FULL);

			final FLEFRecord header = ExportPreparer.prepare(model(), options).model().getHeader();

			Assertions.assertEquals(1, contacts(header), scope.name());
			Assertions.assertEquals("b@example.org", FLEFRecordHelper.getChildValue(header, "submitter.contact.value"), scope.name());
		}
	}

	@Test
	void showingEverythingIsAPrivateExportAndKeepsThem(){
		final ExportOptions options = new ExportOptions(ExportScope.WHOLE_TREE, null, null, null, PrivacyPolicy.SHOW_ALL, true, SourceLevel.FULL);

		Assertions.assertEquals(2, contacts(ExportPreparer.prepare(model(), options).model().getHeader()));
	}

}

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
package io.github.mtrevisan.familylegacy.ui.tools.files;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.grammar.DateTimeNormalizer;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.HeaderReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class FileOpenAssessmentTest{

	private static String header(final String version){
		return "header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion " + version + "\n\t}\n\tdate 2026-01-01T00:00:00Z\n}\n";
	}

	private static final String NOTE = "note N1 {\n\ttext a\n}\n";


	@Test
	void aCleanFileHasNothingToTell(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(header(HeaderReader.PROTOCOL_VERSION) + NOTE);

		final FileOpenAssessment assessment = FileOpenAssessment.of(parser, model);

		Assertions.assertFalse(assessment.hasProblems());
		Assertions.assertFalse(assessment.mustAskToContinue());
	}

	@Test
	void aDuplicateIdMustBeConfirmed(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(header(HeaderReader.PROTOCOL_VERSION) + NOTE + NOTE);

		final FileOpenAssessment assessment = FileOpenAssessment.of(parser, model);

		Assertions.assertTrue(assessment.hasProblems());
		Assertions.assertTrue(assessment.mustAskToContinue());
		Assertions.assertTrue(assessment.message().contains("N1"), assessment.message());
	}

	@Test
	void idsThatDifferInCaseMustBeConfirmed(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(header(HeaderReader.PROTOCOL_VERSION) + NOTE + NOTE.replace("N1", "n1"));

		Assertions.assertTrue(FileOpenAssessment.of(parser, model).mustAskToContinue());
	}

	@Test
	void onlyTheFirstProblemsAreListed(){
		final StringBuilder text = new StringBuilder(header(HeaderReader.PROTOCOL_VERSION));
		for(int i = 0; i < 15; i ++)
			text.append(NOTE);
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(text.toString());

		final String message = FileOpenAssessment.of(parser, model).message();

		Assertions.assertEquals(FileOpenAssessment.MAX_LISTED, message.lines().filter(line -> line.startsWith("- ")).count());
	}

	@Test
	void aMissingHeaderIsReportedAndCreated(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(NOTE);
		final FileOpenAssessment assessment = FileOpenAssessment.of(parser, model);

		Assertions.assertTrue(assessment.hasProblems());
		Assertions.assertFalse(assessment.mustAskToContinue());

		assessment.repairHeader(model);

		Assertions.assertEquals(HeaderReader.PROTOCOL_VERSION,
			FLEFRecordHelper.getChildValue(model.getHeader(), HeaderReader.TAG_PROTOCOL_VERSION));
		Assertions.assertTrue(model.getHeader().hasData());
	}

	@Test
	void anOlderVersionIsRaisedAndANewerOneIsKept(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel older = parser.parse(header("0.1.0") + NOTE);
		final FileOpenAssessment olderAssessment = FileOpenAssessment.of(parser, older);

		Assertions.assertFalse(olderAssessment.hasProblems());
		olderAssessment.repairHeader(older);
		Assertions.assertEquals(HeaderReader.PROTOCOL_VERSION,
			FLEFRecordHelper.getChildValue(older.getHeader(), HeaderReader.TAG_PROTOCOL_VERSION));

		final FLEFModel newer = parser.parse(header("0.9.0") + NOTE);
		final FileOpenAssessment newerAssessment = FileOpenAssessment.of(parser, newer);

		Assertions.assertTrue(newerAssessment.hasProblems());
		Assertions.assertFalse(newerAssessment.mustAskToContinue());
		newerAssessment.repairHeader(newer);
		Assertions.assertEquals("0.9.0", FLEFRecordHelper.getChildValue(newer.getHeader(), HeaderReader.TAG_PROTOCOL_VERSION));
	}

	@Test
	void theCompletedDateTimesAreToldWithoutAQuestion(){
		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(header(HeaderReader.PROTOCOL_VERSION).replace("2026-01-01T00:00:00Z", "2026-01-01") + NOTE);
		final int completed = DateTimeNormalizer.normalize(model, MergeGrammar.instance());

		final FileOpenAssessment assessment = FileOpenAssessment.of(parser, model, completed);

		Assertions.assertEquals(1, completed);
		Assertions.assertTrue(assessment.hasProblems());
		Assertions.assertFalse(assessment.mustAskToContinue());
		Assertions.assertTrue(assessment.message().contains("1 date-time"), assessment.message());
		Assertions.assertFalse(FileOpenAssessment.of(parser, model, 0).hasProblems());
	}

	@Test
	void aHigherPatchIsNotAProblem(){
		Assertions.assertFalse(FileOpenAssessment.isNewerThanCurrent("0.2.9"));
		Assertions.assertTrue(FileOpenAssessment.isNewerThanCurrent("0.3.0"));
		Assertions.assertTrue(FileOpenAssessment.isNewerThanCurrent("1.0.0"));
		Assertions.assertFalse(FileOpenAssessment.isNewerThanCurrent("junk"));
		Assertions.assertTrue(FileOpenAssessment.isOlderThanCurrent("0.1.9"));
		Assertions.assertFalse(FileOpenAssessment.isOlderThanCurrent("0.2.0"));
	}

}

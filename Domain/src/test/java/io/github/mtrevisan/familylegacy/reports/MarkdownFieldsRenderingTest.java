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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/**
 * The fields that are written in Markdown with no media type of their own (the narrative of a conclusion, the text of an extract that is not
 * a transcription) are blocks, with their lists and headings, in a report; the text of a verbatim extract is kept as it is.
 */
class MarkdownFieldsRenderingTest{

	@Test
	void aNarrativeIsParagraphsAndLists(){
		final CitationRenderer citations = renderer(new FLEFModel());

		final List<ReportSection> blocks = citations.markdownBlocks("It was a **sure** thing.\n\n- the baptism\n- the burial", 2, null);

		Assertions.assertEquals(2, blocks.size(), blocks.toString());
		Assertions.assertEquals("It was a **sure** thing.", ((ReportSection.Paragraph)blocks.get(0)).text());
		Assertions.assertEquals(List.of("the baptism", "the burial"), ((ReportSection.BulletList)blocks.get(1)).items());
	}

	@Test
	void theLabelOpensTheFirstParagraph(){
		final CitationRenderer citations = renderer(new FLEFModel());

		final List<ReportSection> blocks = citations.markdownBlocks("First.\n\nSecond.", 3, "Narrative");

		Assertions.assertEquals("**Narrative:** First.", ((ReportSection.Paragraph)blocks.get(0)).text());
		Assertions.assertEquals("Second.", ((ReportSection.Paragraph)blocks.get(1)).text());
	}

	@Test
	void aNarrativeWithNothingHasNoBlocks(){
		final CitationRenderer citations = renderer(new FLEFModel());

		Assertions.assertTrue(citations.markdownBlocks("", 2, null).isEmpty());
		Assertions.assertTrue(citations.markdownBlocks(null, 2, null).isEmpty());
	}

	@Test
	void aSummarizedExtractIsMarkdownInOneLine(){
		final String citation = citationOf(ExtractReader.ENUM_TYPE_SUMMARIZED, "Baptised<!-- to check --> on the\nsame day.");

		Assertions.assertTrue(citation.contains("\"Baptised on the same day.\""), citation);
	}

	@Test
	void aVerbatimExtractIsKeptAsItIs(){
		final String citation = citationOf(ExtractReader.ENUM_TYPE_VERBATIM, "Baptised<!-- to check --> on the\nsame day.");

		Assertions.assertTrue(citation.contains("<!-- to check -->"), citation);
		Assertions.assertTrue(citation.contains("on the\nsame day."), citation);
	}

	@Test
	void anExtractWithNoTypeIsKeptAsItIs(){
		final String citation = citationOf(null, "Baptised<!-- to check --> today.");

		Assertions.assertTrue(citation.contains("<!-- to check -->"), citation);
	}

	@Test
	void theTypeTellsWhetherTheTextIsMarkdown(){
		Assertions.assertTrue(ExtractReader.isMarkdown(ExtractReader.ENUM_TYPE_SUMMARIZED));
		Assertions.assertTrue(ExtractReader.isMarkdown(ExtractReader.ENUM_TYPE_TRANSLATED));
		Assertions.assertTrue(ExtractReader.isMarkdown(ExtractReader.ENUM_TYPE_NORMALIZED));
		Assertions.assertFalse(ExtractReader.isMarkdown(ExtractReader.ENUM_TYPE_VERBATIM));
		Assertions.assertFalse(ExtractReader.isMarkdown((String)null));
	}


	private static CitationRenderer renderer(final FLEFModel model){
		model.addRecord(FLEFRecord.createMainRecord("I1", IndividualReader.TYPE));
		return ReportContext.build(model, model.getRecordById("I1"), ReportConfig.defaults().withLivingPrivacy(LivingPrivacy.SHOW))
			.citations();
	}

	/** @return	The line the report writes for a citation with an extract of this type and text. */
	private static String citationOf(final String type, final String text){
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("S1", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_TITLE_VALUE, "Parish register"))));
		final FLEFRecord extract = FLEFRecord.createMainRecord("X1", ExtractReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, "S1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, text));
		if(type != null)
			extract.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TYPE, type));
		model.addRecord(extract);
		model.addRecord(FLEFRecord.createMainRecord("I1", IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, "S1"))
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_EXTRACT, "X1"))));
		final StringBuilder sb = new StringBuilder();
		for(final ReportSection section : ReportContext.build(model, model.getRecordById("I1"),
				ReportConfig.defaults().withLivingPrivacy(LivingPrivacy.SHOW)).citations().citations(model.getRecordById("I1")))
			switch(section){
				case ReportSection.Paragraph paragraph -> sb.append(paragraph.text()).append('\n');
				case ReportSection.BulletList list -> list.items().forEach(item -> sb.append(item).append('\n'));
				default -> { }
			}
		return sb.toString();
	}

}

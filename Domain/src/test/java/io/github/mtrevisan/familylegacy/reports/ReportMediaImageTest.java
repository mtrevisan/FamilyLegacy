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
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PrivacyReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


/** An image of a media record in a story ({@code ![description](flef:M12)}): the image of its file, in the report. */
class ReportMediaImageTest{

	private static FLEFModel model(final Path file, final String text, final boolean confidential){
		final FLEFModel model = new FLEFModel();
		final FLEFRecord media = FLEFRecord.createMainRecord("M1", MediaReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(MediaReader.TAG_URI, file.toString()));
		if(confidential)
			media.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_PRIVACY)
				.addChild(FLEFRecord.createChildWithTagAndValue(PrivacyReader.TAG_LEVEL, PrivacyReader.ENUM_LEVEL_CONFIDENTIAL)));
		model.addRecord(media);
		model.addRecord(FLEFRecord.createMainRecord("I1", IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NOTE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_KIND, NoteReader.ENUM_KIND_STORY))
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TITLE, "The house"))
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, text))
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_MIME, "text/markdown"))));
		return model;
	}

	private static ReportDocument build(final FLEFModel model, final boolean pictures, final PrivacyPolicy policy){
		final ReportConfig config = ReportConfig.uniform(false, ReportLanguage.ENGLISH, policy)
			.withLivingPrivacy(LivingPrivacy.SHOW)
			.with(ReportOption.STORIES, StoryPlacement.INLINE)
			.with(ReportOption.INCLUDE_PICTURES, pictures);
		return ReportBuilder.build(ReportType.INDIVIDUAL, model, model.getRecordById("I1"), config, ReportProgressListener.NOOP);
	}


	@Test
	void theImageOfTheMediaRecordIsInTheStory(@TempDir final Path directory) throws IOException{
		final Path file = Files.createFile(directory.resolve("my house.png"));

		final ReportDocument document = build(model(file, "Before.\n\n![The house](flef:M1)\n\nAfter.", false), true, PrivacyPolicy.SHOW_ALL);

		Assertions.assertTrue(document.sections().contains(new ReportSection.Image(file.toAbsolutePath(), "The house")), document.sections().toString());
	}

	@Test
	void withoutPicturesTheImageIsItsDescription(@TempDir final Path directory) throws IOException{
		final Path file = Files.createFile(directory.resolve("house.png"));

		final ReportDocument document = build(model(file, "![The house](flef:M1)", false), false, PrivacyPolicy.SHOW_ALL);

		Assertions.assertTrue(document.sections().stream().noneMatch(section -> section instanceof ReportSection.Image));
		Assertions.assertTrue(document.sections().contains(new ReportSection.Paragraph("The house")), document.sections().toString());
	}

	@Test
	void aRecordThatThePolicyHidesIsAPlaceholderAndAMissingFileIsItsDescription(@TempDir final Path directory) throws IOException{
		final Path file = Files.createFile(directory.resolve("house.png"));
		Assertions.assertTrue(build(model(file, "![The house](flef:M1)", true), true, PrivacyPolicy.HIDE_CONFIDENTIAL).sections()
			.contains(new ReportSection.Paragraph("[omitted]")));

		final Path missing = directory.resolve("not there.png");
		Assertions.assertTrue(build(model(missing, "![The house](flef:M1)", false), true, PrivacyPolicy.SHOW_ALL).sections()
			.contains(new ReportSection.Paragraph("The house")));
	}

	@Test
	void anImageInANoteThatIsNotAStoryIsItsDescription(@TempDir final Path directory) throws IOException{
		final Path file = Files.createFile(directory.resolve("house.png"));
		final FLEFModel model = model(file, "x", false);
		model.getRecordById("I1")
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NOTE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, "See ![The house](flef:M1) here."))
				.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_MIME, "text/markdown")));
		final ReportConfig config = ReportConfig.uniform(false, ReportLanguage.ENGLISH, PrivacyPolicy.SHOW_ALL)
			.withLivingPrivacy(LivingPrivacy.SHOW)
			.with(ReportOption.NOTES, true)
			.with(ReportOption.INCLUDE_PICTURES, true);

		final String text = ReportBuilder.build(ReportType.INDIVIDUAL, model, model.getRecordById("I1"), config, ReportProgressListener.NOOP)
			.sections().toString();

		Assertions.assertTrue(text.contains("See The house here."), text);
		Assertions.assertFalse(text.contains("!["), text);
	}

}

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
package io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.reports.ReportPreferences;
import io.github.mtrevisan.familylegacy.reports.StoryDraft;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.handlers.NoteHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;

import javax.swing.JOptionPane;


/**
 * "Draft Story...": writes a note of kind <em>story</em> for the selected individual from the facts of the file (the sentences of the
 * reports, each linked to the event or the attribute it comes from, see {@link StoryDraft}) and shows it in the note editor: it becomes a
 * note of the individual only on OK, and it is marked as a draft (title and first line) so that it is not mistaken for finished prose.
 * It never runs by itself: the narrative stays the user's.
 */
public final class DraftStoryTool implements ToolOperation{

	@Override
	public UxLevel minimumLevel(){
		return UxLevel.STANDARD;
	}

	@Override
	public String getName(){
		return I18N.t("menu.individual.draft_story");
	}

	@Override
	public void run(final ToolContext context){
		final FLEFRecord person = (context.hasSelectedIndividual()? context.getSelectedEntity(): null);
		if(person == null)
			return;

		final StoryDraft.Draft draft = StoryDraft.of(context.model(), person, ReportLanguage.orEnglish(ReportPreferences.application().defaultLanguage()));
		if(draft == null){
			MessageDialogs.show(context.owner(), I18N.t("text.draft_story.nothing"), getName(), JOptionPane.INFORMATION_MESSAGE);
			return;
		}

		final FLEFRecord note = noteOf(draft);
		final RecordDialog dialog = NoteHandler.getInstance().createEditDialog(context.owner(), context.model(), note);
		dialog.setVisible(true);
		if(dialog.isSaved()){
			person.addChild(note);
			context.modelChanged();
		}
	}

	/** @return	The note of the draft, not yet in any record: a story in Markdown, the title and the first line of which say that it is a draft. */
	static FLEFRecord noteOf(final StoryDraft.Draft draft){
		return FLEFRecord.createChildWithTag(NoteReader.TAG_NOTE)
			.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TITLE, I18N.tf("text.draft_story.title", draft.name())))
			.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_KIND, NoteReader.ENUM_KIND_STORY))
			.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, "*" + I18N.t("text.draft_story.marker") + "*\n\n" + draft.text()))
			.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_MIME, NoteReader.MIME_MARKDOWN));
	}

	@Override
	public boolean isEnabled(final ToolContext context){
		return (context != null && context.hasModel() && context.hasSelectedIndividual());
	}

}

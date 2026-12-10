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
package io.github.mtrevisan.familylegacy.ui.tools.reports.operations;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.reports.ReportType;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.handlers.EventHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.GroupHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.PlaceHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.SourceHandler;

import javax.swing.JOptionPane;


/**
 * The book of the stories of the file, one chapter each, in the order of the events they speak of. If an individual, a group, a place, an event
 * or a source is selected, the user chooses between the whole file and only the stories about it.
 */
public final class StoriesBookOperation implements ToolOperation{

	@Override
	public UxLevel minimumLevel(){
		//(the stories are offered from the standard level: the Stories tab, Stories Citing This...)
		return UxLevel.STANDARD;
	}

	@Override
	public String getName(){
		return I18N.t("menu.reports.stories.book");
	}

	@Override
	public boolean isEnabled(final ToolContext context){
		return (context != null && context.hasModel() && (context.hasAnyIndividuals() || context.hasAnyGroups() || context.hasAnyPlaces()));
	}

	@Override
	public void run(final ToolContext context){
		FLEFRecord subject = (context.hasSelectedEntity()? context.getSelectedEntity(): null);
		if(subject != null && !canBeSubject(subject))
			subject = null;
		if(subject != null){
			final String name = HandlerRegistry.getHandler(subject.getTag()).getDisplayText(subject, context.model());
			final String[] options = {I18N.t("button.stories_book.whole_file"), I18N.tf("button.stories_book.only", name)};
			final int answer = JOptionPane.showOptionDialog(context.owner(), I18N.tf("dialog.stories_book.subject.message", name),
				getName(), JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
			if(answer == JOptionPane.CLOSED_OPTION)
				return;
			if(answer == 0)
				subject = null;
		}
		ReportDialog.showDialog(context, ReportType.STORIES_BOOK, subject);
	}

	/** @return	Whether the stories can be about the record: an individual, a group, a place, an event or a source. */
	private static boolean canBeSubject(final FLEFRecord record){
		return (IndividualHandler.isOfType(record) || GroupHandler.isOfType(record) || PlaceHandler.isOfType(record)
			|| EventHandler.isOfType(record) || SourceHandler.isOfType(record));
	}

}

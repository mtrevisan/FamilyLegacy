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
package io.github.mtrevisan.familylegacy.ui.assistant;

import io.github.mtrevisan.familylegacy.assistant.AssistantAction;
import io.github.mtrevisan.familylegacy.assistant.AssistantCategory;
import io.github.mtrevisan.familylegacy.assistant.AssistantContext;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;

import javax.swing.JOptionPane;
import java.awt.Window;
import java.util.List;
import java.util.Optional;


/**
 * "Go to Record": asks for the address of a record ({@code flef:I12}, or just {@code I12}, as written in a link of a note or in the
 * answer of a program) and opens its editor. It only opens the usual editor: nothing changes unless the user edits the record and saves
 * it there. The address may be stale (the record deleted or merged since it was written): then the user is told so.
 */
public final class GoToRecordAction implements AssistantAction{

	/** Below the actions of the assistants that are about what the user is doing. */
	private static final int RELEVANCE = -5;


	/**
	 * Opens the editor of a record (for the windows that show a link to it).
	 *
	 * @param owner	The window the editor belongs to.
	 * @param model	The file.
	 * @param recordId	The record.
	 */
	public static void open(final Window owner, final FLEFModel model, final String recordId){
		OpenRecordsAction.openAll(owner, model, List.of(recordId));
	}

	@Override
	public String id(){
		return "tools.go_to_record";
	}

	@Override
	public AssistantCategory category(){
		return AssistantCategory.TOOLS;
	}

	@Override
	public String title(){
		return I18N.t("assistant.go_to_record");
	}

	@Override
	public String description(){
		return I18N.t("assistant.go_to_record.description");
	}

	@Override
	public boolean isApplicable(final AssistantContext context){
		return (context.model() != null);
	}

	@Override
	public int relevance(final AssistantContext context){
		return RELEVANCE;
	}

	@Override
	public void execute(final AssistantContext context){
		final FLEFModel model = context.model();
		final Window owner = SwingAssistantContext.owner(context);
		final String typed = JOptionPane.showInputDialog(owner, I18N.t("assistant.go_to_record.prompt"), title(),
			JOptionPane.QUESTION_MESSAGE);
		if(typed == null)
			return;

		final Optional<RecordAddress> address = RecordAddress.parse(typed);
		if(address.isEmpty())
			MessageDialogs.show(owner, I18N.tf("assistant.go_to_record.invalid", typed.strip()), title(), JOptionPane.INFORMATION_MESSAGE);
		else if(!address.get().exists(model))
			MessageDialogs.show(owner, I18N.tf("assistant.go_to_record.missing", address.get().uri()), title(),
				JOptionPane.INFORMATION_MESSAGE);
		else
			OpenRecordsAction.openAll(owner, model, List.of(address.get().id()));
	}

}

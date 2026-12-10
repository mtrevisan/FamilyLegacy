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
package io.github.mtrevisan.familylegacy.ui.tools.research;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.ConclusionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchActivityReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchQuestionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchTaskReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.research.ResearchHelper;
import io.github.mtrevisan.familylegacy.research.ResearchTreeBuilder;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.ConclusionRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.ResearchActivityRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.ResearchTaskRecordDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.ConclusionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchActivityHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchQuestionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchTaskHandler;
import io.github.mtrevisan.familylegacy.ui.tools.RecordBoardDialog;
import io.github.mtrevisan.familylegacy.util.DateTimes;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import java.awt.Dimension;
import java.util.List;
import java.util.Locale;


/**
 * Single panel that shows the whole research workflow as a tree:
 * {@code question -> activity -> task}, with the conclusions of each question next to its activities.
 * <p>
 * The tree is built by {@link ResearchTreeBuilder}. Selecting a node shows the details of its record on the right;
 * double-clicking it (or pressing <em>Edit</em>) opens the usual record editor, and the tree is rebuilt after a save,
 * keeping the selection. With a question (or one of its records) selected, <em>New &gt; Activity/Task/Conclusion of the
 * selected question</em> opens a new record whose question is already filled. The filter field keeps only the branches
 * whose text matches.
 * <p>
 * The dialog does not replace the management dialogs of the {@code Research} menu: those remain the tabular way to
 * browse and delete records of one type.
 */
public final class ResearchBoardDialog extends RecordBoardDialog<ResearchTreeBuilder.Kind, ResearchTreeBuilder.Node>{

	private final JMenuItem[] selectedQuestionItems = {
		selectedQuestionItem("menu.item.selected_question_activity", ResearchTreeBuilder.Kind.ACTIVITY),
		selectedQuestionItem("menu.item.selected_question_task", ResearchTreeBuilder.Kind.TASK),
		selectedQuestionItem("menu.item.selected_question_conclusion", ResearchTreeBuilder.Kind.CONCLUSION)
	};


	public ResearchBoardDialog(final ToolContext context){
		super(context, I18N.t("dialog.research_board.title"), "border.research_tree", new Dimension(1200, 640));

		init();
	}


	@Override
	protected List<ResearchTreeBuilder.Node> buildForest(final FLEFModel model){
		return ResearchTreeBuilder.build(model);
	}

	@Override
	protected void fillNewMenu(final JPopupMenu menu){
		menu.add(newItem(I18N.t("confirmation.exist_record.research_question"), ResearchTreeBuilder.Kind.QUESTION));
		menu.add(newItem(I18N.t("confirmation.exist_record.research_activity"), ResearchTreeBuilder.Kind.ACTIVITY));
		menu.add(newItem(I18N.t("confirmation.exist_record.research_task"), ResearchTreeBuilder.Kind.TASK));
		menu.add(newItem(I18N.t("confirmation.exist_record.conclusion"), ResearchTreeBuilder.Kind.CONCLUSION));
		for(final JMenuItem item : selectedQuestionItems)
			menu.add(item);
	}

	@Override
	protected void beforeNewMenuShown(){
		final boolean questionSelected = (selectedQuestion() != null);
		for(final JMenuItem item : selectedQuestionItems)
			item.setEnabled(questionSelected);
	}

	private JMenuItem selectedQuestionItem(final String key, final ResearchTreeBuilder.Kind kind){
		final JMenuItem item = new JMenuItem(I18N.t(key));
		item.addActionListener(e -> openNewForQuestion(kind, selectedQuestion()));
		return item;
	}

	/** The selected question, or the question of the selected activity, task or conclusion; {@code null} if none. */
	private FLEFRecord selectedQuestion(){
		return selectedRecordOrAncestor(node -> node.kind() == ResearchTreeBuilder.Kind.QUESTION);
	}

	@Override
	protected String statusText(final List<ResearchTreeBuilder.Node> shownRoots){
		int questions = 0;
		for(final ResearchTreeBuilder.Node node : shownRoots)
			if(node.kind() == ResearchTreeBuilder.Kind.QUESTION)
				questions ++;
		return I18N.plural("text.research.questions", questions);
	}


	/* ======================================================================
	 *                          Editing
	 * ====================================================================== */

	private void openNewForQuestion(final ResearchTreeBuilder.Kind kind, final FLEFRecord question){
		if(question == null)
			return;

		final FLEFModel model = context.model();
		final RecordDialog dialog = switch(kind){
			case ACTIVITY -> ResearchActivityRecordDialog.createNew(this, model)
				.withQuestion(question);
			case TASK -> ResearchTaskRecordDialog.createNew(this, model)
				.withQuestion(question);
			case CONCLUSION -> ConclusionRecordDialog.createNew(this, model)
				.withQuestion(question);
			case QUESTION, ORPHANS -> null;
		};
		show(dialog);
	}

	@Override
	protected RecordDialog createEditor(final ResearchTreeBuilder.Kind kind, final FLEFRecord record){
		final FLEFModel model = context.model();
		return switch(kind){
			case QUESTION -> (record == null
				? ResearchQuestionHandler.getInstance().createNewDialog(this, model)
				: ResearchQuestionHandler.getInstance().createEditDialog(this, model, record));
			case ACTIVITY -> (record == null
				? ResearchActivityHandler.getInstance().createNewDialog(this, model)
				: ResearchActivityHandler.getInstance().createEditDialog(this, model, record));
			case TASK -> (record == null
				? ResearchTaskHandler.getInstance().createNewDialog(this, model)
				: ResearchTaskHandler.getInstance().createEditDialog(this, model, record));
			case CONCLUSION -> (record == null
				? ConclusionHandler.getInstance().createNewDialog(this, model)
				: ConclusionHandler.getInstance().createEditDialog(this, model, record));
			case ORPHANS -> null;
		};
	}

	@Override
	protected String deleteMessage(final ResearchTreeBuilder.Node node){
		String message = I18N.tf("confirmation.delete.context_record.message",
			I18N.t("confirmation.exist_record." + node.record().getTag().toLowerCase(Locale.ROOT)), node.label());
		//the activities and the tasks of a question are not deleted with it: they are left under "(no question)"
		if(node.kind() == ResearchTreeBuilder.Kind.QUESTION && (node.count(ResearchTreeBuilder.Kind.ACTIVITY) > 0
				|| node.count(ResearchTreeBuilder.Kind.TASK) > 0))
			message += "\n\n" + I18N.tf("confirmation.delete.research_record.orphaned",
				node.count(ResearchTreeBuilder.Kind.ACTIVITY) + node.count(ResearchTreeBuilder.Kind.TASK));
		return message;
	}


	/* ======================================================================
	 *                          Details
	 * ====================================================================== */

	@Override
	protected String describe(final ResearchTreeBuilder.Node node){
		if(node == null)
			return StringUtils.EMPTY;
		final FLEFRecord record = node.record();
		if(record == null)
			return I18N.t("text.research.description.orphans");

		final StringBuilder sb = new StringBuilder();
		switch(node.kind()){
			case QUESTION -> {
				append(sb, "question", ResearchHelper.questionTitle(record));
				append(sb, "text", ResearchHelper.questionText(record));
				append(sb, "status", ResearchHelper.status(record));
				append(sb, "rationale", ResearchHelper.firstTextValue(record, ResearchQuestionReader.TAG_RATIONALE));
				append(sb, "closed_on", ResearchHelper.firstTextValue(record, ResearchQuestionReader.TAG_CLOSED_DATE));
				append(sb, "conclusion", ResearchHelper.firstTextValue(record, ResearchQuestionReader.TAG_CONCLUSION));
				append(sb, "confidence", ResearchHelper.firstTextValue(record, ResearchQuestionReader.TAG_CONCLUSION_CONFIDENCE));
				append(sb, "activities", Integer.toString(node.count(ResearchTreeBuilder.Kind.ACTIVITY)));
				append(sb, "tasks", Integer.toString(node.count(ResearchTreeBuilder.Kind.TASK)));
				append(sb, "conclusions", Integer.toString(node.count(ResearchTreeBuilder.Kind.CONCLUSION)));
			}
			case ACTIVITY -> {
				append(sb, "type", ResearchHelper.activityType(record));
				append(sb, "action", ResearchHelper.action(record));
				append(sb, "status", ResearchHelper.status(record));
				append(sb, "result", ResearchHelper.activityResult(record));
				append(sb, "observation", ResearchHelper.firstTextValue(record, ResearchActivityReader.TAG_OBSERVATION));
				append(sb, "conclusion", ResearchHelper.firstTextValue(record, ResearchActivityReader.TAG_CONCLUSION));
				append(sb, "confidence", ResearchHelper.firstTextValue(record, ResearchActivityReader.TAG_CONCLUSION_CONFIDENCE));
				append(sb, "tasks_created", Integer.toString(node.count(ResearchTreeBuilder.Kind.TASK)));
			}
			case TASK -> {
				append(sb, "description", ResearchHelper.taskDescription(record));
				append(sb, "status", ResearchHelper.status(record));
				append(sb, "priority", ResearchHelper.taskPriority(record));
				append(sb, "due", DateTimes.dayText(ResearchHelper.firstTextValue(record, ResearchTaskReader.TAG_DUE_DATE)));
				append(sb, "outcome", ResearchHelper.firstTextValue(record, ResearchTaskReader.TAG_OUTCOME));
			}
			case CONCLUSION -> {
				append(sb, "issue", ResearchHelper.conclusionIssue(record));
				append(sb, "proof_status", ResearchHelper.proofStatus(record));
				append(sb, "narrative", ResearchHelper.firstTextValue(record, ConclusionReader.TAG_NARRATIVE));
			}
			case ORPHANS -> {}
		}
		append(sb, "id", record.getId());
		return sb.toString();
	}

	private static void append(final StringBuilder sb, final String field, final String value){
		if(StringUtils.isNotBlank(value))
			sb.append(I18N.l("text.research.field." + field))
				.append(StringUtils.SPACE)
				.append(value)
				.append("\n\n");
	}

}

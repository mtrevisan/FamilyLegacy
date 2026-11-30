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
package io.github.mtrevisan.familylegacy.ui.dialogs.records;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchTaskReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextArea;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextField;
import io.github.mtrevisan.familylegacy.ui.components.dates.DatePicker;
import io.github.mtrevisan.familylegacy.ui.components.fields.EntityField;
import io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel;
import io.github.mtrevisan.familylegacy.ui.components.lists.MediaPartListPanel;
import io.github.mtrevisan.familylegacy.ui.dialogs.BaseRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.PanelKey;
import io.github.mtrevisan.familylegacy.ui.dialogs.RecordDialogBuilder;
import io.github.mtrevisan.familylegacy.ui.handlers.ConclusionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.CulturalNormHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.EventHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.EventParticipationHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.GroupAttributeHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.GroupHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HistoricEventHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.IdentityHypothesisHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualAttributeHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.MediaHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.PlaceHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.PlaceRelationshipHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RelationshipHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RepositoryHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchActivityHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchTaskHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.SourceHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JPanel;
import java.awt.Window;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;


/**
 * Dialog for editing a {@code ResearchTaskRecord} according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * record ResearchTaskRecord {
 *   description: Text
 *   question*: Xref&lt;ResearchQuestionRecord&gt;
 *   created_by?: Xref&lt;ResearchActivityRecord&gt;
 *   status: enum { open, in_progress, completed, abandoned }
 *   priority?: enum { low, normal, high }
 *   due_date?: Date
 *   outcome?: Text
 *   related*: ResearchTarget
 *   rationale?: Text
 *   assistant_finding_id?: Text   // set by the Research Assistant, not edited here
 *   note*: NoteStructure
 *   media*: MediaCitation
 *   privacy?: PrivacyStructure
 *   audit: AuditStructure
 * }
 * </pre>
 * <p>
 * Tabs:
 * Tab 1 (Properties): description, question, created_by, status, priority, due_date, outcome, related, rationale
 * Tab 8 (Notes): note, media
 * Tab 9 (Privacy): privacy
 * Tab 10 (Audit): audit
 */
public class ResearchTaskRecordDialog extends BaseRecordDialog{

	private final JPanel propertiesPanel;
	private final MediaPartListPanel mediaCitationPanel;

	private final BoundTextArea descriptionArea;
	private final EntityField createdByField;
	private final BoundComboBox<String> statusCombo;
	private final BoundComboBox<String> priorityCombo;
	private final BoundTextField dueDateField;
	private final BoundTextArea outcomeArea;
	private final EntityListPanel relatedPanel;
	private final BoundTextArea rationaleArea;


	public static ResearchTaskRecordDialog createNew(final Window parent, final FLEFModel model){
		return createNew(parent, model, ResearchTaskRecordDialog::new);
	}

	public static ResearchTaskRecordDialog createEdit(final Window parent, final FLEFModel model,
			final FLEFRecord record){
		return createEdit(parent, model, record, ResearchTaskRecordDialog::new);
	}


	private ResearchTaskRecordDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		super(parent, model, record, ResearchTaskHandler.getInstance());

		propertiesPanel = GUIHelper.createLabelFieldPanel(10, "[]10[]10[]10[]10[]10[]10[]10[]10[]");

		descriptionArea = new BoundTextArea(ResearchTaskReader.TAG_DESCRIPTION, 3, 30);
		createdByField = EntityField.createForRecordFromReference(ResearchTaskReader.TAG_CREATED_BY, this, model,
			ResearchActivityHandler.class);
		statusCombo = new BoundComboBox<>(ResearchTaskReader.TAG_STATUS, ResearchTaskReader.STATUSES);
		statusCombo.setI18NPrefix("enum.research_task.status");
		priorityCombo = new BoundComboBox<>(ResearchTaskReader.TAG_PRIORITY, GUIHelper.fillCombo(ResearchTaskReader.PRIORITIES, null));
		priorityCombo.setI18NPrefix("enum.research_task.priority");
		dueDateField = new BoundTextField(ResearchTaskReader.TAG_DUE_DATE);
		outcomeArea = new BoundTextArea(ResearchTaskReader.TAG_OUTCOME, 3, 30);
		relatedPanel = EntityListPanel.createForOneOfReference(ResearchTaskReader.TAG_RELATED, this, I18N.t("dialog.research_task.related"), model)
			.withHandlerTypes(IndividualHandler.class, GroupHandler.class, EventHandler.class,
				EventParticipationHandler.class, RelationshipHandler.class, IndividualAttributeHandler.class,
				GroupAttributeHandler.class, PlaceHandler.class, PlaceRelationshipHandler.class, RepositoryHandler.class,
				SourceHandler.class, MediaHandler.class, ConclusionHandler.class, IdentityHypothesisHandler.class,
				CulturalNormHandler.class, HistoricEventHandler.class);
		rationaleArea = new BoundTextArea(ResearchTaskReader.TAG_RATIONALE, 3, 30);

		// Build common panels using the builder
		mediaCitationPanel = new MediaPartListPanel(MediaCitationReader.TAG, this, I18N.t("dialog.media_citation.panel"), model);
		components = new RecordDialogBuilder(this, model, this.record)
			.withComponent(PanelKey.RESEARCH_QUESTION, ResearchTaskReader.TAG_QUESTION, I18N.t("dialog.component.research.questions"))
			.withComponent(PanelKey.NOTE, ResearchTaskReader.TAG_NOTE, null)
			.withComponent(PanelKey.PRIVACY, ResearchTaskReader.TAG_PRIVACY, null)
			.withComponent(PanelKey.AUDIT, ResearchTaskReader.TAG_AUDIT, null)
			.build();

		components.bind(descriptionArea);
		components.bind(statusCombo);
		components.bind(priorityCombo);
		components.bind(dueDateField);
		components.bind(outcomeArea);
		components.bind(rationaleArea);


		finalizeDialog(parent);
	}


	@Override
	protected JPanel createPropertiesPanel(){
		// description
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.research_task.description"), descriptionArea);

		// question
		final JPanel notePanel = components.getPanel(PanelKey.RESEARCH_QUESTION);
		GUIHelper.addComponent(propertiesPanel, notePanel);

		// related records
		GUIHelper.addComponent(propertiesPanel, relatedPanel);

		// created by
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.research_task.created.by"), createdByField);

		// status
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.research_task.status"), statusCombo);

		// priority
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.research_task.priority"), GUIHelper.withTooltip(priorityCombo, "tooltip.research_task.priority"));

		// due date
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.research_task.due_date"), DatePicker.withPicker(dueDateField));

		// outcome
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.research_task.outcome"), GUIHelper.withTooltip(outcomeArea, "tooltip.research_task.outcome"));

		// rationale
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.research_task.rationale"), GUIHelper.withTooltip(rationaleArea, "tooltip.research_task.rationale"));

		return propertiesPanel;
	}

	@Override
	protected JPanel createNotesPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]");

		GUIHelper.addComponent(panel, components.getPanel(PanelKey.NOTE));
		//screenshots, documents under evaluation, and other research material
		GUIHelper.addComponent(panel, mediaCitationPanel);

		return panel;
	}

	@Override
	protected JPanel createPrivacyPanel(){
		return components.getPanel(PanelKey.PRIVACY);
	}

	@Override
	protected JPanel createAuditPanel(){
		return components.getPanel(PanelKey.AUDIT);
	}


	/**
	 * Prepares a new task of the given research question: the question is already in the list of questions.
	 *
	 * @param question	The research question (it must already be in the model).
	 * @return	This dialog.
	 */
	public ResearchTaskRecordDialog withQuestion(final FLEFRecord question){
		((io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel)components.getPanel(PanelKey.RESEARCH_QUESTION))
			.addItemDirectly(question);

		return this;
	}

	/**
	 * Starts the new task with a description, a priority and the questions it supports. The task is not saved: the user completes it,
	 * and decides whether to save it.
	 *
	 * @param description	The work to do, used only where still empty.
	 * @param priority	The priority to propose ({@code low}, {@code normal}, {@code high}), or {@code null}.
	 * @param questions	The questions the task supports (they must already be in the model).
	 * @return	This dialog.
	 */
	public ResearchTaskRecordDialog withDraft(final String description, final String priority,
			final List<FLEFRecord> questions){
		if(descriptionArea.isEmpty() && description != null && !description.isBlank())
			descriptionArea.setText(description);
		statusCombo.setSelectedItem(ResearchTaskReader.ENUM_STATUS_OPEN);
		if(priority != null)
			priorityCombo.setSelectedItem(priority);

		final io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel questionsPanel
			= (io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel)components.getPanel(PanelKey.RESEARCH_QUESTION);
		for(final FLEFRecord question : questions)
			questionsPanel.addItemDirectly(question);

		return this;
	}

	/**
	 * Starts the new task with the reason why it is proposed, used only where still empty.
	 *
	 * @param rationale	Why the task is worth doing.
	 * @return	This dialog.
	 */
	public ResearchTaskRecordDialog withRationale(final String rationale){
		if(rationaleArea.isEmpty() && rationale != null && !rationale.isBlank())
			rationaleArea.setText(rationale);

		return this;
	}

	/**
	 * Starts the new task with a record it is about (it must already be in the model).
	 *
	 * @param related	The record.
	 * @return	This dialog.
	 */
	public ResearchTaskRecordDialog withRelated(final FLEFRecord related){
		relatedPanel.addItemDirectly(related);

		return this;
	}

	/**
	 * Proposes a due date for the new task, used only where still empty.
	 *
	 * @param dueDate	The due date (an ISO date), or {@code null}.
	 * @return	This dialog.
	 */
	public ResearchTaskRecordDialog withDueDate(final String dueDate){
		if(dueDateField.isEmpty() && dueDate != null && !dueDate.isBlank())
			dueDateField.setText(dueDate);

		return this;
	}

	@Override
	protected void loadData(){
		components.load(record);
		mediaCitationPanel.load(record);

		relatedPanel.load(record);
		createdByField.load(record);
	}

	@Override
	protected boolean validData(){
		if(descriptionArea.isEmpty()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.research_task.description")),
				tabbedPane, propertiesPanel, descriptionArea);

			return false;
		}

		if(!statusCombo.isValued()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.research_task.status")),
				tabbedPane, propertiesPanel, statusCombo);

			return false;
		}

		//the due date is optional, but when given it must be a date (YYYY-MM-DD, as read everywhere else, e.g. by the gap finder)
		final String dueDate = StringUtils.strip(dueDateField.getText());
		if(StringUtils.isNotEmpty(dueDate) && !isIsoDate(dueDate)){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("text.date_calculator.invalid_date", dueDate),
				tabbedPane, propertiesPanel, dueDateField);

			return false;
		}

		return true;
	}

	private static boolean isIsoDate(final String text){
		try{
			LocalDate.parse(text.substring(0, Math.min(10, text.length())));
			return true;
		}
		catch(final DateTimeParseException ignored){
			return false;
		}
	}

	@Override
	protected void saveData(){
		components.save(record);
		FLEFRecordHelper.removeChildren(record, MediaCitationReader.TAG);
		mediaCitationPanel.saveReferences(record);

		relatedPanel.save(record);
		createdByField.saveReferences(record);
	}


	static void main(final String[] args) throws IOException{
		GUIHelper.launch(ResearchTaskRecordDialog::createEdit, "/tests/test.flef", "RT1");
	}

}

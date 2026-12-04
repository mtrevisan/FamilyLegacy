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
import io.github.mtrevisan.familylegacy.io.model.readers.ConfidenceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchActivityReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextArea;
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
import io.github.mtrevisan.familylegacy.ui.handlers.SourceHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Window;
import java.io.IOException;


/**
 * Dialog for editing a {@code RESEARCH_ACTIVITY_RECORD} according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * record ResearchActivityRecord {
 *   question*: Xref&lt;ResearchQuestionRecord&gt;
 *   activity_type: enum { search, review, analysis, correspondence, interview, hypothesis }
 *   status: enum { planned, in_progress, completed, abandoned }
 *   action: Text
 *
 *   target?: ResearchTarget
 *   search_scope?: struct {
 *     type: enum { entire_source, index_only, partial_source, selected_entries }
 *     detail?: Text
 *   }
 *
 *   result?: enum { positive, negative, inconclusive, conflicting, unavailable }
 *   observation?: Text
 *   conclusion?: Text
 *   conclusion_confidence?: Confidence
 *
 *   source*: SourceCitation
 *   parent_activity?: Xref&lt;ResearchActivityRecord&gt;
 *   follow_up*: Xref&lt;ResearchTaskRecord&gt;
 *   note*: NoteStructure
 *   media*: MediaCitation
 *   privacy?: PrivacyStructure
 *   audit: AuditStructure
 * }
 * </pre>
 * <p>
 * Tabs:
 * Tab 1 (Properties): question, activity_type, status, action, target, search_scope, result, observation, conclusion, conclusion_confidence, parent, task
 * Tab 7 (Sources): source
 * Tab 8 (Notes): note, media
 * Tab 9 (Privacy): privacy
 * Tab 10 (Audit): audit
 */
public class ResearchActivityRecordDialog extends BaseRecordDialog{

	private final JPanel propertiesPanel;
	private JPanel researchPanel;
	private final MediaPartListPanel mediaCitationPanel;

	private final BoundComboBox<String> activityTypeCombo;
	private final BoundComboBox<String> statusCombo;
	private final BoundTextArea actionArea;
	private final EntityField targetField;
	private final BoundComboBox<String> searchScopeTypeCombo;
	private final BoundTextArea searchScopeDetailArea;
	private final BoundComboBox<String> resultCombo;
	private final BoundTextArea observationArea;
	private final BoundTextArea conclusionArea;
	private final BoundComboBox<String> conclusionConfidenceCombo;
	private final EntityField parentActivityField;


	public static ResearchActivityRecordDialog createNew(final Window parent, final FLEFModel model){
		return createNew(parent, model, ResearchActivityRecordDialog::new);
	}

	public static ResearchActivityRecordDialog createEdit(final Window parent, final FLEFModel model,
			final FLEFRecord record){
		return createEdit(parent, model, record, ResearchActivityRecordDialog::new);
	}


	private ResearchActivityRecordDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		super(parent, model, record, ResearchActivityHandler.getInstance());

		propertiesPanel = GUIHelper.createLabelFieldPanel(10, "[]10[]5[]10[]");

		// Initialize components
		activityTypeCombo = new BoundComboBox<>(ResearchActivityReader.TAG_ACTIVITY_TYPE, ResearchActivityReader.TYPES);
		activityTypeCombo.setI18NPrefix("enum.research_activity.type");
		statusCombo = new BoundComboBox<>(ResearchActivityReader.TAG_STATUS, ResearchActivityReader.STATUSES);
		statusCombo.setI18NPrefix("enum.research_activity.status");
		actionArea = new BoundTextArea(ResearchActivityReader.TAG_ACTION, 3, 30);

		targetField = EntityField.createForRecordFromOneofReference(ResearchActivityReader.TAG_TARGET, this, model)
			.withHandlerTypes(IndividualHandler.class, GroupHandler.class, EventHandler.class,
				EventParticipationHandler.class, RelationshipHandler.class, IndividualAttributeHandler.class,
				GroupAttributeHandler.class, PlaceHandler.class, PlaceRelationshipHandler.class, RepositoryHandler.class,
				SourceHandler.class, MediaHandler.class, ConclusionHandler.class, IdentityHypothesisHandler.class,
				CulturalNormHandler.class, HistoricEventHandler.class);
		searchScopeTypeCombo = new BoundComboBox<>(ResearchActivityReader.TAG_SEARCH_SCOPE_TYPE, GUIHelper.fillCombo(ResearchActivityReader.SEARCH_SCOPES, null));
		searchScopeTypeCombo.setI18NPrefix("enum.research_activity.search_scope");
		searchScopeDetailArea = new BoundTextArea(ResearchActivityReader.TAG_SEARCH_SCOPE_DETAIL, 3, 30);

		resultCombo = new BoundComboBox<>(ResearchActivityReader.TAG_RESULT, GUIHelper.fillCombo(ResearchActivityReader.RESULTS, null));
		resultCombo.setI18NPrefix("enum.research_activity.result");
		observationArea = new BoundTextArea(ResearchActivityReader.TAG_OBSERVATION, 3, 30);
		conclusionArea = new BoundTextArea(ResearchActivityReader.TAG_CONCLUSION, 3, 30);
		conclusionConfidenceCombo = new BoundComboBox<>(ResearchActivityReader.TAG_CONCLUSION_CONFIDENCE, GUIHelper.fillCombo(ConfidenceReader.CONFIDENCES, null));
		conclusionConfidenceCombo.setI18NPrefix("enum.confidence");

		parentActivityField = EntityField.createForRecordFromReference(ResearchActivityReader.TAG_PARENT_ACTIVITY, this, model,
			ResearchActivityHandler.class);

		// Build common panels using the builder
		mediaCitationPanel = new MediaPartListPanel(MediaCitationReader.TAG, this, I18N.t("dialog.media_citation.panel"), model);
		components = new RecordDialogBuilder(this, model, this.record)
			.withComponent(PanelKey.RESEARCH_QUESTION, ResearchActivityReader.TAG_QUESTION, I18N.t("dialog.component.research.questions"))
			.withComponent(PanelKey.TASK, ResearchActivityReader.TAG_FOLLOW_UP, I18N.t("dialog.component.research.follow_ups"))
			.withComponent(PanelKey.SOURCE, ResearchActivityReader.TAG_SOURCE, I18N.t("dialog.component.sources_with_citations"))
			.withComponent(PanelKey.NOTE, ResearchActivityReader.TAG_NOTE, null)
			.withComponent(PanelKey.PRIVACY, ResearchActivityReader.TAG_PRIVACY, null)
			.withComponent(PanelKey.AUDIT, ResearchActivityReader.TAG_AUDIT, null)
			.build();

		components.bind(activityTypeCombo);
		components.bind(statusCombo);
		components.bind(actionArea);
		components.bind(searchScopeTypeCombo);
		components.bind(searchScopeDetailArea);
		components.bind(resultCombo);
		components.bind(observationArea);
		components.bind(conclusionArea);
		components.bind(conclusionConfidenceCombo);


		// Set up the image carousel selection listener on the source list
		setupSourceListSelection();

		finalizeDialog(parent);
	}


	/**
	 * Prepares a new activity of the given research question: the question is already in the list of questions.
	 *
	 * @param question	The research question (it must already be in the model).
	 * @return	This dialog.
	 */
	public ResearchActivityRecordDialog withQuestion(final FLEFRecord question){
		((EntityListPanel)components.getPanel(PanelKey.RESEARCH_QUESTION))
			.addItemDirectly(question);

		return this;
	}

	@Override
	protected JPanel createPropertiesPanel(){
		// question
		final JPanel notePanel = components.getPanel(PanelKey.RESEARCH_QUESTION);
		GUIHelper.addComponent(propertiesPanel, notePanel);

		// activity type
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.research_activity.type"), GUIHelper.withTooltip(activityTypeCombo, "tooltip.research_activity.type"));

		// status
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.research_activity.status"), GUIHelper.withTooltip(statusCombo, "tooltip.research_activity.status"));

		// action
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.research_activity.action"), GUIHelper.withTooltip(actionArea, "tooltip.research_activity.action"));

		return propertiesPanel;
	}

	@Override
	protected JPanel createResearchPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]10[]");
		researchPanel = panel;

		// target
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.research_activity.target"), GUIHelper.withTooltip(targetField, "tooltip.research_activity.target"));

		// search scope:
		final JPanel searchScopePanel = GUIHelper.createLabelFieldPanel(5, "[]10[]");
		searchScopePanel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.research_activity.search_scope")));
		// type
		GUIHelper.addLabeledComponent(searchScopePanel, GUIHelper.requiredLabel("dialog.research_activity.search_scope.type"), GUIHelper.withTooltip(searchScopeTypeCombo, "tooltip.research_activity.search_scope.type"));
		// detail
		GUIHelper.addLabeledComponent(searchScopePanel, I18N.l("dialog.research_activity.search_scope.detail"), GUIHelper.withTooltip(searchScopeDetailArea, "tooltip.research_activity.search_scope.detail"));
		GUIHelper.addComponent(panel, GUIHelper.withTooltip(searchScopePanel, "tooltip.research_activity.search_scope"));

		return panel;
	}

	@Override
	protected JPanel createFindingsPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]10[]10[]");

		// result
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.research_activity.result"), GUIHelper.withTooltip(resultCombo, "tooltip.research_activity.result"));

		// observation
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.research_activity.observation"), GUIHelper.withTooltip(observationArea, "tooltip.research_activity.observation"));

		// conclusion panel:
		final JPanel conclusionPanel = GUIHelper.createLabelFieldPanel(5, "[]10[]");
		conclusionPanel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.research_activity.conclusion")));
		// conclusion
		GUIHelper.addComponent(conclusionPanel, GUIHelper.withTooltip(conclusionArea, "tooltip.research_activity.conclusion"));
		// confidence
		GUIHelper.addLabeledComponent(conclusionPanel, I18N.l("dialog.research_activity.confidence"), GUIHelper.withTooltip(conclusionConfidenceCombo, "tooltip.research_activity.confidence"));
		GUIHelper.addComponent(panel, GUIHelper.withTooltip(conclusionPanel, "tooltip.research_activity.conclusion"));

		return panel;
	}

	@Override
	protected JPanel createReferencesPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]10[]");

		// parent
		final JLabel parentActivityLabel = new JLabel(I18N.l("dialog.research_activity.parent.activity"));
		parentActivityLabel.setLabelFor(parentActivityField);
		GUIHelper.withTooltip(parentActivityLabel, "tooltip.research_activity.parent");
		GUIHelper.withTooltip(parentActivityField, "tooltip.research_activity.parent");
		panel.add(parentActivityLabel, "align label");
		panel.add(parentActivityField, "growx,wrap");

		// task
		final JPanel taskPanel = components.getPanel(PanelKey.TASK);
		panel.add(GUIHelper.withTooltip(taskPanel, "tooltip.research_activity.follow_up"), "span 2,growx");

		return panel;
	}

	@Override
	protected JPanel createSourcesPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]");

		final JPanel sourcePanel = components.getPanel(PanelKey.SOURCE);
		GUIHelper.addComponent(panel, sourcePanel);

		// Image carousel below the source list
		// It will be hidden if no images are found
		GUIHelper.addComponent(panel, imageCarouselPanel);

		return panel;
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


	@Override
	protected void loadData(){
		components.load(record);
		mediaCitationPanel.load(record);

		targetField.load(record);
		parentActivityField.load(record);


		// Initially, update carousel based on the first selected source (if any)
		updateCarouselFromSelectedSource();
	}

	@Override
	protected boolean validData(){
		if(!activityTypeCombo.isValued()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.research_activity.type")),
				tabbedPane, propertiesPanel, activityTypeCombo);

			return false;
		}

		if(!statusCombo.isValued()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.research_activity.status")),
				tabbedPane, propertiesPanel, statusCombo);

			return false;
		}

		// Action is required
		if(actionArea.isEmpty()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.research_activity.action")),
				tabbedPane, propertiesPanel, actionArea);

			return false;
		}

		//the type of the search scope is required only when a scope is given (its detail)
		if(!searchScopeTypeCombo.isValued() && !searchScopeDetailArea.isEmpty()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.research_activity.search_scope.type")),
				tabbedPane, researchPanel, searchScopeTypeCombo);

			return false;
		}

		return true;
	}

	@Override
	protected void saveData(){
		components.save(record);
		FLEFRecordHelper.removeChildren(record, MediaCitationReader.TAG);
		mediaCitationPanel.saveReferences(record);

		targetField.saveReferences(record);
		parentActivityField.saveReferences(record);
	}


	static void main(final String[] args) throws IOException{
		GUIHelper.launch(ResearchActivityRecordDialog::createEdit, "/tests/test.flef", "RA1");
	}

}

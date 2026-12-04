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
import io.github.mtrevisan.familylegacy.io.model.readers.CoParentSex;
import io.github.mtrevisan.familylegacy.io.model.readers.ConfidenceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.api.LinkRole;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextField;
import io.github.mtrevisan.familylegacy.ui.components.fields.EntityField;
import io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel;
import io.github.mtrevisan.familylegacy.ui.dialogs.BaseRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.PanelKey;
import io.github.mtrevisan.familylegacy.ui.dialogs.RecordDialogBuilder;
import io.github.mtrevisan.familylegacy.ui.dialogs.structures.DateField;
import io.github.mtrevisan.familylegacy.ui.handlers.ConclusionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ContextImpactHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.GroupHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RelationshipHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchQuestionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchTaskHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.ParentSexGuard;
import io.github.mtrevisan.familylegacy.ui.helpers.RelationshipSentence;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.Window;
import java.io.IOException;
import java.util.List;


/**
 * Dialog for editing a {@code RELATIONSHIP_RECORD} according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * record RelationshipRecord {
 *   subject: RelationshipParticipant
 *   target: RelationshipParticipant
 *   type: enum { biological_child, adoptive_child, foster_child, guarded_child, step_child, civil_spouse, religious_spouse, customary_spouse, cohabiting_partner, engaged_partner, group_member, associate, part_of }
 *   role?: Text
 *   valid_from?: DateStructure
 *   valid_to?: DateStructure
 *   source*: SourceCitation
 *   note*: Xref&lt;NoteRecord&gt;
 *   confidence?: Confidence
 *   privacy?: PrivacyStructure
 *   audit: AuditStructure
 * }
 *
 * RelationshipParticipant = oneof {
 *   individual: Xref&lt;IndividualRecord&gt;
 *   group: Xref&lt;GroupRecord&gt;
 * }
 * </pre>
 * <p>
 * Tabs:
 * Tab 1 (Properties): subject, target, type, role, valid_from, valid_to, confidence
 * Tab 5 (Context): ContextImpactRecord (target[relationship] = this relationship)
 * Tab 6 (Research): ConclusionRecord (resolves = this relationship), ResearchQuestionRecord (target[relationship] = this relationship)
 * Tab 7 (Sources): source
 * Tab 8 (Notes): note
 * Tab 9 (Privacy): privacy
 * Tab 10 (Audit): audit
 */
public class RelationshipRecordDialog extends BaseRecordDialog{

	private final JPanel propertiesPanel;

	private final EntityField subjectField;
	private final BoundComboBox<String> subjectTypeCombo;
	private final EntityField targetField;
	private final BoundTextField subjectRoleField;
	private final JLabel sentenceLabel = new JLabel();
	private final DateField validFromField;
	private final DateField validToField;
	private final BoundComboBox<String> confidenceCombo;


	public static RelationshipRecordDialog createNew(final Window parent, final FLEFModel model){
		return createNew(parent, model, RelationshipRecordDialog::new);
	}

	public static RelationshipRecordDialog createEdit(final Window parent, final FLEFModel model,
			final FLEFRecord record){
		return createEdit(parent, model, record, RelationshipRecordDialog::new);
	}


	private RelationshipRecordDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		super(parent, model, record, RelationshipHandler.getInstance());

		propertiesPanel = GUIHelper.createLabelFieldPanel(10, "[]5[]10[]5[]5[]10[]10[]");

		subjectField = EntityField.createForRecordFromOneofReference(RelationshipReader.TAG_SUBJECT, this, model)
			.withHandlerTypes(IndividualHandler.class, GroupHandler.class);
		subjectField.addPropertyChangeListener(EntityField.PROPERTY_ENTITY_CHANGED, e -> updateSubjectTypeCombo());
		targetField = EntityField.createForRecordFromOneofReference(RelationshipReader.TAG_TARGET, this, model)
			.withHandlerTypes(IndividualHandler.class, GroupHandler.class);
		targetField.addPropertyChangeListener(EntityField.PROPERTY_ENTITY_CHANGED, e -> updateSubjectTypeCombo());
		subjectField.addPropertyChangeListener(EntityField.PROPERTY_ENTITY_CHANGED, e -> {
			final FLEFRecord subject = subjectField.getEntity();
			if(subject != null && !subject.isEmpty()){
				if(GroupHandler.isOfType(subject))
					targetField.restrictHandlerTypes(GroupHandler.class);
				else if(IndividualHandler.isOfType(subject))
					targetField.restrictHandlerTypes(IndividualHandler.class, GroupHandler.class);
			}

			updateSubjectTypeCombo();
		});
		subjectTypeCombo = new BoundComboBox<>(RelationshipReader.TAG_TYPE, RelationshipReader.TYPES);
		subjectTypeCombo.setI18NPrefix("enum.relationship.type");
		subjectRoleField = new BoundTextField(RelationshipReader.TAG_ROLE);
		subjectField.setToolTipText(I18N.t("tooltip.relationship.subject"));
		targetField.setToolTipText(I18N.t("tooltip.relationship.target"));
		subjectTypeCombo.setToolTipText(I18N.t("tooltip.relationship.subject.type"));
		subjectRoleField.setToolTipText(I18N.t("tooltip.relationship.subject.role"));
		//the relationship read in the natural direction, whatever the way it is stored
		subjectTypeCombo.addActionListener(e -> updateSentence());
		subjectRoleField.getDocument().addDocumentListener(new DocumentListener(){
			@Override
			public void insertUpdate(final DocumentEvent e){
				updateSentence();
			}

			@Override
			public void removeUpdate(final DocumentEvent e){
				updateSentence();
			}

			@Override
			public void changedUpdate(final DocumentEvent e){
				updateSentence();
			}
		});
		validFromField = DateField.createWithWrapperTag(RelationshipReader.TAG_VALID_FROM, this, I18N.t("dialog.date.valid_from"), model);
		validToField = DateField.createWithWrapperTag(RelationshipReader.TAG_VALID_TO, this, I18N.t("dialog.date.valid_to"), model);
		confidenceCombo = new BoundComboBox<>(RelationshipReader.TAG_CONFIDENCE, GUIHelper.fillCombo(ConfidenceReader.CONFIDENCES, null));
		confidenceCombo.setI18NPrefix("enum.confidence");

		// Build common panels using the builder
		components = new RecordDialogBuilder(this, model, this.record)
			.withComponent(PanelKey.CONTEXT_IMPACT_ON_TARGET, ContextImpactHandler.TYPE, I18N.t("dialog.component.context.impacts"))
			.withComponent(PanelKey.CONCLUSION_ON_RESOLVES, ConclusionHandler.TYPE, I18N.t("dialog.component.conclusions"))
			.withComponent(PanelKey.RESEARCH_QUESTION_ON_TARGET, ResearchQuestionHandler.TYPE, I18N.t("dialog.component.research.questions"))
			.withComponent(PanelKey.RESEARCH_TASK_ON_RELATED, ResearchTaskHandler.TYPE, I18N.t("dialog.component.research.tasks"))
			.withComponent(PanelKey.SOURCE, RelationshipReader.TAG_SOURCE, I18N.t("dialog.component.sources_with_citations"))
			.withComponent(PanelKey.NOTE, RelationshipReader.TAG_NOTE, null)
			.withComponent(PanelKey.PRIVACY, RelationshipReader.TAG_PRIVACY, null)
			.withComponent(PanelKey.AUDIT, RelationshipReader.TAG_AUDIT, null)
			.build();

		components.bind(subjectTypeCombo);
		components.bind(subjectRoleField);
		components.bind(confidenceCombo);


		// Set up the image carousel selection listener on the source list
		setupSourceListSelection();

		finalizeDialog(parent);
	}

	/**
	 * Starts the new relationship with a subject, a target and a type. The relationship is not saved: the user completes it, and
	 * decides whether to save it.
	 *
	 * @param subject	The subject (it must already be in the model).
	 * @param target	The target (it must already be in the model).
	 * @param type	The type to propose, or {@code null} to leave the choice to the user (it is used only if valid for the participants).
	 * @return	This dialog.
	 */
	public RelationshipRecordDialog withParticipants(final FLEFRecord subject, final FLEFRecord target, final String type){
		subjectField.setEntity(subject);
		targetField.setEntity(target);
		updateSubjectTypeCombo();

		return withType(type);
	}

	/**
	 * Starts the relationship from the evidence of an event: the sources the event cites and, if asked, its date as the date from which
	 * the relationship is valid (what the event was about may be the beginning of the relationship, as a marriage is). They are copies, put
	 * only where still empty: the event is not touched and nothing is saved until the user saves the relationship.
	 *
	 * @param event	The event that is the evidence (it may be {@code null}: nothing is done).
	 * @param copyDate	Whether the date of the event is the date from which the relationship is valid.
	 * @return	This dialog.
	 */
	public RelationshipRecordDialog withEvidenceOf(final FLEFRecord event, final boolean copyDate){
		if(event == null)
			return this;

		final FLEFRecord eventDate = FLEFRecordHelper.findChild(event, EventReader.TAG_DATE);
		if(copyDate && eventDate != null && eventDate.hasChildren() && !validFromField.hasData()){
			final FLEFRecord copy = FLEFRecord.createEmpty();
			eventDate.deepCopyTo(copy);
			final FLEFRecord validFrom = FLEFRecord.createChildWithTag(RelationshipReader.TAG_VALID_FROM);
			validFrom.addChildren(copy.getChildren());
			validFromField.setRecord(validFrom);
		}

		final EntityListPanel sources = (EntityListPanel)components.getPanel(PanelKey.SOURCE);
		if(sources != null && sources.isEmpty())
			for(final FLEFRecord citation : FLEFRecordHelper.findChildren(event, EventReader.TAG_SOURCE)){
				final FLEFRecord copy = FLEFRecord.createEmpty();
				citation.deepCopyTo(copy);
				sources.addItemDirectly(copy);
			}

		return this;
	}

	/**
	 * Proposes a type for the relationship in the editor. The relationship is not changed: the user decides whether to save it.
	 *
	 * @param type	The type to propose (it is used only if valid for the participants, otherwise the choice is left to the user).
	 * @return	This dialog.
	 */
	public RelationshipRecordDialog withType(final String type){
		if(type != null
				&& List.of(RelationshipReader.getValidTypes(subjectField.getEntity(), targetField.getEntity())).contains(type))
			subjectTypeCombo.setSelectedItem(type);

		return this;
	}

	private void updateSubjectTypeCombo(){
		final FLEFRecord subject = subjectField.getEntity();
		final FLEFRecord target = targetField.getEntity();
		final String[] validTypes = RelationshipReader.getValidTypes(subject, target);
		subjectTypeCombo.updateItems(List.of(validTypes));
		//the type is shown only once subject and target are chosen (it depends on them)
		GUIHelper.setComponentVisible(subjectTypeCombo, validTypes.length > 0);

		updateSentence();
	}

	private void updateSentence(){
		final FLEFRecord subject = subjectField.getEntity();
		final FLEFRecord target = targetField.getEntity();
		final String type = (subjectTypeCombo.isValued()? subjectTypeCombo.getText(): null);
		if(type == null || subject == null || subject.isEmpty() || target == null || target.isEmpty()){
			sentenceLabel.setText(null);
			return;
		}

		sentenceLabel.setText(RelationshipSentence.of(type, displayText(subject), displayText(target), subjectRoleField.getText()));
	}

	private String displayText(final FLEFRecord entity){
		return HandlerRegistry.getHandler(entity.getTag())
			.getDisplayText(entity, model);
	}


	@Override
	protected JPanel createPropertiesPanel(){
		// subject
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.relationship.subject"), subjectField);

		// (subject) type
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.relationship.subject.type"), subjectTypeCombo);

		// (subject) role
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.relationship.subject.role"), subjectRoleField);

		// target
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.relationship.target"), targetField);

		// the relationship as a sentence
		sentenceLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
		GUIHelper.addComponent(propertiesPanel, sentenceLabel);

		// validity range:
		final JPanel validityPanel = GUIHelper.createLabelFieldPanel(5, "[]5[]");
		validityPanel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.validity.range")));
		// valid from
		GUIHelper.addLabeledComponent(validityPanel, I18N.l("dialog.valid_from"), validFromField);
		// valid to
		GUIHelper.addLabeledComponent(validityPanel, I18N.l("dialog.valid_to"), validToField);
		GUIHelper.addComponent(propertiesPanel, validityPanel);

		// confidence
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.relationship.confidence"), confidenceCombo);

		return propertiesPanel;
	}

	@Override
	protected JPanel createContextPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]");

		final JPanel contextPanel = components.getPanel(PanelKey.CONTEXT_IMPACT_ON_TARGET);
		GUIHelper.addComponent(panel, contextPanel);

		return panel;
	}

	@Override
	protected JPanel createResearchPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]10[]10[]");

		// conclusion
		final JPanel conclusionPanel = components.getPanel(PanelKey.CONCLUSION_ON_RESOLVES);
		GUIHelper.addComponent(panel, conclusionPanel);

		// research question
		final JPanel researchQuestionPanel = components.getPanel(PanelKey.RESEARCH_QUESTION_ON_TARGET);
		GUIHelper.addComponent(panel, researchQuestionPanel);

		// research tasks that name this record
		GUIHelper.addComponent(panel, components.getPanel(PanelKey.RESEARCH_TASK_ON_RELATED));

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

		final JPanel notePanel = components.getPanel(PanelKey.NOTE);
		GUIHelper.addComponent(panel, notePanel);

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
	public BaseRecordDialog withParentEntity(final FLEFRecord parent){
		MessageDialogs.show(this,
			I18N.tf("error.cannot_set_parent.message", RelationshipHandler.getInstance().getLabel()),
			I18N.t("error.title"), JOptionPane.ERROR_MESSAGE);

		return this;
	}

	public RelationshipRecordDialog withSubject(final FLEFRecord subject){
		super.withParentEntity(subject);

		if(parentEntity != null && !parentEntity.isEmpty()){
			subjectField.setEntity(FLEFRecord.createMainRecord(parentEntity.getText(), parentEntity.getPath()));

			final boolean showAll = (parentEntity == null || parentEntity.isEmpty());
			GUIHelper.setComponentEnabled(subjectField, showAll);
			GUIHelper.setComponentEnabled(targetField, true);
		}

		return this;
	}

	public RelationshipRecordDialog withTarget(final FLEFRecord target){
		super.withParentEntity(target);

		if(parentEntity != null && !parentEntity.isEmpty()){
			targetField.setEntity(FLEFRecord.createMainRecord(parentEntity.getText(), parentEntity.getPath()));

			final boolean showAll = (parentEntity == null || parentEntity.isEmpty());
			GUIHelper.setComponentEnabled(subjectField, true);
			GUIHelper.setComponentEnabled(targetField, showAll);
		}

		return this;
	}


	@Override
	protected void loadData(){
		subjectField.load(record);
		targetField.load(record);

		components.load(record);

		validFromField.load(record);
		validToField.load(record);

		updateSubjectTypeCombo();
		updateSentence();


		// Initially, update carousel based on the first selected source (if any)
		updateCarouselFromSelectedSource();
	}

	@Override
	protected boolean validData(){
		if(!subjectField.hasData()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.relationship.subject")),
				tabbedPane, propertiesPanel, subjectField);

			return false;
		}

		if(!targetField.hasData()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.relationship.target")),
				tabbedPane, propertiesPanel, targetField);

			return false;
		}

		if(subjectField.equals(targetField)){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required_not_same", I18N.t("dialog.relationship.subject"), I18N.t("dialog.relationship.target")),
				tabbedPane, propertiesPanel, subjectField);

			return false;
		}

		if(subjectTypeCombo.isEnabled() && !subjectTypeCombo.isValued()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.relationship.subject.type")),
				tabbedPane, propertiesPanel, subjectTypeCombo);

			return false;
		}

		//two biological parents of the same child must be of different sexes (subject = child, target = parent)
		final FLEFRecord child = subjectField.getEntity();
		final FLEFRecord parent = targetField.getEntity();
		if(IndividualHandler.isOfType(child)
			&& IndividualHandler.isOfType(parent)){
			final CoParentSex.Clash clash = CoParentSex.findClashingParent(child.getId(), parent.getId(), subjectTypeCombo.getText(),
				record.getId(), model);
			if(!ParentSexGuard.confirm(this, clash, parent.getId(), model)){
				tabbedPane.setSelectedComponent(propertiesPanel);
				subjectTypeCombo.requestFocusInWindow();

				return false;
			}
		}

		return true;
	}

	@Override
	protected void saveData(){
		subjectField.saveReferences(record);
		targetField.saveReferences(record);

		components.save(record);

		validFromField.save(record);
		validToField.save(record);
	}


	static void main(final String[] args) throws IOException{
		GUIHelper.launch(RelationshipRecordDialog::createEdit, "/tests/test.flef", "RL1");
	}


	@Override
	public void link(final LinkRole role, final FLEFRecord record){
		if(role == LinkRole.SUBJECT)
			withSubject(record);
		else if(role == LinkRole.TARGET)
			withTarget(record);
	}

}

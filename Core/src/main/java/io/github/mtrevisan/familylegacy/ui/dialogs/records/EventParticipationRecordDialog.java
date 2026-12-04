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
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.api.LinkRole;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.components.fields.EntityField;
import io.github.mtrevisan.familylegacy.ui.dialogs.BaseRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.PanelKey;
import io.github.mtrevisan.familylegacy.ui.dialogs.RecordDialogBuilder;
import io.github.mtrevisan.familylegacy.ui.handlers.ConclusionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ContextImpactHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.EventHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.EventParticipationHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.GroupHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.PlaceHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RecordTypeHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchQuestionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchTaskHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JPanel;
import java.awt.Window;
import java.io.IOException;
import java.util.List;
import java.util.Locale;


/**
 * Dialog for editing an {@code EVENT_PARTICIPATION_RECORD} according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * record EventParticipationRecord {
 *   participant: EventParticipant
 *   event: Xref&lt;EventRecord&gt;
 *   role?: enum {
 *     principal, sponsor, power_of_attorney, prisoner, witness, officiant, informant, executor, grantor, grantee,
 *     landlord, tenant, soldier, commander, victim, survivor, accused, judge, property
 *   } | Text
 *   source*: SourceCitation
 *   note*: Xref&lt;NoteRecord&gt;
 *   confidence?: Confidence   // confidence that this participation was true
 *   privacy?: PrivacyStructure
 *   audit: AuditStructure
 * }
 *
 * EventParticipant = oneof {
 *   individual: Xref&lt;IndividualRecord&gt;
 *   group: Xref&lt;GroupRecord&gt;
 *   place: Xref&lt;PlaceRecord&gt;
 * }
 * </pre>
 * <p>
 * Tabs:
 * Tab 1 (Properties): event, participant, role, confidence
 * Tab 5 (Context): ContextImpactRecord (target[event_participation] = this participation)
 * Tab 6 (Research): ConclusionRecord (resolves = this participation), ResearchQuestionRecord (target[event_participation] = this participation)
 * Tab 7 (Sources): source
 * Tab 8 (Notes): note
 * Tab 9 (Privacy): privacy
 * Tab 10 (Audit): audit
 */
public class EventParticipationRecordDialog extends BaseRecordDialog{

	private final JPanel propertiesPanel;

	private final EntityField participantField;
	private final EntityField eventField;
	private final BoundComboBox<String> roleCombo;
	private final BoundComboBox<String> confidenceCombo;


	public static EventParticipationRecordDialog createNew(final Window parent, final FLEFModel model){
		return createNew(parent, model, EventParticipationRecordDialog::new);
	}

	public static EventParticipationRecordDialog createEdit(final Window parent, final FLEFModel model,
			final FLEFRecord record){
		return createEdit(parent, model, record, EventParticipationRecordDialog::new);
	}


	private EventParticipationRecordDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		super(parent, model, record, EventParticipationHandler.getInstance());

		propertiesPanel = GUIHelper.createLabelFieldPanel(10, "[]5[]");

		participantField = EntityField.createForRecordFromOneofReference(EventParticipationReader.TAG_PARTICIPANT, this, model)
			.withHandlerTypes(IndividualHandler.class, GroupHandler.class, PlaceHandler.class);
		participantField.addPropertyChangeListener(EntityField.PROPERTY_ENTITY_CHANGED, e -> updateRoleCombo());
		eventField = EntityField.createForRecordFromReference(EventParticipationReader.TAG_EVENT, this, model, EventHandler.class);
		roleCombo = new BoundComboBox<>(EventParticipationReader.TAG_ROLE, GUIHelper.fillCombo(EventParticipationReader.ROLES, null));
		roleCombo.setI18NPrefix("enum.event_participation.role");
		roleCombo.setEditable(true);
		confidenceCombo = new BoundComboBox<>(EventParticipationReader.TAG_CONFIDENCE, GUIHelper.fillCombo(ConfidenceReader.CONFIDENCES, null));
		confidenceCombo.setI18NPrefix("enum.confidence");
		confidenceCombo.setToolTipText(I18N.t("tooltip.event_participation.confidence"));

		// Build common panels using the builder
		components = new RecordDialogBuilder(this, model, this.record)
			.withComponent(PanelKey.CONTEXT_IMPACT_ON_TARGET, ContextImpactHandler.TYPE, I18N.t("dialog.component.context.impacts"))
			.withComponent(PanelKey.CONCLUSION_ON_RESOLVES, ConclusionHandler.TYPE, I18N.t("dialog.component.conclusions"))
			.withComponent(PanelKey.RESEARCH_QUESTION_ON_TARGET, ResearchQuestionHandler.TYPE, I18N.t("dialog.component.research.questions"))
			.withComponent(PanelKey.RESEARCH_TASK_ON_RELATED, ResearchTaskHandler.TYPE, I18N.t("dialog.component.research.tasks"))
			.withComponent(PanelKey.SOURCE, EventParticipationReader.TAG_SOURCE, I18N.t("dialog.component.sources_with_citations"))
			.withComponent(PanelKey.NOTE, EventParticipationReader.TAG_NOTE, null)
			.withComponent(PanelKey.PRIVACY, EventParticipationReader.TAG_PRIVACY, null)
			.withComponent(PanelKey.AUDIT, EventParticipationReader.TAG_AUDIT, null)
			.build();

		components.bind(roleCombo);
		components.bind(confidenceCombo);


		// Set up the image carousel selection listener on the source list
		setupSourceListSelection();

		finalizeDialog(parent);
	}

	private void updateRoleCombo(){
		final FLEFRecord participant = participantField.getEntity();
		final String[] validRoles = EventParticipationReader.getValidRoles(participant);
		roleCombo.updateItems(List.of(validRoles));
		//the role is shown only once the participant is chosen (it depends on it)
		GUIHelper.setComponentVisible(roleCombo, validRoles.length > 0);
	}


	@Override
	protected JPanel createPropertiesPanel(){
		// participant
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.event_participation.participant"), participantField);

		// event
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.event_participation.event"), eventField);

		// role
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.event_participation.role"), roleCombo);

		// confidence
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.event_participation.confidence"), confidenceCombo);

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


	public EventParticipationRecordDialog withEvent(final FLEFRecord event){
		if(!confirmRecordExistsForType(event.getId(), EventHandler.getInstance().getLabel()))
			return this;

		return applyEvent(event);
	}

	private EventParticipationRecordDialog applyEvent(final FLEFRecord event){
		final String eventId = event.getId();
		GUIHelper.setComponentEnabled(participantField, true);

		eventField.setEntity(FLEFRecord.createMainRecord(eventId, HandlerRegistry.getHandlerType(EventHandler.class)));
		GUIHelper.setComponentEnabled(eventField, false);

		return this;
	}

	public EventParticipationRecordDialog withParticipant(final FLEFRecord participant){
		final RecordTypeHandler<?> participantHandler = HandlerRegistry.getHandler(participant.getTag());
		if(!confirmRecordExistsForType(participant.getId(), participantHandler.getLabel()))
			return this;

		return applyParticipant(participant);
	}

	private EventParticipationRecordDialog applyParticipant(final FLEFRecord participant){
		final String participantId = participant.getId();
		final RecordTypeHandler<?> participantHandler = HandlerRegistry.getHandler(participant.getTag());
		GUIHelper.setComponentEnabled(eventField, true);

		participantField.setEntity(FLEFRecord.createMainRecord(participantId, participantHandler.getType()));
		GUIHelper.setComponentEnabled(participantField, false);

		return this;
	}


	@Override
	protected void loadData(){
		participantField.load(record);
		eventField.load(record);

		components.load(record);

		updateRoleCombo();


		// Initially, update carousel based on the first selected source (if any)
		updateCarouselFromSelectedSource();
	}

	@Override
	protected boolean validData(){
		if(!participantField.hasData()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.event_participation.participant")),
				tabbedPane, propertiesPanel, participantField);

			return false;
		}

		if(!eventField.hasData()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.event_participation.event")),
				tabbedPane, propertiesPanel, eventField);

			return false;
		}

		//a place participant MUST have the role `property` (or a custom role); individuals and groups MUST NOT use `property`
		final boolean placeParticipant = PlaceHandler.isOfType(participantField.getEntity());
		final String role = StringUtils.trimToNull(roleCombo.getText());
		if(placeParticipant && role == null){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required_when_is", I18N.t("dialog.event_participation.role"),
					I18N.t("dialog.event_participation.participant"), PlaceHandler.getInstance().getLabel()),
				tabbedPane, propertiesPanel, roleCombo);

			return false;
		}
		final boolean propertyRole = EventParticipationReader.ENUM_ROLE_PROPERTY.equalsIgnoreCase(role);
		if(role != null && propertyRole != placeParticipant && (propertyRole || List.of(EventParticipationReader.ROLES).contains(role.toLowerCase(Locale.ROOT)))){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.t("validation.event_participation.property_role"),
				tabbedPane, propertiesPanel, roleCombo);

			return false;
		}

		return true;
	}

	@Override
	protected void saveData(){
		participantField.saveReferences(record);
		eventField.saveReferences(record);

		components.save(record);
	}


	static void main(final String[] args) throws IOException{
		GUIHelper.launch(EventParticipationRecordDialog::createEdit, "/tests/test.flef", "EP1");
	}


	@Override
	public void link(final LinkRole role, final FLEFRecord record){
		//the participant (or the event) may be a new one, that is not in the model yet
		if(role == LinkRole.PARTICIPANT)
			applyParticipant(record);
		else if(role == LinkRole.EVENT)
			applyEvent(record);
	}

}

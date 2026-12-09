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
package io.github.mtrevisan.familylegacy.ui.dialogs;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.ConclusionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ContextImpactReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentityHypothesisReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchActivityReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchQuestionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchTaskReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.bindings.BindingManager;
import io.github.mtrevisan.familylegacy.ui.bindings.PathBound;
import io.github.mtrevisan.familylegacy.ui.components.AuditPanel;
import io.github.mtrevisan.familylegacy.ui.components.EvidenceQualifiersPanel;
import io.github.mtrevisan.familylegacy.ui.components.PrivacyPanel;
import io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel;
import io.github.mtrevisan.familylegacy.ui.features.FeatureVisibilityService;

import javax.swing.JPanel;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;


/**
 * Centralized container for all common UI panels used in record dialogs.
 * Handles loading and saving of data for all panels.
 */
public final class RecordDialogComponents{

	private final BindingManager bindingManager = new BindingManager();
	private final Map<PanelKey, JPanel> panels = new EnumMap<>(PanelKey.class);


	RecordDialogComponents(final RecordDialogBuilder builder){
		final BaseRecordDialog owner = builder.owner;
		final FLEFModel model = builder.model;
		final FLEFRecord record = builder.record;

		// Initialize each panel using builder configuration or key self-creation
		for(final Map.Entry<PanelKey, RecordDialogBuilder.EntityReferenceConfig> entry : builder.configs.entrySet()){
			final PanelKey key = entry.getKey();
			final RecordDialogBuilder.EntityReferenceConfig cfg = entry.getValue();

			// Delegates panel instantiation to the factory mapped to the key or builder custom factory
			final JPanel panel = cfg.factory() != null
				? cfg.factory().createPanel(owner, cfg, model, record)
				: key.createPanel(owner, cfg, model, record);

			//a panel of a higher level than the one of the user is not shown (the layouts hide an invisible component, gaps included): it is
			//built and loaded all the same, so that saving the record never loses what it holds
			if(panel != null && !BaseRecordDialog.isOfferedAt(owner.handler.getType(), key.minimumLevel(), FeatureVisibilityService.shared()))
				panel.setVisible(false);
			panels.put(key, panel);
		}
	}

	public JPanel getPanel(final PanelKey key){
		return panels.get(key);
	}

	/**
	 * Registers a bound component.
	 *
	 * @param component the component to register.
	 */
	public void bind(final PathBound component){
		bindingManager.bind(component);
	}

	/**
	 * Loads data from the given record into all panels.
	 */
	public void load(final FLEFRecord record){
		if(!record.hasChildren()){
			//a new record has nothing to load, but the lists of its attributes must know whose they are: the editor of what they add needs it
			loadReferenceIfPresent(PanelKey.INDIVIDUAL_ATTRIBUTE, elp -> elp.withParentEntity(record).withConclusions().loadReference(record.getId()));
			loadReferenceIfPresent(PanelKey.GROUP_ATTRIBUTE, elp -> elp.withParentEntity(record).withConclusions().loadReference(record.getId()));

			return;
		}

		bindingManager.load(record);

		/*
		2. Nei pannelli di dettaglio o nelle liste (Gestione delle alternative)
		Quando l'utente apre il dettaglio di un individuo, di un evento o di una relazione, puoi implementare un approccio
		trasparente sfruttando proprio la tua intuizione sul grigetto/stile attenuato:
		- Il valore/record scelto (preferred): Viene mostrato normalmente, magari arricchito da un’icona o un badge
			discreto (es. un'etichetta "Concluso: Proven" o "Concluso: Supported").
		- Le alternative in conflitto (resolves esclusi dal preferred) o disprovate (disproven):
			- In grigetto / Dimmed: Puoi renderizzarle con un colore attenuato (grigio) o un font sbiadito nelle liste
				storiche o nei pannelli delle fonti.
			- Barrate (Strikethrough): Se il proof_status della conclusione è disproven (provato falso), un testo barrato o
				un'etichetta esplicita "Smentito / Disproven" è perfetto per indicare visivamente che quella pista è stata
				scartata dall'analisi.
		3. Mostrare il "Perché" (Narrative e Proof Status)
		Un valore aggiunto enorme per un software genealogico basato su FLEF è rendere cliccabile o ispezionabile il
		ConclusionRecord:
			- Se l'utente clicca su un'informazione derivata da una conclusione, un tooltip o un piccolo pannello laterale
				dovrebbe mostrare il campo narrative del ConclusionRecord (la spiegazione logica del ricercatore) e le
				source a supporto della conclusione stessa.

		resta fuori: event, individual, group, cultural_norm, historic_event
		 */
		loadReferenceIfPresent(PanelKey.INDIVIDUAL_ATTRIBUTE, elp -> elp.withConclusions().loadReference(record.getId()));
		loadReferenceIfPresent(PanelKey.GROUP_ATTRIBUTE, elp -> elp.withConclusions().loadReference(record.getId()));

		loadReferenceIfPresent(PanelKey.RELATIONSHIP_ON_SUBJECT, elp -> elp.withConclusions().loadReferenceWithType(record.getId(), RelationshipReader.TAG_SUBJECT));
		loadReferenceIfPresent(PanelKey.RELATIONSHIP_ON_OBJECT, elp -> elp.withConclusions().loadReferenceWithType(record.getId(), RelationshipReader.TAG_TARGET));

		loadReferenceIfPresent(PanelKey.PLACE_RELATIONSHIP_ON_SUBJECT, elp -> elp.withConclusions().loadReferenceWithType(record.getId(), PlaceRelationshipReader.TAG_SUBJECT));
		loadReferenceIfPresent(PanelKey.PLACE_RELATIONSHIP_ON_OBJECT, elp -> elp.withConclusions().loadReferenceWithType(record.getId(), PlaceRelationshipReader.TAG_TARGET));

		loadReferenceIfPresent(PanelKey.EVENT_PARTICIPATION_ON_PARTICIPANT, elp -> elp.withConclusions().loadReferenceWithType(record.getId(), EventParticipationReader.TAG_PARTICIPANT));
		loadReferenceIfPresent(PanelKey.EVENT_PARTICIPATION_ON_EVENT, elp -> elp.withConclusions().withParentEntity(record).loadCitationsWithType(record.getId(), EventParticipationReader.TAG_EVENT));

		loadReferenceIfPresent(PanelKey.CONTEXT_IMPACT_ON_TARGET, elp -> elp.loadReferenceWithType(record.getId(), ContextImpactReader.TAG_TARGET));
		loadReferenceIfPresent(PanelKey.CONTEXT_IMPACT_ON_CONTEXT, elp -> elp.loadReferenceWithType(record.getId(), ContextImpactReader.TAG_CONTEXT));

		loadReferenceIfPresent(PanelKey.CONCLUSION_ON_RESOLVES, elp -> elp.loadReferenceWithType(record.getId(), ConclusionReader.TAG_RESOLVES));
		loadReferenceIfPresent(PanelKey.CONCLUSION_ON_RESEARCH, elp -> elp.withParentEntity(record).loadCitationsWithType(record.getId(), ConclusionReader.TAG_RESEARCH));
		loadReferenceIfPresent(PanelKey.IDENTITY_HYPOTHESIS_ON_IDENTITY, elp -> elp.withConclusions().loadReferenceWithType(record.getId(), IdentityHypothesisReader.TAG_IDENTITY));
		loadReferenceIfPresent(PanelKey.RESEARCH_QUESTION_ON_TARGET, elp -> elp.loadReferenceWithType(record.getId(), ResearchQuestionReader.TAG_TARGET));
		loadReferenceIfPresent(PanelKey.RESEARCH_TASK_ON_RELATED, elp -> elp.loadReferenceWithType(record.getId(), ResearchTaskReader.TAG_RELATED));
		loadReferenceIfPresent(PanelKey.RESEARCH_ACTIVITY_ON_QUESTION, elp -> elp.withParentEntity(record).loadCitationsWithType3(record.getId(), ResearchActivityReader.TAG_QUESTION));
		loadReferenceIfPresent(PanelKey.RESEARCH_ACTIVITY_ON_SOURCE, elp -> elp.withParentEntity(record).loadCitationsWithType2(record.getId(), ResearchActivityReader.TAG_SOURCE));

		loadReferenceIfPresent(PanelKey.PLACE, elp -> elp.withConclusions().load(record));
		loadReferenceIfPresent(PanelKey.REPOSITORY, elp -> elp.load(record));
		loadReferenceIfPresent(PanelKey.SOURCE, elp -> elp.withConclusions().load(record));
		loadReferenceIfPresent(PanelKey.SOURCE_FOR_CAUSE, elp -> elp.withConclusions().load(record));
		loadReferenceIfPresent(PanelKey.SOURCE_FOR_LOCATION, elp -> elp.withConclusions().load(record));
		loadReferenceIfPresent(PanelKey.EXTRACT_ON_SOURCE, elp -> elp.withParentEntity(record).loadReferencesByValue(record.getId(), ExtractReader.TAG_SOURCE));
		loadReferenceIfPresent(PanelKey.SOURCE_ON_REPOSITORY, elp -> elp.withConclusions().withParentEntity(record).loadCitationsWithType2(record.getId(), SourceReader.TAG_REPOSITORY));
		loadReferenceIfPresent(PanelKey.SOURCE_ON_DOCUMENT, elp -> elp.withConclusions().withParentEntity(record).loadCitationsWithType3(record.getId(), SourceReader.TAG_MEDIA));

		loadReferenceIfPresent(PanelKey.DOCUMENT, elp -> elp.load(record));
		loadReferenceIfPresent(PanelKey.RESEARCH_QUESTION, elp -> elp.load(record));
		loadReferenceIfPresent(PanelKey.RESEARCH_TASK_ON_QUESTION, elp -> elp.withParentEntity(record).loadCitationsWithType(record.getId(), ResearchTaskReader.TAG_QUESTION));
		loadReferenceIfPresent(PanelKey.NOTE, elp -> elp.load(record));
		loadReferenceIfPresent(PanelKey.STORY, elp -> elp.load(record));
		loadReferenceIfPresent(PanelKey.NOTE_EXCEPT_STORIES, elp -> elp.load(record));
		loadReferenceIfPresent(PanelKey.TASK, elp -> elp.load(record));

		final EvidenceQualifiersPanel evidence = ((EvidenceQualifiersPanel)getPanel(PanelKey.EVIDENCE));
		if(evidence != null)
			evidence.load(record);

		final PrivacyPanel privacy = ((PrivacyPanel)getPanel(PanelKey.PRIVACY));
		if(privacy != null)
			privacy.load(record);

		final AuditPanel audit = ((AuditPanel)getPanel(PanelKey.AUDIT));
		if(audit != null)
			audit.load(record);
	}

	private void loadReferenceIfPresent(final PanelKey key, final Consumer<EntityListPanel> consumer){
		final JPanel panel = getPanel(key);
		if(panel instanceof EntityListPanel elp)
			consumer.accept(elp);
	}

	/**
	 * Hands a note whose kind changed to the list that shows its new kind.
	 *
	 * @param note	the note
	 */
	public void adoptNote(final FLEFRecord note){
		for(final JPanel panel : panels.values())
			if(panel instanceof EntityListPanel elp && elp.adopt(note))
				return;
	}

	/**
	 * @return	Whether the panels that check what they hold (the privacy one) are valid; the first invalid one tells the user.
	 */
	public boolean validPanels(){
		for(final JPanel panel : panels.values())
			if(panel instanceof PrivacyPanel pp && !pp.validateData())
				return false;

		return true;
	}

	/**
	 * Saves data from all panels into the given record.
	 */
	public void save(final FLEFRecord record){
		bindingManager.save(record);

		for(final JPanel panel : panels.values()){
			if(panel instanceof EntityListPanel elp)
				elp.save(record);
			else if(panel instanceof EvidenceQualifiersPanel eqp)
				eqp.save(record);
			else if(panel instanceof PrivacyPanel pp)
				pp.save(record);
			else if(panel instanceof AuditPanel ap)
				ap.save(record);
		}
	}

}

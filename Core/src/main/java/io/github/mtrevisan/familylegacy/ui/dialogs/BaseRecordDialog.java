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

import io.github.mtrevisan.familylegacy.dossier.EditorTab;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordChangeSummary;
import io.github.mtrevisan.familylegacy.io.model.RecordTags;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextField;
import io.github.mtrevisan.familylegacy.ui.components.ImageCarouselPanel;
import io.github.mtrevisan.familylegacy.ui.components.TagsPanel;
import io.github.mtrevisan.familylegacy.ui.components.lists.AbstractListPanel;
import io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel;
import io.github.mtrevisan.familylegacy.ui.components.media.MediaViewerDialog;
import io.github.mtrevisan.familylegacy.ui.features.ContextualSuggestions;
import io.github.mtrevisan.familylegacy.ui.features.FeatureVisibilityService;
import io.github.mtrevisan.familylegacy.ui.features.Suggestion;
import io.github.mtrevisan.familylegacy.ui.handlers.ConclusionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ContextImpactHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.CulturalNormHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HistoricEventHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.IdentityHypothesisHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RecordTypeHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchActivityHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchQuestionHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.ResearchTaskHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.SourceHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;
import io.github.mtrevisan.familylegacy.ui.helpers.WindowSizing;
import io.github.mtrevisan.familylegacy.ui.undo.ChangedMarkIcon;
import io.github.mtrevisan.familylegacy.ui.undo.ComboBoxUndoSelectionListener;
import io.github.mtrevisan.familylegacy.ui.undo.EditableComboAdapter;
import io.github.mtrevisan.familylegacy.ui.undo.UndoController;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.Icon;
import javax.swing.InputMap;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.ListSelectionListener;
import javax.swing.text.JTextComponent;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


/**
 * Abstract base class for all record editing dialogs.
 * Provides common functionality and utility methods.
 */
public abstract class BaseRecordDialog extends JDialog implements RecordDialog{

	private static final int DIALOG_MARGIN = GUIHelper.DIALOG_MARGIN;

	static final String PANEL_PROPERTY_NAME = "name";
	/** The records that belong to the research workflow and to the historical context: their editors show every tab at every level. */
	private static final Set<String> ADVANCED_RECORD_TYPES = Set.of(ConclusionHandler.TYPE, IdentityHypothesisHandler.TYPE,
		ResearchQuestionHandler.TYPE, ResearchActivityHandler.TYPE, ResearchTaskHandler.TYPE, CulturalNormHandler.TYPE,
		HistoricEventHandler.TYPE, ContextImpactHandler.TYPE);

	public static final String TAB_NAME_PROPERTIES = EditorTab.PROPERTIES;
	public static final String TAB_NAME_CAUSE = EditorTab.CAUSE;
	public static final String TAB_NAME_LOCATION = EditorTab.LOCATION;
	public static final String TAB_NAME_ATTRIBUTES = EditorTab.ATTRIBUTES;
	public static final String TAB_NAME_RELATIONSHIPS = EditorTab.RELATIONSHIPS;
	public static final String TAB_NAME_PARTICIPATIONS = EditorTab.PARTICIPATIONS;
	public static final String TAB_NAME_CONTEXT = EditorTab.CONTEXT;
	public static final String TAB_NAME_RESEARCH = EditorTab.RESEARCH;
	public static final String TAB_NAME_FINDINGS = EditorTab.FINDINGS;
	public static final String TAB_NAME_REFERENCES = EditorTab.REFERENCES;
	public static final String TAB_NAME_SOURCES = EditorTab.SOURCES;
	public static final String TAB_NAME_NOTES = EditorTab.NOTES;
	public static final String TAB_NAME_TAGS = EditorTab.TAGS;
	public static final String TAB_NAME_PRIVACY = EditorTab.PRIVACY;
	public static final String TAB_NAME_AUDIT = EditorTab.AUDIT;
	public static final String TAB_NAME_SUBMITTER = EditorTab.SUBMITTER;

	private static final String ACTION_GLOBAL_UNDO = "globalUndo";
	private static final String ACTION_GLOBAL_REDO = "globalRedo";


	protected final RecordTypeHandler<?> handler;
	protected final FLEFModel model;
	protected final FLEFRecord record;
	protected final boolean isNew;
	protected boolean isSaved;
	/** The record as it was when the dialog was opened (only for an existing record), to restore it if the dialog is not saved. */
	private final FLEFRecord originalState;

	/**
	 * What to do to undo what the dialogs below this one saved into the model by themselves (a record created, or the previous
	 * version of one edited): done if this dialog is not saved, passed to the dialog that opened this one if it is.
	 */
	private final List<Runnable> nestedUndo = new ArrayList<>();

	private final UndoController undoController = new UndoController();
	private TabChangeTracker tabChanges;
	/** Looks at the tabs now and then: any component can be changed, in ways that tell nothing to the editor. */
	private Timer changedTabsTimer;
	/** Set by the user's input (keys, mouse): the timer looks at the tabs only if something could have changed since the last look. */
	private boolean tabsMaybeChanged;
	private AWTEventListener inputListener;
	/** The list of the sources and what listens to its selection, to take it off when the dialog goes away. */
	private JList<?> sourceSelectionList;
	private ListSelectionListener sourceSelectionListener;

	protected BoundTextField parentEntity;

	protected RecordDialogComponents components;

	protected final JTabbedPane tabbedPane = new JTabbedPane();

	protected final ImageCarouselPanel imageCarouselPanel = new ImageCarouselPanel();
	/** The quiet strip where the advanced concepts that could help with the record are suggested (only in the editors with tabs). */
	private SuggestionStrip suggestionStrip;
	/** The free tags of the record (only for the kinds of record that can be tagged, see {@link RecordTags#isTaggable}). */
	private TagsPanel tagsPanel;


	protected BaseRecordDialog(final Window parent, final FLEFModel model, final FLEFRecord record,
			final RecordTypeHandler<?> handler){
		super(parent, ModalityType.APPLICATION_MODAL);

		this.handler = handler;
		this.model = model;
		this.record = (record != null? record: createNewRecord());
		this.isNew = (record == null);
		//the nested dialogs edit the records (and their children) in place: what the user did is undone if this dialog is cancelled
		this.originalState = (record != null? copyOf(record): null);

		setTitle(buildTitle(this.handler, (record == null)));

		imageCarouselPanel.setOpenListener(this::openMediaViewer);
	}

	/** Opens the image of a thumbnail of the carousel at full size, with the regions of its media (nothing if no media has that URI). */
	private void openMediaViewer(final String uri){
		for(final FLEFRecord media : model.getRecordsByType(MediaReader.TYPE))
			if(uri.equals(MediaReader.extractUri(media))){
				MediaViewerDialog.open(this, model, media);

				return;
			}
	}


	protected void finalizeDialog(final Window parent){
		initComponents();
		installUsageTooltip();

		loadData();

		// Clear any edits generated during loadData() before binding listeners
		undoController.discardAllEdits();
		tabChanges = new TabChangeTracker(tabbedPane);
		tabChanges.capture();
		refreshChangedTabs();
		undoController.setChangeListener(this::refreshChangedTabs);
		//(an idle editor costs nothing: with big lists, comparing every tab four times a second is not free)
		inputListener = event -> tabsMaybeChanged = true;
		Toolkit.getDefaultToolkit()
			.addAWTEventListener(inputListener, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
		changedTabsTimer = new Timer(250, e -> {
			if(tabsMaybeChanged){
				tabsMaybeChanged = false;
				refreshChangedTabs();
			}
		});
		changedTabsTimer.start();
		registerUndoSupportRecursively(getContentPane());

		setupKeyboardShortcuts();

		pack();

		revalidate();
		repaint();

		setLocationRelativeTo(parent);

		//what the callers fill in before showing the editor (a draft, the participants of a relationship) is not a change of the user:
		//the changes are counted from the moment the editor is shown
		addComponentListener(new ComponentAdapter(){
			@Override
			public void componentShown(final ComponentEvent e){
				SwingUtilities.invokeLater(() -> {
					undoController.discardAllEdits();
					tabChanges.capture();
					refreshChangedTabs();
				});
			}
		});

		installSuggestions();
	}

	/**
	 * Asks, away from the event dispatch thread, which advanced concepts could help with the record, and shows them in the strip of the
	 * editor when they are known. Nothing is asked for a new record (the assistant knows only what is saved), and nothing is shown if
	 * there is nothing to suggest: the editor is not interrupted.
	 */
	private void installSuggestions(){
		if(suggestionStrip == null || isNew || record.getId() == null)
			return;

		ContextualSuggestions.find()
			.ifPresent(provider -> provider.suggest(this, model, record.getId(), this::showSuggestions));
	}

	private void showSuggestions(final List<Suggestion> suggestions){
		//the user may have closed the editor meanwhile
		if(!isDisplayable())
			return;

		suggestionStrip.show(suggestions);
		//the editor grows by what the strip needs, instead of the strip taking room from the fields
		setSize(getWidth(), getHeight() + suggestionStrip.getPreferredSize().height);
		//...but never beyond the screen
		WindowSizing.fit(this);
		validate();
	}

	/** Explains, on the first tab, when the record is to be used (if the translations define it). */
	private void installUsageTooltip(){
		final String html = GUIHelper.usageTooltip(handler.getType());
		if(html == null)
			return;

		if(tabbedPane.getTabCount() > 0)
			tabbedPane.setToolTipTextAt(0, html);
		else if(getContentPane() instanceof JComponent content)
			content.setToolTipText(html);
	}

	protected void initComponents(){
		final JPanel propertiesPanel = createPropertiesPanel();
		final JPanel causePanel = createCausePanel();
		final JPanel mapPanel = createLocationPanel();
		final JPanel attributesPanel = createAttributesPanel();
		final JPanel relationshipsPanel = createRelationshipsPanel();
		final JPanel participationsPanel = createParticipationsPanel();
		//the tabs of the research workflow and of the historical context are offered from the standard and advanced levels (the panels are
		//built all the same: only the tab is not shown), except in the editors of those very records
		final JPanel contextPanel = visibleAt(handler.getType(), UxLevel.ADVANCED, createContextPanel(), FeatureVisibilityService.shared());
		final JPanel researchPanel = visibleAt(handler.getType(), UxLevel.STANDARD, createResearchPanel(), FeatureVisibilityService.shared());
		final JPanel findingsPanel = createFindingsPanel();
		final JPanel referencesPanel = createReferencesPanel();
		final JPanel sourcesPanel = createSourcesPanel();
		final JPanel notesPanel = createNotesPanel();
		//the tags and the audit are for who organizes and checks the file: from the standard level
		final JPanel tagsTab = visibleAt(handler.getType(), UxLevel.STANDARD, createTagsPanel(), FeatureVisibilityService.shared());
		final JPanel privacyPanel = createPrivacyPanel();
		final JPanel auditPanel = visibleAt(handler.getType(), UxLevel.STANDARD, createAuditPanel(), FeatureVisibilityService.shared());

		if(attributesPanel == null && relationshipsPanel == null && participationsPanel == null && contextPanel == null
				&& researchPanel == null && findingsPanel == null && referencesPanel == null && sourcesPanel == null
				&& notesPanel == null && tagsTab == null && privacyPanel == null && auditPanel == null){
			// No optional panels, just show the properties panel (with the same margin the tabbed dialogs have: no content touches the edge)
			setLayout(GUIHelper.createLabelFieldLayout(DIALOG_MARGIN, "[]"));
			GUIHelper.addComponent(this, propertiesPanel);
		}
		else{
			addTabIfNotNull(tabbedPane, TAB_NAME_PROPERTIES, propertiesPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_CAUSE, causePanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_LOCATION, mapPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_ATTRIBUTES, attributesPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_RELATIONSHIPS, relationshipsPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_PARTICIPATIONS, participationsPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_CONTEXT, contextPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_RESEARCH, researchPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_FINDINGS, findingsPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_REFERENCES, referencesPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_SOURCES, sourcesPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_NOTES, notesPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_TAGS, tagsTab);
			addTabIfNotNull(tabbedPane, TAB_NAME_PRIVACY, privacyPanel);
			addTabIfNotNull(tabbedPane, TAB_NAME_AUDIT, auditPanel);
		}

		finalizeLayout(tabbedPane);
	}

	/**
	 * @param recordType the type of the record the editor is about
	 * @param minimum    the lowest level the tab is shown at
	 * @param panel      the panel of the tab ({@code null} if the editor has none)
	 * @param features   what tells the level of the user
	 * @return the panel if its tab is shown, otherwise {@code null}: the record of the research workflow and of the context are edited
	 * 	with all their tabs at every level (the user got there on purpose), the other records show those tabs only from {@code minimum}
	 */
	static JPanel visibleAt(final String recordType, final UxLevel minimum, final JPanel panel, final FeatureVisibilityService features){
		return (panel == null || !isOfferedAt(recordType, minimum, features)? null: panel);
	}

	/**
	 * @param recordType the type of the record the editor is about
	 * @param minimum    the lowest level the tab or the panel is shown at
	 * @param features   what tells the level of the user
	 * @return whether the tab or the panel is shown: the editors of the research workflow and of the context records show everything at
	 * 	every level (the user got there on purpose), the others only from {@code minimum}
	 */
	static boolean isOfferedAt(final String recordType, final UxLevel minimum, final FeatureVisibilityService features){
		return (ADVANCED_RECORD_TYPES.contains(recordType) || features.isVisible(minimum));
	}

	protected void setupKeyboardShortcuts(){
		final JComponent rootPane = getRootPane();
		final InputMap inputMap = rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
		inputMap.put(ShortcutRegistry.EDIT_UNDO.keyStroke(), ACTION_GLOBAL_UNDO);
		inputMap.put(ShortcutRegistry.EDIT_REDO.keyStroke(), ACTION_GLOBAL_REDO);

		final ActionMap actionMap = rootPane.getActionMap();
		actionMap.put(ACTION_GLOBAL_UNDO, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				performUndo();
			}
		});
		actionMap.put(ACTION_GLOBAL_REDO, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				performRedo();
			}
		});
	}

	protected void registerUndoSupport(final JTextComponent textComponent){
		if(textComponent == null)
			return;

		//record only what the user types: programmatic `setText` calls (loading data, placeholders "(right-click to set)", refresh
		//after a nested dialog) would otherwise pollute the stack, requiring several undos or altering untouched components
		textComponent.getDocument()
			.addUndoableEditListener(e -> {
				if(textComponent.isEditable() && textComponent.hasFocus())
					undoController.addEdit(e.getEdit(), textComponent);
			});

		// Remove component-level shortcuts so they route through the dialog's RootPane
		final InputMap inputMap = textComponent.getInputMap(JComponent.WHEN_FOCUSED);
		inputMap.put(ShortcutRegistry.EDIT_UNDO.keyStroke(), "none");
		inputMap.put(ShortcutRegistry.EDIT_REDO.keyStroke(), "none");
	}

	protected void registerUndoSupport(final JComboBox<?> comboBox){
		if(comboBox == null)
			return;

		if(comboBox.isEditable()){
			final Component editorComp = comboBox.getEditor().getEditorComponent();
			if(editorComp instanceof JTextComponent textComp){
				// Remove local text component shortcuts
				final InputMap compInputMap = textComp.getInputMap(JComponent.WHEN_FOCUSED);
				compInputMap.put(ShortcutRegistry.EDIT_UNDO.keyStroke(), "none");
				compInputMap.put(ShortcutRegistry.EDIT_REDO.keyStroke(), "none");

				final EditableComboAdapter adapter = new EditableComboAdapter(comboBox, textComp, undoController);
				textComp.addFocusListener(adapter);
				textComp.getDocument()
					.addDocumentListener(adapter);
				comboBox.addActionListener(adapter);
			}
		}
		else{
			final ComboBoxUndoSelectionListener listener = new ComboBoxUndoSelectionListener(comboBox, undoController);
			comboBox.addActionListener(listener);
		}
	}

	protected void registerUndoSupportRecursively(final Container container){
		if(container == null)
			return;

		for(final Component component : container.getComponents()){
			if(component instanceof AbstractListPanel<?> listPanel)
				listPanel.registerUndo(undoController);
			if(component instanceof JComboBox<?> comboBox)
				registerUndoSupport(comboBox);
			else if(component instanceof JTextComponent textComponent)
				registerUndoSupport(textComponent);
			else if(component instanceof Container subContainer)
				registerUndoSupportRecursively(subContainer);
		}
	}

	/**
	 * Records a change made in place to a record by a nested dialog, so that it can be undone from this one.
	 *
	 * @param target	The record that was modified.
	 * @param before	A copy of the record before the change.
	 * @param after	A copy of the record after the change.
	 * @param refresh	Refreshes the components showing the record.
	 */
	@Override
	public void addNestedEdit(final FLEFRecord target, final FLEFRecord before, final FLEFRecord after, final Runnable refresh){
		//a nested editor closed with OK and nothing changed is not a change: the record is left as it was (the editor rewrites the audit and
		//the order of the children), and the tab does not get the red dot
		if(RecordChangeSummary.describe(before, after).isEmpty()){
			target.clear();
			before.deepCopyTo(target);
			return;
		}

		//the nested editors are opened from the tab that is shown
		undoController.addEdit(new AbstractUndoableEdit(){
			@Override
			public void undo() throws CannotUndoException{
				super.undo();

				restore(before);
			}

			@Override
			public void redo() throws CannotRedoException{
				super.redo();

				restore(after);
			}

			private void restore(final FLEFRecord state){
				target.clear();
				state.deepCopyTo(target);

				refresh.run();
			}
		}, tabbedPane.getSelectedComponent());
	}

	/** Marks with a red dot the tabs where something was changed (and no longer the ones whose changes were undone). */
	private void refreshChangedTabs(){
		//what the components of the tab hold, and what the nested editors changed in place (that is not in the components)
		final Set<Component> changed = new HashSet<>(tabChanges.changedTabs());
		for(final Component source : undoController.changedSources())
			if(source.getParent() == tabbedPane)
				changed.add(source);

		for(int i = 0, count = tabbedPane.getTabCount(); i < count; i ++){
			final Icon icon = (changed.contains(tabbedPane.getComponentAt(i))? ChangedMarkIcon.INSTANCE: null);
			if(tabbedPane.getIconAt(i) != icon)
				tabbedPane.setIconAt(i, icon);
		}
		markFilledTabs();
	}

	/** The property of a tab that keeps its title as the translation gives it (the title shown is the same in bold, if the tab holds data). */
	private static final String PROPERTY_BASE_TITLE = "baseTitle";

	/** Writes in bold the title of the tabs that hold data, so that one sees at a glance where the data of the record is. */
	private void markFilledTabs(){
		for(int i = 0, count = tabbedPane.getTabCount(); i < count; i ++){
			final JComponent tab = (JComponent)tabbedPane.getComponentAt(i);
			String base = (String)tab.getClientProperty(PROPERTY_BASE_TITLE);
			if(base == null){
				base = tabbedPane.getTitleAt(i);
				tab.putClientProperty(PROPERTY_BASE_TITLE, base);
			}

			final boolean audit = "audit".equals(tab.getClientProperty(PANEL_PROPERTY_NAME));
			final String title = (!audit && TabChangeTracker.hasContent(tab)? "<html><b>" + base.replace("&", "&amp;").replace("<", "&lt;") + "</b></html>": base);
			if(!title.equals(tabbedPane.getTitleAt(i)))
				tabbedPane.setTitleAt(i, title);
		}
	}

	public void performUndo(){
		if(undoController.canUndo())
			undoController.undo();
	}

	public void performRedo(){
		if(undoController.canRedo())
			undoController.redo();
	}

	/**
	 * Adds a tab to the tabbed pane only if the panel is not {@code null}.
	 *
	 * @param tabbedPane the tabbed pane
	 * @param tabName    the tab name
	 * @param panel      the panel to add (maybe {@code null})
	 */
	void addTabIfNotNull(final JTabbedPane tabbedPane, final String tabName, final JPanel panel){
		if(panel != null){
			panel.putClientProperty(PANEL_PROPERTY_NAME, tabName);

			//the first tab has the "when to use this record" tooltip
			if(tabbedPane.getTabCount() == 0)
				tabbedPane.addTab(I18N.t("tab.title." + tabName), panel);
			else
				GUIHelper.addTab(tabbedPane, I18N.t("tab.title." + tabName), tabName, panel);
		}
	}

	/**
	 * @param features	What tells the level of the user.
	 * @return	Whether the stories of a record have a list of their own, apart from the other notes in the tab of the notes: from the
	 * 	standard level (below it the user has the one list of the notes, with the kind of each one).
	 */
	protected static boolean storiesApart(final FeatureVisibilityService features){
		return features.isVisible(UxLevel.STANDARD);
	}

	/** What tells the level for the list of the stories: the one of the user, unless a test says another (the level is a preference of the user). */
	private static volatile FeatureVisibilityService storiesFeatures;

	/** @return	Whether the stories have a list of their own at the level of the user. */
	protected static boolean storiesApart(){
		final FeatureVisibilityService features = storiesFeatures;
		return storiesApart(features != null? features: FeatureVisibilityService.shared());
	}

	/** For the tests: the level that decides the list of the stories, instead of the preference of the user ({@code null} to go back to it). */
	static void useLevelForStories(final FeatureVisibilityService features){
		storiesFeatures = features;
	}

	@Override
	public void adoptNote(final FLEFRecord note){
		if(components != null)
			components.adoptNote(note);
	}

	public boolean showSelectedTab(final String tabName){
		if(tabName != null && tabbedPane != null)
			for(int i = 0, count = tabbedPane.getTabCount(); i < count; i ++)
				if(tabbedPane.getComponentAt(i) instanceof JPanel panel
						&& tabName.equals(panel.getClientProperty(PANEL_PROPERTY_NAME))){
					tabbedPane.setSelectedIndex(i);

					return true;
				}
		return false;
	}

	@Override
	public void showRelationshipsAsObject(){
		showSelectedTabAndComponent(TAB_NAME_RELATIONSHIPS, PanelKey.RELATIONSHIP_ON_OBJECT);
	}

	public boolean showSelectedTabAndComponent(final String tabName, final PanelKey componentKey){
		if(tabName != null && tabbedPane != null)
			for(int i = 0, count = tabbedPane.getTabCount(); i < count; i ++)
				if(tabbedPane.getComponentAt(i) instanceof JPanel panel
						&& tabName.equals(panel.getClientProperty(PANEL_PROPERTY_NAME))){
					tabbedPane.setSelectedIndex(i);

					if(componentKey != null && panel.getComponentCount() > 0){
						final JPanel jpanel = components.getPanel(componentKey);
						if(jpanel != null)
							jpanel.requestFocusInWindow();
					}

					return true;
				}
		return false;
	}

	@Override
	public void showEntry(final String tabName, final FLEFRecord nested){
		if(tabName == null || tabbedPane == null)
			return;

		//the stories are in the tab of the notes (in a list of their own from the standard level)
		if(EditorTab.STORIES.equals(tabName)){
			showEntry(EditorTab.NOTES, nested);

			return;
		}

		for(int i = 0, count = tabbedPane.getTabCount(); i < count; i ++)
			if(tabbedPane.getComponentAt(i) instanceof JPanel panel
					&& tabName.equals(panel.getClientProperty(PANEL_PROPERTY_NAME))){
				tabbedPane.setSelectedIndex(i);

				//the editor is modal: it is shown after this call, and only then the focus can be given
				addWindowListener(new WindowAdapter(){
					@Override
					public void windowOpened(final WindowEvent e){
						removeWindowListener(this);

						EventQueue.invokeLater(() -> focusEntry(panel, nested));
					}
				});
				return;
			}
	}

	/**
	 * Goes to a tab of the editor that is already shown, and selects an entry of its lists (what {@link #showEntry} does for an editor that
	 * is about to open).
	 *
	 * @param tabName	The tab.
	 * @param nested	The entry to select ({@code null}: only the tab).
	 */
	public void goToEntry(final String tabName, final FLEFRecord nested){
		if(tabName == null || tabbedPane == null)
			return;

		for(int i = 0, count = tabbedPane.getTabCount(); i < count; i ++)
			if(tabbedPane.getComponentAt(i) instanceof JPanel panel
					&& tabName.equals(panel.getClientProperty(PANEL_PROPERTY_NAME))){
				tabbedPane.setSelectedIndex(i);
				EventQueue.invokeLater(() -> focusEntry(panel, nested));

				return;
			}
	}

	private void focusEntry(final JPanel panel, final FLEFRecord nested){
		if(nested != null && selectInLists(panel, nested))
			return;

		final Component first = getFocusTraversalPolicy()
			.getFirstComponent(panel);
		if(first != null)
			first.requestFocusInWindow();
	}

	private static boolean selectInLists(final Container container, final FLEFRecord nested){
		for(final Component component : container.getComponents()){
			if(component instanceof EntityListPanel listPanel){
				if(listPanel.selectAndFocus(item -> isSameRecord(item, nested)))
					return true;
			}
			else if(component instanceof Container child && selectInLists(child, nested))
				return true;
		}
		return false;
	}

	private static boolean isSameRecord(final FLEFRecord item, final FLEFRecord nested){
		return (item.getId() != null && nested.getId() != null
			? item.getId().equals(nested.getId())
			: item.equals(nested));
	}

	/**
	 * A tab made of the panels of the components, one under the other.
	 *
	 * @param gap	The gap of the panel.
	 * @param rows	The row constraints of the panel (one per key, with the gaps between them).
	 * @param keys	The panels to show, from the top.
	 */
	protected final JPanel stackOf(final int gap, final String rows, final PanelKey... keys){
		final JPanel panel = GUIHelper.createLabelFieldPanel(gap, rows);
		for(final PanelKey key : keys)
			GUIHelper.addComponent(panel, components.getPanel(key));

		return panel;
	}

	protected JPanel createPropertiesPanel(){
		return null;
	}

	protected JPanel createCausePanel(){
		return null;
	}

	protected JPanel createLocationPanel(){
		return null;
	}

	protected JPanel createAttributesPanel(){
		return null;
	}

	protected JPanel createRelationshipsPanel(){
		return null;
	}

	protected JPanel createParticipationsPanel(){
		return null;
	}

	protected JPanel createContextPanel(){
		return null;
	}

	protected JPanel createResearchPanel(){
		return null;
	}

	protected JPanel createFindingsPanel(){
		return null;
	}

	protected JPanel createReferencesPanel(){
		return null;
	}

	protected JPanel createSourcesPanel(){
		return null;
	}

	protected JPanel createNotesPanel(){
		return null;
	}

	/**
	 * The free tags of the record: they are not in the file but of the application, so the tab is the same in every editor of a record that
	 * can be tagged, and nothing is written to the record.
	 */
	protected JPanel createTagsPanel(){
		if(!RecordTags.isTaggable(handler.getType()) || record.getId() == null)
			return null;

		tagsPanel = new TagsPanel(model, record.getId());
		return tagsPanel;
	}

	protected JPanel createPrivacyPanel(){
		return null;
	}

	protected JPanel createAuditPanel(){
		return null;
	}

	/** @return	The name to show in the title of the editor of the record (the preferred name for an individual), {@code null} if none. */
	private String nameOf(final RecordTypeHandler<?> handler){
		String name;
		if(IndividualHandler.isOfType(record))
			name = IndividualReader.extractPrimaryFullname(record);
		else{
			name = handler.getDisplayText(record, model);
			if(name != null){
				name = GUIHelper.limitTextLength(StringUtils.replaceChars(name, '\n', ' '));
				if(GUIHelper.EMPTY_TEXT.equals(name) || name.equals(record.getId()))
					name = null;
			}
		}
		return name;
	}

	private String buildTitle(final RecordTypeHandler<?> handler, final boolean isNew){
		final String dialogType = I18N.t(isNew? "dialog.title.new": "dialog.title.edit");
		final String label = handler.getLabel();
		final StringBuilder sb = new StringBuilder(dialogType)
			.append(StringUtils.SPACE)
			.append(label);

		String id = record.getId();
		if(id == null)
			// in case of a citation
			id = FLEFRecordHelper.getChildValue(record, handler.getCitedType());

		final String name = (!isNew? nameOf(handler): null);
		if(StringUtils.isNotEmpty(name))
			sb.append(" - ")
				.append(name);

		if(StringUtils.isNotEmpty(id))
			sb.append(StringUtils.SPACE)
				.append('[')
				.append(id)
				.append(']');
		return sb.toString();
	}


	/**
	 * Collapses the {@code createNew(Dialog, FLEFModel)} boilerplate that used to be duplicated, near-verbatim, in every
	 * subclass. Call it from the subclass's own {@code createNew}, passing its constructor as a method reference:
	 * <pre>
	 * public static NoteRecordDialog createNew(final Window parent, final FLEFModel model){
	 *     return createNew(parent, model, NoteRecordDialog::new);
	 * }
	 * </pre>
	 *
	 * @param parent	The parent window.
	 * @param model	The FLEF model.
	 * @param factory	Reference to the subclass's private constructor (e.g. {@code NoteRecordDialog::new}).
	 * @return	A new dialog instance, for a new record.
	 */
	protected static <T extends BaseRecordDialog> T createNew(final Window parent, final FLEFModel model,
			final DialogFactory<T> factory){
		return factory.create(parent, model, null);
	}

	/**
	 * Collapses the {@code createEdit(Dialog, FLEFModel, FLEFRecord)} boilerplate (including the "record cannot be null"
	 * guard) that used to be duplicated, near-verbatim, in every subclass. Call it from the subclass's own
	 * {@code createEdit}, passing its constructor as a method reference:
	 * <pre>
	 * public static NoteRecordDialog createEdit(final Window parent, final FLEFModel model, final FLEFRecord record){
	 *     return createEdit(parent, model, record, NoteRecordDialog::new);
	 * }
	 * </pre>
	 *
	 * @param parent	The parent window.
	 * @param model	The FLEF model.
	 * @param record	The record to edit (must not be {@code null}).
	 * @param factory	Reference to the subclass's private constructor (e.g. {@code NoteRecordDialog::new}).
	 * @return	A new dialog instance, for editing an existing record.
	 */
	protected static <T extends BaseRecordDialog> T createEdit(final Window parent, final FLEFModel model,
			final FLEFRecord record, final DialogFactory<T> factory){
		return factory.create(parent, model, record);
	}


	/**
	 * Wires up the standard dialog chrome that used to be repeated at the end of every {@code initComponents()}:
	 * the frame's layout, the tabbed pane, and the Save button row (ESC cancels). Call it last, from the subclass's own
	 * {@code initComponents()}, after all tabs have been added:
	 * <pre>
	 * tabbedPane.addTab("Main", createMainPanel());
	 * tabbedPane.addTab("Audit", auditPanel);
	 *
	 * finalizeLayout(tabbedPane);
	 * </pre>
	 *
	 * @param tabbedPane	The dialog's fully populated tabbed pane.
	 */
	protected void finalizeLayout(final JTabbedPane tabbedPane){
		if(tabbedPane.getTabCount() > 0){
			//the room that the user gives to the editor goes to the tabs, not to the empty space under them
			setLayout(new MigLayout("ins " + DIALOG_MARGIN + ",fill", "", "[grow,fill]"));

			add(tabbedPane, "grow");

			suggestionStrip = new SuggestionStrip();
			add(suggestionStrip, "newline,growx,hidemode 3");
		}

		final JPanel buttonPanel = GUIHelper.createButtonPanel(this,
			this::save,
			this::cancel);
		addNestedHint(buttonPanel);
		add(buttonPanel, BorderLayout.SOUTH);

		//the reserved ID is released on any close without save (Cancel, ESC, window X, programmatic dispose), once
		addWindowListener(new WindowAdapter(){
			private boolean released;

			@Override
			public void windowClosed(final WindowEvent e){
				if(!released && isNew && !isSaved){
					released = true;
					FLEFRecord.releaseReservedId(handler.getIdPrefix(), record.getId());
				}
			}
		});
	}


	/**
	 * The text beside OK of a nested editor: whatever it saves (a part of the parent record, or a record of the file it creates or
	 * edits) is kept only if the editor that opened it is confirmed.
	 *
	 * @param openedFromRecordDialog	Whether the editor was opened from another record editor.
	 * @return	The key of the text that tells what OK does when the editor is nested, {@code null} if the editor is not nested.
	 */
	static String nestedHintKey(final boolean openedFromRecordDialog){
		return (openedFromRecordDialog? "dialog.nested.hint.pending": null);
	}

	/** Tells, beside OK, that the change is kept only if the parent editor is confirmed (closing it with ESC discards everything). */
	private void addNestedHint(final JPanel buttonPanel){
		final String key = nestedHintKey(getOwner() instanceof BaseRecordDialog);
		if(key == null)
			return;

		final String text = I18N.t(key);
		final JLabel hint = new JLabel(text);
		//legible (an enabled label, not a greyed one): it is information, not an unavailable control
		hint.setFont(hint.getFont().deriveFont(Font.ITALIC));
		//the OK button is the only component of the panel: the hint goes before it
		final JComponent ok = (JComponent)buttonPanel.getComponent(0);
		ok.setToolTipText(text);
		buttonPanel.add(hint, 0);
	}


	/**
	 * Sets up a listener on the source list to update the image carousel when a source is selected.
	 */
	protected void setupSourceListSelection(){
		// Find the JList inside the source panel (assume it's an EntityListPanel or a panel with a list)
		final EntityListPanel sourcePanel = (EntityListPanel)components.getPanel(PanelKey.SOURCE);
		if(sourcePanel == null)
			return;

		//(a second call replaces the first listener, it does not add another one)
		releaseSourceListSelection();
		sourceSelectionList = sourcePanel.getList();
		sourceSelectionListener = e -> {
			if(!e.getValueIsAdjusting())
				updateCarouselFromSelectedSource();
		};
		sourceSelectionList.addListSelectionListener(sourceSelectionListener);
	}

	private void releaseSourceListSelection(){
		if(sourceSelectionList != null && sourceSelectionListener != null)
			sourceSelectionList.removeListSelectionListener(sourceSelectionListener);
		sourceSelectionList = null;
		sourceSelectionListener = null;
	}

	/**
	 * Updates the image carousel based on the currently selected source citation.
	 * Extracts URI from the selected source record's structure.
	 */
	protected void updateCarouselFromSelectedSource(){
		final EntityListPanel sourcePanel = (EntityListPanel)components.getPanel(PanelKey.SOURCE);
		if(sourcePanel == null)
			return;

		final FLEFRecord selected = sourcePanel.getSelectedItem();
		List<String> uris = null;
		if(selected != null)
			uris = extractUrisFromSource(selected);
		imageCarouselPanel.setImageUris(uris);

		imageCarouselPanel.revalidate();
		imageCarouselPanel.repaint();
	}

	/**
	 * Extracts image URIs from a source citation record.
	 * Assumes the source record has children with tag "URI" or references a media record.
	 */
	private List<String> extractUrisFromSource(final FLEFRecord sourceCitation){
		final List<String> uris = new ArrayList<>();

		final String sourceId = FLEFRecordHelper.getChildValue(sourceCitation, SourceHandler.TYPE);
		final FLEFRecord source = model.getRecordById(sourceId);
		final List<FLEFRecord> documents = FLEFRecordHelper.findChildren(source, SourceReader.TAG_MEDIA);
		for(final FLEFRecord documentRef : documents){
			final String documentId = documentRef.getValue();

			final FLEFRecord doc = model.getRecordById(documentId);
			final String uri = FLEFRecordHelper.getChildValue(doc, MediaReader.TAG_URI);
			if(StringUtils.isNotEmpty(uri))
				uris.add(uri);
		}

		return uris;
	}


	public BaseRecordDialog withParentEntity(final FLEFRecord parent){
		parentEntity = new BoundTextField(parent.getTag());
		parentEntity.setText(parent.getId());

		return this;
	}

	protected abstract void loadData();

	/**
	 * Public save method that performs validation and then saves.
	 * Called by the Save button.
	 */
	public final void save(){
		if(validData() && (components == null || components.validPanels())){
			//a new record has no previous version to compare with: its creation is already recorded by the audit
			final FLEFRecord previous = (!isNew && handler.isTopLevelEntity()? copyOf(record): null);

			saveData();

			if(previous != null){
				//saving without having changed anything leaves the record as it was: the editor rewrites it (children in another order,
				//a new creation date in the audit), which would be taken as a change of the file
				if(RecordChangeSummary.describe(previous, record).isEmpty()){
					record.clear();
					previous.deepCopyTo(record);
				}
				else
					recordChanges(previous);
			}

			Runnable ownUndo = null;
			if(handler.isTopLevelEntity()){
				if(isNew){
					model.addRecord(record);
					final String id = record.getId();
					ownUndo = () -> model.removeRecord(id);
				}
				else{
					final FLEFRecord before = originalState;
					ownUndo = () -> {
						record.clear();
						before.deepCopyTo(record);
					};
				}
			}
			if(tagsPanel != null)
				tagsPanel.apply();
			isSaved = true;
			passUndoToOwner(ownUndo);
			//an edit may change the privacy of the records
			PrivacyService.invalidate();

			dispose();
		}
	}

	/**
	 * ESC, the window X: the same as cancelling. If something was changed (every edit, also the ones of the nested editors, is in the undo
	 * history) the user is asked before it is thrown away.
	 */
	protected void cancel(){
		if(isShowing() && undoController.canUndo() && !MessageDialogs.confirmDiscard(this))
			return;

		dispose();
	}

	/**
	 * Closes the dialog; if it was not saved, the changes that the nested dialogs (saved by themselves) made in place to the record, and
	 * the records that they created or edited in the model, are discarded.
	 */
	@Override
	public void dispose(){
		if(changedTabsTimer != null)
			changedTabsTimer.stop();
		if(inputListener != null){
			Toolkit.getDefaultToolkit()
				.removeAWTEventListener(inputListener);
			inputListener = null;
		}
		releaseSourceListSelection();

		if(!isSaved && originalState != null){
			record.clear();
			originalState.deepCopyTo(record);
		}

		if(!isSaved)
			undoNestedSaves();

		super.dispose();
	}

	/** Undoes, last first, what the dialogs below this one saved straight into the model. */
	private void undoNestedSaves(){
		if(nestedUndo.isEmpty())
			return;

		for(int i = nestedUndo.size() - 1; i >= 0; i --)
			nestedUndo.get(i).run();
		nestedUndo.clear();
		PrivacyService.invalidate();
	}

	/**
	 * Registers what to do to undo records that this dialog added to the model by itself when it was saved (not through a nested
	 * dialog): it is done if the dialog that opened this one is not saved, as for the records of the nested dialogs.
	 *
	 * @param undo	What to do.
	 */
	@Override
	public final void addNestedUndo(final Runnable undo){
		nestedUndo.add(undo);
	}

	/** Hands to the dialog that opened this one what to do to undo what this one, and the ones below it, saved. */
	private void passUndoToOwner(final Runnable ownUndo){
		if(getOwner() instanceof BaseRecordDialog owner){
			owner.nestedUndo.addAll(nestedUndo);
			if(ownUndo != null)
				owner.nestedUndo.add(ownUndo);
		}
		nestedUndo.clear();
	}

	private static FLEFRecord copyOf(final FLEFRecord source){
		final FLEFRecord copy = FLEFRecord.createEmpty();
		source.deepCopyTo(copy);
		return copy;
	}

	/**
	 * Adds an update to the audit of the record, whose comment tells what was changed, added or removed.
	 * <p>
	 * Nothing is added if nothing changed, or if the record has no audit.
	 * </p>
	 *
	 * @param previous	The record as it was before the save.
	 */
	private void recordChanges(final FLEFRecord previous){
		RecordChangeSummary.recordUpdate(previous, record);
	}

	/**
	 * Validates the data before saving.
	 * Subclasses must implement this method to check required fields.
	 *
	 * @return	Whether the data is valid.
	 */
	protected boolean validData(){
		return true;
	}

	/**
	 * Saves the record data to the model.
	 * Subclasses must call validateData() at the beginning of this method.
	 */
	protected abstract void saveData();

	private FLEFRecord createNewRecord(){
		if(!handler.isTopLevelEntity())
			return FLEFRecord.createEmpty();

		return FLEFRecord.createMainRecord(handler.getType(), handler.getIdPrefix(), model);
	}


	protected String getChildValue(final String tag){
		return FLEFRecordHelper.getChildValue(record, tag);
	}

	protected FLEFRecord findChild(final String tag){
		return FLEFRecordHelper.findChild(record, tag);
	}

	protected List<FLEFRecord> findChildren(final String tag){
		return FLEFRecordHelper.findChildren(record, tag);
	}

	protected void updateChildValue(final String tag, final String value){
		FLEFRecordHelper.updateChildValue(record, tag, value);
	}

	protected void addChild(final String tag, final String value){
		FLEFRecordHelper.addChildValue(record, tag, value);
	}


	@Override
	public boolean isSaved(){
		return isSaved;
	}

	@Override
	public FLEFRecord getRecord(){
		return (!record.isEmpty()? record: null);
	}

	@Override
	public Window window(){
		return this;
	}


	protected boolean confirmRecordExistsForType(final String participantId, final String participantLabel){
		if(model.getRecordById(participantId) == null){
			MessageDialogs.show(this,
				I18N.tf("message.unknown_participant_id", participantLabel),
				I18N.t("error.title"), JOptionPane.ERROR_MESSAGE);

			return false;
		}

		return true;
	}

}

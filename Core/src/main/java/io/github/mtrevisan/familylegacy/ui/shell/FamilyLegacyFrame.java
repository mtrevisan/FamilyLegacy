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
package io.github.mtrevisan.familylegacy.ui.shell;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.ModelHistory;
import io.github.mtrevisan.familylegacy.io.model.RecordAddress;
import io.github.mtrevisan.familylegacy.io.model.RecordTags;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import io.github.mtrevisan.familylegacy.preferences.BoxAppearance;
import io.github.mtrevisan.familylegacy.preferences.TagStore;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import io.github.mtrevisan.familylegacy.tree.OrderPreferences;
import io.github.mtrevisan.familylegacy.tree.ProjectionMutator;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContexts;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDispatcher;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.components.projections.bookmarks.Bookmark;
import io.github.mtrevisan.familylegacy.ui.components.projections.bookmarks.BookmarkStore;
import io.github.mtrevisan.familylegacy.ui.components.projections.bookmarks.BookmarkType;
import io.github.mtrevisan.familylegacy.ui.components.projections.chronomap.ChronomapWorkspace;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.ProjectionType;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.TreeType;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.AdvancedSearchDialog;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.FindRecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.JumpToIndividualDialog;
import io.github.mtrevisan.familylegacy.ui.features.FeatureVisibilityService;
import io.github.mtrevisan.familylegacy.ui.handlers.GroupHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RecordTypeHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.AppIcon;
import io.github.mtrevisan.familylegacy.ui.helpers.ClippedTextTooltips;
import io.github.mtrevisan.familylegacy.ui.helpers.DialogEscapeSupport;
import io.github.mtrevisan.familylegacy.ui.helpers.DialogPlacement;
import io.github.mtrevisan.familylegacy.ui.helpers.EmptyComboDisabled;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.QuickViewHost;
import io.github.mtrevisan.familylegacy.ui.helpers.StatusMessages;
import io.github.mtrevisan.familylegacy.ui.helpers.TextFieldStart;
import io.github.mtrevisan.familylegacy.ui.helpers.WindowSizing;
import io.github.mtrevisan.familylegacy.ui.preferences.AppearanceManager;
import io.github.mtrevisan.familylegacy.ui.preferences.ThemeManager;
import io.github.mtrevisan.familylegacy.ui.tools.files.FileMenuController;
import io.github.mtrevisan.familylegacy.ui.tools.files.RecentFilesManager;
import io.github.mtrevisan.familylegacy.ui.tools.research.TasksPanel;
import org.apache.commons.lang3.StringUtils;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JSplitPane;
import javax.swing.JToolBar;
import javax.swing.JWindow;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;


/**
 * Main application frame.
 */
public class FamilyLegacyFrame extends JFrame implements QuickViewHost{

	/** Initial width of the switcher side of the split pane. */
	private static final int SWITCHER_WIDTH = 1000;
	/** Initial width of the dossier side of the split pane. */
	private static final int DOSSIER_WIDTH = 400;
	/** Initial height of the tasks panel, below the views. */
	private static final int TASKS_HEIGHT = 180;
	private static final int TASKS_WIDTH = 460;
	private static final String CARD_VIEWS = "views";
	private static final String CARD_START = "start";


	private final TreeType treeType;

	private FLEFModel model;
	/** The remembered view waits this long after the last step before it is written. */
	private static final int VIEW_SAVE_DELAY = 600;
	private Runnable pendingViewSave;
	private Runnable menuRefresh = () -> {};
	private final Timer viewSaveTimer = new Timer(VIEW_SAVE_DELAY, e -> flushViewMemory());
	{
		viewSaveTimer.setRepeats(false);
	}
	private final ModelHistory history;
	/** The Research Assistant, if the application has one: it is found as a service, so that the window does not depend on it. */
	private final ResearchAssistantPort assistant = ResearchAssistantPort.find()
		.orElse(null);
	private RecentChangesDialog recentChangesDialog;
	private PeopleListDialog peopleListDialog;
	private ProjectionSwitcherPanel switcher;
	private final BookmarkStore bookmarkStore = new BookmarkStore();
	/** Where the free tags of the records are kept, for each file (they are not in the file: see {@link RecordTags}). */
	private final TagStore tagStore = new TagStore();
	/** The listener that writes the tags (one instance, so that binding the same model again does not register it twice). */
	private final Runnable tagsSaver = this::saveTags;
	private final FileMenuController fileController;
	//the size, position and maximized state of the window are kept for the next session (not by the tests, that replace the terminator)
	private Runnable terminator = () -> {
		WindowSizing.save(this);
		System.exit(0);
	};
	private final JSplitPane split;
	/** Holds the views, or the start page while the file has nobody in it. */
	private final JPanel viewsHost = new JPanel(new CardLayout());
	private final StartPage startPage;
	/** The research tasks still to be done, below the views (see {@link #setTasksPanelVisible(boolean)}). */
	private final TasksPanel tasksPanel;
	/** The views (with the dossier) above the tasks panel; {@code null} while the panel is hidden. */
	private JSplitPane tasksSplit;

	private final JToolBar toolBar;

	/** The name of the action of ESC that leaves the full screen. */
	private static final String LEAVE_FULL_SCREEN = "leaveFullScreen";
	/** How long the hint on how to leave the full screen is shown (ms). */
	private static final int FULL_SCREEN_HINT_DELAY = 3_000;

	/** Whether the window covers the whole screen. */
	private boolean fullScreen;
	/** Where the window was before going in full screen. */
	private Rectangle windowedBounds;
	/** Whether the window was maximized before going in full screen. */
	private int windowedState = NORMAL;

	private static final String APP_TITLE = "Family Legacy";

	private final ToolBarBuilder toolBarBuilder = new ToolBarBuilder();
	private final DossierManager dossierManager;


	public FamilyLegacyFrame(final TreeType treeType, final FLEFModel model){
		super(APP_TITLE);
		setIconImages(AppIcon.windowImages());

		this.treeType = treeType;

		this.model = model;
		if(assistant != null){
			assistant.install(this::model, this::readOnlyModel, this::currentFilePath, this::currentSelectionId);
			//the assistant can show the individual of a finding in the view
			assistant.installRecordViewer(this::loadRoot);
		}
		DialogEscapeSupport.install();
		ClippedTextTooltips.install();
		TextFieldStart.install();
		EmptyComboDisabled.install();
		DialogPlacement.install();
		history = new ModelHistory(model);
		switcher = new ProjectionSwitcherPanel(treeType, model);
		fileController = new FileMenuController(this, this::model, this::replaceModel, history);
		//there are no unsaved changes: every change of the model is written to the file by itself
		history.addChangeListener(fileController::documentChanged);
		history.addChangeListener(() -> menuRefresh.run());
		//the tags go with the file: they are written when they change, and follow the document when it is saved as another file
		bindTags(model);
		fileController.setSameDocumentFileListener(this::documentFileChanged);
		//the title says which file is open
		fileController.setCurrentFileListener(file -> setTitle(file != null? file.getName() + " - " + APP_TITLE: APP_TITLE));

		//what to do first, for a file with nobody in it: the buttons start what the menus offer
		startPage = new StartPage(() -> runMenuItem(I18N.t("menu.individual.add.individual")),
			() -> runMenuItem(I18N.t("menu.individual.quick_entry")), () -> runMenuItem(I18N.t("menu.file.import")),
			() -> new GuidedTour(this).start());
		installSwitcher();
		history.addChangeListener(this::updateStartPage);

		split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, viewsHost, null);
		split.setResizeWeight(1.);
		split.setDividerLocation(SWITCHER_WIDTH);
		split.setContinuousLayout(true);

		dossierManager = new DossierManager(split, model, SWITCHER_WIDTH);
		//a record edited from the dossier (a name, an event...) may be shown in the views too
		dossierManager.setOnRecordEdited(() -> SwingUtilities.invokeLater(this::refreshViewsAfterDossierEdit));
		//the name of a relative in the relationships of the dossier shows the relative in the views (Back brings the user home)
		dossierManager.setOnNavigate(this::loadRoot);

		tasksPanel = new TasksPanel(this::model, this::currentSelectionId);
		//a task saved, or its status changed, from the panel is a step of the history (and is written to the file)
		tasksPanel.setAfterChange(history::checkpoint);
		tasksPanel.setOnHide(() -> setTasksPanelVisible(false));
		tasksPanel.setDock(TasksPanel.Dock.of(AppPreferences.getInstance().tasksDock()));
		tasksPanel.setOnDock(this::setTasksDock);
		//the tasks are listed again when the model changes (a step of the history, an undo, a redo, another file)
		history.addChangeListener(() -> {
			if(tasksSplit != null)
				tasksPanel.refresh();
		});

		// Event Bindings
		bindSwitcher(switcher, model);

		toolBar = toolBarBuilder.build(
			() -> {
				if(switcher.canGoBack())
					switcher.navigateBack();
			},
			() -> {
				if(switcher.canGoForward())
					switcher.navigateForward();
			},
			this::openJumpToDialog,
			() -> editEntity(currentSelectionId()),
			//(the switcher is replaced when another file is opened: the one that is current when the button is pressed)
			type -> switcher.setProjection(type),
			generations -> switcher.setGenerations(generations),
			dossierManager::setSidebarVisible,
			dossierManager.isSidebarVisible()
		);

		switcher.setProjectionChangeListener(toolBarBuilder::updateProjectionState);
		toolBarBuilder.updateProjectionState(switcher.getCurrentProjectionType());

		//what a tool did (a quick entry: what it created), at the right end of the toolbar, for a few seconds
		final StatusMessageView statusMessage = new StatusMessageView();
		StatusMessages.shared()
			.setListener(statusMessage::show);
		//whether what is in memory is on the file
		final SaveStateView saveState = new SaveStateView();
		fileController.setSaveStateListener(saveState::show);
		if(assistant == null){
			toolBar.add(Box.createHorizontalGlue());
			toolBar.add(statusMessage);
			toolBar.add(saveState);
		}
		if(assistant != null){
			//how many findings the Research Assistant has, at the right end of the toolbar; a click opens it
			final ResearchAssistantPort.Indicator indicator = assistant.createIndicator(this, this::model, this::readOnlyModel,
				this::currentFilePath, FamilyLegacyFrame::isModalDialogShowing);
			toolBar.add(Box.createHorizontalGlue());
			toolBar.add(statusMessage);
			toolBar.add(saveState);
			toolBar.add(indicator.component());
			//the findings are computed again when the model changes (a step of the history, an undo, a redo, another file)
			history.addChangeListener(indicator::refreshSoon);
			//the findings that are counted depend on the level of the interface
			FeatureVisibilityService.shared()
				.addListener(indicator::refreshSoon);
			indicator.refreshSoon();
		}

		setLayout(new BorderLayout());
		add(toolBar, BorderLayout.NORTH);
		add(split, BorderLayout.CENTER);
		applyTasksPanelVisibility();

		setSize(SWITCHER_WIDTH + DOSSIER_WIDTH, 800);
		setMinimumSize(new Dimension(900, 500));
		//the window is closed by exitApplication(), that asks what to do with the unsaved changes first
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter(){
			@Override
			public void windowClosing(final WindowEvent e){
				exitApplication();
			}
		});
		if(!WindowSizing.restore(this))
			setLocationRelativeTo(null);

		GlobalKeyboardController.install(this, () -> switcher);

		final JMenuBar menuBar = new ApplicationMenuBar(this)
			.build(() -> switcher.getRepository());
		setJMenuBar(menuBar);
		//the level of the interface decides which items the menus offer: they are built again when it changes
		FeatureVisibilityService.shared()
			.addListener(() -> SwingUtilities.invokeLater(() -> {
				setJMenuBar(new ApplicationMenuBar(this).build(() -> switcher.getRepository()));
				//the tasks panel is part of the research, shown from the standard level
				applyTasksPanelVisibility();
				revalidate();
				repaint();
			}));

		PrivacyService.addListener(this::refreshPrivacy);
		//the order of children and partners is a view preference: changing it only rebuilds the views
		OrderPreferences.addListener(this::refreshPrivacy);
		//what a box shows is a view preference too
		BoxAppearance.addListener(this::refreshPrivacy);
		installUndoCheckpoints();
	}

	/** Tells the views what to do when the user selects or reaches a record: show it in the dossier, list its tasks. */
	private void bindSwitcher(final ProjectionSwitcherPanel switcher, final FLEFModel model){
		switcher.setSelectionCallback(id -> {
			dossierManager.showIndividualDossier(id);
			tasksPanel.selectionChanged();
		});
		switcher.setGroupSelectionCallback(id -> {
			dossierManager.showGroupDossier(id);
			tasksPanel.selectionChanged();
		});
		switcher.withNavigationListener(id -> {
			dossierManager.syncDossier(id, model);
			tasksPanel.selectionChanged();
			rememberView(id);
			menuRefresh.run();
		});
		switcher.setHistoryListener(() -> toolBarBuilder.updateNavigationState(switcher.canGoBack(), switcher.canGoForward()));
		toolBarBuilder.updateNavigationState(switcher.canGoBack(), switcher.canGoForward());
	}

	/** Rebuilds the views after the privacy policy changed. */
	private void refreshPrivacy(){
		SwingUtilities.invokeLater(this::rebuildViews);
	}

	/** Shows again the individual (or group) of the views, whose data were changed from the dossier. */
	private void refreshViewsAfterDossierEdit(){
		PrivacyService.invalidate();
		switcher.getRepository()
			.invalidateIndices();

		loadRoot(switcher.getCurrentRootId());
	}

	private void rebuildViews(){
		updateStartPage();
		PrivacyService.invalidate();
		switcher.getRepository()
			.invalidateIndices();

		String rootId = switcher.getCurrentRootId();
		if(rootId == null || !model.hasRecord(rootId))
			rootId = ModelUtils.findLowestIndividualId(model);
		loadRoot(rootId);
		dossierManager.rebuild(model);
		//the privacy policy decides which tasks are listed
		if(tasksSplit != null)
			tasksPanel.refresh();
	}

	/**
	 * Detects the changes made to the model so far, so that each user action ends up in its own undo step.
	 * <p>
	 * The listener runs <em>before</em> the event is dispatched, hence the changes of the previous actions are recorded just before
	 * the next one starts; a closing dialog is the exception, as it is where a record dialog saves.
	 */
	private void installUndoCheckpoints(){
		Toolkit.getDefaultToolkit()
			.addAWTEventListener(event -> {
				//nested dialogs (e.g. name -> name part) save into the model one after the other: they make a single step, recorded
				//when the last modal dialog closes
				if(event instanceof WindowEvent windowEvent){
					if(windowEvent.getID() == WindowEvent.WINDOW_CLOSED && windowEvent.getWindow() instanceof JDialog
							&& !isModalDialogShowing())
						history.checkpoint(ModelHistory.Origin.DIALOG);
				}
				else if(!isModalDialogShowing()){
					if(event instanceof ActionEvent
							|| event instanceof MouseEvent mouseEvent && mouseEvent.getID() == MouseEvent.MOUSE_PRESSED
							|| event instanceof KeyEvent keyEvent && keyEvent.getID() == KeyEvent.KEY_PRESSED)
						history.checkpoint();
				}
			}, AWTEvent.ACTION_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK | AWTEvent.WINDOW_EVENT_MASK);
	}

	private static boolean isModalDialogShowing(){
		for(final Window window : Window.getWindows())
			if(window instanceof JDialog dialog && dialog.isModal() && dialog.isShowing())
				return true;
		return false;
	}

	/**
	 * Closes the application, as the Exit command and the close button of the window do: the user is asked what to do with the
	 * unsaved changes, and can cancel.
	 */
	void exitApplication(){
		flushViewMemory();
		if(fileController.exit())
			terminator.run();
	}

	/**
	 * Closes the application as {@link #exitApplication()} does, and runs the action just before the process ends (it is what starts the
	 * installer of an update).
	 *
	 * @param beforeExit	The action; returns whether the application can end (if not, it stays open).
	 */
	void exitApplicationAndRun(final BooleanSupplier beforeExit){
		flushViewMemory();
		if(fileController.exit() && beforeExit.getAsBoolean())
			terminator.run();
	}

	/** Replaces what ends the process once the window is closed (the tests do not end theirs). */
	void setTerminator(final Runnable terminator){
		this.terminator = terminator;
	}

	void undo(){
		final ModelHistory.Origin origin = history.peekUndoOrigin();
		if(origin == ModelHistory.Origin.DIALOG
				&& MessageDialogs.confirm(this, I18N.t("confirmation.undo.dialog.message"),
				I18N.t("confirmation.undo.dialog.title"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE)
				!= JOptionPane.YES_OPTION)
			return;

		if(history.undo())
			rebuildViews();
	}

	void showRecentChanges(){
		if(recentChangesDialog != null && recentChangesDialog.isDisplayable()){
			recentChangesDialog.toFront();
			recentChangesDialog.refresh();
			return;
		}

		recentChangesDialog = new RecentChangesDialog(this, this::model, history, this::rebuildViews);
		recentChangesDialog.setVisible(true);
	}

	boolean canUndo(){
		return history.canUndo();
	}

	boolean canRedo(){
		return history.canRedo();
	}

	/**
	 * What brings the menu items that have a shortcut up to date: it runs at every change of the history (a step recorded, an undo, a redo,
	 * another model) and of the selection. Only the one of the last menu bar built is kept (the menu is rebuilt when the level of the
	 * interface changes).
	 */
	void setMenuRefresh(final Runnable refresh){
		menuRefresh = (refresh != null? refresh: () -> {});
	}

	void redo(){
		if(history.redo())
			rebuildViews();
	}

	/** Jump to an individual: the same from the toolbar, the shortcut and the Navigate menu. */
	void openJumpToDialog(){
		final ProjectionType projectionType = switcher.getCurrentProjectionType();
		final String id = JumpToIndividualDialog.showAndGet(this, model, projectionType == ProjectionType.EGO_NETWORK);
		if(id == null)
			return;

		final ChronomapWorkspace.JumpResult result = switcher.jumpInChronomap(id);
		if(result == null || result == ChronomapWorkspace.JumpResult.OK){
			//not in the chronomap: re-root the view; in the chronomap, the jump has been done
			if(result == null)
				loadRoot(id);
			return;
		}

		final String[] options = {I18N.t("button.ok"), I18N.t("chronomap.jump.show_anyway")};
		final String message = I18N.t(result == ChronomapWorkspace.JumpResult.NO_POSITION? "chronomap.jump.no_position":
			"chronomap.jump.no_time");
		final int choice = MessageDialogs.option(this, message, I18N.t("chronomap.jump.title"), JOptionPane.DEFAULT_OPTION,
			JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
		if(choice == 1)
			loadRoot(id);
	}

	/**
	 * Finds a record of any type (Ctrl+F). An individual is shown in the views, as Ctrl+J does, and so is a group in the ego network;
	 * any other record is opened in its editor, and the views are built again if it is saved.
	 */
	void openFindDialog(){
		final FindRecordDialog.Found found = FindRecordDialog.showAndGet(this, model);
		if(found != null)
			showRecord(found.record(), found.handler());
	}

	/**
	 * Goes to a record by its address (Ctrl+G): {@code flef:I12}, the identifier alone, or a whole link of a note. It is shown as the records
	 * found by {@link #openFindDialog()} are.
	 */
	void openGoToRecordDialog(){
		final String text = MessageDialogs.input(this, I18N.t("goto.prompt"), I18N.t("goto.title"), null);
		if(text == null || text.isBlank())
			return;

		if(RecordAddress.parse(text) == null){
			MessageDialogs.show(this, I18N.tf("goto.not_address", text.strip()), I18N.t("goto.title"), JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		final FLEFRecord record = RecordAddress.resolve(model, text);
		if(record == null){
			MessageDialogs.show(this, I18N.tf("goto.not_found", RecordAddress.parse(text)), I18N.t("goto.title"), JOptionPane.INFORMATION_MESSAGE);
			return;
		}

		showRecord(record, HandlerRegistry.getHandler(record.getTag()));
	}

	/**
	 * Lists everybody in a table to browse, sort and filter (Ctrl+Shift+L); selecting a row shows the individual in the views and in the
	 * sidebar. The window stays open beside the views.
	 */
	void openPeopleList(){
		if(peopleListDialog != null && peopleListDialog.isDisplayable()){
			peopleListDialog.toFront();
			peopleListDialog.refresh();
			return;
		}

		peopleListDialog = new PeopleListDialog(this, this::model, this::loadRoot);
		peopleListDialog.setVisible(true);
	}

	/**
	 * Searches the individuals with conditions that can be combined, and saves the search (Ctrl+Shift+F). An individual chosen in the result
	 * is shown in the views.
	 */
	void openAdvancedSearchDialog(){
		new AdvancedSearchDialog(this, model, currentFilePath(), record -> showRecord(record, HandlerRegistry.getHandler(record.getTag())))
			.setVisible(true);
	}

	/** Opens the advanced search with the question of a quick view filled in and answered. */
	@Override
	public void openQuickView(final QueryNode query){
		final AdvancedSearchDialog dialog = new AdvancedSearchDialog(this, model, currentFilePath(),
			record -> showRecord(record, HandlerRegistry.getHandler(record.getTag())));
		dialog.preload(query);
		dialog.setVisible(true);
	}

	/**
	 * Shows a record: an individual in the views, as Ctrl+J does, and so is a group in the ego network; any other record is opened in its
	 * editor, and the views are built again if it is saved.
	 *
	 * @param record	The record.
	 * @param handler	The handler of its type, {@code null} if it has none (and then the record cannot be opened).
	 */
	private void showRecord(final FLEFRecord record, final RecordTypeHandler<?> handler){
		final boolean ego = (switcher.getCurrentProjectionType() == ProjectionType.EGO_NETWORK);
		if(IndividualHandler.isOfType(record) || ego && GroupHandler.isOfType(record)){
			loadRoot(record.getId());
			return;
		}
		if(handler == null){
			MessageDialogs.show(this, I18N.tf("goto.no_editor", record.getId()), I18N.t("goto.title"), JOptionPane.INFORMATION_MESSAGE);
			return;
		}

		final RecordDialog dialog = handler.createEditDialog(this, model, record);
		dialog.setVisible(true);
		if(dialog.isSaved())
			SwingUtilities.invokeLater(this::rebuildViews);
	}

	/** @return	Whether the window covers the whole screen (see {@link #setFullScreen(boolean)}). */
	public boolean isFullScreen(){
		return fullScreen;
	}

	public void toggleFullScreen(){
		setFullScreen(!isFullScreen());
	}

	/**
	 * Puts the window in full screen on the screen it is on, or brings it back as it was.
	 * <p>
	 * In full screen the window has no title bar and no borders, and covers the task bar; the menus stay. The decorations can be
	 * changed only while the window is not displayable, hence it is disposed and shown again: the windows it owns that are open
	 * (non-modal dialogs) are closed.
	 * <p>
	 * The window is only given the bounds of the screen, it is not made the full-screen window of the device
	 * ({@link GraphicsDevice#setFullScreenWindow(Window)}): on Windows the exclusive mode minimizes the window every time it loses
	 * the focus, even to one of its own dialogs, and gives it back right after; the window flickers (on and on while a dialog is
	 * open), showing what is behind it.
	 *
	 * @param fullScreen	Whether the window covers the whole screen.
	 */
	public void setFullScreen(final boolean fullScreen){
		if(fullScreen == isFullScreen())
			return;

		//the windows of the application that are open (non-modal dialogs) are closed by the change: the user is told, not surprised
		final long open = Arrays.stream(getOwnedWindows())
			.filter(window -> window instanceof JDialog && window.isShowing())
			.count();
		if(open > 0 && MessageDialogs.confirm(this,
				I18N.tf(fullScreen? "confirmation.full_screen.enter": "confirmation.full_screen.leave", open),
				I18N.t("confirmation.full_screen.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION)
			return;

		this.fullScreen = fullScreen;
		if(fullScreen){
			final Rectangle screenBounds = getGraphicsConfiguration().getBounds();
			windowedBounds = getBounds();
			windowedState = (getExtendedState() & ~ICONIFIED);

			dispose();
			setUndecorated(true);
			//a maximized window would cover only the area outside the task bar
			setExtendedState(NORMAL);
			setBounds(screenBounds);
			setVisible(true);
		}
		else{
			dispose();
			setUndecorated(false);
			setBounds(windowedBounds);
			setVisible(true);
			setExtendedState(windowedState);
		}
		validate();
		toFront();
		requestFocus();

		if(fullScreen){
			installLeaveFullScreenKey();
			showFullScreenHint();
		}
	}

	/** ESC leaves the full screen (when nothing of the window consumes it: an open dialog has its own ESC). */
	private void installLeaveFullScreenKey(){
		final JRootPane root = getRootPane();
		if(root.getActionMap().get(LEAVE_FULL_SCREEN) != null)
			return;

		root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
			.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), LEAVE_FULL_SCREEN);
		root.getActionMap()
			.put(LEAVE_FULL_SCREEN, new AbstractAction(){
				@Override
				public void actionPerformed(final ActionEvent e){
					if(isFullScreen())
						setFullScreen(false);
				}
			});
	}

	/** Tells for a moment how to leave the full screen (the window has no title bar to do it with). */
	private void showFullScreenHint(){
		final JLabel label = new JLabel(I18N.tf("status.full_screen.exit", KeyEvent.getKeyText(KeyEvent.VK_F11)));
		label.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
		label.setOpaque(true);
		label.setBackground(UIManager.getColor("ToolTip.background"));
		label.setForeground(UIManager.getColor("ToolTip.foreground"));

		final JWindow hint = new JWindow(this);
		hint.setFocusableWindowState(false);
		hint.add(label);
		hint.pack();
		final Rectangle bounds = getBounds();
		hint.setLocation(bounds.x + (bounds.width - hint.getWidth()) / 2, bounds.y + 40);
		hint.setVisible(true);

		final Timer timer = new Timer(FULL_SCREEN_HINT_DELAY, e -> hint.dispose());
		timer.setRepeats(false);
		timer.start();
	}

	public boolean isToolbarVisible(){
		return (toolBar != null && toolBar.isVisible());
	}

	public void setToolbarVisible(final boolean visible){
		if(toolBar != null){
			toolBar.setVisible(visible);

			revalidate();
		}
	}

	public boolean isSidebarVisible(){
		return dossierManager.isSidebarVisible();
	}

	/** @return	Whether the tasks panel can be shown: the research is part of the interface from the standard level. */
	public boolean isTasksPanelAvailable(){
		return FeatureVisibilityService.shared()
			.isVisible(UxLevel.STANDARD);
	}

	/** @return	Whether the tasks panel is shown below the views. */
	public boolean isTasksPanelVisible(){
		return (isTasksPanelAvailable() && AppPreferences.getInstance().tasksPanelVisible());
	}

	/** Shows or hides the tasks panel below the views; the choice is kept in the user preferences. */
	public void setTasksPanelVisible(final boolean visible){
		AppPreferences.getInstance()
			.setTasksPanelVisible(visible);
		applyTasksPanelVisibility();
	}

	/** Docks the tasks panel at a side of the window; the choice is kept in the user preferences. */
	public void setTasksDock(final TasksPanel.Dock dock){
		AppPreferences.getInstance()
			.setTasksDock(dock.name().toLowerCase(Locale.ROOT));
		tasksPanel.setDock(dock);
		detachTasksSplit();
		applyTasksPanelVisibility();
	}

	private void detachTasksSplit(){
		if(tasksSplit == null)
			return;

		remove(tasksSplit);
		tasksSplit.removeAll();
		tasksSplit = null;
		add(split, BorderLayout.CENTER);
	}

	/** Puts the tasks panel beside the views, or takes it away, as the preference and the level of the interface say. */
	private void applyTasksPanelVisibility(){
		final boolean visible = isTasksPanelVisible();
		if(visible && tasksSplit == null){
			remove(split);
			final TasksPanel.Dock dock = tasksPanel.getDock();
			final boolean first = (dock == TasksPanel.Dock.TOP || dock == TasksPanel.Dock.LEFT);
			tasksSplit = new JSplitPane((dock.isSide()? JSplitPane.HORIZONTAL_SPLIT: JSplitPane.VERTICAL_SPLIT),
				(first? tasksPanel: split), (first? split: tasksPanel));
			tasksSplit.setResizeWeight(first? 0.: 1.);
			tasksSplit.setContinuousLayout(true);
			tasksSplit.setBorder(null);
			placeTasksDivider(tasksSplit, dock);
			add(tasksSplit, BorderLayout.CENTER);
			tasksPanel.refresh();
		}
		else if(!visible)
			detachTasksSplit();
		revalidate();
		repaint();
	}

	/** Gives the tasks panel its initial size as soon as the split pane has one (the window may not be shown yet). */
	private static void placeTasksDivider(final JSplitPane splitPane, final TasksPanel.Dock dock){
		final boolean first = (dock == TasksPanel.Dock.TOP || dock == TasksPanel.Dock.LEFT);
		final int panelSize = (dock.isSide()? TASKS_WIDTH: TASKS_HEIGHT);
		final Runnable place = () -> {
			final int total = (dock.isSide()? splitPane.getWidth(): splitPane.getHeight());
			splitPane.setDividerLocation(first? panelSize: Math.max(0, total - splitPane.getDividerSize() - panelSize));
		};
		if(splitPane.getHeight() > 0 && splitPane.getWidth() > 0){
			SwingUtilities.invokeLater(place);
			return;
		}

		splitPane.addComponentListener(new ComponentAdapter(){
			@Override
			public void componentResized(final ComponentEvent e){
				if(splitPane.getHeight() <= 0 || splitPane.getWidth() <= 0)
					return;

				splitPane.removeComponentListener(this);
				place.run();
			}
		});
	}

	public void setSidebarVisible(final boolean visible){
		dossierManager.setSidebarVisible(visible);
		toolBarBuilder.updateSidebarState(visible);

		revalidate();
	}

	public void loadRoot(final String individualId){
		if(individualId != null)
			switcher.loadRoot(individualId);
		updateStartPage();
	}

	/** Puts the views (the current ones) next to the start page, and shows whichever is needed. */
	private void installSwitcher(){
		viewsHost.removeAll();
		viewsHost.add(switcher, CARD_VIEWS);
		viewsHost.add(startPage, CARD_START);
		updateStartPage();
	}

	/** Shows the start page while the file has no individual, the views otherwise. */
	private void updateStartPage(){
		final boolean empty = !model.hasRecordsByType(IndividualReader.TYPE);
		((CardLayout)viewsHost.getLayout()).show(viewsHost, (empty? CARD_START: CARD_VIEWS));
	}

	/** @return whether the start page is shown in place of the views */
	boolean isStartPageShown(){
		return startPage.isVisible();
	}

	/**
	 * Does what the menu item with the given label does, if it is there (at the level of the interface) and enabled.
	 *
	 * @param label	the text of the item, as it is written in the menu.
	 */
	void runMenuItem(final String label){
		final JMenuBar bar = getJMenuBar();
		if(bar == null)
			return;

		for(int i = 0; i < bar.getMenuCount(); i ++){
			final JMenu menu = bar.getMenu(i);
			final JMenuItem item = (menu != null? findItem(menu, label): null);
			if(item != null){
				if(item.isEnabled())
					item.doClick(0);
				return;
			}
		}
	}

	private static JMenuItem findItem(final JMenu menu, final String label){
		for(final Component component : menu.getMenuComponents())
			if(component instanceof JMenu submenu){
				final JMenuItem found = findItem(submenu, label);
				if(found != null)
					return found;
			}
			else if(component instanceof JMenuItem item && label.equals(item.getText()))
				return item;
		return null;
	}

	/** @return the Research Assistant, if the application has one */
	ResearchAssistantPort assistant(){
		return assistant;
	}

	FLEFModel model(){
		return model;
	}

	/**
	 * @return a copy of the model as it is now that nobody changes, for what is read away from the event dispatch thread while the user
	 * 	may be editing (call it on that thread)
	 */
	private FLEFModel readOnlyModel(){
		return history.readOnlyView();
	}

	BookmarkStore bookmarkStore(){
		return bookmarkStore;
	}

	/** Gives the model the tags that were kept for its file, and writes them again at every change. */
	private void bindTags(final FLEFModel newModel){
		final RecordTags tags = newModel.tags();
		final String path = bookmarkFilePath();
		//the bookmarks are kept next to the file too
		bookmarkStore.bindDocument(path);
		if(path != null){
			tags.replaceAll(tagStore.load(path));
			//the tags of a record that is not in the file any more (it was deleted by other means) are forgotten
			tags.retainOnly(newModel::hasRecord);
		}
		tags.removeChangeListener(tagsSaver);
		tags.addChangeListener(tagsSaver);
	}

	/** The open document is now in another file (it was saved as): its tags are written next to it, and the bookmarks are the ones copied there. */
	private void documentFileChanged(){
		saveTags();
		bookmarkStore.bindDocument(bookmarkFilePath());
	}

	/** Remembers the person and the view next to the file, so that it opens there the next time. */
	private void rememberView(final String rootId){
		if(model == null || switcher == null)
			return;

		//written a moment after the last step, not at each one (a walk by the arrow keys is many steps); what is written is what is shown now
		final String path = bookmarkFilePath();
		final ProjectionType projection = switcher.getCurrentProjectionType();
		final FLEFModel current = model;
		pendingViewSave = () -> ViewMemory.save(path, rootId, projection, current);
		viewSaveTimer.restart();
	}

	/** Writes the view that was waiting to be written. */
	private void flushViewMemory(){
		viewSaveTimer.stop();
		final Runnable pending = pendingViewSave;
		pendingViewSave = null;
		if(pending != null)
			pending.run();
	}

	/** Writes the tags of the open document under the path of its file (a document with no file has none yet: they are written when it has). */
	private void saveTags(){
		final String path = bookmarkFilePath();
		if(path != null && model != null)
			tagStore.save(path, model.tags());
	}

	ProjectionSwitcherPanel switcher(){
		return switcher;
	}

	/** @return the path of the file being edited (what the findings ignored by the user are kept by), or {@code null} if it was never saved */
	private String currentFilePath(){
		final File file = fileController.currentFile();
		return (file != null? file.getAbsolutePath(): null);
	}

	FileMenuController fileController(){
		return fileController;
	}

	/** Opens the given FLEF file, as the File &gt; Open command does (with the progress dialog and the Recent files list). */
	public void openFile(final File file){
		fileController.openFile(file);
	}

	/** Starts the guided tour of the first steps if it was never shown (it is offered once); call it on the event thread. */
	public void startGuidedTourOnce(){
		new GuidedTour(this)
			.startOnce();
	}

	/** Looks for a newer release, if the user wants it and it is time (see {@link AutomaticUpdatePolicy}); call it on the event thread. */
	public void checkForUpdatesAtStartup(){
		new UpdateFlow(this).startAutomatic();
	}

	void editEntity(final String id){
		switcher.editEntity(id);
	}

	String currentSelectionId(){
		return switcher.getSelectedEntityId();
	}

	void replaceModel(final FLEFModel newModel){
		replaceModel(newModel, false);
	}

	/**
	 * @param modified	{@code true} if the model is not the content of the file (a restored backup): it is written to the file.
	 */
	private void replaceModel(final FLEFModel newModel, final boolean modified){
		if(newModel == null)
			return;

		SwingUtilities.invokeLater(() -> {
			//what was waiting to be remembered of the previous file is written before the one of this is read
			flushViewMemory();
			model = newModel;
			history.reset(newModel);
			bindTags(newModel);
			if(modified){
				history.markUnsaved();
				//what is in memory is not what is on the file: it is written to it
				fileController.documentChanged();
			}

			//what was shown the last time the file was used is read before the switcher starts to write what is shown now
			final ViewMemory.Start start = ViewMemory.read(bookmarkFilePath(), newModel);

			switcher = new ProjectionSwitcherPanel(treeType, newModel);
			bindSwitcher(switcher, newModel);
			switcher.setProjectionChangeListener(type -> {
				toolBarBuilder.updateProjectionState(type);
				rememberView(switcher.getCurrentRootId());
			});
			//the generations chosen in the toolbar are the ones of the new file too
			switcher.setGenerations(toolBarBuilder.generations());

			dossierManager.rebuild(newModel);

			installSwitcher();
			split.setDividerLocation(SWITCHER_WIDTH);

			split.revalidate();
			split.repaint();

			if(start != null && start.projection() != null && start.projection() != switcher.getCurrentProjectionType())
				switcher.setProjection(start.projection());
			loadRoot(start != null? start.rootId(): ModelUtils.findLowestIndividualId(newModel));
		});
	}

	Bookmark captureCurrentState(final String name){
		final ProjectionType projection = switcher.getCurrentProjectionType();
		final Map<String, String> props = new LinkedHashMap<>();

		final BookmarkType bookmarkType;
		final String rootId;
		switch(projection){
			case BIOLOGICAL_TREE -> {
				bookmarkType = BookmarkType.BIOLOGICAL_TREE;
				rootId = switcher.getTreeGraphPanel()
					.getRootIndividualId();
			}
			case SUGIYAMA_GRAPH -> {
				bookmarkType = BookmarkType.SUGIYAMA_GRAPH;
				rootId = switcher.getTreeGraphPanel()
					.getRootIndividualId();
				props.put("showPartner", "true");
			}
			case CHRONOMAP -> {
				bookmarkType = BookmarkType.CHRONOMAP;
				rootId = switcher.getCurrentRootId();
			}
			default -> {
				bookmarkType = BookmarkType.EGO_NETWORK;
				rootId = switcher.getEgoPanel()
					.getCurrentEgoId();
			}
		}

		if(StringUtils.isEmpty(rootId))
			return null;

		//the bookmark is of the file it was made in: the identifiers of another file are other records. A document with no file has no
		//bookmarks: one made here would belong to none, and would never be listed
		final String file = bookmarkFilePath();
		if(file == null)
			return null;

		props.put(BookmarkStore.FILE_PROPERTY, file);

		return new Bookmark(BookmarkStore.newId(), name, bookmarkType, rootId, props, System.currentTimeMillis());
	}

	/** @return	The path the bookmarks are tied to (the file of the document, in its normal form), or {@code null} if it has none. */
	String bookmarkFilePath(){
		final File file = fileController.currentFile();
		return (file != null? RecentFilesManager.normalized(file).getAbsolutePath(): null);
	}

	void applyBookmark(final Bookmark bookmark){
		if(bookmark == null){
			return;
		}

		//the root can be gone (deleted since the bookmark was made)
		if(!bookmark.rootId().isEmpty() && !model.hasRecord(bookmark.rootId())){
			MessageDialogs.show(this, I18N.tf("dialog.bookmark.missing_root.message", bookmark.name()),
				I18N.t("dialog.bookmark.missing_root.title"), JOptionPane.INFORMATION_MESSAGE);

			return;
		}

		final ProjectionType projection = switch(bookmark.type()){
			case BIOLOGICAL_TREE -> ProjectionType.BIOLOGICAL_TREE;
			case SUGIYAMA_GRAPH -> ProjectionType.SUGIYAMA_GRAPH;
			case EGO_NETWORK -> ProjectionType.EGO_NETWORK;
			case CHRONOMAP -> ProjectionType.CHRONOMAP;
		};

		switcher.setProjection(projection);
		switcher.loadRoot(bookmark.rootId());
	}

	/**
	 * Builds a tool context from the current application state. Every menu
	 * item that triggers a tool obtains its context from this method, so
	 * the tools are always wired to the same model, owner, and callbacks.
	 */
	ToolContext createToolContext(){
		return ToolContexts.custom(model, currentSelectionId(), switcher.getSelectedPanel(),
			new ToolDispatcher(){
				@Override
				public boolean isEgoNetworkActive(){
					return (switcher.getCurrentProjectionType() == ProjectionType.EGO_NETWORK);
				}

				@Override
				public String[] getRootIds(){
					return switcher.getRootIds();
				}

				@Override
				public void editEntity(final String id){
					switcher.editEntity(id);
				}

				@Override
				public void loadRoot(final String id){
					FamilyLegacyFrame.this.loadRoot(id);
				}

				@Override
				public void modelChanged(){
					history.checkpoint(ModelHistory.Origin.DIALOG);
					SwingUtilities.invokeLater(FamilyLegacyFrame.this::rebuildViews);
				}

				@Override
				public void replaceModel(final FLEFModel newModel){
					FamilyLegacyFrame.this.replaceModel(newModel);
				}

				@Override
				public void openFile(final File file){
					FamilyLegacyFrame.this.openFile(file);
				}

				@Override
				public String documentPath(){
					return bookmarkFilePath();
				}

				@Override
				public void restoreModel(final FLEFModel restoredModel){
					FamilyLegacyFrame.this.replaceModel(restoredModel, true);
				}

				@Override
				public boolean confirmDiscardChanges(){
					return fileController.confirmDiscardChanges();
				}

				@Override
				public void runTool(final ToolOperation tool){
					if(tool.isEnabled(createToolContext()))
						tool.run(createToolContext());
				}

				@Override
				public void jumpToIndividual(){
					//after the model of the import is shown: it is queued behind its replacement
					SwingUtilities.invokeLater(() -> {
						if(model != null && model.hasRecordsByType(IndividualReader.TYPE))
							openJumpToDialog();
					});
				}

				@Override
				public File openImported(final FLEFModel importedModel, final File source){
					return fileController.openImported(importedModel, source);
				}

				@Override
				public void removeEntity(final String id){
					switcher.removeEntity(id);
				}

				@Override
				public FLEFModel readOnlyModel(){
					return FamilyLegacyFrame.this.readOnlyModel();
				}

				@Override
				public ProjectionMutator getMutator(){
					return switcher.getMutator();
				}
			});
	}


	static void main(final String[] args) throws IOException{
		final String modelUri = "/tests/TGMZ.flef";
//		final String rootIndividualId = "I1";
		final String rootIndividualId = "I1430";

		final String content;
		try(final InputStream is = FamilyLegacyFrame.class.getResourceAsStream(modelUri)){
			content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}

		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(content);

		SwingUtilities.invokeLater(() -> {
			//the look of the application: light, dark or the one of the operating system (before any window is created)
			ThemeManager.applySaved();

			// Apply persisted language and font before any window is created.
			AppearanceManager.applySaved();

//			final TreeType treeType = TreeType.BIOLOGICAL;
			final TreeType treeType = TreeType.FAMILY;
			final FamilyLegacyFrame frame = new FamilyLegacyFrame(treeType, model);
			frame.loadRoot(rootIndividualId);
			frame.setVisible(true);

			//after the window is shown, so it does not interfere with the creation of the UI fonts
			SwingUtilities.invokeLater(AppearanceManager::preloadFontFamilies);
		});
	}

}

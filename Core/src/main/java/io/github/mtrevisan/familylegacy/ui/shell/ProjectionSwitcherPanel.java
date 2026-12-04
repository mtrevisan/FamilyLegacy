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

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import io.github.mtrevisan.familylegacy.tree.ProjectionMutator;
import io.github.mtrevisan.familylegacy.ui.components.projections.chronomap.ChronomapWorkspace;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.ProjectionType;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.SpatialNavigation;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeLayout;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.IndividualTreeGraphPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.TreeType;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.layout.TreeLayoutEngine;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.layout.sugiyama.GraphLayoutEngine;
import io.github.mtrevisan.familylegacy.ui.components.projections.relationshipgraph.EgoNetworkPanel;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;


/**
 * Container that hosts the projection views (ancestor tree, Sugiyama
 * pedigree graph, ego network, chronomap) and allows the user to switch
 * between them with keyboard shortcuts.
 * <p>
 * <b>Shortcuts.</b> The shortcuts are installed on the panel itself
 * with {@link JComponent#WHEN_IN_FOCUSED_WINDOW}:
 * <ul>
 *   <li>{@code Ctrl+1} switches to the ancestor tree;</li>
 *   <li>{@code Ctrl+2} switches to the Sugiyama graph;</li>
 *   <li>{@code Ctrl+3} switches to the ego network;</li>
 *   <li>{@code Ctrl+4} switches to the chronomap.</li>
 * </ul>
 * The same accelerators are also set on the View menu items, purely as
 * a visual hint. The panel bindings exist because menu accelerators can
 * be shadowed by component-level bindings or intercepted by the window
 * manager on some platforms; having both guarantees the switch always
 * fires.
 * <p>
 * <b>Switching.</b> The projection is swapped in place, with no
 * cross-fade: the new panel replaces the old one and a synchronous
 * recursive layout ensures the incoming projection has valid bounds
 * before the next paint. The asynchronous validation pass scheduled by
 * Swing would normally handle this, but on some look-and-feels it does
 * not reach the inner canvases before the first frame, leaving the
 * first screen blank; forcing the layout here makes the very first
 * frame identical to every subsequent one.
 */
public final class ProjectionSwitcherPanel extends JPanel{

	/** Background color of the container. Matches the Sugiyama canvas. */

	private static final String ACTION_PROJECTION_ANCESTOR_TREE = "projectionTree";
	private static final String ACTION_PROJECTION_SUGIYAMA_GRAPH = "projectionGraph";
	private static final String ACTION_PROJECTION_EGO = "projectionEgo";
	private static final String ACTION_PROJECTION_CHRONOMAP = "projectionChronomap";
	private static final TreeLayoutEngine TREE_LAYOUT_ENGINE = new TreeLayoutEngine();
	private static final GraphLayoutEngine GRAPH_LAYOUT_ENGINE = new GraphLayoutEngine();


	private final FLEFModel model;
	private final GenealogyRepository repository;
	private final IndividualTreeGraphPanel treeGraphPanel;
	private final EgoNetworkPanel egoPanel;
	/** Created the first time it is shown: it geocodes the places of the file. */
	private ChronomapWorkspace chronomapPanel;

	/** Shared browser-style navigation history across the three views. */
	private final NavigationHistory navigationHistory = new NavigationHistory();

	private JPanel currentPanel;

	/**
	 * Whether the first valid paint has already forced a synchronous
	 * recursive layout of the current projection's subtree.
	 */
	private boolean initialLayoutDone;

	/**
	 * Listener fired whenever the current root changes, regardless of
	 * the source. Used by the enclosing frame to keep the dossiers in
	 * sync with the active projection.
	 */
	private Consumer<String> navigationListener;
	private Runnable historyListener;

	/** Listener fired whenever the active projection changes. */
	private Consumer<ProjectionType> projectionChangeListener;

	/** Told when an individual is selected in any of the views. */
	private Consumer<String> selectionCallback;


	/** The background follows the theme, also when it is changed while the window is open. */
	@Override
	public void updateUI(){
		super.updateUI();
		setBackground(ThemeColors.sidebar());
	}

	public ProjectionSwitcherPanel(final TreeType treeType, final FLEFModel model){
		this.model = model;
		final String[] allowedTypes = computeAllowedRelationshipTypes(treeType);
		repository = new GenealogyRepository(allowedTypes, model);
		this.treeGraphPanel = new IndividualTreeGraphPanel(TreeLayout.VERTICAL, TREE_LAYOUT_ENGINE, repository,
				model)
			.withShowPartner();
		this.egoPanel = new EgoNetworkPanel(TreeLayout.VERTICAL, repository, model);

		setOpaque(true);
		setBackground(ThemeColors.sidebar());

		setLayout(new BorderLayout());
		currentPanel = treeGraphPanel;
		add(treeGraphPanel, BorderLayout.CENTER);

		//a new root (a click, an arrow, a confirmation...) is recorded and tells the frame, so the dossier follows it
		treeGraphPanel.withNavigationCallback(this::onRootChanged);
		egoPanel.withNavigationCallback(this::onRootChanged);

		setupSwitchShortcut(this);
	}

	public static String[] computeAllowedRelationshipTypes(final TreeType treeType){
		return switch(treeType){
			case BIOLOGICAL -> RelationshipReader.BIOLOGICAL;
			case FAMILY -> RelationshipReader.FAMILY;
		};
	}

	/* ======================================================================
	 *                          Public API
	 * ====================================================================== */

	/**
	 * Loads the given individual as the root of the currently visible
	 * view. Only the current panel is populated: the other two are left
	 * untouched and will be synchronized on the next switch.
	 * <p>
	 * The call pushes the new root into the navigation history, exactly
	 * like a user click. Use {@link #navigateBack()} and
	 * {@link #navigateForward()} to move the cursor without pushing.
	 *
	 * @param individualId the id of the individual to use as root; may be
	 *                     {@code null} to leave the view unchanged
	 */
	public void loadRoot(final String individualId){
		if(individualId == null)
			return;

		if(isChronomapShown()){
			refreshChronomap();
			chronomapPanel.selection()
				.select(individualId);
		}
		else if(currentPanel == treeGraphPanel)
			treeGraphPanel.load(individualId, treeGraphPanel.getMaxAncestors());
		else
			egoPanel.load(individualId);

		notifyNavigation(individualId);
	}

	/** Sets how many generations of ancestors the tree and the graph show (for every person from now on). */
	public void setGenerations(final int generations){
		treeGraphPanel.setMaxAncestors(generations);
	}

	/** @return how many generations of ancestors the tree and the graph show */
	public int getGenerations(){
		return treeGraphPanel.getMaxAncestors();
	}

	/**
	 * Goes to the individual in the chronomap (see {@link ChronomapWorkspace#goTo(String)}), and records the move in the history when
	 * it succeeds.
	 *
	 * @param individualId	The id of the individual.
	 * @return	The outcome; {@code null} if the chronomap is not the view shown.
	 */
	public ChronomapWorkspace.JumpResult jumpInChronomap(final String individualId){
		if(individualId == null || !isChronomapShown())
			return null;

		refreshChronomap();
		final ChronomapWorkspace.JumpResult result = chronomapPanel.goTo(individualId);
		if(result == ChronomapWorkspace.JumpResult.OK)
			notifyNavigation(individualId);
		return result;
	}

	/** @return	The individual the current projection is rooted on. */
	public String getCurrentRootId(){
		if(isChronomapShown())
			return chronomapPanel.selection()
				.get();
		if(currentPanel == treeGraphPanel)
			return treeGraphPanel.getRootIndividualId();
		return egoPanel.getCurrentEgoId();
	}

	public String[] getRootIds(){
		if(isChronomapShown())
			return new String[]{chronomapPanel.selection().get(), null};
		if(currentPanel == treeGraphPanel)
			return treeGraphPanel.getRootIds();
		else
			return new String[]{egoPanel.getCurrentEgoId(), null};
	}

	/**
	 * Returns the type of the currently visible projection.
	 *
	 * @return the active projection type, never {@code null}
	 */
	public ProjectionType getCurrentProjectionType(){
		if(isChronomapShown())
			return ProjectionType.CHRONOMAP;
		if(currentPanel == treeGraphPanel)
			return (treeGraphPanel.getLayoutEngine() == TREE_LAYOUT_ENGINE? ProjectionType.BIOLOGICAL_TREE : ProjectionType.SUGIYAMA_GRAPH);

		return ProjectionType.EGO_NETWORK;
	}

	/**
	 * Switches to the given projection and synchronizes the current root.
	 *
	 * @param type the projection to activate; must not be {@code null}
	 */
	public void setProjection(final ProjectionType type){
		if(type == null)
			return;

		final JPanel target = switch(type){
			case BIOLOGICAL_TREE -> {
				treeGraphPanel.setLayoutEngine(TREE_LAYOUT_ENGINE);
				yield treeGraphPanel;
			}
			case SUGIYAMA_GRAPH -> {
				treeGraphPanel.setLayoutEngine(GRAPH_LAYOUT_ENGINE);
				yield treeGraphPanel;
			}
			case EGO_NETWORK -> egoPanel;
			case CHRONOMAP -> chronomap();
		};

		// Synchronize the target projection's root before swapping
		//the family tree and the chronomap can only be rooted on an individual: a selected group becomes one of its members
		final String selectedId = getSelectedEntityId();
		final String currentRootId = (target == egoPanel? selectedId: egoPanel.resolveIndividualId(selectedId));
		if(target == chronomapPanel)
			refreshChronomap();
		if(currentRootId != null){
			if(target == treeGraphPanel)
				treeGraphPanel.load(currentRootId, treeGraphPanel.getMaxAncestors());
			else if(target == egoPanel)
				egoPanel.load(currentRootId);
			else if(target == chronomapPanel)
				chronomapPanel.selection()
					.select(currentRootId);
		}

		swapPanels(target);

		notifyProjectionChanged(type);
	}

	private void notifyProjectionChanged(final ProjectionType type){
		if(projectionChangeListener != null)
			projectionChangeListener.accept(type);
	}

	/**
	 * Registers a callback invoked whenever an individual is selected in
	 * any of the hosted views.
	 *
	 * @param callback the callback; may be {@code null} to remove it
	 */
	public void setSelectionCallback(final Consumer<String> callback){
		selectionCallback = callback;

		treeGraphPanel.withSelectionCallback(callback);
		egoPanel.withSelectionCallback(callback);
	}

	/**
	 * Registers a callback invoked whenever a group is selected in any of
	 * the hosted views.
	 *
	 * @param callback the callback; may be {@code null} to remove it
	 */
	public void setGroupSelectionCallback(final Consumer<String> callback){
		egoPanel.withGroupSelectionCallback(callback);
	}

	/**
	 * Registers a listener invoked whenever the current root changes,
	 * regardless of the source.
	 *
	 * @param listener the listener; may be {@code null} to remove it
	 */
	public ProjectionSwitcherPanel withNavigationListener(final Consumer<String> listener){
		navigationListener = listener;

		return this;
	}

	/**
	 * Registers a listener invoked whenever the active projection changes.
	 *
	 * @param listener the listener; may be {@code null} to remove it
	 */
	public ProjectionSwitcherPanel setProjectionChangeListener(final Consumer<ProjectionType> listener){
		projectionChangeListener = listener;

		return this;
	}

	/**
	 * Opens the edit dialog for the given entity.
	 */
	public void editEntity(final String id){
		if(isChronomapShown()){
			//the editing is the same whatever the view is
			treeGraphPanel.editEntity(id);

			refreshChronomap();
		}
		else if(currentPanel == treeGraphPanel)
			treeGraphPanel.editEntity(id);
		else
			egoPanel.editEntity(id);
	}

	/**
	 * Moves the visual selection of the currently active projection in the
	 * given direction.
	 *
	 * @param direction the direction to move; must not be {@code null}
	 */
	public void moveSelection(final SpatialNavigation.Direction direction){
		//the chronomap is not made of boxes to move through: the arrows belong to its timeline
		if(direction == null || isChronomapShown())
			return;

		if(currentPanel == treeGraphPanel)
			treeGraphPanel.moveSelection(direction);
		else
			egoPanel.moveSelection(direction);
	}

	/**
	 * Confirms the current selection of the active projection by making it
	 * the new root.
	 */
	public void confirmSelection(){
		if(isChronomapShown())
			return;

		final String id = getSelectedEntityId();
		if(currentPanel == treeGraphPanel)
			treeGraphPanel.rootConfirmSelection(id);
		else
			egoPanel.egoConfirmSelection(id);
	}

	public JPanel getCurrentPanel(){
		return currentPanel;
	}

	/**
	 * Returns the panel (e.g., {@code IndividualPanel} or {@code GroupPanel}) currently selected
	 * within the active projection view, or {@code null} if no panel is selected.
	 */
	public Component getSelectedPanel(){
		if(isChronomapShown())
			return null;
		if(currentPanel == treeGraphPanel)
			return treeGraphPanel.getSelectedPanel();
		return egoPanel.getSelectedPanel();
	}

	public IndividualTreeGraphPanel getTreeGraphPanel(){
		return treeGraphPanel;
	}

	public ProjectionMutator getMutator(){
		return treeGraphPanel.getMutator();
	}

	public EgoNetworkPanel getEgoPanel(){
		return egoPanel;
	}

	/**
	 * Returns the id of the entity currently selected in the active
	 * projection, or {@code null} when nothing is selected.
	 * <p>
	 * The definition of "selected" depends on the view:
	 * <ul>
	 *   <li>tree: the individual highlighted with the red border, which may
	 *       differ from the root;</li>
	 *   <li>Sugiyama: the root of the graph, which is the only focus the
	 *       view has;</li>
	 *   <li>ego network: the individual or group highlighted with the red
	 *       border.</li>
	 * </ul>
	 */
	public String getSelectedEntityId(){
		if(isChronomapShown())
			return chronomapPanel.selection()
				.get();
		if(currentPanel == treeGraphPanel)
			return treeGraphPanel.getSelectedIndividualId();
		return egoPanel.getSelectedEntityId();
	}

	public GenealogyRepository getRepository(){
		return repository;
	}

	/**
	 * Removes the specified entity from the currently active projection view.
	 *
	 * @param id the id of the entity to remove
	 */
	public void removeEntity(final String id){
		if(id == null)
			return;

		if(isChronomapShown()){
			//the removal is the same whatever the view is
			treeGraphPanel.removeEntity(id);

			if(id.equals(chronomapPanel.selection().get()))
				chronomapPanel.selection()
					.clear();
			refreshChronomap();
		}
		else if(currentPanel == treeGraphPanel)
			treeGraphPanel.removeEntity(id);
		else
			egoPanel.removeEntity(id);
	}


	/* ======================================================================
	 *                          Navigation history
	 * ====================================================================== */

	/** Returns {@code true} when there is at least one previous entry. */
	public boolean canGoBack(){
		return navigationHistory.canGoBack(this::exists);
	}

	/** Returns {@code true} when there is at least one next entry. */
	public boolean canGoForward(){
		return navigationHistory.canGoForward(this::exists);
	}

	/** Moves the navigation history one step back and applies the previous entry. */
	public void navigateBack(){
		final String id = navigationHistory.goBack(this::exists);
		if(id == null)
			return;

		navigateCurrentViewTo(id);
		notifyNavigation(id);
	}

	/** Moves the navigation history one step forward and applies the next entry. */
	public void navigateForward(){
		final String id = navigationHistory.goForward(this::exists);
		if(id == null)
			return;

		navigateCurrentViewTo(id);
		notifyNavigation(id);
	}

	/**
	 * Clears the shared navigation history. The three views keep their
	 * current content; only the timeline is reset, so {@code canGoBack()}
	 * and {@code canGoForward()} both return {@code false} afterwards.
	 */
	public void clearHistory(){
		navigationHistory.clear();
		fireHistoryChanged();
	}

	/** Whether the record of an entry of the history is still in the model: one that was deleted is skipped by Back and Forward. */
	private boolean exists(final String id){
		return model.hasRecord(id);
	}


	/* ======================================================================
	 *                          Painting
	 * ====================================================================== */

	/**
	 * Forces a synchronous recursive layout of the current projection
	 * the first time the container is painted with a valid size.
	 * <p>
	 * The asynchronous validation pass scheduled by Swing may not have
	 * reached the current projection's inner canvases by the time the
	 * first frame is painted; those canvases would have zero bounds and
	 * their {@code paintComponent} would exit immediately, leaving the
	 * first screen without the tree background and without the
	 * connection lines. Forcing the layout here makes the very first
	 * frame identical to every subsequent one.
	 */
	@Override
	public void paint(final Graphics g){
		if(!initialLayoutDone && getWidth() > 0 && getHeight() > 0){
			doLayout();
			if(currentPanel != null)
				layoutRecursively(currentPanel);
			initialLayoutDone = true;
		}
		super.paint(g);
	}


	/* ======================================================================
	 *                          Shortcuts
	 * ====================================================================== */

	private void setupSwitchShortcut(final JComponent component){
		final InputMap inputMap = component.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
		final ActionMap actionMap = component.getActionMap();

		bindProjection(inputMap, actionMap,
			ShortcutRegistry.VIEW_BIOLOGICAL_TREE.keyStroke(),
			ProjectionType.BIOLOGICAL_TREE, ACTION_PROJECTION_ANCESTOR_TREE);
		bindProjection(inputMap, actionMap,
			ShortcutRegistry.VIEW_SUGIYAMA_GRAPH.keyStroke(),
			ProjectionType.SUGIYAMA_GRAPH, ACTION_PROJECTION_SUGIYAMA_GRAPH);
		bindProjection(inputMap, actionMap,
			ShortcutRegistry.VIEW_EGO_NETWORK.keyStroke(),
			ProjectionType.EGO_NETWORK, ACTION_PROJECTION_EGO);
		bindProjection(inputMap, actionMap,
			ShortcutRegistry.VIEW_CHRONOMAP.keyStroke(),
			ProjectionType.CHRONOMAP, ACTION_PROJECTION_CHRONOMAP);
	}

	private void bindProjection(final InputMap inputMap, final ActionMap actionMap,
		final KeyStroke stroke, final ProjectionType type, final String actionKey){
		inputMap.put(stroke, actionKey);
		actionMap.put(actionKey, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				setProjection(type);
			}
		});
	}


	/* ======================================================================
	 *                          Switching
	 * ====================================================================== */

	private void navigateCurrentViewTo(final String id){
		if(isChronomapShown())
			chronomapPanel.selection()
				.select(id);
		else if(currentPanel == treeGraphPanel)
			treeGraphPanel.navigateTo(id);
		else
			egoPanel.navigateTo(id);
	}

	private boolean isChronomapShown(){
		return (chronomapPanel != null && currentPanel == chronomapPanel);
	}

	/** Creates the chronomap the first time it is needed (it geocodes the places of the file). */
	private ChronomapWorkspace chronomap(){
		if(chronomapPanel == null){
			chronomapPanel = new ChronomapWorkspace(model);
			chronomapPanel.selection().addListener(id -> {
				if(id != null && selectionCallback != null)
					selectionCallback.accept(id);
			});
			chronomapPanel.setIndividuals(visibleIndividuals());
		}
		return chronomapPanel;
	}

	/** Shows what the file contains now: the individuals may have been changed, added or removed, or hidden by the privacy. */
	private void refreshChronomap(){
		if(chronomapPanel == null)
			return;

		chronomapPanel.index()
			.rebuild();
		chronomapPanel.setIndividuals(visibleIndividuals());
	}

	private List<String> visibleIndividuals(){
		return PrivacyService.visible(model, model.getRecordsByType(IndividualHandler.TYPE)).stream()
			.map(FLEFRecord::getId)
			.toList();
	}

	private void onRootChanged(final String id){
		navigationHistory.push(id);
		notifyNavigation(id);
	}

	private void notifyNavigation(final String id){
		if(navigationListener != null && id != null)
			navigationListener.accept(id);
		fireHistoryChanged();
	}

	private void fireHistoryChanged(){
		if(historyListener != null)
			historyListener.run();
	}

	/** Registers what is told whenever the navigation history changes (to enable or disable Back and Forward). */
	public void setHistoryListener(final Runnable listener){
		historyListener = listener;
	}

	/**
	 * Replaces the visible projection with the given target and forces a
	 * synchronous recursive layout of the target's subtree, so the next
	 * paint sees the incoming projection at its final bounds. Without
	 * the forced layout, the tree canvas and its connection lines would
	 * not be drawn on the first frame after the switch, because the
	 * asynchronous validation pass scheduled by Swing might not have
	 * reached them yet.
	 */
	private void swapPanels(final JPanel target){
		removeAll();
		add(target, BorderLayout.CENTER);
		currentPanel = target;

		// Force the layout on the container and on the target's subtree,
		// so the very next paint finds every inner canvas at its final
		// bounds. Revalidate afterwards to notify the layout managers up
		// the tree that the structure has changed.
		doLayout();
		layoutRecursively(target);

		revalidate();
		repaint();
	}

	/**
	 * Recursively lays out a container and its visible descendants. This
	 * is the synchronous counterpart of the asynchronous validation pass
	 * that Swing schedules through {@code revalidate()}.
	 */
	private static void layoutRecursively(final Container container){
		container.doLayout();
		for(final Component child : container.getComponents()){
			if(child instanceof Container c && c.isVisible())
				layoutRecursively(c);
		}
	}


	/* ======================================================================
	 *                          Bootstrap
	 * ====================================================================== */

	static void main(final String[] args) throws IOException{
		try{
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		}
		catch(final Exception ignored){}

		final String modelUri = "/tests/TGMZ.flef";
		final String individualId = "I1";

		final String content;
		try(final InputStream is = ProjectionSwitcherPanel.class.getResourceAsStream(modelUri)){
			content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}

		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(content);

		SwingUtilities.invokeLater(() -> {
			final ProjectionSwitcherPanel panel = new ProjectionSwitcherPanel(TreeType.BIOLOGICAL, model);
			panel.loadRoot(individualId);

			final JFrame frame = new JFrame("Projection Switcher View");
			frame.setLayout(new BorderLayout());
			frame.add(panel, BorderLayout.CENTER);
			frame.pack();
			frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
			frame.setLocationRelativeTo(null);
			frame.setVisible(true);
		});
	}

}

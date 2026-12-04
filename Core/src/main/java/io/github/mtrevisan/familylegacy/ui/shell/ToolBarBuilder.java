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
import io.github.mtrevisan.familylegacy.ui.components.projections.common.ProjectionType;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.IndividualTreeGraphPanel;
import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;
import io.github.mtrevisan.familylegacy.ui.helpers.SymbolIcon;
import io.github.mtrevisan.familylegacy.ui.helpers.SymbolIcon.Symbol;

import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.SpinnerNumberModel;
import java.util.function.Consumer;


/**
 * Encapsulates the construction and action bindings of the main application toolbar.
 */
public final class ToolBarBuilder{

	private static final int DEFAULT_GENERATIONS = IndividualTreeGraphPanel.DEFAULT_MAX_ANCESTORS;
	private static final int MIN_GENERATIONS = 1;
	private static final int MAX_GENERATIONS = 12;

	private final JToolBar toolBar = new JToolBar(I18N.t("toolbar.title"));
	private JButton btnBack;
	private JButton btnForward;
	private JToggleButton btnTreeLayout;
	private JToggleButton btnGraphLayout;
	private JToggleButton btnEgoLayout;
	private JToggleButton btnChronomap;
	private JToggleButton btnToggleSidebar;
	private JLabel generationsLabel;
	private JSpinner generationsSpinner;


	public JToolBar build(final Runnable onBack, final Runnable onForward, final Runnable onJump, final Runnable onEdit,
			final Consumer<ProjectionType> onProjectionSelect, final Consumer<Integer> onGenerations, final Consumer<Boolean> onSidebarToggle,
			final boolean initialSidebarVisible){
		toolBar.setFloatable(false);

		// Navigation
		final JButton btnBack = new JButton(SymbolIcon.of(Symbol.PLAY_LEFT));
		btnBack.setToolTipText(I18N.t("toolbar.navigate.back") + " (" + ShortcutRegistry.NAV_BACK.displayKeys() + ")");
		btnBack.getAccessibleContext().setAccessibleName(I18N.t("toolbar.navigate.back"));
		btnBack.addActionListener(e -> onBack.run());

		final JButton btnForward = new JButton(SymbolIcon.of(Symbol.PLAY_RIGHT));
		btnForward.setToolTipText(I18N.t("toolbar.navigate.forward") + " (" + ShortcutRegistry.NAV_FORWARD.displayKeys() + ")");
		btnForward.getAccessibleContext().setAccessibleName(I18N.t("toolbar.navigate.forward"));
		btnForward.addActionListener(e -> onForward.run());

		final JButton btnJump = new JButton(I18N.t("button.jump_to"));
		btnJump.setToolTipText(I18N.t("toolbar.jump.to") + " (" + ShortcutRegistry.NAV_JUMP_TO_INDIVIDUAL_OR_GROUP.displayKeys() + ")");
		btnJump.addActionListener(e -> onJump.run());

		final JButton btnEdit = new JButton(I18N.t("button.edit"));
		btnEdit.setToolTipText(I18N.t("toolbar.edit.selection") + " (" + ShortcutRegistry.EDIT_SELECTION_INDIVIDUAL.displayKeys() + ")");
		btnEdit.addActionListener(e -> onEdit.run());

		this.btnBack = btnBack;
		this.btnForward = btnForward;
		btnBack.setEnabled(false);
		btnForward.setEnabled(false);
		toolBar.add(btnBack);
		toolBar.add(btnForward);
		toolBar.add(btnJump);
		toolBar.add(btnEdit);
		toolBar.addSeparator();

		// Projections
		btnTreeLayout = new JToggleButton(I18N.t("toolbar.projection.biological_tree.layout"));
		btnTreeLayout.setToolTipText(I18N.t("toolbar.projection.biological_tree.layout.tooltip") + " (" + ShortcutRegistry.VIEW_BIOLOGICAL_TREE.displayKeys() + ")");
		btnTreeLayout.setSelected(true);
		btnTreeLayout.addActionListener(e -> onProjectionSelect.accept(ProjectionType.BIOLOGICAL_TREE));

		btnGraphLayout = new JToggleButton(I18N.t("toolbar.projection.sugiyama_graph"));
		btnGraphLayout.setToolTipText(I18N.t("toolbar.projection.sugiyama_graph.tooltip") + " (" + ShortcutRegistry.VIEW_SUGIYAMA_GRAPH.displayKeys() + ")");
		btnGraphLayout.addActionListener(e -> onProjectionSelect.accept(ProjectionType.SUGIYAMA_GRAPH));

		btnEgoLayout = new JToggleButton(I18N.t("toolbar.projection.ego_network"));
		btnEgoLayout.setToolTipText(I18N.t("toolbar.projection.ego_network.tooltip") + " (" + ShortcutRegistry.VIEW_EGO_NETWORK.displayKeys() + ")");
		btnEgoLayout.addActionListener(e -> onProjectionSelect.accept(ProjectionType.EGO_NETWORK));

		btnChronomap = new JToggleButton(I18N.t("toolbar.projection.chronomap"));
		btnChronomap.setToolTipText(I18N.t("toolbar.projection.chronomap.tooltip") + " (" + ShortcutRegistry.VIEW_CHRONOMAP.displayKeys() + ")");
		btnChronomap.addActionListener(e -> onProjectionSelect.accept(ProjectionType.CHRONOMAP));

		final ButtonGroup projectionGroup = new ButtonGroup();
		projectionGroup.add(btnTreeLayout);
		projectionGroup.add(btnGraphLayout);
		projectionGroup.add(btnEgoLayout);
		projectionGroup.add(btnChronomap);

		toolBar.add(btnTreeLayout);
		toolBar.add(btnGraphLayout);
		toolBar.add(btnEgoLayout);
		toolBar.add(btnChronomap);
		toolBar.addSeparator();

		// Generations of ancestors shown by the tree and the graph
		generationsLabel = new JLabel(I18N.l("toolbar.generations"));
		generationsSpinner = new JSpinner(new SpinnerNumberModel(DEFAULT_GENERATIONS, MIN_GENERATIONS, MAX_GENERATIONS, 1));
		generationsSpinner.setToolTipText(I18N.t("toolbar.generations.tooltip"));
		generationsLabel.setLabelFor(generationsSpinner);
		generationsSpinner.addChangeListener(e -> onGenerations.accept(generations()));
		generationsSpinner.setMaximumSize(generationsSpinner.getPreferredSize());
		toolBar.add(generationsLabel);
		toolBar.add(Box.createHorizontalStrut(6));
		toolBar.add(generationsSpinner);
		toolBar.addSeparator();

		// Sidebar Toggle
		btnToggleSidebar = new JToggleButton(I18N.t("toolbar.sidebar"), initialSidebarVisible);
		btnToggleSidebar.setToolTipText(I18N.t("toolbar.sidebar.tooltip"));
		btnToggleSidebar.addActionListener(e -> onSidebarToggle.accept(btnToggleSidebar.isSelected()));

		toolBar.add(btnToggleSidebar);

		return toolBar;
	}

	/** @return	The generations of ancestors chosen in the toolbar. */
	public int generations(){
		return (generationsSpinner != null? (Integer)generationsSpinner.getValue(): DEFAULT_GENERATIONS);
	}

	/** Enables Back and Forward only when there is somewhere to go. */
	public void updateNavigationState(final boolean canGoBack, final boolean canGoForward){
		if(btnBack != null)
			btnBack.setEnabled(canGoBack);
		if(btnForward != null)
			btnForward.setEnabled(canGoForward);
	}

	/** Shows the state of the sidebar when it is changed from elsewhere (the View menu). */
	public void updateSidebarState(final boolean visible){
		if(btnToggleSidebar != null)
			btnToggleSidebar.setSelected(visible);
	}

	public void updateProjectionState(final ProjectionType type){
		//only the tree and the graph have generations
		final boolean withGenerations = (type == ProjectionType.BIOLOGICAL_TREE || type == ProjectionType.SUGIYAMA_GRAPH);
		if(generationsSpinner != null){
			generationsSpinner.setEnabled(withGenerations);
			generationsLabel.setEnabled(withGenerations);
		}
		switch(type){
			case BIOLOGICAL_TREE -> btnTreeLayout.setSelected(true);
			case SUGIYAMA_GRAPH -> btnGraphLayout.setSelected(true);
			case EGO_NETWORK -> btnEgoLayout.setSelected(true);
			case CHRONOMAP -> btnChronomap.setSelected(true);
		}
	}

}

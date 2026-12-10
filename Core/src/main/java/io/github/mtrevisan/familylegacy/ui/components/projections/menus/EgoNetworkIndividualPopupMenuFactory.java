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
package io.github.mtrevisan.familylegacy.ui.components.projections.menus;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.PopupMenuHelper;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContexts;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.AddChildTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.AddParentTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.AddPartnerTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.ConnectChildTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.ConnectParentTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.ConnectPartnerTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.ConsanguinityLoopsTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.DeleteIndividualTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.DraftStoryTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.EditIndividualTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.HistoricalTimelineTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.IndividualCareerTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.PasteAsChildTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.PasteAsParentTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.PasteAsPartnerTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.PasteIndividualTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.RelativesTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.UnlinkIndividualRelationshipsTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.provenance.EvidenceTraceTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.provenance.ProvenanceTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.EntityPopupMenuFactory;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualListener;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;
import io.github.mtrevisan.familylegacy.ui.features.FeatureVisibilityService;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.PopupMenuAdapter;
import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;


/**
 * Creates the popup menu tailored for an {@link IndividualPanel} within an {@code EgoNetworkPanel} projection.
 * <p>
 * As in the tree menu, the actions that share a verb are grouped in the submenus <em>Add</em>, <em>Connect</em> and
 * <em>Paste as</em> (only for the ego), and the read-only tools in <em>Analyze</em>.
 * </p>
 */
public class EgoNetworkIndividualPopupMenuFactory implements EntityPopupMenuFactory<IndividualPanel, IndividualListener>{

	private final boolean isEgo;


	public static EgoNetworkIndividualPopupMenuFactory createForEgo(){
		return new EgoNetworkIndividualPopupMenuFactory(true);
	}

	public static EgoNetworkIndividualPopupMenuFactory createForChild(){
		return new EgoNetworkIndividualPopupMenuFactory(false);
	}


	private EgoNetworkIndividualPopupMenuFactory(final boolean isEgo){
		this.isEgo = isEgo;
	}


	@Override
	public JPopupMenu createPopupMenu(final IndividualPanel panel, final IndividualListener listener,
			final FLEFModel model){
		final JMenuItem editItem = new JMenuItem(I18N.t("menu.individual.edit.individual"), 'E');
		final JMenuItem draftStoryItem = new JMenuItem(I18N.t("menu.individual.draft_story"));
		editItem.setAccelerator(ShortcutRegistry.EDIT_SELECTION_INDIVIDUAL.keyStroke());
		final JMenu addMenu = (isEgo? new JMenu(I18N.t("menu.individual.submenu.add")): null);
		final JMenuItem addPartnerItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.partner")): null);
		final JMenuItem addParentItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.parent")): null);
		final JMenuItem addChildItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.child")): null);
		final JMenu connectMenu = (isEgo? new JMenu(I18N.t("menu.individual.submenu.connect")): null);
		final JMenuItem connectPartnerItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.partner")): null);
		final JMenuItem connectParentItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.parent")): null);
		final JMenuItem connectChildItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.child")): null);
		final JMenu pasteAsMenu = (isEgo? new JMenu(I18N.t("menu.individual.submenu.paste_as")): null);
		final JMenuItem pasteAsPartnerItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.as.partner")): null);
		final JMenuItem pasteAsParentItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.as.parent")): null);
		final JMenuItem pasteAsChildItem = (isEgo? new JMenuItem(I18N.t("menu.individual.sub.as.child")): null);
		if(isEgo){
			addMenu.setMnemonic('A');
			connectMenu.setMnemonic('C');
		}
		final JMenuItem deleteItem = new JMenuItem(I18N.t("menu.individual.delete"), 'D');
		final JMenuItem pasteItem = new JMenuItem(I18N.t("menu.individual.paste"), 'P');
		final JMenuItem unlinkItem = new JMenuItem(I18N.t("menu.individual.unlink.relationships"), 'U');
		final JMenu analyzeMenu = new JMenu(I18N.t("menu.individual.submenu.analyze"));
		final JMenuItem careerItem = new JMenuItem(I18N.t("menu.individual.group_career"));
		final JMenuItem provenanceItem = new JMenuItem(I18N.t("menu.source_citation.provenance"));
		final JMenuItem explainItem = new JMenuItem(I18N.t("menu.individual.explain"));
		final JMenuItem loopsItem = new JMenuItem(I18N.t("menu.individual.consanguinity_loops"));
		final JMenuItem relativesItem = new JMenuItem(I18N.t("menu.individual.relatives"));
		final JMenuItem timelineItem = new JMenuItem(I18N.t("menu.event.historical_timeline"));
		final QuickViewsMenu relatedMenu = new QuickViewsMenu(panel, listener, model);

		// Evaluate item states right before display
		final JPopupMenu popup = new JPopupMenu();
		popup.addPopupMenuListener(new PopupMenuAdapter(){
			@Override
			public void popupMenuWillBecomeVisible(final PopupMenuEvent e){
				//the provenance (citation by citation, with stance and evidence) is offered from the standard level, as in the menu bar
				provenanceItem.setVisible(FeatureVisibilityService.shared().isVisible(new ProvenanceTool().minimumLevel()));
				explainItem.setVisible(FeatureVisibilityService.shared().isVisible(new EvidenceTraceTool().minimumLevel()));
				draftStoryItem.setVisible(FeatureVisibilityService.shared().isVisible(new DraftStoryTool().minimumLevel()));
				final IndividualSummary data = panel.getData();
				final boolean hasData = (data != null && !data.isEmpty());
				final boolean hasIndividuals = model.hasRecordsByType(IndividualHandler.TYPE);

				final ToolContext context = ToolContexts.withMutator(model, listener, panel, null);

				// Update paste item state and title based on clipboard content
				final boolean canPaste = (!hasData && PopupMenuHelper.isPasteAllowed(model, panel) && context.canPaste());
				pasteItem.setEnabled(canPaste);
				if(canPaste){
					final String clippedName = context.getClippedRecordDisplayText();
					pasteItem.setText(I18N.tf("menu.individual.paste.here", clippedName));
				}
				else
					pasteItem.setText(I18N.t("menu.individual.paste"));

				// Enable/disable menu options depending on entity existence and capabilities
				editItem.setEnabled(hasData);
				draftStoryItem.setEnabled(hasData);
				//the same condition of the tree menu: anything that refers to the individual, not only what the box shows
				unlinkItem.setEnabled(hasData && (data.hasParents() || data.hasPartner() || data.hasChildren()
					|| UnlinkIndividualRelationshipsTool.hasLinks(model, data.getId())));
				careerItem.setEnabled(hasData);
				//both read the selected individual: on an empty box there is nothing to show
				provenanceItem.setEnabled(hasData);
				explainItem.setEnabled(hasData);
				loopsItem.setEnabled(hasData);
				relativesItem.setEnabled(hasData);
				timelineItem.setEnabled(hasData);
				if(isEgo){
					addPartnerItem.setEnabled(hasData);
					addParentItem.setEnabled(hasData && data.getParentCount() < 2);
					connectPartnerItem.setEnabled(hasData && hasIndividuals);
					connectParentItem.setEnabled(hasData && hasIndividuals && data.getParentCount() < 2);
					addChildItem.setEnabled(hasData && panel.isEnableAddChildMenu());
					connectChildItem.setEnabled(hasData && hasIndividuals && panel.isEnableAddChildMenu());
					final ToolContext selected = (hasData? ToolContexts.withMutator(model, listener, panel, data.getId()): null);
					pasteAsPartnerItem.setEnabled(hasData && new PasteAsPartnerTool().isEnabled(selected));
					pasteAsParentItem.setEnabled(hasData && data.getParentCount() < 2 && new PasteAsParentTool().isEnabled(selected));
					pasteAsChildItem.setEnabled(hasData && new PasteAsChildTool().isEnabled(selected));

					PopupMenuHelper.syncSubmenuState(addMenu);
					PopupMenuHelper.syncSubmenuState(connectMenu);
					PopupMenuHelper.syncSubmenuState(pasteAsMenu);
				}
				deleteItem.setEnabled(hasData);
				PopupMenuHelper.syncSubmenuState(analyzeMenu);
				relatedMenu.update(model, listener, panel, (hasData? data.getId(): null));
			}
		});

		// Add menu items with their bound callbacks
		PopupMenuHelper.addMenuItem(popup, editItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new EditIndividualTool()
				.run(context);
		});
		PopupMenuHelper.addMenuItem(popup, draftStoryItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new DraftStoryTool()
				.run(context);
		});
		if(isEgo){
			PopupMenuHelper.addMenuItem(addMenu, addPartnerItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new AddPartnerTool()
					.run(context);
			});
			PopupMenuHelper.addMenuItem(addMenu, addParentItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new AddParentTool()
					.run(context);
			});
			PopupMenuHelper.addMenuItem(addMenu, addChildItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new AddChildTool()
					.run(context);
			});
			popup.add(addMenu);

			PopupMenuHelper.addMenuItem(connectMenu, connectPartnerItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new ConnectPartnerTool()
					.run(context);
			});
			PopupMenuHelper.addMenuItem(connectMenu, connectParentItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new ConnectParentTool()
					.run(context);
			});
			PopupMenuHelper.addMenuItem(connectMenu, connectChildItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new ConnectChildTool()
					.run(context);
			});
			popup.add(connectMenu);

			PopupMenuHelper.addMenuItem(pasteAsMenu, pasteAsPartnerItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new PasteAsPartnerTool()
					.run(context);
			});
			PopupMenuHelper.addMenuItem(pasteAsMenu, pasteAsParentItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new PasteAsParentTool()
					.run(context);
			});
			PopupMenuHelper.addMenuItem(pasteAsMenu, pasteAsChildItem, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new PasteAsChildTool()
					.run(context);
			});
			popup.add(pasteAsMenu);
		}
		popup.addSeparator();
		PopupMenuHelper.addMenuItem(popup, pasteItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, null);
			new PasteIndividualTool()
				.run(context);
		});
		PopupMenuHelper.addMenuItem(popup, unlinkItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new UnlinkIndividualRelationshipsTool()
				.run(context);
		});
		popup.addSeparator();
		PopupMenuHelper.addMenuItem(analyzeMenu, careerItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new IndividualCareerTool()
				.run(context);
		});
		PopupMenuHelper.addMenuItem(analyzeMenu, provenanceItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new ProvenanceTool()
				.run(context);
		});
		PopupMenuHelper.addMenuItem(analyzeMenu, explainItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new EvidenceTraceTool()
				.run(context);
		});
		PopupMenuHelper.addMenuItem(analyzeMenu, loopsItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new ConsanguinityLoopsTool()
				.run(context);
		});
		PopupMenuHelper.addMenuItem(analyzeMenu, relativesItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new RelativesTool()
				.run(context);
		});
		PopupMenuHelper.addMenuItem(analyzeMenu, timelineItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new HistoricalTimelineTool()
				.run(context);
		});
		popup.add(analyzeMenu);
		relatedMenu.addTo(popup);
		popup.addSeparator();
		PopupMenuHelper.addMenuItem(popup, deleteItem, panel, record -> {
			final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
			new DeleteIndividualTool()
				.run(context);
		});

		return popup;
	}

}

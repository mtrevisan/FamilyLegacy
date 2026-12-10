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
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.PopupMenuHelper;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContexts;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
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
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.RelocateIndividualTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.UnlinkIndividualRelationshipsTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.provenance.EvidenceTraceTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.provenance.ProvenanceTool;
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
import java.util.function.Supplier;


/**
 * Builds the popup menu of an individual box, shared by the biological tree and the ego network projections.
 * <p>
 * The actions that share a verb are grouped in the submenus <em>Add</em>, <em>Connect</em> and <em>Paste as</em>, and the
 * read-only tools in <em>Analyze</em>.
 * The two projections differ only in whether the relationship submenus are offered and in the <em>Relocate</em> entry.
 * </p>
 */
final class IndividualPopupMenuBuilder{

	private final boolean relationshipMenus;
	private final boolean relocate;

	private final IndividualPanel panel;
	private final IndividualListener listener;
	private final FLEFModel model;


	/**
	 * @param relationshipMenus	Whether the <em>Add</em>, <em>Connect</em> and <em>Paste as</em> submenus are offered.
	 * @param relocate	Whether the <em>Relocate</em> entry (and the shortcut of <em>Delete</em>) is offered.
	 */
	static JPopupMenu build(final boolean relationshipMenus, final boolean relocate, final IndividualPanel panel,
			final IndividualListener listener, final FLEFModel model){
		return new IndividualPopupMenuBuilder(relationshipMenus, relocate, panel, listener, model)
			.build();
	}


	private IndividualPopupMenuBuilder(final boolean relationshipMenus, final boolean relocate, final IndividualPanel panel,
			final IndividualListener listener, final FLEFModel model){
		this.relationshipMenus = relationshipMenus;
		this.relocate = relocate;
		this.panel = panel;
		this.listener = listener;
		this.model = model;
	}


	private JPopupMenu build(){
		final JMenuItem editItem = new JMenuItem(I18N.t("menu.individual.edit.individual"), 'E');
		editItem.setAccelerator(ShortcutRegistry.EDIT_SELECTION_INDIVIDUAL.keyStroke());
		final JMenuItem draftStoryItem = new JMenuItem(I18N.t("menu.individual.draft_story"));

		final JMenu addMenu = submenu("menu.individual.submenu.add", 'A');
		final JMenuItem addPartnerItem = item("menu.individual.sub.partner");
		final JMenuItem addParentItem = item("menu.individual.sub.parent");
		final JMenuItem addChildItem = item("menu.individual.sub.child");
		final JMenu connectMenu = submenu("menu.individual.submenu.connect", 'C');
		final JMenuItem connectPartnerItem = item("menu.individual.sub.partner");
		final JMenuItem connectParentItem = item("menu.individual.sub.parent");
		final JMenuItem connectChildItem = item("menu.individual.sub.child");
		final JMenu pasteAsMenu = submenu("menu.individual.submenu.paste_as", '\0');
		final JMenuItem pasteAsPartnerItem = item("menu.individual.sub.as.partner");
		final JMenuItem pasteAsParentItem = item("menu.individual.sub.as.parent");
		final JMenuItem pasteAsChildItem = item("menu.individual.sub.as.child");

		final JMenuItem relocateItem = new JMenuItem(I18N.t("menu.individual.relocate"), 'R');
		relocateItem.setAccelerator(ShortcutRegistry.EDIT_RELOCATE_INDIVIDUAL.keyStroke());
		final JMenuItem pasteItem = new JMenuItem(I18N.t("menu.individual.paste"), 'P');
		final JMenuItem deleteItem = new JMenuItem(I18N.t("menu.individual.delete"), 'D');
		if(relocate)
			deleteItem.setAccelerator(ShortcutRegistry.EDIT_DELETE_INDIVIDUAL.keyStroke());
		final JMenuItem unlinkItem = new JMenuItem(I18N.t("menu.individual.unlink.relationships"), 'U');

		final JMenu analyzeMenu = new JMenu(I18N.t("menu.individual.submenu.analyze"));
		final JMenuItem careerItem = item("menu.individual.group_career");
		final JMenuItem provenanceItem = item("menu.source_citation.provenance");
		final JMenuItem explainItem = item("menu.individual.explain");
		final JMenuItem loopsItem = item("menu.individual.consanguinity_loops");
		final JMenuItem relativesItem = item("menu.individual.relatives");
		final JMenuItem timelineItem = item("menu.event.historical_timeline");
		final QuickViewsMenu relatedMenu = new QuickViewsMenu(panel, listener, model);

		final JPopupMenu popup = new JPopupMenu();
		popup.addPopupMenuListener(new PopupMenuAdapter(){
			@Override
			public void popupMenuWillBecomeVisible(final PopupMenuEvent e){
				//the provenance (citation by citation, with stance and evidence) is offered from the standard level, as in the menu bar
				provenanceItem.setVisible(isVisible(new ProvenanceTool()));
				explainItem.setVisible(isVisible(new EvidenceTraceTool()));
				draftStoryItem.setVisible(isVisible(new DraftStoryTool()));
				final IndividualSummary data = panel.getData();
				final boolean hasData = (data != null && !data.isEmpty());
				final boolean hasIndividuals = model.hasRecordsByType(IndividualHandler.TYPE);

				final ToolContext context = ToolContexts.withMutator(model, listener, panel, null);

				//update paste item state and title based on clipboard content
				final boolean canPaste = (!hasData && PopupMenuHelper.isPasteAllowed(model, panel) && context.canPaste());
				pasteItem.setEnabled(canPaste);
				if(canPaste)
					pasteItem.setText(I18N.tf("menu.individual.paste.here", context.getClippedRecordDisplayText()));
				else
					pasteItem.setText(I18N.t("menu.individual.paste"));

				editItem.setEnabled(hasData);
				draftStoryItem.setEnabled(hasData);
				if(relationshipMenus){
					final boolean canAddParent = (hasData && data.getParentCount() < 2);
					final boolean canAddChild = (hasData && panel.isEnableAddChildMenu());
					//a partner can always be added (a person may have several); a parent only while one of the two is missing
					addPartnerItem.setEnabled(hasData);
					addParentItem.setEnabled(canAddParent);
					addChildItem.setEnabled(canAddChild);
					connectPartnerItem.setEnabled(hasData && hasIndividuals);
					connectParentItem.setEnabled(canAddParent && hasIndividuals);
					connectChildItem.setEnabled(canAddChild && hasIndividuals);
					final ToolContext selected = (hasData? ToolContexts.withMutator(model, listener, panel, data.getId()): null);
					pasteAsPartnerItem.setEnabled(hasData && new PasteAsPartnerTool().isEnabled(selected));
					pasteAsParentItem.setEnabled(canAddParent && new PasteAsParentTool().isEnabled(selected));
					pasteAsChildItem.setEnabled(hasData && new PasteAsChildTool().isEnabled(selected));

					PopupMenuHelper.syncSubmenuState(addMenu);
					PopupMenuHelper.syncSubmenuState(connectMenu);
					PopupMenuHelper.syncSubmenuState(pasteAsMenu);
				}
				relocateItem.setEnabled(hasData);
				deleteItem.setEnabled(hasData);
				//anything that refers to the individual, not only what the box shows
				unlinkItem.setEnabled(hasData && (data.hasParents() || data.hasPartner() || data.hasChildren()
					|| UnlinkIndividualRelationshipsTool.hasLinks(model, data.getId())));
				//the analysis tools read the selected individual: on an empty box there is nothing to show
				careerItem.setEnabled(hasData);
				provenanceItem.setEnabled(hasData);
				explainItem.setEnabled(hasData);
				loopsItem.setEnabled(hasData);
				relativesItem.setEnabled(hasData);
				timelineItem.setEnabled(hasData);

				PopupMenuHelper.syncSubmenuState(analyzeMenu);
				relatedMenu.update(model, listener, panel, (hasData? data.getId(): null));
			}
		});

		bind(popup, editItem, EditIndividualTool::new);
		bind(popup, draftStoryItem, DraftStoryTool::new);
		if(relationshipMenus){
			bind(addMenu, addPartnerItem, AddPartnerTool::new);
			bind(addMenu, addParentItem, AddParentTool::new);
			bind(addMenu, addChildItem, AddChildTool::new);
			popup.add(addMenu);

			bind(connectMenu, connectPartnerItem, ConnectPartnerTool::new);
			bind(connectMenu, connectParentItem, ConnectParentTool::new);
			bind(connectMenu, connectChildItem, ConnectChildTool::new);
			popup.add(connectMenu);

			bind(pasteAsMenu, pasteAsPartnerItem, PasteAsPartnerTool::new);
			bind(pasteAsMenu, pasteAsParentItem, PasteAsParentTool::new);
			bind(pasteAsMenu, pasteAsChildItem, PasteAsChildTool::new);
			popup.add(pasteAsMenu);
		}
		popup.addSeparator();
		if(relocate)
			bind(popup, relocateItem, RelocateIndividualTool::new);
		//the paste goes to the (empty) box itself, not to the individual it shows
		PopupMenuHelper.addMenuItem(popup, pasteItem, panel, record -> run(new PasteIndividualTool(), null));
		bind(popup, unlinkItem, UnlinkIndividualRelationshipsTool::new);
		popup.addSeparator();
		bind(analyzeMenu, careerItem, IndividualCareerTool::new);
		bind(analyzeMenu, provenanceItem, ProvenanceTool::new);
		bind(analyzeMenu, explainItem, EvidenceTraceTool::new);
		bind(analyzeMenu, loopsItem, ConsanguinityLoopsTool::new);
		bind(analyzeMenu, relativesItem, RelativesTool::new);
		bind(analyzeMenu, timelineItem, HistoricalTimelineTool::new);
		popup.add(analyzeMenu);
		relatedMenu.addTo(popup);
		popup.addSeparator();
		bind(popup, deleteItem, DeleteIndividualTool::new);

		return popup;
	}

	private static boolean isVisible(final ToolOperation tool){
		return FeatureVisibilityService.shared().isVisible(tool.minimumLevel());
	}

	private static JMenuItem item(final String key){
		return new JMenuItem(I18N.t(key));
	}

	private static JMenu submenu(final String key, final char mnemonic){
		final JMenu menu = new JMenu(I18N.t(key));
		if(mnemonic != '\0')
			menu.setMnemonic(mnemonic);
		return menu;
	}

	private void bind(final JPopupMenu popup, final JMenuItem item, final Supplier<? extends ToolOperation> tool){
		PopupMenuHelper.addMenuItem(popup, item, panel, record -> run(tool.get(), idOf(record)));
	}

	private void bind(final JMenu submenu, final JMenuItem item, final Supplier<? extends ToolOperation> tool){
		PopupMenuHelper.addMenuItem(submenu, item, panel, record -> run(tool.get(), idOf(record)));
	}

	private void run(final ToolOperation tool, final String individualId){
		tool.run(ToolContexts.withMutator(model, listener, panel, individualId));
	}

	private static String idOf(final FLEFRecord record){
		return (record != null? record.getId(): null);
	}

}

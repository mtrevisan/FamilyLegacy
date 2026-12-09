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
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.search.query.QuickViews;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.PopupMenuHelper;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContexts;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.QuickViewTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualListener;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import java.util.EnumMap;
import java.util.Map;


/**
 * The <em>Related</em> submenu of the popup menu of an individual box: the quick views ("who else has the same surname, was born in the
 * same place...") of the individual in the box. An entry is enabled only if the individual has what it asks (a surname, a birth place...).
 */
final class QuickViewsMenu{

	private final JMenu menu = new JMenu(I18N.t("menu.individual.submenu.related"));
	private final Map<QuickViews.Kind, JMenuItem> items = new EnumMap<>(QuickViews.Kind.class);


	QuickViewsMenu(final IndividualPanel panel, final IndividualListener listener, final FLEFModel model){
		for(final QuickViews.Kind kind : QuickViews.Kind.values()){
			final JMenuItem item = new JMenuItem(QuickViewTool.label(kind));
			items.put(kind, item);
			PopupMenuHelper.addMenuItem(menu, item, panel, record -> {
				final ToolContext context = ToolContexts.withMutator(model, listener, panel, record.getId());
				new QuickViewTool(kind)
					.run(context);
			});
		}
	}


	/** Adds the submenu to the popup. */
	void addTo(final JPopupMenu popup){
		popup.add(menu);
	}


	/**
	 * Enables the entries that the individual can be asked, and the submenu if there is any.
	 *
	 * @param model	The model.
	 * @param listener	The listener of the panel.
	 * @param panel	The panel.
	 * @param individualId	The identifier of the individual in the box, {@code null} if the box is empty.
	 */
	void update(final FLEFModel model, final IndividualListener listener, final IndividualPanel panel, final String individualId){
		final ToolContext context = (individualId != null? ToolContexts.withMutator(model, listener, panel, individualId): null);
		for(final Map.Entry<QuickViews.Kind, JMenuItem> entry : items.entrySet())
			entry.getValue()
				.setEnabled(context != null && new QuickViewTool(entry.getKey()).isEnabled(context));
		PopupMenuHelper.syncSubmenuState(menu);
	}

}

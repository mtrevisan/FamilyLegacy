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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.EntityPopupMenuFactory;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualListener;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;

import javax.swing.JPopupMenu;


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
		return IndividualPopupMenuBuilder.build(isEgo, false, panel, listener, model);
	}

}

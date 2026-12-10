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
import io.github.mtrevisan.familylegacy.tree.EntityListener;
import io.github.mtrevisan.familylegacy.tree.ProjectionMutator;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDispatcher;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.EntityPopupMenuFactory;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualListener;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;

import javax.swing.JPanel;
import javax.swing.JPopupMenu;


/**
 * Creates the popup menu for individual boxes used within the biological tree projection ({@code IndividualTreePanel}).
 * <p>
 * The menu is kept short: the actions that share a verb are grouped in the submenus <em>Add</em>, <em>Connect</em> and
 * <em>Paste as</em>, and the read-only tools in <em>Analyze</em>.
 * </p>
 */
public class EntityTreePopupMenuFactory implements EntityPopupMenuFactory<IndividualPanel, IndividualListener>{

	@Override
	public JPopupMenu createPopupMenu(final IndividualPanel panel, final IndividualListener listener,
			final FLEFModel model){
		return IndividualPopupMenuBuilder.build(true, true, panel, listener, model);
	}

	/**
	 * Builds a {@link ToolContext} whose dispatcher exposes the projection
	 * mutator obtained from the listener. Tools that mutate the
	 * relationship graph ({@code UnlinkRelationshipsTool},
	 * {@code DeleteIndividualTool}, {@code PasteIndividualTool}, ...) rely
	 * on this dispatcher to invalidate the shared repository and tree
	 * caches after the mutation; without it, they fall back to a direct
	 * model mutation that leaves the caches stale and the tree drawing
	 * outdated connections.
	 */
	static ToolContext toolContext(final FLEFModel model, final EntityListener listener, final JPanel panel,
			final String entityId){
		return new ToolContext(model, entityId, panel, new ToolDispatcher(){
			@Override
			public ProjectionMutator getMutator(){
				return listener.getMutator();
			}
		});
	}

}

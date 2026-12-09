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
package io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import io.github.mtrevisan.familylegacy.search.query.QuickViews;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.helpers.QuickViewHost;

import java.awt.Window;
import java.util.Locale;


/**
 * A quick view of the selected individual: who else has the same surname, was born in the same place or year, is cited in the same
 * source. It opens the advanced search with the question filled in and answered, so the user can refine or save it.
 */
public final class QuickViewTool implements ToolOperation{

	private final QuickViews.Kind kind;


	public QuickViewTool(final QuickViews.Kind kind){
		this.kind = kind;
	}


	/** @return	The label of the entry of a kind of quick view. */
	public static String label(final QuickViews.Kind kind){
		return I18N.t("menu.individual.related." + kind.name().toLowerCase(Locale.ROOT));
	}

	@Override
	public String getName(){
		return label(kind);
	}

	@Override
	public void run(final ToolContext context){
		final QueryNode query = queryOf(context);
		final Window owner = context.owner();
		if(query != null && owner instanceof QuickViewHost host)
			host.openQuickView(query);
	}

	@Override
	public boolean isEnabled(final ToolContext context){
		return (context != null && context.hasSelectedIndividual() && queryOf(context) != null);
	}


	private QueryNode queryOf(final ToolContext context){
		final String id = context.selectedEntityId();
		final FLEFRecord individual = (id != null? context.model().getRecordById(id): null);
		return QuickViews.of(context.model(), individual, kind);
	}

}

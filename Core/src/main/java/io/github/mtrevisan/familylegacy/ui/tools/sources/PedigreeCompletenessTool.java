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
package io.github.mtrevisan.familylegacy.ui.tools.sources;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;

import java.util.List;


/**
 * The pedigree completeness matrix: how much of the ancestry of an individual is known and how well it is proven, generation by
 * generation, and what to look for next (see {@link io.github.mtrevisan.familylegacy.reports.PedigreeCompleteness}). It starts from the
 * selected individual, else from the root of the tree on view, else from the first individual of the file; the individual can be changed
 * in the window. The tool does not modify the model.
 */
public final class PedigreeCompletenessTool implements ToolOperation{

	@Override
	public UxLevel minimumLevel(){
		return UxLevel.STANDARD;
	}

	@Override
	public String getName(){
		return I18N.t("menu.source_citation.pedigree_completeness");
	}

	@Override
	public void run(final ToolContext context){
		new PedigreeCompletenessDialog(context.owner(), context.model(), startingIndividual(context))
			.setVisible(true);
	}

	/** @return	The identifier of the selected individual, else of the first root of the tree, else of the first individual of the file. */
	private static String startingIndividual(final ToolContext context){
		if(context.hasSelectedIndividual())
			return context.selectedEntityId();

		final String root = context.dispatcher().getRootIds()[0];
		if(root != null && IndividualHandler.isOfType(context.model().getRecordById(root)))
			return root;

		final List<FLEFRecord> individuals = context.model().getRecordsByType(IndividualReader.TYPE);
		return (individuals.isEmpty()? null: individuals.getFirst().getId());
	}

	@Override
	public boolean isEnabled(final ToolContext context){
		return (context != null && context.hasAnyIndividuals());
	}

}

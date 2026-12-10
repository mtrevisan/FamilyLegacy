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
package io.github.mtrevisan.familylegacy.ui.tools.context;

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.ContextImpactReader;
import io.github.mtrevisan.familylegacy.io.model.readers.CulturalNormReader;
import io.github.mtrevisan.familylegacy.io.model.readers.HistoricEventReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.research.ContextTreeBuilder;
import io.github.mtrevisan.familylegacy.research.ResearchHelper;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.ContextImpactRecordDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.ContextImpactHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.CulturalNormHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HistoricEventHandler;
import io.github.mtrevisan.familylegacy.ui.tools.RecordBoardDialog;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import java.awt.Dimension;
import java.util.List;
import java.util.Locale;


/**
 * Single panel that shows the historical and cultural context as a tree: historic events and cultural norms, each with the
 * impacts it has on the records it influences.
 * <p>
 * The tree is built by {@link ContextTreeBuilder}. Selecting a node shows the details of its record on the right;
 * double-clicking it (or pressing <em>Edit</em>) opens the usual record editor, and the tree is rebuilt after a save,
 * keeping the selection. With a context (or one of its impacts) selected, <em>New &gt; Impact of the selected context</em>
 * opens a new impact whose context is already filled. The filter field keeps only the branches whose text matches.
 */
public final class ContextBoardDialog extends RecordBoardDialog<ContextTreeBuilder.Kind, ContextTreeBuilder.Node>{

	private final JMenuItem selectedContextItem = new JMenuItem(I18N.t("menu.item.selected_impact"));


	public ContextBoardDialog(final ToolContext context){
		super(context, I18N.t("dialog.context_board.title"), "border.context_tree", new Dimension(1100, 640));

		init();
	}


	@Override
	protected List<ContextTreeBuilder.Node> buildForest(final FLEFModel model){
		return ContextTreeBuilder.build(model);
	}

	@Override
	protected void fillNewMenu(final JPopupMenu menu){
		menu.add(newItem(I18N.t("confirmation.exist_record.historic_event"), ContextTreeBuilder.Kind.HISTORIC_EVENT));
		menu.add(newItem(I18N.t("confirmation.exist_record.cultural_norm"), ContextTreeBuilder.Kind.CULTURAL_NORM));
		menu.add(newItem(I18N.t("confirmation.exist_record.context_impact"), ContextTreeBuilder.Kind.IMPACT));
		selectedContextItem.addActionListener(e -> openNewImpact(selectedContext()));
		menu.add(selectedContextItem);
	}

	@Override
	protected void beforeNewMenuShown(){
		selectedContextItem.setEnabled(selectedContext() != null);
	}

	/** The selected context, or the context of the selected impact; {@code null} if neither is selected. */
	private FLEFRecord selectedContext(){
		return selectedRecordOrAncestor(node -> node.kind().isContext());
	}

	@Override
	protected String statusText(final List<ContextTreeBuilder.Node> shownRoots){
		int contexts = 0;
		for(final ContextTreeBuilder.Node node : shownRoots)
			for(final ContextTreeBuilder.Node child : node.children())
				if(child.kind().isContext())
					contexts ++;
		return I18N.tf("status.contexts", contexts);
	}


	/* ======================================================================
	 *                          Editing
	 * ====================================================================== */

	@Override
	protected RecordDialog createEditor(final ContextTreeBuilder.Kind kind, final FLEFRecord record){
		final FLEFModel model = context.model();
		return switch(kind){
			case HISTORIC_EVENT -> (record == null
				? HistoricEventHandler.getInstance().createNewDialog(this, model)
				: HistoricEventHandler.getInstance().createEditDialog(this, model, record));
			case CULTURAL_NORM -> (record == null
				? CulturalNormHandler.getInstance().createNewDialog(this, model)
				: CulturalNormHandler.getInstance().createEditDialog(this, model, record));
			case IMPACT -> (record == null
				? ContextImpactHandler.getInstance().createNewDialog(this, model)
				: ContextImpactHandler.getInstance().createEditDialog(this, model, record));
			case HISTORIC_EVENTS, CULTURAL_NORMS, ORPHANS -> null;
		};
	}

	private void openNewImpact(final FLEFRecord contextRecord){
		if(contextRecord != null)
			show(ContextImpactRecordDialog.createNew(this, context.model())
				.withContext(contextRecord));
	}

	@Override
	protected String deleteMessage(final ContextTreeBuilder.Node node){
		String message = I18N.tf("confirmation.delete.context_record.message",
			I18N.t("confirmation.exist_record." + node.record().getTag().toLowerCase(Locale.ROOT)), node.label());
		//the impacts of a context are not deleted with it: they are left under "(no context)"
		if(node.kind().isContext() && !node.children().isEmpty())
			message += "\n\n" + I18N.tf("confirmation.delete.context_record.orphaned", node.children().size());
		return message;
	}


	/* ======================================================================
	 *                          Details
	 * ====================================================================== */

	@Override
	protected String describe(final ContextTreeBuilder.Node node){
		if(node == null)
			return (isTreeEmpty() && searchBox.isBlank()? I18N.t("text.context.empty"): StringUtils.EMPTY);
		final FLEFRecord record = node.record();
		if(record == null)
			return switch(node.kind()){
				case ORPHANS -> I18N.t("text.context.description.orphans");
				case HISTORIC_EVENTS -> I18N.t("text.context.description.historic_events");
				default -> I18N.t("text.context.description.cultural_norms");
			};

		final FLEFModel model = context.model();

		final StringBuilder sb = new StringBuilder();
		switch(node.kind()){
			case HISTORIC_EVENT -> {
				append(sb, "title", HistoricEventReader.extractTitle(record));
				append(sb, "type", HistoricEventReader.extractType(record));
				append(sb, "date", EventHelper.dateText(record, HistoricEventReader.TAG_DATE));
				append(sb, "place", EventSummary.placeName(record, model));
				append(sb, "confidence", ResearchHelper.firstTextValue(record, HistoricEventReader.TAG_CONFIDENCE));
				appendImpacts(sb, node);
			}
			case CULTURAL_NORM -> {
				append(sb, "title", CulturalNormReader.extractTitle(record));
				append(sb, "type", CulturalNormReader.extractType(record));
				append(sb, "place", EventSummary.placeName(record, model));
				append(sb, "valid_from", EventHelper.dateText(record, CulturalNormReader.TAG_VALID_FROM));
				append(sb, "valid_to", EventHelper.dateText(record, CulturalNormReader.TAG_VALID_TO));
				append(sb, "confidence", ResearchHelper.firstTextValue(record, CulturalNormReader.TAG_CONFIDENCE));
				appendImpacts(sb, node);
			}
			case IMPACT -> {
				append(sb, "impact", node.label());
				append(sb, "impact_type", ContextImpactReader.extractImpactType(record));
				append(sb, "rationale", ResearchHelper.firstTextValue(record, ContextImpactReader.TAG_RATIONALE));
				append(sb, "confidence", ResearchHelper.firstTextValue(record, ContextImpactReader.TAG_CONFIDENCE));
			}
			case HISTORIC_EVENTS, CULTURAL_NORMS, ORPHANS -> {}
		}
		append(sb, "id", record.getId());
		return sb.toString();
	}

	/** The records a context acts on, one per line: what the user wants to know of a context besides its own data. */
	private static void appendImpacts(final StringBuilder sb, final ContextTreeBuilder.Node node){
		if(node.children().isEmpty())
			return;

		sb.append(I18N.l("text.context.field.impacts"))
			.append(StringUtils.LF);
		for(final ContextTreeBuilder.Node impact : node.children())
			sb.append("\u2022 ")
				.append(impact.label())
				.append(StringUtils.LF);
		sb.append(StringUtils.LF);
	}

	private static void append(final StringBuilder sb, final String field, final String value){
		if(StringUtils.isNotBlank(value))
			sb.append(I18N.l("text.context.field." + field))
				.append(": ")
				.append(value)
				.append("\n\n");
	}

}

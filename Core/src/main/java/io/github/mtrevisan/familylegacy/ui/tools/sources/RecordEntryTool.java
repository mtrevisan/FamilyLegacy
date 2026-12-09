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
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.quickentry.FamilyQuickEntry;
import io.github.mtrevisan.familylegacy.quickentry.RecordEntry;
import io.github.mtrevisan.familylegacy.tree.ProjectionMutator;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.components.quickentry.RecordEntryDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;
import io.github.mtrevisan.familylegacy.ui.helpers.StatusMessages;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


/**
 * Opens the form of a record of a register: the event, the people it names with their roles, the citation with the transcript and the scan,
 * written in one step (see {@link RecordEntry}). The records are added to the file, then the relationships that link the people through
 * the view that is open, so that it is up to date; the whole entry is one step of Undo.
 */
public final class RecordEntryTool implements ToolOperation{

	@Override
	public String getName(){
		return I18N.t("menu.source.record_entry");
	}

	@Override
	public void run(final ToolContext context){
		final FLEFModel model = context.model();
		if(model == null)
			return;

		final String selectedId = (context.hasSelectedIndividual()? context.selectedEntityId(): null);
		RecordEntryDialog.show(context.owner(), model, input -> commit(context, model, selectedId, input));
	}

	/**
	 * Writes a record and links its people.
	 *
	 * @return	What was written, {@code null} if there was nothing to write.
	 * @throws IllegalArgumentException	If the record cannot be written (nothing was added).
	 */
	private static RecordEntryDialog.Entered commit(final ToolContext context, final FLEFModel model, final String selectedId,
			final RecordEntry.Input input){
		final RecordEntry.Created created = RecordEntry.create(model, input);
		if(created == null)
			return null;

		//the relationships are created through the view, which keeps what it needs to know about them
		final ProjectionMutator mutator = context.mutator();
		if(mutator != null){
			for(final FamilyQuickEntry.Relationship relationship : created.relationships()){
				final List<FLEFRecord> citation = (created.citation() != null? List.of(created.citation().toRecord()): List.of());
				mutator.createRelationship(relationship.subjectId(), relationship.targetId(), relationship.type(), citation);
			}
			if(created.firstId() != null)
				mutator.invalidateAndNotifyTreeChanged(selectedId != null? selectedId: created.firstId());
		}
		else
			RecordEntry.addRelationships(model, created);

		//a person that is shown stays where it is
		if(selectedId == null && created.firstId() != null)
			context.loadRoot(created.firstId());

		final String summary = summary(model, created);
		StatusMessages.shared()
			.show(summary);
		return new RecordEntryDialog.Entered(created.sourceId(), summary, created.people());
	}

	/**
	 * @param model	The model that the records were added to.
	 * @param created	What was written.
	 * @return	What the entry wrote in words (the people, the events, the places, the relationships), and that Undo takes it back.
	 */
	static String summary(final FLEFModel model, final RecordEntry.Created created){
		int people = 0;
		int events = 0;
		int places = 0;
		for(final String id : created.recordIds()){
			final FLEFRecord record = model.getRecordById(id);
			if(record == null || record.getTag() == null)
				continue;

			switch(record.getTag().toLowerCase(Locale.ROOT)){
				case "individual" -> people ++;
				case "event" -> events ++;
				case "place" -> places ++;
				default -> {}
			}
		}

		final List<String> parts = new ArrayList<>(4);
		if(people > 0)
			parts.add(I18N.tf("message.quick_entry.count.people", people));
		if(events > 0)
			parts.add(I18N.tf("message.quick_entry.count.events", events));
		if(places > 0)
			parts.add(I18N.tf("message.quick_entry.count.places", places));
		if(!created.relationships().isEmpty())
			parts.add(I18N.tf("message.quick_entry.count.relationships", created.relationships().size()));
		return I18N.tf("message.record_entry.created", String.join(", ", parts), ShortcutRegistry.EDIT_UNDO.displayKeys());
	}

}

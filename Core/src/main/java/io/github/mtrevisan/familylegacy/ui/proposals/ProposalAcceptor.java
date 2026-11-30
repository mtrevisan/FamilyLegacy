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
package io.github.mtrevisan.familylegacy.ui.proposals;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.proposals.Proposal;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.ConclusionRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.ResearchTaskRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.structures.NoteStructureDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;

import javax.swing.JOptionPane;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;


/**
 * Accepting a proposal means opening the usual editor with its values, and nothing more: the user completes it and confirms, or closes it
 * (ESC), and then nothing was created. It is the same mechanism as the drafts of the Research Assistant.
 * <p>
 * The records the proposal names may have been changed or deleted since it arrived: the ones that are gone are left out (the editor of a
 * note needs its owner, and without it the proposal cannot be accepted).
 * </p>
 */
public final class ProposalAcceptor{

	private ProposalAcceptor(){}


	/**
	 * Opens the editor of the proposal over the window.
	 *
	 * @param owner	The window.
	 * @param model	The file.
	 * @param proposal	The proposal.
	 * @return	Whether the user confirmed the editor, that is whether something was created (the proposal is then done with).
	 */
	public static boolean accept(final Window owner, final FLEFModel model, final Proposal proposal){
		final List<FLEFRecord> records = existing(model, proposal.recordIds());
		return switch(proposal.kind()){
			case TASK -> acceptTask(owner, model, proposal, records);
			case CONCLUSION -> acceptConclusion(owner, model, proposal, records);
			case NOTE -> acceptNote(owner, model, proposal, records);
		};
	}


	private static boolean acceptTask(final Window owner, final FLEFModel model, final Proposal proposal, final List<FLEFRecord> records){
		final ResearchTaskRecordDialog dialog = ResearchTaskRecordDialog.createNew(owner, model)
			.withDraft(proposal.text(), proposal.priority(), List.of())
			.withDueDate(proposal.dueDate())
			.withRationale(proposal.rationale());
		for(final FLEFRecord record : records)
			dialog.withRelated(record);
		dialog.setVisible(true);
		return dialog.isSaved();
	}

	private static boolean acceptConclusion(final Window owner, final FLEFModel model, final Proposal proposal,
			final List<FLEFRecord> records){
		if(records.isEmpty()){
			tell(owner, "proposals.gone");
			return false;
		}

		//the proof status is left blank: the researcher chooses it, and which record is preferred
		final ConclusionRecordDialog dialog = ConclusionRecordDialog.createNew(owner, model)
			.withDraft(null, proposal.text() + "\n\n" + I18N.tf("proposals.proposed_by", proposal.origin(), proposal.rationale()));
		for(final FLEFRecord record : records)
			dialog.withResolvedTarget(record, proposal.title());
		dialog.setVisible(true);
		return dialog.isSaved();
	}

	private static boolean acceptNote(final Window owner, final FLEFModel model, final Proposal proposal, final List<FLEFRecord> records){
		if(records.isEmpty()){
			tell(owner, "proposals.gone");
			return false;
		}

		final NoteStructureDialog dialog = NoteStructureDialog.createNew(owner, model);
		dialog.presetNoteKind(proposal.noteKind());
		dialog.withDraft(proposal.title(), proposal.text());
		dialog.setVisible(true);
		if(!dialog.isSaved() || dialog.getRecord() == null)
			return false;

		attachNote(records.getFirst(), dialog.getRecord());
		return true;
	}

	/**
	 * Adds a note that was written in its editor to the record it belongs to.
	 *
	 * @param owner	The record the note is written in.
	 * @param note	The content of the note (what the editor of the note gave).
	 */
	public static void attachNote(final FLEFRecord owner, final FLEFRecord note){
		final FLEFRecord child = FLEFRecord.createChildWithTag(NoteReader.TAG_NOTE);
		//a copy of each part of the note: the editor keeps its own content
		for(final FLEFRecord part : note.getChildren()){
			final FLEFRecord copy = FLEFRecord.createEmpty();
			part.deepCopyTo(copy);
			child.addChild(copy);
		}
		owner.addChild(child);
	}

	private static List<FLEFRecord> existing(final FLEFModel model, final List<String> ids){
		final List<FLEFRecord> records = new ArrayList<>();
		for(final String id : ids){
			final FLEFRecord record = model.getRecordById(id);
			if(record != null)
				records.add(record);
		}
		return records;
	}

	private static void tell(final Window owner, final String key){
		MessageDialogs.show(owner, I18N.t(key), I18N.t("proposals.title"), JOptionPane.INFORMATION_MESSAGE);
	}

}

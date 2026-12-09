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
package io.github.mtrevisan.familylegacy.dossier;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordChangeSummary;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.quickentry.LifeFactUpdater;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;


/**
 * What of a dossier row can be edited beside the view, in the row itself, instead of in the modal editor of its record: the date and the
 * place of an event, the sex, the value of a part of a name, the text of a note.
 * <p>
 * The rule is the one of {@link LifeFactUpdater}: what is cited is not overwritten here (a name with a source, a part with variants of
 * its spelling, a note with a translation), because the citation, or the variant, would be left pointing at a value that is no longer
 * the one it supports; those rows open the modal editor, where the user settles the matter (two sources that disagree are two
 * assertions, not one overwritten).
 * <p>
 * Every change gives back how to undo it, as {@link LifeFactUpdater.Applied}, and adds an update to the audit of what was changed.
 */
public final class InlineEdits{

	/** What a row is edited as. */
	public enum Kind{

		/** The row cannot be edited in place: it opens the modal editor. */
		NONE,
		/** The date and the place of an event ({@link LifeFactUpdater#update}). */
		EVENT,
		/** The sex ({@link LifeFactUpdater#setSex}). */
		SEX,
		/** The value of a part of a name ({@link #setNamePart}). */
		NAME_PART,
		/** The text of a note ({@link #setNoteText}). */
		NOTE

	}


	private InlineEdits(){}


	/**
	 * @param entry	A row of the dossier.
	 * @return	How the row is edited in place ({@link Kind#NONE} if it is not).
	 */
	public static Kind kindOf(final DossierEntry entry){
		final FLEFRecord record = entry.editRecord();
		if(record == null)
			return Kind.NONE;

		if(entry.isNamePart())
			return (entry.part() != null && entry.focus() != null && isNamePartEditable(entry.focus(), entry.part())
				? Kind.NAME_PART
				: Kind.NONE);

		final FLEFRecord focus = entry.focus();
		if(focus != null && NoteReader.isOfType(focus))
			return (isNoteEditable(focus)? Kind.NOTE: Kind.NONE);
		if(entry.tab() != null)
			//(a row that is about something of the record, as a name or the privacy: not the record as a whole)
			return Kind.NONE;

		if(Strings.CI.equals(EventReader.TYPE, record.getTag()))
			return (LifeFactUpdater.isDateEditable(record) || LifeFactUpdater.isPlaceEditable(record)? Kind.EVENT: Kind.NONE);
		if(Strings.CI.equals(IndividualAttributeReader.TYPE, record.getTag())
				&& Strings.CI.equals(IndividualAttributeReader.ENUM_TYPE_SEX,
				FLEFRecordHelper.getChildValue(record, IndividualAttributeReader.TAG_TYPE)))
			return Kind.SEX;
		return Kind.NONE;
	}

	/**
	 * @param name	A name of an individual.
	 * @param part	A part of the name.
	 * @return	Whether the value of the part can be replaced: the name has no source, and the part has no variant of its spelling.
	 */
	public static boolean isNamePartEditable(final FLEFRecord name, final FLEFRecord part){
		return (FLEFRecordHelper.findChildren(name, NameReader.TAG_SOURCE).isEmpty()
			&& FLEFRecordHelper.findChildren(part, NameReader.TAG_PART_VARIANT).isEmpty());
	}

	/**
	 * @param note	A note.
	 * @return	Whether its text can be replaced: the note has no translation (it would be left saying what the text does not any more), and
	 * 	it is plain text or Markdown (an HTML note is written in its editor).
	 */
	public static boolean isNoteEditable(final FLEFRecord note){
		return (FLEFRecordHelper.findChildren(note, NoteReader.TAG_TRANSLATION).isEmpty()
			&& !NoteReader.MIME_HTML.equals(NoteReader.normalizeMime(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_MIME))));
	}


	/**
	 * Replaces the value of a part of a name.
	 *
	 * @param model	The model.
	 * @param individual	The individual (of the model) that has the name: its audit tells the change.
	 * @param part	The part (of the individual).
	 * @param value	The new value (blank: the part is not changed, the value is required).
	 * @return	What was done ({@link LifeFactUpdater.Applied#NOTHING} if nothing was to be changed).
	 * @throws IllegalStateException	If the part is not editable ({@link #isNamePartEditable}).
	 */
	public static LifeFactUpdater.Applied setNamePart(final FLEFModel model, final FLEFRecord individual, final FLEFRecord part,
			final String value){
		final String text = StringUtils.normalizeSpace(value);
		if(StringUtils.isEmpty(text) || text.equals(StringUtils.normalizeSpace(FLEFRecordHelper.getChildValue(part, NameReader.TAG_PART_VALUE))))
			return LifeFactUpdater.Applied.NOTHING;

		final FLEFRecord name = nameOf(individual, part);
		if(name == null || !isNamePartEditable(name, part))
			throw new IllegalStateException("The name part is not editable: " + individual.getId());

		return replace(model, individual, individual, () -> FLEFRecordHelper.updateChildValue(part, NameReader.TAG_PART_VALUE, text));
	}

	/**
	 * Replaces the text of a note.
	 *
	 * @param model	The model.
	 * @param note	The note (of a record of the model): its audit tells the change.
	 * @param text	The new text (blank: the note is not changed, the text is required).
	 * @return	What was done ({@link LifeFactUpdater.Applied#NOTHING} if nothing was to be changed).
	 * @throws IllegalStateException	If the note is not editable ({@link #isNoteEditable}).
	 */
	public static LifeFactUpdater.Applied setNoteText(final FLEFModel model, final FLEFRecord note, final String text){
		final String stripped = StringUtils.strip(text);
		if(StringUtils.isEmpty(stripped) || stripped.equals(StringUtils.strip(NoteReader.extractText(note))))
			return LifeFactUpdater.Applied.NOTHING;

		if(!isNoteEditable(note))
			throw new IllegalStateException("The note is not editable");

		return replace(model, note, note, () -> FLEFRecordHelper.updateChildValue(note, NoteReader.TAG_TEXT, stripped));
	}


	private static FLEFRecord nameOf(final FLEFRecord individual, final FLEFRecord part){
		for(final FLEFRecord name : FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NAME))
			for(final FLEFRecord candidate : FLEFRecordHelper.findChildren(name, NameReader.TAG_PART))
				if(candidate == part)
					return name;
		return null;
	}

	/**
	 * Runs the change on a record (or inside it), adds the update to its audit and gives back how to undo it.
	 *
	 * @param holder	The record whose copy is kept to undo (it is restored as a whole).
	 * @param audited	The record that has the audit.
	 */
	private static LifeFactUpdater.Applied replace(final FLEFModel model, final FLEFRecord holder, final FLEFRecord audited,
			final Runnable change){
		final FLEFRecord before = copyOf(holder);
		change.run();
		RecordChangeSummary.recordUpdate(before, audited);
		model.invalidateDerived();

		return new LifeFactUpdater.Applied(java.util.List.of(), () -> {
			holder.clear();
			before.deepCopyTo(holder);
			model.invalidateDerived();
		});
	}

	private static FLEFRecord copyOf(final FLEFRecord record){
		final FLEFRecord copy = FLEFRecord.createEmpty();
		record.deepCopyTo(copy);
		return copy;
	}

}

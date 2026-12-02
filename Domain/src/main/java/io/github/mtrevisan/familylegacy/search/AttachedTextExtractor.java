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
package io.github.mtrevisan.familylegacy.search;

import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.io.model.record.RecordLookup;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * Collects the text of the notes and of the citations that belong to a record, so that the search can look into them
 * ({@link SearchMode#NOTES_AND_CITATIONS}), and the text of its stories ({@link SearchMode#STORIES}), that are kept apart.
 * <p>
 * The notes of a record are the {@code note} structures written in it, at any depth (e.g. in a name, a date, a citation), and, for
 * a record that is itself a note, its own text. For each note the title, the text and the text of its translations are taken.
 * The citations are the {@code source} structures written in it: for each one the locator and the text and remarks of its extracts.
 * The notes and citations of the <em>other</em> records the record points to (the events of an individual, for example) are not
 * included: they are found as the records that own them.
 */
public final class AttachedTextExtractor{

	private AttachedTextExtractor(){}


	/**
	 * @param record	The record to read.
	 * @param lookup	Where the extracts referenced by the citations are looked up.
	 * @return	The text of all its notes, separated by a line break; empty if it has none.
	 */
	public static String extract(final FLEFRecord record, final RecordLookup lookup){
		if(record == null)
			return StringUtils.EMPTY;

		final StringBuilder sb = new StringBuilder();
		for(final Part part : parts(record, lookup))
			append(sb, part.text());
		return sb.toString();
	}

	/** What a piece of attached text is. */
	public enum Kind{

		/** A note (a story excepted): the title and the text of the note and of its translations. */
		NOTE,
		/** The locator of a citation. */
		CITATION,
		/** The text or the remark of an extract that a citation references. */
		EXTRACT

	}

	/**
	 * A piece of the text attached to a record, and where it comes from.
	 *
	 * @param kind	What it is.
	 * @param text	The text.
	 * @param originId	The id of the record that holds the text when it is not the searched one: the extract, or the source cited by the
	 * 	citation; {@code null} for a note, that is written in the record.
	 * @param caption	What tells which one it is: the title of the note, the id of the cited source, the id of the extract; may be {@code null}.
	 */
	public record Part(Kind kind, String text, String originId, String caption){}

	/**
	 * The same text as {@link #extract(FLEFRecord, RecordLookup)}, piece by piece and in the same order, each with the place it comes from.
	 *
	 * @param record	The record to read.
	 * @param lookup	Where the extracts referenced by the citations are looked up.
	 * @return	The pieces, never {@code null}.
	 */
	public static List<Part> parts(final FLEFRecord record, final RecordLookup lookup){
		if(record == null)
			return List.of();

		final List<Part> parts = new ArrayList<>();
		if(NoteReader.isOfType(record) && !NoteReader.isStory(record))
			addNote(record, parts);
		collectParts(record, lookup, parts);
		return parts;
	}

	/**
	 * @param record	The record to read.
	 * @return	The text of its stories (the notes of kind story, written at any depth, or the record itself if it is one), separated by a
	 * 	line break; empty if it has none.
	 */
	public static String extractStories(final FLEFRecord record){
		if(record == null)
			return StringUtils.EMPTY;

		final StringBuilder sb = new StringBuilder();
		if(NoteReader.isOfType(record) && NoteReader.isStory(record))
			appendNote(record, sb);
		collectStories(record, sb);
		return sb.toString();
	}

	private static void collectParts(final FLEFRecord node, final RecordLookup lookup, final List<Part> parts){
		for(final FLEFRecord child : node.getChildren()){
			final String tag = child.getTag();
			if(NoteReader.TYPE.equalsIgnoreCase(tag)){
				if(!NoteReader.isStory(child))
					addNote(child, parts);
			}
			else if(SourceCitationReader.TAG_SOURCE.equalsIgnoreCase(tag) || SourceReader.TAG_DERIVED_FROM.equalsIgnoreCase(tag))
				addCitation(child, lookup, parts);
			collectParts(child, lookup, parts);
		}
	}

	private static void collectStories(final FLEFRecord node, final StringBuilder sb){
		for(final FLEFRecord child : node.getChildren()){
			if(NoteReader.TYPE.equalsIgnoreCase(child.getTag()) && NoteReader.isStory(child))
				appendNote(child, sb);
			collectStories(child, sb);
		}
	}

	/**
	 * The locator, and the text and the remarks of every extract (the source cited is another record: not read here; the extracts are
	 * records of their own, but they are read as part of the citation that references them).
	 */
	private static void addCitation(final FLEFRecord citation, final RecordLookup lookup, final List<Part> parts){
		final String cited = SourceCitationReader.extractSource(citation);
		final String sourceId = (StringUtils.isNotBlank(cited)? cited: null);
		for(final FLEFRecord child : citation.getChildren())
			if(SourceCitationReader.TAG_LOCATOR.equalsIgnoreCase(child.getTag()))
				addPart(parts, Kind.CITATION, child.getValue(), sourceId, sourceId);
		for(final FLEFRecord extract : ExtractReader.extractsOf(citation, lookup))
			for(final FLEFRecord part : extract.getChildren())
				if(ExtractReader.TAG_TEXT.equalsIgnoreCase(part.getTag()) || ExtractReader.TAG_REMARK.equalsIgnoreCase(part.getTag()))
					addPart(parts, Kind.EXTRACT, part.getValue(), extract.getId(), extract.getId());
	}

	/** One piece for the whole note: its title, its text and the text of its translations, one per line. */
	private static void addNote(final FLEFRecord note, final List<Part> parts){
		final StringBuilder sb = new StringBuilder();
		appendNote(note, sb);
		addPart(parts, Kind.NOTE, sb.toString(), null, FLEFRecordHelper.getChildValue(note, NoteReader.TAG_TITLE));
	}

	private static void addPart(final List<Part> parts, final Kind kind, final String text, final String originId, final String caption){
		if(StringUtils.isNotBlank(text))
			parts.add(new Part(kind, text, originId, (StringUtils.isNotBlank(caption)? caption: null)));
	}

	private static void appendNote(final FLEFRecord note, final StringBuilder sb){
		for(final FLEFRecord child : note.getChildren()){
			final String tag = child.getTag();
			if(NoteReader.TAG_TITLE.equalsIgnoreCase(tag) || NoteReader.TAG_TEXT.equalsIgnoreCase(tag))
				append(sb, child.getValue());
			else if(NoteReader.TAG_TRANSLATION.equalsIgnoreCase(tag))
				for(final FLEFRecord translationPart : child.getChildren())
					if(NoteReader.TAG_TEXT.equalsIgnoreCase(translationPart.getTag()))
						append(sb, translationPart.getValue());
		}
	}

	private static void append(final StringBuilder sb, final String text){
		if(StringUtils.isBlank(text))
			return;

		if(!sb.isEmpty())
			sb.append('\n');
		sb.append(text);
	}

}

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
package io.github.mtrevisan.familylegacy.proposals;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchTaskReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import org.apache.commons.lang3.StringUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;


/**
 * The inbox of the proposals: the one way a program (an AI) can put something in front of the user, and it is not a way to change the file.
 * A proposal is checked when it arrives (every field, the records it names, the limits), waits here until the user accepts it (an editor
 * opens with its values, and nothing is stored until the user confirms it there) or discards it, and is forgotten after
 * {@link #LIFETIME}.
 * <p>
 * The inbox is kept next to the file ({@link ProposalStore}), not in it. It is safe to use from any thread.
 * </p>
 */
public final class ProposalInbox{

	/** How long a proposal that nobody looked at is kept. */
	public static final Duration LIFETIME = Duration.ofDays(30);
	/** How many proposals wait at most: a program that fills the inbox is told to stop. */
	public static final int MAX_PENDING = 100;
	static final int MAX_TITLE = 200;
	static final int MAX_TEXT = 4000;
	static final int MAX_RATIONALE = 2000;
	static final int MAX_RECORDS = 20;
	private static final Set<String> NOTE_OWNER_TYPES = Set.of(IndividualReader.TYPE, GroupReader.TYPE, EventReader.TYPE, PlaceReader.TYPE,
		SourceReader.TYPE);


	private final Clock clock;
	private final List<Proposal> pending = new ArrayList<>();
	private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
	private String documentPath;


	public ProposalInbox(){
		this(Clock.systemUTC());
	}

	public ProposalInbox(final Clock clock){
		this.clock = clock;
	}


	/**
	 * Checks a proposal and puts it in the inbox.
	 *
	 * @param draft	What was sent.
	 * @param model	The file the records of the proposal must be in.
	 * @return	The proposal as it is kept.
	 * @throws ProposalException	If it is not acceptable: the message says why and what to do.
	 */
	public Proposal submit(final ProposalDraft draft, final FLEFModel model){
		final Proposal proposal;
		synchronized(this){
			purgeExpiredLocked();
			proposal = check(draft, model);
			pending.add(proposal);
			save();
		}
		notifyListeners();
		return proposal;
	}

	private Proposal check(final ProposalDraft draft, final FLEFModel model){
		if(draft == null || draft.kind() == null)
			throw new ProposalException("invalid_kind", "A proposal needs a kind", "Use a task, a note or a conclusion");

		final String title = limited("title", draft.title(), MAX_TITLE);
		final String text = limited(draft.kind() == ProposalKind.TASK? "description": (draft.kind() == ProposalKind.NOTE? "text": "narrative"),
			draft.text(), MAX_TEXT);
		final String rationale = limited("rationale", draft.rationale(), MAX_RATIONALE);
		final List<String> ids = recordsOf(draft, model);

		String priority = null;
		String dueDate = null;
		String noteKind = null;
		switch(draft.kind()){
			case TASK -> {
				if(StringUtils.isNotBlank(draft.priority())){
					priority = draft.priority().strip().toLowerCase(Locale.ROOT);
					if(!Arrays.asList(ResearchTaskReader.PRIORITIES).contains(priority))
						throw new ProposalException("invalid_priority", "'" + draft.priority() + "' is not a priority",
							"Use low, normal or high");
				}
				if(StringUtils.isNotBlank(draft.dueDate()))
					try{
						dueDate = LocalDate.parse(draft.dueDate().strip()).toString();
					}
					catch(final DateTimeParseException e){
						throw new ProposalException("invalid_due_date", "'" + draft.dueDate() + "' is not a date", "Use YYYY-MM-DD");
					}
			}
			case NOTE -> {
				noteKind = (StringUtils.isNotBlank(draft.noteKind())
					? draft.noteKind().strip().toLowerCase(Locale.ROOT)
					: NoteReader.ENUM_KIND_GENERAL);
				if(!Arrays.asList(NoteReader.KINDS).contains(noteKind))
					throw new ProposalException("invalid_note_kind", "'" + draft.noteKind() + "' is not a kind of note",
						"Use general, research or story");
			}
			case CONCLUSION -> {
				//nothing more: the user decides the proof status
			}
		}

		for(final Proposal other : pending)
			if(other.kind() == draft.kind() && other.title().equalsIgnoreCase(title) && Set.copyOf(other.recordIds()).equals(Set.copyOf(ids)))
				throw new ProposalException("duplicate", "The same proposal is already waiting (" + other.id() + ")",
					"Wait for the user to look at it");
		if(pending.size() >= MAX_PENDING)
			throw new ProposalException("inbox_full", "The inbox has " + MAX_PENDING + " proposals waiting",
				"Stop proposing: the user has to look at the ones that are there first");

		final Instant now = clock.instant();
		return new Proposal(newId(), draft.kind(), title, text, rationale, ids, StringUtils.defaultIfBlank(draft.origin(), "an AI program"), now,
			now.plus(LIFETIME), priority, dueDate, noteKind);
	}

	private static String limited(final String field, final String value, final int max){
		final String text = (value != null? value.strip(): StringUtils.EMPTY);
		if(text.isEmpty())
			throw new ProposalException("missing_" + field, "'" + field + "' is missing", "Say it in a few words");
		if(text.length() > max)
			throw new ProposalException("too_long_" + field, "'" + field + "' has " + text.length() + " characters: at most " + max,
				"Shorten it");
		return text;
	}

	private static List<String> recordsOf(final ProposalDraft draft, final FLEFModel model){
		final Set<String> ids = new LinkedHashSet<>();
		for(final String text : draft.recordIds()){
			final RecordAddress address = RecordAddress.parse(text)
				.orElseThrow(() -> new ProposalException("invalid_address", "'" + text + "' is not the address of a record",
					"Use the address of a record (flef:I12)"));
			final FLEFRecord record = address.resolve(model);
			if(record == null)
				throw new ProposalException("unknown_record", "No record " + address.uri(), "Search for the record first");
			ids.add(address.id());
		}
		if(ids.size() > MAX_RECORDS)
			throw new ProposalException("too_many_records", "A proposal names at most " + MAX_RECORDS + " records", "Name the ones that matter");

		switch(draft.kind()){
			case NOTE -> {
				if(ids.size() != 1)
					throw new ProposalException("one_record", "A note is about exactly one record (the one it is written in)", "Name its owner");
				final FLEFRecord owner = model.getRecordById(ids.iterator().next());
				if(!NOTE_OWNER_TYPES.contains(owner.getTag().toUpperCase(Locale.ROOT)))
					throw new ProposalException("cannot_have_note", "A " + owner.getTag().toLowerCase(Locale.ROOT)
						+ " cannot have a note here", "Use an individual, a family, an event, a place or a source");
			}
			case CONCLUSION -> {
				if(ids.isEmpty())
					throw new ProposalException("records_needed", "A conclusion is about the records it settles", "Name the competing records");
			}
			case TASK -> {
				//a task may be about nothing in particular
			}
		}
		return new ArrayList<>(ids);
	}

	private static String newId(){
		return "PR" + UUID.randomUUID().toString().substring(0, 8);
	}


	/** @return	The proposals waiting, the oldest first (the expired ones are forgotten first). */
	public synchronized List<Proposal> pending(){
		if(purgeExpiredLocked())
			save();
		return List.copyOf(pending);
	}

	public synchronized Optional<Proposal> find(final String id){
		return pending.stream()
			.filter(proposal -> proposal.id().equals(id))
			.findFirst();
	}

	/** Takes a proposal out of the inbox (accepted or discarded). */
	public boolean remove(final String id){
		final boolean removed;
		synchronized(this){
			removed = pending.removeIf(proposal -> proposal.id().equals(id));
			if(removed)
				save();
		}
		if(removed)
			notifyListeners();
		return removed;
	}

	/** Forgets all the proposals. */
	public void clear(){
		synchronized(this){
			if(pending.isEmpty())
				return;

			pending.clear();
			save();
		}
		notifyListeners();
	}

	private boolean purgeExpiredLocked(){
		final Instant now = clock.instant();
		return pending.removeIf(proposal -> proposal.isExpired(now));
	}


	/**
	 * Binds the inbox to the file it is kept next to. A new file (the inbox of another one) is read; a file that was never saved and now has
	 * a path keeps what it had.
	 *
	 * @param path	The path of the FLEF file, {@code null} if it has none.
	 */
	public void bind(final String path){
		synchronized(this){
			if(StringUtils.equals(path, documentPath))
				return;

			final boolean unnamed = (documentPath == null);
			documentPath = path;
			if(path == null)
				pending.clear();
			else if(unnamed && !pending.isEmpty())
				save();
			else{
				pending.clear();
				pending.addAll(ProposalStore.load(path));
				purgeExpiredLocked();
			}
		}
		notifyListeners();
	}

	private void save(){
		if(documentPath != null)
			ProposalStore.save(documentPath, pending);
	}

	/** Calls {@code listener} when the inbox changes (from any thread). */
	public void addListener(final Runnable listener){
		listeners.add(listener);
	}

	public void removeListener(final Runnable listener){
		listeners.remove(listener);
	}

	private void notifyListeners(){
		for(final Runnable listener : listeners)
			listener.run();
	}

}

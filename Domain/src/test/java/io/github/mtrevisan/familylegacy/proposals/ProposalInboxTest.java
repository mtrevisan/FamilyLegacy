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

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;


/** The inbox of the proposals: what it accepts, what it refuses, how long it keeps, and where it is kept. */
class ProposalInboxTest{

	private static final Instant START = Instant.parse("2026-11-30T10:00:00Z");
	private static final String FLEF = """
		individual I1 {
			name.part {
				type given
				value Anna
			}
		}
		individual I2 {
			name.part {
				type given
				value Bruno
			}
		}
		individual_attribute A1 {
			individual I1
			type occupation
			value weaver
		}
		event E1 {
			type birth
		}
		event E2 {
			type birth
		}
		""";

	@TempDir
	Path directory;


	/** A clock that the test moves. */
	private static final class MovingClock extends Clock{

		private Instant now = START;


		void advance(final Duration duration){
			now = now.plus(duration);
		}

		@Override
		public java.time.ZoneId getZone(){
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(final java.time.ZoneId zone){
			return this;
		}

		@Override
		public Instant instant(){
			return now;
		}

	}


	private static FLEFModel model(){
		return new FLEFParser().parse(FLEF);
	}

	private static ProposalDraft task(final String title, final String... records){
		return new ProposalDraft(ProposalKind.TASK, title, "Search the register", "The birth has no source", List.of(records), "Claude", "High",
			"2027-01-31", null);
	}

	private static ProposalException refused(final ProposalInbox inbox, final ProposalDraft draft){
		return Assertions.assertThrows(ProposalException.class, () -> inbox.submit(draft, model()));
	}


	@Test
	void aTaskIsKeptWithEverythingTheUserNeedsToDecide(){
		final ProposalInbox inbox = new ProposalInbox(new MovingClock());

		final Proposal proposal = inbox.submit(task("Find the birth", "flef:I1", "E1", "I1"), model());

		Assertions.assertTrue(proposal.id().startsWith("PR"));
		Assertions.assertEquals(ProposalKind.TASK, proposal.kind());
		Assertions.assertEquals(List.of("I1", "E1"), proposal.recordIds());
		Assertions.assertEquals("high", proposal.priority());
		Assertions.assertEquals("2027-01-31", proposal.dueDate());
		Assertions.assertEquals("Claude", proposal.origin());
		Assertions.assertEquals(START, proposal.created());
		Assertions.assertEquals(START.plus(ProposalInbox.LIFETIME), proposal.expires());
		Assertions.assertEquals(List.of(proposal), inbox.pending());
	}

	@Test
	void aNoteNeedsExactlyOneOwnerThatCanHoldItAndAKindItKnows(){
		final ProposalInbox inbox = new ProposalInbox();
		final ProposalDraft note = new ProposalDraft(ProposalKind.NOTE, "Note", "Text", "Why", List.of("I1"), null, null, null, "Story");

		final Proposal proposal = inbox.submit(note, model());

		Assertions.assertEquals("story", proposal.noteKind());
		Assertions.assertEquals("an AI program", proposal.origin());
		Assertions.assertEquals("one_record", refused(inbox, new ProposalDraft(ProposalKind.NOTE, "N", "T", "W", List.of("I1", "I2"), null, null, null,
			null)).code());
		Assertions.assertEquals("one_record", refused(inbox, new ProposalDraft(ProposalKind.NOTE, "N", "T", "W", List.of(), null, null, null, null))
			.code());
		Assertions.assertEquals("cannot_have_note", refused(inbox, new ProposalDraft(ProposalKind.NOTE, "N", "T", "W", List.of("A1"), null, null, null,
			null)).code());
		Assertions.assertEquals("invalid_note_kind", refused(inbox, new ProposalDraft(ProposalKind.NOTE, "N", "T", "W", List.of("I2"), null, null, null,
			"secret")).code());
	}

	@Test
	void aConclusionNeedsTheRecordsItWouldSettle(){
		final ProposalInbox inbox = new ProposalInbox();

		Assertions.assertEquals("records_needed", refused(inbox, new ProposalDraft(ProposalKind.CONCLUSION, "birth_date", "N", "W", List.of(), null,
			null, null, null)).code());
		Assertions.assertEquals(ProposalKind.CONCLUSION, inbox.submit(new ProposalDraft(ProposalKind.CONCLUSION, "birth_date", "N", "W",
			List.of("E1", "E2"), null, null, null, null), model()).kind());
	}

	@Test
	void everyFieldIsCheckedAndTheRefusalSaysWhatToDo(){
		final ProposalInbox inbox = new ProposalInbox();

		Assertions.assertEquals("invalid_kind", refused(inbox, new ProposalDraft(null, "t", "t", "r", List.of(), null, null, null, null)).code());
		Assertions.assertEquals("missing_title", refused(inbox, new ProposalDraft(ProposalKind.TASK, " ", "t", "r", List.of(), null, null, null,
			null)).code());
		Assertions.assertEquals("missing_description", refused(inbox, new ProposalDraft(ProposalKind.TASK, "t", "", "r", List.of(), null, null, null,
			null)).code());
		Assertions.assertEquals("missing_rationale", refused(inbox, new ProposalDraft(ProposalKind.TASK, "t", "t", null, List.of(), null, null, null,
			null)).code());
		Assertions.assertEquals("too_long_text", refused(inbox, new ProposalDraft(ProposalKind.NOTE, "t", "x".repeat(ProposalInbox.MAX_TEXT + 1), "r",
			List.of("I1"), null, null, null, null)).code());
		Assertions.assertEquals("invalid_priority", refused(inbox, new ProposalDraft(ProposalKind.TASK, "t", "t", "r", List.of(), null, "urgent", null,
			null)).code());
		Assertions.assertEquals("invalid_due_date", refused(inbox, new ProposalDraft(ProposalKind.TASK, "t", "t", "r", List.of(), null, null,
			"31/01/2027", null)).code());
		Assertions.assertEquals("invalid_address", refused(inbox, task("t", "two words")).code());
		Assertions.assertEquals("unknown_record", refused(inbox, task("t", "I99")).code());
		Assertions.assertFalse(refused(inbox, task("t", "I99")).hint().isBlank());
		Assertions.assertEquals(List.of(), inbox.pending());
	}

	@Test
	void theSameProposalTwiceAndAFullInboxAreRefused(){
		final ProposalInbox inbox = new ProposalInbox();
		final FLEFModel model = model();
		inbox.submit(task("Same", "I1", "I2"), model);

		Assertions.assertEquals("duplicate", refused(inbox, task("SAME", "I2", "I1")).code());
		//another record, another proposal
		inbox.submit(task("Same", "I1"), model);

		for(int i = inbox.pending().size(); i < ProposalInbox.MAX_PENDING; i ++)
			inbox.submit(task("T" + i), model);
		Assertions.assertEquals("inbox_full", refused(inbox, task("one more")).code());
	}

	@Test
	void aProposalThatNobodyLookedAtIsForgottenAfterItsLifetime(){
		final MovingClock clock = new MovingClock();
		final ProposalInbox inbox = new ProposalInbox(clock);
		inbox.submit(task("Old"), model());
		clock.advance(ProposalInbox.LIFETIME.minusDays(1));
		inbox.submit(task("Recent"), model());

		Assertions.assertEquals(2, inbox.pending().size());
		clock.advance(Duration.ofDays(2));

		Assertions.assertEquals(List.of("Recent"), inbox.pending().stream()
			.map(Proposal::title)
			.toList());
	}

	@Test
	void acceptingOrDiscardingTakesItOutAndTellsTheListeners(){
		final ProposalInbox inbox = new ProposalInbox();
		final AtomicInteger changes = new AtomicInteger();
		inbox.addListener(changes::incrementAndGet);
		final Proposal first = inbox.submit(task("A"), model());
		inbox.submit(task("B"), model());

		Assertions.assertTrue(inbox.remove(first.id()));
		Assertions.assertFalse(inbox.remove(first.id()));
		Assertions.assertTrue(inbox.find(first.id()).isEmpty());
		inbox.clear();

		Assertions.assertEquals(List.of(), inbox.pending());
		Assertions.assertEquals(4, changes.get());
	}

	@Test
	void theInboxIsKeptNextToTheFileAndFollowsIt() throws IOException{
		final String documentA = directory.resolve("a.flef").toString();
		final String documentB = directory.resolve("b.flef").toString();
		final ProposalInbox inbox = new ProposalInbox();

		//a file that was never saved keeps what it has when it gets a path
		inbox.submit(task("Written before the file had a name\nwith two lines", "I1"), model());
		inbox.bind(documentA);
		Assertions.assertTrue(Files.exists(ProposalStore.file(documentA)));

		final ProposalInbox again = new ProposalInbox();
		again.bind(documentA);
		Assertions.assertEquals(inbox.pending(), again.pending());

		//another file has its own
		again.bind(documentB);
		Assertions.assertEquals(List.of(), again.pending());
		again.submit(task("Only for B"), model());
		again.bind(documentA);
		Assertions.assertEquals(1, again.pending().size());
		Assertions.assertTrue(again.pending().getFirst().title().startsWith("Written before"));
		again.remove(again.pending().getFirst().id());
		again.bind(documentB);
		Assertions.assertEquals(List.of("Only for B"), again.pending().stream()
			.map(Proposal::title)
			.toList());
	}

	@Test
	void aProposalThatCannotBeReadIsSkippedAndTheOthersAreKept() throws IOException{
		final String document = directory.resolve("c.flef").toString();
		final ProposalInbox inbox = new ProposalInbox();
		inbox.bind(document);
		inbox.submit(task("Good"), model());
		final Path file = ProposalStore.file(document);
		Files.writeString(file, Files.readString(file, StandardCharsets.ISO_8859_1) + "proposal.1.id=PRbad\nproposal.1.kind=NOPE\n",
			StandardCharsets.ISO_8859_1);

		Assertions.assertEquals(List.of("Good"), ProposalStore.load(document).stream()
			.map(Proposal::title)
			.toList());
		Assertions.assertEquals(List.of(), ProposalStore.load(null));
		Assertions.assertFalse(ProposalStore.save(null, List.of()));
	}

}

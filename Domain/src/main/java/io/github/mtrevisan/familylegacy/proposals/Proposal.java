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

import java.time.Instant;
import java.util.List;


/**
 * A proposal waiting in the inbox: something an AI suggests to create, with why, about which records and from whom. Nothing of it is in
 * the file until the user accepts it and confirms the editor that opens with its values; until then it lives next to the file (in the
 * {@code .meta} folder), and it expires.
 *
 * @param id	Identifies it in the inbox.
 * @param kind	What it proposes.
 * @param title	A short name of it.
 * @param text	The body (the description of the task, the text of the note, the narrative of the conclusion).
 * @param rationale	Why it is proposed.
 * @param recordIds	The identifiers of the records it is about, all of them in the file when it arrived.
 * @param origin	Who proposed it.
 * @param created	When it arrived.
 * @param expires	When it is forgotten if nobody looked at it.
 * @param priority	For a task, {@code null} if none.
 * @param dueDate	For a task, an ISO date, {@code null} if none.
 * @param noteKind	For a note, {@code general}, {@code research} or {@code story}.
 */
public record Proposal(String id, ProposalKind kind, String title, String text, String rationale, List<String> recordIds, String origin,
		Instant created, Instant expires, String priority, String dueDate, String noteKind){

	public Proposal{
		recordIds = List.copyOf(recordIds);
	}


	/** @return	Whether it is past its expiry at the given time. */
	public boolean isExpired(final Instant now){
		return !expires.isAfter(now);
	}

}

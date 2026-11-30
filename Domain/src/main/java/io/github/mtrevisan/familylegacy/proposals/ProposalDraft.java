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

import java.util.List;


/**
 * What a program (an AI) sends to the inbox: a suggestion of something to create. It is not trusted: {@link ProposalInbox#submit} checks
 * every field before it becomes a {@link Proposal}.
 *
 * @param kind	What it proposes.
 * @param title	A short name of it (for a conclusion, the issue).
 * @param text	The body: the description of the task, the text of the note, the narrative of the conclusion.
 * @param rationale	Why it is proposed (required: the user decides from it).
 * @param recordIds	The records it is about, as written (addresses or identifiers): the owner of a note, the competing records of a conclusion,
 * 	the related records of a task.
 * @param origin	Who proposes it (the name of the client program), for the user to see.
 * @param priority	For a task: {@code low}, {@code normal} or {@code high}; {@code null} if none.
 * @param dueDate	For a task: an ISO date; {@code null} if none.
 * @param noteKind	For a note: {@code general}, {@code research} or {@code story}; {@code null} for general.
 */
public record ProposalDraft(ProposalKind kind, String title, String text, String rationale, List<String> recordIds, String origin,
		String priority, String dueDate, String noteKind){

	public ProposalDraft{
		recordIds = (recordIds != null? List.copyOf(recordIds): List.of());
	}

}

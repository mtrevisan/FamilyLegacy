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
package io.github.mtrevisan.familylegacy.externalcontext;

import io.github.mtrevisan.familylegacy.proposals.Proposal;
import io.github.mtrevisan.familylegacy.proposals.ProposalDraft;
import io.github.mtrevisan.familylegacy.proposals.ProposalException;

import java.util.List;


/**
 * Where a program that reads the file may put a suggestion: the inbox of proposals of the application, and nothing else. It is the only way
 * in, and it changes nothing of the file: the user accepts a proposal (an editor opens with its values, to confirm) or discards it.
 */
public interface ProposalSink{

	/**
	 * @param draft	What the program suggests.
	 * @return	The proposal as it waits in the inbox.
	 * @throws ProposalException	If it is not acceptable: the message says why and what to do.
	 */
	Proposal submit(ProposalDraft draft);

	/** @return	The proposals that wait for the user, so that a program does not suggest the same twice. */
	List<Proposal> pending();

}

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

import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.proposals.Proposal;
import io.github.mtrevisan.familylegacy.proposals.ProposalDraft;
import io.github.mtrevisan.familylegacy.proposals.ProposalException;
import io.github.mtrevisan.familylegacy.proposals.ProposalInbox;
import io.github.mtrevisan.familylegacy.ui.helpers.StatusMessages;

import java.util.List;
import java.util.function.Supplier;


/**
 * The inbox of the proposals of the application: what an AI program suggests waits here until the user accepts it (an editor opens with
 * its values, and nothing is stored until the user confirms it) or discards it. The inbox is kept next to the file, so it follows the file
 * and is forgotten with it.
 * <p>
 * It is also the {@link ProposalSink} that the servers for AI programs put suggestions in: it checks them against the file as it is now
 * (the inbox does the checking), and tells the user a proposal arrived.
 * </p>
 */
public final class ProposalsController implements ProposalSink{

	private static final ProposalsController SHARED = new ProposalsController(new ProposalInbox());


	private final ProposalInbox inbox;
	private Supplier<FLEFModel> model = () -> null;


	ProposalsController(final ProposalInbox inbox){
		this.inbox = inbox;
	}


	/** @return	The controller of the application. */
	public static ProposalsController shared(){
		return SHARED;
	}


	/**
	 * Tells where the file the proposals are checked against comes from.
	 *
	 * @param modelSupplier	Gives a copy of the file that nobody changes (any thread may ask: the application keeps the copy until the file
	 * 	changes).
	 */
	public void install(final Supplier<FLEFModel> modelSupplier){
		model = modelSupplier;
	}

	/** Binds the inbox to the file it is kept next to (called when the file is opened, or saved with another name). */
	public void bind(final String documentPath){
		inbox.bind(documentPath);
	}

	public ProposalInbox inbox(){
		return inbox;
	}

	/** @return	How many proposals wait for the user. */
	public int pendingCount(){
		return inbox.pending().size();
	}


	@Override
	public Proposal submit(final ProposalDraft draft){
		final FLEFModel current = model.get();
		if(current == null)
			throw new ProposalException("no_project", "No project is open", "Open a file in the application");

		final Proposal proposal = inbox.submit(draft, current);
		StatusMessages.shared()
			.show(I18N.tf("proposals.arrived", proposal.origin(), proposal.title()));
		return proposal;
	}

	@Override
	public List<Proposal> pending(){
		return inbox.pending();
	}

}

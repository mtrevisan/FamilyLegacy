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
package io.github.mtrevisan.familylegacy.ui.assistant;

import io.github.mtrevisan.familylegacy.assistant.AssistantAction;
import io.github.mtrevisan.familylegacy.assistant.AssistantCategory;
import io.github.mtrevisan.familylegacy.assistant.AssistantContext;
import io.github.mtrevisan.familylegacy.assistant.AssistantContributor;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.aiaccess.AiAccessController;
import io.github.mtrevisan.familylegacy.ui.proposals.ProposalsController;
import io.github.mtrevisan.familylegacy.ui.proposals.ProposalsDialog;

import java.util.List;


/**
 * "Review Proposals" in the palette: the suggestions that an AI program put in the inbox, to accept (an editor opens with their values) or to
 * discard. It is there only if a server for AI programs is installed, or if proposals are waiting (so that they are never lost from sight).
 */
public final class ProposalsAssistantContributor implements AssistantContributor{

	@Override
	public List<AssistantAction> actions(){
		return List.of(new ReviewAction());
	}


	private static final class ReviewAction implements AssistantAction{

		@Override
		public String id(){
			return "proposals.review";
		}

		@Override
		public AssistantCategory category(){
			return AssistantCategory.RESEARCH;
		}

		@Override
		public String title(){
			return I18N.t("assistant.proposals.review");
		}

		@Override
		public String description(){
			return I18N.t("assistant.proposals.review.description");
		}

		@Override
		public boolean isApplicable(final AssistantContext context){
			return (context.model() != null && (AiAccessController.shared().isAvailable() || ProposalsController.shared().pendingCount() > 0));
		}

		@Override
		public int relevance(final AssistantContext context){
			//what waits for the user is worth seeing first
			return (ProposalsController.shared().pendingCount() > 0? 5: -5);
		}

		@Override
		public void execute(final AssistantContext context){
			ProposalsDialog.show(SwingAssistantContext.owner(context), context::model);
		}

	}

}

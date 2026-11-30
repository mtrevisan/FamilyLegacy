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
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.ui.aiassistant.AiAssistantController;
import io.github.mtrevisan.familylegacy.ui.aiassistant.AskAiDialog;

import java.awt.Window;
import java.util.List;
import java.util.function.BooleanSupplier;


/**
 * "Ask AI..." in the palette: only if the plugin of the assistant is installed; without it the application has no trace of any AI feature.
 * It opens a window to ask questions about the file; it changes nothing.
 */
public final class AskAiAssistantContributor implements AssistantContributor{

	private final BooleanSupplier available;


	public AskAiAssistantContributor(){
		this(() -> AiAssistantController.shared().isAvailable());
	}

	AskAiAssistantContributor(final BooleanSupplier available){
		this.available = available;
	}


	@Override
	public List<AssistantAction> actions(){
		return (available.getAsBoolean()? List.of(new AskAiAction()): List.of());
	}


	private final class AskAiAction implements AssistantAction{

		@Override
		public String id(){
			return "ai_assistant.ask";
		}

		@Override
		public AssistantCategory category(){
			return AssistantCategory.TOOLS;
		}

		@Override
		public String title(){
			return I18N.t("assistant.ask_ai");
		}

		@Override
		public String description(){
			return I18N.t("assistant.ask_ai.description");
		}

		@Override
		public boolean isApplicable(final AssistantContext context){
			return (context.model() != null && available.getAsBoolean());
		}

		@Override
		public int relevance(final AssistantContext context){
			return -5;
		}

		@Override
		public void execute(final AssistantContext context){
			if(context.model() == null)
				return;

			final Window owner = SwingAssistantContext.owner(context);
			final FLEFModel model = context.model();
			AskAiDialog.open(owner, model, context.selectedRecordId(), id -> GoToRecordAction.open(owner, model, id));
		}

	}

}

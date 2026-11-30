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
import io.github.mtrevisan.familylegacy.assistant.Diagnostic;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ContextProvider;
import io.github.mtrevisan.familylegacy.externalcontext.ContextProviders;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.aiaccess.ContextForAiDialog;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.SwingUtilities;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;


/**
 * "Copy Context for AI" in the palette: only if a provider of context is installed (the plugin {@code ai-context.jar}); without it the
 * application has no trace of any AI feature. It hands the user a text to copy: it sends nothing, changes nothing.
 */
public final class AiContextAssistantContributor implements AssistantContributor{

	private static final Logger LOGGER = LoggerFactory.getLogger(AiContextAssistantContributor.class);


	private final Function<AssistantContext, List<Diagnostic>> findings;
	private final Supplier<List<ContextProvider>> providers;


	/** @param findings	Gives the findings to put in the context (the ones the user can see in the palette); called away from the event dispatch thread. */
	public AiContextAssistantContributor(final Function<AssistantContext, List<Diagnostic>> findings){
		this(findings, ContextProviders::available);
	}

	public AiContextAssistantContributor(final Function<AssistantContext, List<Diagnostic>> findings,
			final Supplier<List<ContextProvider>> providers){
		this.findings = findings;
		this.providers = providers;
	}


	@Override
	public List<AssistantAction> actions(){
		return (providers.get().isEmpty()? List.of(): List.of(new CopyContextAction()));
	}


	private final class CopyContextAction implements AssistantAction{

		@Override
		public String id(){
			return "ai_context.copy";
		}

		@Override
		public AssistantCategory category(){
			return AssistantCategory.TOOLS;
		}

		@Override
		public String title(){
			return I18N.t("assistant.ai_context");
		}

		@Override
		public String description(){
			return I18N.t("assistant.ai_context.description");
		}

		@Override
		public boolean isApplicable(final AssistantContext context){
			return (context.model() != null && !providers.get().isEmpty());
		}

		@Override
		public int relevance(final AssistantContext context){
			return -5;
		}

		@Override
		public void execute(final AssistantContext context){
			final List<ContextProvider> available = providers.get();
			final FLEFModel model = context.model();
			if(model == null || available.isEmpty())
				return;

			final Window owner = SwingAssistantContext.owner(context);
			final ContextForAiDialog dialog = new ContextForAiDialog(owner, model, context.selectedRecordId(), available.getFirst());
			//the findings are looked at away from the event dispatch thread, on a copy of the model that nobody changes
			final AssistantContext reading = context.forReading();
			CompletableFuture
				.supplyAsync(() -> toContextFindings(findings.apply(reading)))
				.whenComplete((list, error) -> SwingUtilities.invokeLater(() -> {
					if(error != null){
						LOGGER.warn("Cannot compute the findings: {}", error.toString());
						dialog.setFindingsFailed();
					}
					else
						dialog.setFindings(list);
				}));
			dialog.setVisible(true);
		}

	}


	/** @return	The findings of the assistant as a context takes them (the ones that are about records, with their kind and severity). */
	public static List<ContextFinding> toContextFindings(final List<Diagnostic> diagnostics){
		final List<ContextFinding> list = new ArrayList<>(diagnostics.size());
		for(final Diagnostic diagnostic : diagnostics)
			if(!diagnostic.recordIds().isEmpty())
				list.add(new ContextFinding(diagnostic.kind(), diagnostic.severity().name().toLowerCase(Locale.ROOT),
					diagnostic.title(), diagnostic.explanation(), diagnostic.recordIds()));
		return list;
	}

}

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
package io.github.mtrevisan.familylegacy.ui.aiaccess;

import io.github.mtrevisan.familylegacy.assistant.AssistantAction;
import io.github.mtrevisan.familylegacy.assistant.AssistantContext;
import io.github.mtrevisan.familylegacy.assistant.Diagnostic;
import io.github.mtrevisan.familylegacy.assistant.PlainAssistantContext;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ContextKind;
import io.github.mtrevisan.familylegacy.externalcontext.ContextProvider;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.externalcontext.PromptInfo;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.ui.assistant.AiContextAssistantContributor;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.Action;
import javax.swing.JComponent;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;


/** "Copy Context for AI": it exists only with a provider of context, asks what the user chose, and closes with ESC. */
class ContextForAiDialogTest{

	private static final String FLEF = """
		individual I1 {
			name.part {
				type given
				value Anna
			}
		}
		source S1 {
			title.value Register
		}
		""";

	/** A provider that records what it is asked and answers with a fixed text. */
	private static final class RecordingProvider implements ContextProvider{

		private final List<ContextRequest> requests = new ArrayList<>();
		private final List<String> prompts = new ArrayList<>();


		@Override
		public String id(){
			return "fake";
		}

		@Override
		public ContextResult build(final ContextRequest request){
			requests.add(request);
			return new ContextResult("# Context of " + request.kind(), "{\"kind\":\"" + request.kind() + "\"}", 42, List.of(), null);
		}

		@Override
		public boolean hasHistoricalData(){
			return true;
		}

		@Override
		public List<PromptInfo> prompts(){
			return List.of(new PromptInfo("missing_records", "Missing records", "Suggest the records that may exist", ContextKind.PERSON, true, 6000),
				new PromptInfo("research_planning", "Research planning", "Plan the research", ContextKind.RESEARCH, false, 8000));
		}

		@Override
		public ContextResult prompt(final ContextRequest request, final String promptId, final String focus){
			requests.add(request);
			prompts.add(promptId + "|" + focus);
			return new ContextResult("PROMPT " + promptId + " " + focus, "{}", 7, List.of(), null);
		}

		private ContextRequest last(){
			return requests.getLast();
		}

	}


	private static FLEFModel model(){
		return new FLEFParser().parse(FLEF);
	}


	@Test
	void withoutAProviderThePaletteHasNoSuchAction(){
		final AiContextAssistantContributor none = new AiContextAssistantContributor(context -> List.of(), List::of);
		final AiContextAssistantContributor installed = new AiContextAssistantContributor(context -> List.of(),
			() -> List.of(new RecordingProvider()));

		Assertions.assertEquals(List.of(), none.actions());
		Assertions.assertEquals(List.of("ai_context.copy"), installed.actions().stream()
			.map(AssistantAction::id)
			.toList());
		final AssistantContext context = new PlainAssistantContext(model());
		Assertions.assertTrue(installed.actions().getFirst().isApplicable(context));
		Assertions.assertFalse(installed.actions().getFirst().isApplicable(new PlainAssistantContext(null)));
	}

	@Test
	void theFindingsOfTheAssistantBecomeFindingsOfTheContextAndTheOnesAboutNothingAreLeftOut(){
		final List<ContextFinding> findings = AiContextAssistantContributor.toContextFindings(List.of(
			new Diagnostic(Diagnostic.Severity.WARNING, io.github.mtrevisan.familylegacy.assistant.AssistantCategory.RESEARCH, "Title", "Why",
				List.of("I1"), null, io.github.mtrevisan.familylegacy.assistant.DiagnosticKeys.of("gap.no_birth", List.of("I1"))),
			new Diagnostic(Diagnostic.Severity.INFORMATION, io.github.mtrevisan.familylegacy.assistant.AssistantCategory.RESEARCH,
				"About the file", "No record")));

		Assertions.assertEquals(1, findings.size());
		Assertions.assertEquals("gap.no_birth", findings.getFirst().kind());
		Assertions.assertEquals("warning", findings.getFirst().severity());
		Assertions.assertEquals(List.of("I1"), findings.getFirst().recordIds());
	}

	@Test
	void theDialogAsksForTheSelectedIndividualAndForAServiceOutsideByDefault(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final RecordingProvider provider = new RecordingProvider();

		final ContextForAiDialog dialog = new ContextForAiDialog(null, model(), "I1", provider);

		final ContextRequest request = provider.last();
		Assertions.assertEquals(ContextKind.PERSON, request.kind());
		Assertions.assertEquals("I1", request.recordId());
		//what goes outside is the default: the safe one
		Assertions.assertTrue(request.external());
		Assertions.assertFalse(request.allowFreeText());
		Assertions.assertEquals(ContextRequest.DEFAULT_TOKEN_BUDGET, request.tokenBudget());
		Assertions.assertTrue(dialog.previewText().contains("Context of PERSON"), dialog.previewText());
		dialog.dispose();
	}

	@Test
	void withNoIndividualSelectedOnlyTheResearchOfTheWholeFileIsOffered(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final RecordingProvider provider = new RecordingProvider();

		final ContextForAiDialog dialog = new ContextForAiDialog(null, model(), "S1", provider);

		Assertions.assertEquals(ContextKind.RESEARCH, provider.last().kind());
		Assertions.assertNull(provider.last().recordId());
		dialog.dispose();
	}

	@Test
	void theFindingsArrivingLaterMakeTheContextAgain(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final RecordingProvider provider = new RecordingProvider();
		final ContextForAiDialog dialog = new ContextForAiDialog(null, model(), "I1", provider);
		final int before = provider.requests.size();

		dialog.setFindings(List.of(new ContextFinding("gap.no_birth", "information", "T", "E", List.of("I1"))));

		Assertions.assertEquals(before + 1, provider.requests.size());
		Assertions.assertEquals(1, provider.last().findings().size());
		dialog.dispose();
	}

	@Test
	void aTaskForTheAiIsOfferedForWhatTheContextIsAboutAndTheFocusGoesToThePrompt(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final RecordingProvider provider = new RecordingProvider();
		final ContextForAiDialog dialog = new ContextForAiDialog(null, model(), "I1", provider);
		//no task chosen: just the context
		Assertions.assertTrue(provider.prompts.isEmpty());
		Assertions.assertTrue(dialog.previewText().contains("Context of PERSON"));

		dialog.chooseTask("missing_records");
		dialog.typeFocus("the baptism");

		Assertions.assertEquals("missing_records|the baptism", provider.prompts.getLast());
		Assertions.assertEquals("I1", provider.last().recordId());
		Assertions.assertTrue(dialog.previewText().contains("PROMPT missing_records the baptism"), dialog.previewText());
		//the prompt has its own rules: the general instructions are not put before it
		Assertions.assertFalse(dialog.previewText().contains(I18N.t("assistant.ai_context.header")));
		//a research prompt does not fit a person
		Assertions.assertThrows(IllegalArgumentException.class, () -> dialog.chooseTask("research_planning"));
		dialog.dispose();
	}

	@Test
	void theSiblingsAreAskedForOnlyInAFamilyAndTheArchivesOnlyInTheResearchOfAnIndividual(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final RecordingProvider provider = new RecordingProvider();
		final ContextForAiDialog dialog = new ContextForAiDialog(null, model(), "I1", provider);

		//the context of a person has neither option, whatever the boxes say
		dialog.ask(true, true);
		Assertions.assertEquals(Set.of(), provider.last().options());
		dialog.dispose();
	}

	@Test
	void withNoIndividualOnlyThePromptsOfTheResearchAreOffered(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final RecordingProvider provider = new RecordingProvider();
		final ContextForAiDialog dialog = new ContextForAiDialog(null, model(), "S1", provider);

		dialog.chooseTask("research_planning");

		Assertions.assertEquals("research_planning|null", provider.prompts.getLast());
		Assertions.assertNull(provider.last().recordId());
		Assertions.assertThrows(IllegalArgumentException.class, () -> dialog.chooseTask("missing_records"));
		dialog.dispose();
	}

	@Test
	void theDialogClosesWithEsc(){
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final ContextForAiDialog dialog = new ContextForAiDialog(null, model(), "I1", new RecordingProvider());

		final Object binding = dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(GUIHelper.ESCAPE_STROKE);
		Assertions.assertNotNull(binding, "ESC is not bound");
		final Action action = dialog.getRootPane().getActionMap().get(binding);
		action.actionPerformed(new ActionEvent(dialog, ActionEvent.ACTION_PERFORMED, "escape"));

		Assertions.assertFalse(dialog.isDisplayable());
	}

}

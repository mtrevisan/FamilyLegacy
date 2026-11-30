package io.github.mtrevisan.familylegacy.ui.assistant;

import io.github.mtrevisan.familylegacy.assistant.AssistantAction;
import io.github.mtrevisan.familylegacy.assistant.PlainAssistantContext;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** "Ask AI..." in the palette: only with the plugin of the assistant, and only with a file open. */
class AskAiAssistantContributorTest{

	@Test
	void withoutThePluginThePaletteHasNoSuchAction(){
		Assertions.assertEquals(List.of(), new AskAiAssistantContributor(() -> false).actions());
	}

	@Test
	void withThePluginTheActionIsThereAndNeedsAFile(){
		final List<AssistantAction> actions = new AskAiAssistantContributor(() -> true).actions();

		Assertions.assertEquals(List.of("ai_assistant.ask"), actions.stream().map(AssistantAction::id).toList());
		Assertions.assertTrue(actions.getFirst().isApplicable(new PlainAssistantContext(new FLEFParser().parse("individual I1 {\n}\n"))));
		Assertions.assertFalse(actions.getFirst().isApplicable(new PlainAssistantContext(null)));
	}

}

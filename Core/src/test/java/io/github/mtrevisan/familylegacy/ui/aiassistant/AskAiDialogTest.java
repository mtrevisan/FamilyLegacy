package io.github.mtrevisan.familylegacy.ui.aiassistant;

import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


/** "Ask AI": it asks the provider that was chosen, shows what the file says with links, warns about addresses that are not records, closes with ESC. */
class AskAiDialogTest{

	private static final String FLEF = """
		individual I1 {
			name.part {
				type given
				value Anna
			}
		}
		""";

	private final FakeChat chat = new FakeChat();
	private final Map<String, String> preferences = new HashMap<>();
	private final FLEFModel model = new FLEFParser().parse(FLEF);
	private final List<String> opened = new ArrayList<>();


	private AiAssistantController controller(){
		return new AiAssistantController(new AiAssistantController.Store(){

			@Override
			public String get(final String key, final String fallback){
				return preferences.getOrDefault(key, fallback);
			}

			@Override
			public void set(final String key, final String value){
				preferences.put(key, value);
			}

		}, new SecretStore(){

			@Override
			public boolean isAvailable(){
				return false;
			}

			@Override
			public Optional<String> get(final String name){
				return Optional.empty();
			}

			@Override
			public void put(final String name, final String secret){}

			@Override
			public void remove(final String name){}

		}, () -> Optional.of(chat), new AiAssistantController.Source(){

			@Override
			public FLEFModel snapshot(){
				return model;
			}

			@Override
			public List<ContextFinding> findings(final FLEFModel snapshot){
				return List.of();
			}

		});
	}

	private AskAiDialog dialog(final String individualId) throws Exception{
		final AskAiDialog[] holder = new AskAiDialog[1];
		SwingUtilities.invokeAndWait(() -> holder[0] = new AskAiDialog(null, model, individualId, controller(), opened::add));
		return holder[0];
	}

	private static void waitUntilIdle(final AskAiDialog dialog) throws Exception{
		final long end = System.currentTimeMillis() + 10_000L;
		do{
			Thread.sleep(20L);
			SwingUtilities.invokeAndWait(() -> {});
		}while(dialog.isBusy() && System.currentTimeMillis() < end);
		SwingUtilities.invokeAndWait(() -> {});
	}

	private static void ask(final AskAiDialog dialog, final String question) throws Exception{
		SwingUtilities.invokeAndWait(() -> dialog.ask(question));
		waitUntilIdle(dialog);
	}


	@Test
	void theAnswerIsShownWithTheLinksToTheRecordsAndTheWarningAboutTheOnesThatAreNot() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		//a provider on this computer: no key is needed and the first-use preview does not stop the test
		final AskAiDialog dialog = dialog(null);

		ask(dialog, "Who is Anna?");

		Assertions.assertEquals(List.of("Who is Anna?"), chat.asked);
		final String text = dialog.transcriptText();
		Assertions.assertTrue(text.contains("Who is Anna?"), text);
		Assertions.assertTrue(text.contains("href=\"flef:I1\""), text);
		Assertions.assertTrue(text.contains("Anna (1800"), text);
		Assertions.assertTrue(text.contains("flef:I9"), text);
		Assertions.assertTrue(text.contains("not records of your file"), text);
		Assertions.assertTrue(dialog.statusText().contains("330"), dialog.statusText());
		SwingUtilities.invokeAndWait(dialog::dispose);
	}

	@Test
	void theRecordTheUserIsLookingAtIsToldToTheModelOnlyWithTheFirstQuestion() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final AskAiDialog dialog = dialog("I1");

		ask(dialog, "Who is this?");
		ask(dialog, "And then?");

		Assertions.assertTrue(chat.asked.getFirst().contains("flef:I1") && chat.asked.getFirst().endsWith("Who is this?"), chat.asked.getFirst());
		Assertions.assertEquals("And then?", chat.asked.get(1));
		//the settings did not change: the same conversation went on
		Assertions.assertEquals(1, chat.opened.size());
		SwingUtilities.invokeAndWait(dialog::dispose);
	}

	@Test
	void aFailureIsToldInTheConversationAndTheWindowGoesOn() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final AskAiDialog dialog = dialog(null);
		chat.failure = new ChatException("The provider refused the key (401)");

		ask(dialog, "Hello");

		Assertions.assertTrue(dialog.transcriptText().contains("refused the key"), dialog.transcriptText());
		Assertions.assertFalse(dialog.isBusy());
		SwingUtilities.invokeAndWait(dialog::dispose);
	}

	@Test
	void aProviderThatNeedsAKeyDoesNotStartWithoutIt() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		preferences.put("ai.assistant.provider", "cloud1");
		final AskAiDialog dialog = dialog(null);

		SwingUtilities.invokeAndWait(() -> dialog.ask("Hello"));

		Assertions.assertTrue(chat.opened.isEmpty(), "nothing was opened without the key");
		Assertions.assertTrue(dialog.statusText().contains("API key"), dialog.statusText());
		SwingUtilities.invokeAndWait(dialog::dispose);
	}

	@Test
	void theQueryTheModelRanCanBeEditedAndRunAgainWithoutTheModel() {
		Assertions.assertEquals("{\"kind\":\"name\",\"text\":\"anna\"}", AskAiDialog.queryOf("{\"text\":\"anna\"}"));
		Assertions.assertEquals("{\"kind\":\"sex\",\"sex\":\"male\"}", AskAiDialog.queryOf("{\"query\":{\"kind\":\"sex\",\"sex\":\"male\"}}"));
		Assertions.assertEquals("{}", AskAiDialog.queryOf("not json"));
	}

	@Test
	void theWindowClosesWithEscAndOnlyItself() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final AskAiDialog dialog = dialog(null);
		SwingUtilities.invokeAndWait(() -> dialog.setVisible(true));
		try{
			final Action escape = dialog.getRootPane().getActionMap().get("closeDialog");
			Assertions.assertNotNull(escape);
			Assertions.assertNotNull(dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(
				javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0)));
			SwingUtilities.invokeAndWait(() -> escape.actionPerformed(new ActionEvent(dialog, ActionEvent.ACTION_PERFORMED, "close")));
			Assertions.assertFalse(dialog.isDisplayable());
		}
		finally{
			SwingUtilities.invokeAndWait(dialog::dispose);
		}
		Assertions.assertNotNull(GUIHelper.class);
	}

}

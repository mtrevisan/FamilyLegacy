package io.github.mtrevisan.familylegacy.ui.aiassistant;

import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSettings;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


/** What the assistant remembers: the choices, and the key only if asked and only in the secure store. */
class AiAssistantControllerTest{

	private static final class MemoryStore implements AiAssistantController.Store{

		private final Map<String, String> values = new HashMap<>();


		@Override
		public String get(final String key, final String fallback){
			return values.getOrDefault(key, fallback);
		}

		@Override
		public void set(final String key, final String value){
			values.put(key, value);
		}

	}

	private static final class MemorySecrets implements SecretStore{

		private final Map<String, String> secrets = new HashMap<>();
		private final boolean available;


		private MemorySecrets(final boolean available){
			this.available = available;
		}

		@Override
		public boolean isAvailable(){
			return available;
		}

		@Override
		public Optional<String> get(final String name){
			return Optional.ofNullable(secrets.get(name));
		}

		@Override
		public void put(final String name, final String secret) throws IOException{
			if(!available)
				throw new IOException("none");
			secrets.put(name, secret);
		}

		@Override
		public void remove(final String name){
			secrets.remove(name);
		}

	}

	private final MemoryStore store = new MemoryStore();
	private final MemorySecrets secrets = new MemorySecrets(true);
	private final FakeChat chat = new FakeChat();
	private FLEFModel snapshot = new FLEFParser().parse("individual I1 {\n}\n");


	private AiAssistantController controller(final MemorySecrets secretStore, final boolean installed){
		return new AiAssistantController(store, secretStore, () -> (installed? Optional.of(chat): Optional.empty()), new AiAssistantController.Source(){

			@Override
			public FLEFModel snapshot(){
				return snapshot;
			}

			@Override
			public List<ContextFinding> findings(final FLEFModel model){
				return List.of();
			}

		});
	}


	@Test
	void withoutThePluginThereIsNothing(){
		final AiAssistantController controller = controller(secrets, false);

		Assertions.assertFalse(controller.isAvailable());
		Assertions.assertEquals(List.of(), controller.providers());
		Assertions.assertNull(controller.lastProvider());
		Assertions.assertThrows(ChatException.class, () -> controller.open(new ChatSettings("cloud1", "e", "m", "k", false)));
	}

	@Test
	void theChoicesAreRememberedForEachProvider(){
		final AiAssistantController controller = controller(secrets, true);

		controller.remember(new ChatSettings("cloud1", "https://other.example/v1", "m2", "k", true), false);

		Assertions.assertEquals(FakeChat.CLOUD, controller.lastProvider());
		final ChatSettings saved = controller.savedSettings(FakeChat.CLOUD);
		Assertions.assertEquals("https://other.example/v1", saved.endpoint());
		Assertions.assertEquals("m2", saved.model());
		Assertions.assertTrue(saved.allowFreeText());
		//another provider keeps its own address and model
		Assertions.assertEquals("m-local", controller.savedSettings(FakeChat.LOCAL).model());
	}

	@Test
	void theKeyIsKeptOnlyIfAskedAndOnlyInTheSecureStore(){
		final AiAssistantController controller = controller(secrets, true);

		controller.remember(new ChatSettings("cloud1", "e", "m", "the-key", false), false);
		Assertions.assertNull(controller.savedSettings(FakeChat.CLOUD).apiKey());
		Assertions.assertTrue(secrets.secrets.isEmpty());

		controller.remember(new ChatSettings("cloud1", "e", "m", "the-key", false), true);
		Assertions.assertEquals("the-key", controller.savedSettings(FakeChat.CLOUD).apiKey());
		Assertions.assertTrue(controller.keyRemembered(FakeChat.CLOUD));
		//the key is nowhere in the preferences
		Assertions.assertFalse(store.values.values().contains("the-key"));

		//unticking it forgets it
		controller.remember(new ChatSettings("cloud1", "e", "m", "the-key", false), false);
		Assertions.assertNull(controller.savedSettings(FakeChat.CLOUD).apiKey());
		Assertions.assertTrue(secrets.secrets.isEmpty());
	}

	@Test
	void withoutASecureStoreTheKeyIsNotKept(){
		final AiAssistantController controller = controller(new MemorySecrets(false), true);

		controller.remember(new ChatSettings("cloud1", "e", "m", "the-key", false), true);

		Assertions.assertFalse(controller.canKeepKey());
		Assertions.assertFalse(controller.keyRemembered(FakeChat.CLOUD));
		Assertions.assertNull(controller.savedSettings(FakeChat.CLOUD).apiKey());
	}

	@Test
	void aModelOnThisComputerNeedsNoKeyNorFreeTextPermission(){
		final AiAssistantController controller = controller(secrets, true);

		controller.remember(new ChatSettings("local1", "e", "m", "ignored", true), true);

		Assertions.assertTrue(secrets.secrets.isEmpty());
		Assertions.assertFalse(controller.savedSettings(FakeChat.LOCAL).allowFreeText());
	}

	@Test
	void theUserSeesWhatIsSentOnceForEachProviderThatLeavesTheComputer(){
		final AiAssistantController controller = controller(secrets, true);

		Assertions.assertTrue(controller.hasSeenWhatIsSent(FakeChat.LOCAL), "nothing leaves the computer");
		Assertions.assertFalse(controller.hasSeenWhatIsSent(FakeChat.CLOUD));
		controller.markWhatIsSentSeen(FakeChat.CLOUD);
		Assertions.assertTrue(controller.hasSeenWhatIsSent(FakeChat.CLOUD));
	}

	@Test
	void theConversationIsOpenedOnTheFileAndFailsWithNoFile() throws Exception{
		final AiAssistantController controller = controller(secrets, true);

		Assertions.assertEquals(FakeChat.CLOUD, controller.open(new ChatSettings("cloud1", "e", "m", "k", false)).provider());
		Assertions.assertEquals(1, chat.opened.size());
		snapshot = null;
		Assertions.assertThrows(ChatException.class, () -> controller.open(new ChatSettings("cloud1", "e", "m", "k", false)));
	}

}

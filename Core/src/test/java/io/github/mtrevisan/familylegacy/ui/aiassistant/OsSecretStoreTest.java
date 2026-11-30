package io.github.mtrevisan.familylegacy.ui.aiassistant;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


/** The secure store of the system: what it asks of each system, and that the secret never goes where it could be seen. */
class OsSecretStoreTest{

	private static final String SECRET = "sk-very-secret-0123";

	private record Call(List<String> command, String input, Map<String, String> environment){}

	/** Plays the commands of the system: it records them and answers with what the test says. */
	private static final class FakeRunner implements OsSecretStore.Runner{

		private final List<Call> calls = new ArrayList<>();
		private OsSecretStore.Result answer = new OsSecretStore.Result(0, "");


		@Override
		public OsSecretStore.Result run(final List<String> command, final String input, final Map<String, String> environment) throws IOException{
			calls.add(new Call(command, input, environment));
			return answer;
		}

	}

	private static final class MemoryBlobs implements OsSecretStore.Blobs{

		private final Map<String, String> values = new HashMap<>();


		@Override
		public String get(final String key){
			return values.getOrDefault(key, "");
		}

		@Override
		public void set(final String key, final String value){
			values.put(key, value);
		}

		@Override
		public void remove(final String key){
			values.remove(key);
		}

	}


	@Test
	void onWindowsTheSecretGoesByTheEnvironmentAndIsKeptEncrypted() throws IOException{
		final FakeRunner runner = new FakeRunner();
		final MemoryBlobs blobs = new MemoryBlobs();
		final OsSecretStore store = new OsSecretStore(OsSecretStore.Kind.WINDOWS, runner, blobs);

		runner.answer = new OsSecretStore.Result(0, "01000000d08c9ddf0115d1118c7a\r\n");
		store.put("ai-assistant-openai", SECRET);

		final Call protect = runner.calls.getFirst();
		Assertions.assertEquals("powershell", protect.command().getFirst());
		Assertions.assertFalse(String.join(" ", protect.command()).contains(SECRET), "the secret is not in the arguments");
		Assertions.assertEquals(SECRET, protect.environment().get("FLEF_SECRET"));
		Assertions.assertEquals("01000000d08c9ddf0115d1118c7a", blobs.get("ai-assistant-openai"));
		Assertions.assertFalse(blobs.values.values().contains(SECRET), "what is kept is not the secret");

		runner.answer = new OsSecretStore.Result(0, SECRET + "\r\n");
		Assertions.assertEquals(Optional.of(SECRET), store.get("ai-assistant-openai"));
		Assertions.assertEquals("01000000d08c9ddf0115d1118c7a", runner.calls.getLast().environment().get("FLEF_BLOB"));

		store.remove("ai-assistant-openai");
		Assertions.assertEquals(Optional.empty(), store.get("ai-assistant-openai"));
	}

	@Test
	void onWindowsAProtectionThatFailsKeepsNothing(){
		final FakeRunner runner = new FakeRunner();
		final MemoryBlobs blobs = new MemoryBlobs();
		runner.answer = new OsSecretStore.Result(1, "");

		Assertions.assertThrows(IOException.class, () -> new OsSecretStore(OsSecretStore.Kind.WINDOWS, runner, blobs).put("a", SECRET));

		Assertions.assertTrue(blobs.values.isEmpty());
	}

	@Test
	void onLinuxTheSecretGoesByTheInputOfTheCommand() throws IOException{
		final FakeRunner runner = new FakeRunner();
		final OsSecretStore store = new OsSecretStore(OsSecretStore.Kind.LINUX, runner, new MemoryBlobs());

		store.put("ai-assistant-openai", SECRET);

		final Call call = runner.calls.getFirst();
		Assertions.assertEquals("secret-tool", call.command().getFirst());
		Assertions.assertEquals(SECRET, call.input());
		Assertions.assertFalse(String.join(" ", call.command()).contains(SECRET));

		runner.answer = new OsSecretStore.Result(0, SECRET + "\n");
		Assertions.assertEquals(Optional.of(SECRET), store.get("ai-assistant-openai"));
		runner.answer = new OsSecretStore.Result(1, "");
		Assertions.assertEquals(Optional.empty(), store.get("ai-assistant-openai"));
	}

	@Test
	void onMacTheKeychainIsUsed() throws IOException{
		final FakeRunner runner = new FakeRunner();
		final OsSecretStore store = new OsSecretStore(OsSecretStore.Kind.MACOS, runner, new MemoryBlobs());

		store.put("ai-assistant-openai", SECRET);
		store.remove("ai-assistant-openai");

		Assertions.assertEquals(List.of("security", "add-generic-password", "-U", "-s", "FamilyLegacy", "-a", "ai-assistant-openai", "-w", SECRET),
			runner.calls.getFirst().command());
		Assertions.assertEquals("delete-generic-password", runner.calls.getLast().command().get(1));
	}

	@Test
	void whereThereIsNoStoreNothingIsKept(){
		final OsSecretStore store = new OsSecretStore(OsSecretStore.Kind.NONE, new FakeRunner(), new MemoryBlobs());

		Assertions.assertFalse(store.isAvailable());
		Assertions.assertThrows(IOException.class, () -> store.put("a", SECRET));
		Assertions.assertEquals(Optional.empty(), store.get("a"));
	}

	@Test
	void aNameThatCouldMeanSomethingToAShellIsRefused(){
		final OsSecretStore store = new OsSecretStore(OsSecretStore.Kind.LINUX, new FakeRunner(), new MemoryBlobs());

		Assertions.assertThrows(IllegalArgumentException.class, () -> store.get("a; rm -rf /"));
		Assertions.assertThrows(IllegalArgumentException.class, () -> store.put("", SECRET));
		Assertions.assertThrows(IOException.class, () -> store.put("fine-name_1", " "));
	}

}

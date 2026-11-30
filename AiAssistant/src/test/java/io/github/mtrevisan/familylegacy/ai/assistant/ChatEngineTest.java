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
package io.github.mtrevisan.familylegacy.ai.assistant;

import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.externalcontext.ChatLink;
import io.github.mtrevisan.familylegacy.externalcontext.ChatProviderInfo;
import io.github.mtrevisan.familylegacy.externalcontext.ChatReply;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSession;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSettings;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;


/** The conversation, against a provider that is a small server of the test (no key, no network). */
class ChatEngineTest{

	/** What the provider received. */
	private final List<String> received = new CopyOnWriteArrayList<>();
	private final List<Map<String, String>> receivedHeaders = new CopyOnWriteArrayList<>();
	private final Queue<String> scripted = new LinkedBlockingQueue<>();
	private volatile int status = 200;
	private volatile String path;
	private ServerSocket server;
	private final FLEFModel model = golden();


	private static FLEFModel golden(){
		try(final InputStream is = ChatEngineTest.class.getResourceAsStream("/golden/golden.flef")){
			return new FLEFParser().parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
		catch(final IOException e){
			throw new IllegalStateException(e);
		}
	}

	@BeforeEach
	void startProvider() throws IOException{
		server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
		final Thread thread = new Thread(() -> {
			while(!server.isClosed())
				try(final Socket socket = server.accept()){
					serve(socket);
				}
				catch(final IOException ignored){
					//closed by the test
				}
		}, "fake-provider");
		thread.setDaemon(true);
		thread.start();
	}

	/** Reads one request and answers it: a provider that has nothing but what the test scripted. */
	private void serve(final Socket socket) throws IOException{
		final InputStream in = socket.getInputStream();
		final ByteArrayOutputStream head = new ByteArrayOutputStream();
		int last4 = 0;
		while(last4 != 0x0D0A0D0A){
			final int b = in.read();
			if(b < 0)
				return;
			head.write(b);
			last4 = (last4 << 8) | b;
		}
		final String[] lines = head.toString(StandardCharsets.UTF_8).split("\r\n");
		path = lines[0].split(" ")[1];
		final Map<String, String> headers = new HashMap<>();
		int length = 0;
		for(int i = 1; i < lines.length; i ++){
			final int colon = lines[i].indexOf(':');
			if(colon > 0){
				final String name = lines[i].substring(0, colon).toLowerCase(Locale.ROOT);
				final String value = lines[i].substring(colon + 1).strip();
				headers.put(name, value);
				if("content-length".equals(name))
					length = Integer.parseInt(value);
			}
		}
		received.add(new String(in.readNBytes(length), StandardCharsets.UTF_8));
		receivedHeaders.add(Map.of("authorization", String.valueOf(headers.get("authorization")),
			"x-api-key", String.valueOf(headers.get("x-api-key")),
			"anthropic-version", String.valueOf(headers.get("anthropic-version"))));

		final String answer = (status == 200? scripted.poll(): "{\"error\":{\"message\":\"nope, the key is wrong\"}}");
		final byte[] bytes = (answer != null? answer: "{}").getBytes(StandardCharsets.UTF_8);
		final OutputStream out = socket.getOutputStream();
		out.write(("HTTP/1.1 " + status + " X\r\nContent-Type: application/json\r\nContent-Length: " + bytes.length
			+ "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
		out.write(bytes);
		out.flush();
	}

	@AfterEach
	void stopProvider() throws IOException{
		server.close();
	}


	private String endpoint(){
		return "http://127.0.0.1:" + server.getLocalPort();
	}

	private ChatSession open(final String provider, final String key) throws ChatException{
		return new AssistantChatService().open(new ChatSettings(provider, endpoint(), "test-model", key, false), model, List::of, null);
	}

	private static String openAiCall(final String id, final String tool, final String arguments){
		return MiniJson.write(Map.of("choices", List.of(Map.of("message", Map.of("role", "assistant", "content", "", "tool_calls",
			List.of(Map.of("id", id, "type", "function", "function", Map.of("name", tool, "arguments", arguments)))))),
			"usage", Map.of("prompt_tokens", 100, "completion_tokens", 10)));
	}

	private static String openAiText(final String text){
		return MiniJson.write(Map.of("choices", List.of(Map.of("message", Map.of("role", "assistant", "content", text))),
			"usage", Map.of("prompt_tokens", 200, "completion_tokens", 20)));
	}


	@Test
	void theProvidersOfTheCatalogAreTheOnesTheUserAsked() {
		final List<String> ids = new AssistantChatService().providers().stream().map(ChatProviderInfo::id).toList();

		Assertions.assertEquals(List.of("openai", "anthropic", "gemini", "deepseek", "github", "ollama", "lmstudio"), ids);
		Assertions.assertTrue(new AssistantChatService().providers().stream().filter(ChatProviderInfo::local).allMatch(info -> !info.needsKey()));
	}

	@Test
	void aSearchThatTheModelAsksForIsRunOnTheFileAndTheRecordsFoundComeFromTheFile() throws Exception{
		scripted.add(openAiCall("c1", "search", "{\"text\":\"rossi\"}"));
		scripted.add(openAiText("I looked for the Rossi: see flef:I9 and also flef:I999."));
		final ChatSession session = open("openai", "secret-key");

		final ChatReply reply = session.ask("Who are the Rossi?");

		Assertions.assertEquals("/chat/completions", path);
		Assertions.assertEquals("Bearer secret-key", receivedHeaders.getFirst().get("authorization"));
		Assertions.assertEquals(1, reply.steps().size());
		Assertions.assertEquals("search", reply.steps().getFirst().tool());
		Assertions.assertFalse(reply.steps().getFirst().error());
		final List<String> found = reply.steps().getFirst().found().stream().map(ChatLink::address).toList();
		Assertions.assertTrue(found.contains("flef:I9"), found.toString());
		//the second request carries the answer of the tool, and the tools were declared
		Assertions.assertTrue(received.get(1).contains("\"role\":\"tool\""));
		Assertions.assertTrue(received.getFirst().contains("\"name\":\"search\""));
		//an address that is not in the file is reported
		Assertions.assertEquals(List.of("flef:I999"), reply.unresolved());
		Assertions.assertEquals(300, session.usage().inputTokens());
		Assertions.assertEquals(30, session.usage().outputTokens());
		Assertions.assertEquals(2, session.usage().requests());
	}

	@Test
	void aToolThatFailsTellsTheModelAndNotTheUser() throws Exception{
		scripted.add(openAiCall("c1", "get_person_context", "{\"id\":\"I99999\"}"));
		scripted.add(openAiText("That person is not in the file."));
		final ChatSession session = open("ollama", null);

		final ChatReply reply = session.ask("Tell me about I99999");

		Assertions.assertTrue(reply.steps().getFirst().error());
		Assertions.assertTrue(received.get(1).contains("not_available") || received.get(1).contains("error"), received.get(1));
		Assertions.assertEquals("That person is not in the file.", reply.text());
		//no key was needed nor sent
		Assertions.assertEquals("null", receivedHeaders.getFirst().get("authorization"));
	}

	@Test
	void anAnswerOfTheProviderThatRefusesIsToldInWordsAndTheQuestionIsForgotten() throws Exception{
		final ChatSession session = open("openai", "wrong");
		status = 401;

		final ChatException refused = Assertions.assertThrows(ChatException.class, () -> session.ask("Hello"));

		Assertions.assertTrue(refused.getMessage().contains("refused the key"), refused.getMessage());
		Assertions.assertTrue(refused.getMessage().contains("nope, the key is wrong"), refused.getMessage());
		Assertions.assertFalse(refused.getMessage().contains("wrong\""));
		//the failed question is not in the conversation any more
		status = 200;
		scripted.add(openAiText("Hello."));
		session.ask("Hi");
		Assertions.assertFalse(received.getLast().contains("Hello\""), received.getLast());
	}

	@Test
	void aProviderThatCannotBeReachedIsTold() throws Exception{
		final ChatSession session = new AssistantChatService().open(new ChatSettings("ollama", "http://127.0.0.1:1", "m", null, false), model, List::of, null);

		final ChatException e = Assertions.assertThrows(ChatException.class, () -> session.ask("Hello"));

		Assertions.assertTrue(e.getMessage().contains("Cannot reach"), e.getMessage());
	}

	@Test
	void theSettingsAreCheckedBeforeAnythingIsSent() {
		final AssistantChatService service = new AssistantChatService();

		Assertions.assertThrows(ChatException.class, () -> service.open(new ChatSettings("openai", endpoint(), "m", " ", false), model, List::of, null));
		Assertions.assertThrows(ChatException.class, () -> service.open(new ChatSettings("nobody", endpoint(), "m", "k", false), model, List::of, null));
		Assertions.assertThrows(ChatException.class, () -> service.open(new ChatSettings("ollama", " ", "m", null, false), model, List::of, null));
		Assertions.assertThrows(ChatException.class, () -> service.open(new ChatSettings("ollama", endpoint(), "", null, false), model, List::of, null));
		Assertions.assertTrue(received.isEmpty());
	}

	@Test
	void theKeyIsNeverInTheTextOfTheSettingsNorInThePreview() throws Exception{
		final ChatSettings settings = new ChatSettings("openai", endpoint(), "m", "secret-key", false);

		Assertions.assertFalse(settings.toString().contains("secret-key"));
		final String preview = new AssistantChatService().open(settings, model, List::of, null).preview("Hello");

		Assertions.assertFalse(preview.contains("secret-key"));
		Assertions.assertTrue(preview.contains("It leaves this computer"));
		Assertions.assertTrue(preview.contains("You: Hello"));
		Assertions.assertTrue(preview.contains("search:"));
		Assertions.assertTrue(received.isEmpty(), "the preview sends nothing");
	}

	@Test
	void aLocalModelSaysThatNothingLeavesTheComputer() throws Exception{
		Assertions.assertTrue(open("lmstudio", null).preview("Hello").contains("It stays on this computer"));
	}

	@Test
	void theConversationIsKeptBetweenQuestionsAndForgottenOnReset() throws Exception{
		scripted.add(openAiText("First."));
		scripted.add(openAiText("Second."));
		scripted.add(openAiText("Third."));
		final ChatSession session = open("ollama", null);
		session.ask("one");
		session.ask("two");

		Assertions.assertTrue(received.get(1).contains("one") && received.get(1).contains("First."));
		session.reset();
		session.ask("three");

		Assertions.assertFalse(received.get(2).contains("First."));
		Assertions.assertEquals(3, session.usage().requests());
	}

	@Test
	void aModelThatNeverStopsCallingToolsIsStopped() throws Exception{
		for(int i = 0; i < ChatEngine.MAX_ROUNDS + 1; i ++)
			scripted.add(openAiCall("c" + i, "describe_project", "{}"));
		final ChatSession session = open("ollama", null);

		final ChatException e = Assertions.assertThrows(ChatException.class, () -> session.ask("loop"));

		Assertions.assertTrue(e.getMessage().contains("kept calling tools"), e.getMessage());
		Assertions.assertEquals(ChatEngine.MAX_ROUNDS, received.size());
	}

	@Test
	void theUserCanRunTheQueryAgainWithoutTheModel() throws Exception{
		final ChatSession session = open("ollama", null);

		final List<String> found = session.search("{\"kind\":\"name\",\"text\":\"rossi\"}").stream().map(ChatLink::address).toList();

		Assertions.assertTrue(found.contains("flef:I9"), found.toString());
		Assertions.assertTrue(session.search("not json").isEmpty());
		Assertions.assertTrue(received.isEmpty());
	}

	@Test
	void anOldQuestionIsForgottenWhenTheConversationIsTooLong() throws Exception{
		final ChatSession session = open("ollama", null);
		final String big = "x".repeat(ChatEngine.MAX_HISTORY_CHARACTERS / 2 + 10);
		for(int i = 0; i < 3; i ++){
			scripted.add(openAiText(big));
			session.ask("question " + i);
		}

		Assertions.assertFalse(received.getLast().contains("question 0"));
		Assertions.assertTrue(received.getLast().contains("question 2"));
	}


	/* ======================================================================
	 *                          Anthropic
	 * ====================================================================== */

	private static String anthropicCall(final String id, final String tool, final Map<String, Object> input){
		return MiniJson.write(Map.of("content", List.of(Map.of("type", "text", "text", "Let me look."),
			Map.of("type", "tool_use", "id", id, "name", tool, "input", input)), "usage", Map.of("input_tokens", 50, "output_tokens", 5)));
	}

	@Test
	void claudeIsTalkedToInItsOwnForm() throws Exception{
		scripted.add(anthropicCall("t1", "search", Map.of("text", "rossi")));
		scripted.add(MiniJson.write(Map.of("content", List.of(Map.of("type", "text", "text", "Found flef:I9.")), "usage",
			Map.of("input_tokens", 70, "output_tokens", 7))));
		final ChatSession session = open("anthropic", "ak");

		final ChatReply reply = session.ask("Who are the Rossi?");

		Assertions.assertEquals("/messages", path);
		Assertions.assertEquals("ak", receivedHeaders.getFirst().get("x-api-key"));
		Assertions.assertEquals("2023-06-01", receivedHeaders.getFirst().get("anthropic-version"));
		Assertions.assertTrue(received.getFirst().contains("\"input_schema\""));
		Assertions.assertTrue(received.getFirst().contains("\"system\""));
		//the answer of the tool goes back as a tool_result of the user
		Assertions.assertTrue(received.get(1).contains("\"tool_result\"") && received.get(1).contains("\"tool_use_id\":\"t1\""), received.get(1));
		Assertions.assertTrue(reply.steps().getFirst().found().stream().anyMatch(link -> link.address().equals("flef:I9")));
		Assertions.assertEquals("Found flef:I9.", reply.text());
		Assertions.assertEquals(List.of(), reply.unresolved());
		Assertions.assertEquals(132, session.usage().tokens());
	}

}

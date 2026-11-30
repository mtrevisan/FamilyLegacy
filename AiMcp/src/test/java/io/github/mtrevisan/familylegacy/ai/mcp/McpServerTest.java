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
package io.github.mtrevisan.familylegacy.ai.mcp;

import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessCall;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessConfig;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessServer;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.externalcontext.HistorySource;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.proposals.Proposal;
import io.github.mtrevisan.familylegacy.proposals.ProposalDraft;
import io.github.mtrevisan.familylegacy.proposals.ProposalInbox;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;


/** The server of the MCP, over a real socket: who may ask, what the tools answer, and what is never given. */
class McpServerTest{

	private static final String TOKEN = "0123456789abcdef0123";
	private static final List<ContextFinding> FINDINGS = List.of(
		new ContextFinding("gap.unsourced_vital_event", "information", "The birth has no source", "Nothing says where it comes from",
			List.of("I3", "E5")),
		new ContextFinding("chronology.child_before_parent", "warning", "A child before a parent", "Check the dates", List.of("I5", "I3")),
		new ContextFinding("gap.no_death_probable_relatives", "information", "No death for Paolo Verdi", "He may have died", List.of("I6")));

	private final HttpClient client = HttpClient.newHttpClient();
	private final List<ExternalAccessCall> calls = Collections.synchronizedList(new ArrayList<>());
	private final ProposalInbox inbox = new ProposalInbox();
	private FLEFModel served;
	private ExternalAccessServer.Running running;
	private int nextId = 1;


	private static FLEFModel golden(){
		try(final InputStream is = McpServerTest.class.getResourceAsStream("/golden/golden.flef")){
			return new FLEFParser().parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
		catch(final IOException e){
			throw new IllegalStateException(e);
		}
	}

	private ExternalAccessServer.Running start(final boolean freeText, final FLEFModel model) throws IOException{
		served = model;
		final ProposalSink sink = new ProposalSink(){

			@Override
			public Proposal submit(final ProposalDraft draft){
				return inbox.submit(draft, model);
			}

			@Override
			public List<Proposal> pending(){
				return inbox.pending();
			}

		};
		return new McpAccessServer().start(new ExternalAccessConfig(0, TOKEN, freeText, () -> model, () -> FINDINGS, calls::add, sink));
	}

	@BeforeEach
	void startServer() throws IOException{
		running = start(false, golden());
	}

	@AfterEach
	void stopServer(){
		running.stop();
		McpAccessServer.historyForTests = null;
	}


	private String url(){
		return "http://127.0.0.1:" + running.port() + McpAccessServer.PATH;
	}

	private HttpResponse<String> post(final String body, final String token, final String... headers) throws Exception{
		final HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url()))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body));
		if(token != null)
			builder.header("Authorization", "Bearer " + token);
		for(int i = 0; i + 1 < headers.length; i += 2)
			builder.header(headers[i], headers[i + 1]);
		return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
	}

	private Map<String, Object> rpc(final String method, final String params) throws Exception{
		final HttpResponse<String> response = post("{\"jsonrpc\":\"2.0\",\"id\":" + (nextId ++) + ",\"method\":\"" + method + "\""
			+ (params != null? ",\"params\":" + params: "") + "}", TOKEN);
		Assertions.assertEquals(200, response.statusCode(), response.body());
		return MiniJson.parseObject(response.body());
	}

	/** Calls a tool and gives the structured answer. */
	@SuppressWarnings("unchecked")
	private Map<String, Object> tool(final String name, final String arguments) throws Exception{
		final Map<String, Object> result = (Map<String, Object>)rpc("tools/call", "{\"name\":\"" + name + "\",\"arguments\":" + arguments + "}")
			.get("result");
		return (Map<String, Object>)result.get("structuredContent");
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> error(final Map<String, Object> structured){
		return (Map<String, Object>)structured.get("error");
	}


	/* ======================================================================
	 *                          Who may ask
	 * ====================================================================== */

	@Test
	void aRequestWithoutTheRightTokenIsRefusedAndLogged() throws Exception{
		Assertions.assertEquals(401, post("{}", null).statusCode());
		Assertions.assertEquals(401, post("{}", "not-the-token-at-all-0000").statusCode());
		Assertions.assertEquals("Bearer", post("{}", "x").headers().firstValue("WWW-Authenticate").orElse(null));

		Assertions.assertEquals(3, running.calls());
		Assertions.assertTrue(calls.stream().allMatch(call -> !call.ok() && "(refused)".equals(call.tool())), calls.toString());
	}

	@Test
	void aPageOfABrowserFromAnotherSiteIsRefusedEvenWithTheToken() throws Exception{
		Assertions.assertEquals(403, post("{}", TOKEN, "Origin", "https://evil.example").statusCode());
		Assertions.assertEquals(200, post("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}", TOKEN, "Origin", "http://localhost:3000")
			.statusCode());
	}

	@Test
	void aRequestForAnotherHostNameIsRefused() throws Exception{
		try(final Socket socket = new Socket(InetAddress.getLoopbackAddress(), running.port())){
			final String body = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}";
			socket.getOutputStream().write(("POST /mcp HTTP/1.1\r\nHost: evil.example\r\nAuthorization: Bearer " + TOKEN
				+ "\r\nContent-Length: " + body.length() + "\r\n\r\n" + body).getBytes(StandardCharsets.UTF_8));
			final String answer = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

			Assertions.assertTrue(answer.startsWith("HTTP/1.1 403"), answer);
		}
	}

	@Test
	void onlyPostToTheEndpointIsAnswered() throws Exception{
		final HttpResponse<String> get = client.send(HttpRequest.newBuilder(URI.create(url()))
			.header("Authorization", "Bearer " + TOKEN)
			.GET()
			.build(), HttpResponse.BodyHandlers.ofString());
		final HttpResponse<String> elsewhere = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + running.port() + "/other"))
			.header("Authorization", "Bearer " + TOKEN)
			.POST(HttpRequest.BodyPublishers.ofString("{}"))
			.build(), HttpResponse.BodyHandlers.ofString());

		Assertions.assertEquals(405, get.statusCode());
		Assertions.assertEquals("POST", get.headers().firstValue("Allow").orElse(null));
		Assertions.assertEquals(404, elsewhere.statusCode());
	}

	@Test
	void aBodyThatIsTooBigIsRefusedBeforeItIsRead() throws Exception{
		try(final Socket socket = new Socket(InetAddress.getLoopbackAddress(), running.port())){
			socket.getOutputStream().write(("POST /mcp HTTP/1.1\r\nHost: 127.0.0.1\r\nAuthorization: Bearer " + TOKEN
				+ "\r\nContent-Length: 5000000\r\n\r\n").getBytes(StandardCharsets.UTF_8));
			final String answer = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

			Assertions.assertTrue(answer.startsWith("HTTP/1.1 413"), answer);
		}
	}

	@Test
	void theServerListensOnTheLoopbackAddressAndStopsWhenAsked() throws Exception{
		final int port = running.port();
		Assertions.assertTrue(port > 0);

		running.stop();

		Assertions.assertThrows(ConnectException.class, () -> new Socket(InetAddress.getLoopbackAddress(), port).close());
		running = start(false, golden());
	}

	@Test
	void aTokenThatIsTooShortCannotStartTheServer(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> new ExternalAccessConfig(0, "short", false, () -> null, List::of, call -> {}, null));
	}


	/* ======================================================================
	 *                          The protocol
	 * ====================================================================== */

	@Test
	@SuppressWarnings("unchecked")
	void theServerNegotiatesTheVersionAndSaysWhatItCanDo() throws Exception{
		final Map<String, Object> newest = (Map<String, Object>)rpc("initialize", "{\"protocolVersion\":\"2025-06-18\"}").get("result");
		final Map<String, Object> older = (Map<String, Object>)rpc("initialize", "{\"protocolVersion\":\"2024-11-05\"}").get("result");
		final Map<String, Object> unknown = (Map<String, Object>)rpc("initialize", "{\"protocolVersion\":\"2030-01-01\"}").get("result");

		Assertions.assertEquals("2025-06-18", newest.get("protocolVersion"));
		Assertions.assertEquals("2024-11-05", older.get("protocolVersion"));
		Assertions.assertEquals("2025-06-18", unknown.get("protocolVersion"));
		Assertions.assertTrue(((Map<String, Object>)newest.get("capabilities")).containsKey("tools"));
		Assertions.assertTrue(((String)newest.get("instructions")).contains("cannot change it"));
		Assertions.assertTrue(((String)newest.get("instructions")).contains("propose_task"));
		Assertions.assertEquals(202, post("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}", TOKEN).statusCode());
	}

	@Test
	@SuppressWarnings("unchecked")
	void everyToolIsListedAsReadOnlyWithItsSchema() throws Exception{
		final List<Object> tools = (List<Object>)((Map<String, Object>)rpc("tools/list", null).get("result")).get("tools");

		Assertions.assertEquals(List.of("describe_project", "search", "get_record", "get_person_context", "get_family_context",
			"get_research_context", "get_timeline", "trace_evidence", "list_findings", "list_conflicts", "get_historical_context", "check_answer",
			"list_proposals", "propose_task",
			"propose_note", "propose_conclusion"), tools.stream()
				.map(tool -> ((Map<String, Object>)tool).get("name"))
				.toList());
		for(final Object tool : tools){
			final Map<String, Object> map = (Map<String, Object>)tool;
			//what only reads says so; what proposes does not, and still never changes the file
			Assertions.assertEquals(!map.get("name").toString().startsWith("propose_"),
				((Map<String, Object>)map.get("annotations")).get("readOnlyHint"), map.get("name").toString());
			Assertions.assertEquals("object", ((Map<String, Object>)map.get("inputSchema")).get("type"));
			Assertions.assertFalse(((String)map.get("description")).isBlank());
		}
	}

	@Test
	void whatIsNotAValidMessageIsAnsweredWithTheRightError() throws Exception{
		final Map<String, Object> unknown = rpc("tools/nothing", null);
		final Map<String, Object> badJson = MiniJson.parseObject(post("{not json", TOKEN).body());
		final Map<String, Object> notRpc = MiniJson.parseObject(post("{\"hello\":1}", TOKEN).body());
		final Map<String, Object> noTool = rpc("tools/call", "{\"name\":\"delete_everything\"}");

		Assertions.assertEquals(-32601L, ((Map<?, ?>)unknown.get("error")).get("code"));
		Assertions.assertEquals(-32700L, ((Map<?, ?>)badJson.get("error")).get("code"));
		Assertions.assertEquals(-32600L, ((Map<?, ?>)notRpc.get("error")).get("code"));
		Assertions.assertEquals(-32602L, ((Map<?, ?>)noTool.get("error")).get("code"));
	}

	@Test
	void aBatchIsAnsweredMessageByMessageAndNotificationsAreLeftOut() throws Exception{
		final HttpResponse<String> response = post("[{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"},"
			+ "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/cancelled\"},{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"ping\"}]", TOKEN);

		Assertions.assertEquals(2, ((List<?>)MiniJson.parse(response.body())).size());
	}

	@Test
	void theResourcesAreTheContextsAndThePromptsAreTheGenealogyTasks() throws Exception{
		@SuppressWarnings("unchecked")
		final Map<String, Object> templates = (Map<String, Object>)rpc("resources/templates/list", null).get("result");

		Assertions.assertEquals(3, ((List<?>)templates.get("resourceTemplates")).size());
	}

	@Test
	@SuppressWarnings("unchecked")
	void thePromptsAreListedWithTheirArguments() throws Exception{
		final List<Object> prompts = (List<Object>)((Map<String, Object>)rpc("prompts/list", null).get("result")).get("prompts");

		Assertions.assertEquals(List.of("missing_records", "conflict_analysis", "migration_analysis", "evidence_review", "research_planning",
			"historical_interpretation"), prompts.stream()
				.map(prompt -> ((Map<String, Object>)prompt).get("name"))
				.toList());
		final Map<String, Object> missing = (Map<String, Object>)prompts.getFirst();
		final List<Object> arguments = (List<Object>)missing.get("arguments");
		Assertions.assertEquals(List.of("id", "focus", "max_tokens"), arguments.stream()
			.map(argument -> ((Map<String, Object>)argument).get("name"))
			.toList());
		Assertions.assertEquals(true, ((Map<String, Object>)arguments.getFirst()).get("required"));
		//the research plan may be of the whole file
		final Map<String, Object> planning = (Map<String, Object>)prompts.get(4);
		Assertions.assertEquals(false, ((Map<String, Object>)((List<Object>)planning.get("arguments")).getFirst()).get("required"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void aPromptIsAUserMessageWithTheTaskTheRulesAndTheContext() throws Exception{
		final Map<String, Object> result = (Map<String, Object>)rpc("prompts/get",
			"{\"name\":\"missing_records\",\"arguments\":{\"id\":\"flef:I3\",\"focus\":\"the baptism\"}}").get("result");

		final Map<String, Object> message = (Map<String, Object>)((List<Object>)result.get("messages")).getFirst();
		final String text = (String)((Map<String, Object>)message.get("content")).get("text");
		Assertions.assertEquals("user", message.get("role"));
		Assertions.assertFalse(((String)result.get("description")).isBlank());
		for(final String expected : List.of("# Task: Missing records", "## How to answer", "check_answer", "the baptism", "## Context",
				"# Person: Antonio Rossi (flef:I3)"))
			Assertions.assertTrue(text.contains(expected), expected);
		Assertions.assertEquals(text, ((Map<String, Object>)((Map<String, Object>)((List<Object>)((Map<String, Object>)rpc("prompts/get",
			"{\"name\":\"missing_records\",\"arguments\":{\"id\":\"I3\",\"focus\":\"the baptism\"}}").get("result")).get("messages")).getFirst())
				.get("content")).get("text"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void aPromptOfTheWholeResearchNeedsNoIndividualAndTheTokensCanBeLimited() throws Exception{
		final Map<String, Object> planning = (Map<String, Object>)rpc("prompts/get", "{\"name\":\"research_planning\"}").get("result");
		final Map<String, Object> small = (Map<String, Object>)rpc("prompts/get",
			"{\"name\":\"evidence_review\",\"arguments\":{\"id\":\"I3\",\"max_tokens\":\"500\"}}").get("result");

		final String text = (String)((Map<String, Object>)((Map<String, Object>)((List<Object>)planning.get("messages")).getFirst())
			.get("content")).get("text");
		final String cut = (String)((Map<String, Object>)((Map<String, Object>)((List<Object>)small.get("messages")).getFirst())
			.get("content")).get("text");
		Assertions.assertTrue(text.contains("# Research of the file"));
		Assertions.assertTrue(cut.contains("What is not in this context"));
	}

	@Test
	void aPromptThatCannotBeMadeIsAnInvalidParameterWithWhatToDo() throws Exception{
		final String[] bad = {"{\"name\":\"nothing\"}", "{\"name\":\"missing_records\"}", "{\"name\":\"missing_records\",\"arguments\":{\"id\":\"I4\"}}",
			"{\"name\":\"missing_records\",\"arguments\":{\"id\":\"E1\"}}", "{\"name\":\"missing_records\",\"arguments\":{\"id\":\"I3\",\"max_tokens\":\"lots\"}}",
			"{}"};
		for(final String params : bad){
			final Map<String, Object> answer = rpc("prompts/get", params);

			Assertions.assertEquals(-32602L, ((Map<?, ?>)answer.get("error")).get("code"), params);
			Assertions.assertFalse(((String)((Map<?, ?>)answer.get("error")).get("message")).isBlank(), params);
		}
	}

	@Test
	@SuppressWarnings("unchecked")
	void aPromptNamesNobodyWhoMayBeLivingAndIsLogged() throws Exception{
		final Map<String, Object> result = (Map<String, Object>)rpc("prompts/get",
			"{\"name\":\"historical_interpretation\",\"arguments\":{\"id\":\"I6\"}}").get("result");

		final String text = (String)((Map<String, Object>)((Map<String, Object>)((List<Object>)result.get("messages")).getFirst()).get("content"))
			.get("text");
		Assertions.assertTrue(text.contains("Living (flef:I6)"));
		for(final String secret : List.of("Paolo", "Verdi", "1930", "XYZ123"))
			Assertions.assertFalse(text.contains(secret), secret);
		Assertions.assertEquals("prompts/get historical_interpretation", calls.getLast().tool());
		Assertions.assertEquals(List.of("I6"), calls.getLast().recordIds());
	}

	@Test
	@SuppressWarnings("unchecked")
	void anAnswerIsCheckedAgainstTheFileBeforeItIsGiven() throws Exception{
		final Map<String, Object> good = tool("check_answer", "{\"text\":\"Antonio was born in 1806 (flef:E5), son of flef:I1.\"}");
		final Map<String, Object> bad = tool("check_answer", "{\"text\":\"See flef:E5, flef:E99, flef:I4 and the birth flef:E10.\"}");
		final Map<String, Object> uncited = tool("check_answer", "{\"text\":\"The family certainly moved to the coast because of the war, "
			+ "as everybody knows in that region.\"}");

		Assertions.assertEquals(true, good.get("passed"));
		Assertions.assertEquals(2L, good.get("addressesCited"));
		Assertions.assertEquals(false, bad.get("passed"));
		//invented, asked not to be given, and about somebody who may be living: not told apart
		Assertions.assertEquals(List.of("flef:E99", "flef:I4", "flef:E10"), bad.get("unresolved"));
		Assertions.assertTrue(((String)bad.get("advice")).contains("do not invent"));
		Assertions.assertEquals(true, uncited.get("passed"));
		Assertions.assertEquals(1L, uncited.get("paragraphsWithoutAddress"));
		Assertions.assertTrue(((String)uncited.get("advice")).contains("cite"));
		Assertions.assertEquals("missing_argument", error(tool("check_answer", "{}")).get("code"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void aContextCanBeReadAsAResourceAndAWithheldOneIsNotFound() throws Exception{
		final Map<String, Object> read = (Map<String, Object>)rpc("resources/read", "{\"uri\":\"flef://person/I1\"}").get("result");
		final String text = (String)((Map<String, Object>)((List<?>)read.get("contents")).getFirst()).get("text");
		final Map<String, Object> restricted = rpc("resources/read", "{\"uri\":\"flef://person/I4\"}");
		final Map<String, Object> project = (Map<String, Object>)rpc("resources/read", "{\"uri\":\"flef://project\"}").get("result");

		Assertions.assertTrue(text.contains("Giovanni Rossi (flef:I1)"), text);
		Assertions.assertEquals(-32002L, ((Map<?, ?>)restricted.get("error")).get("code"));
		Assertions.assertTrue(((String)((Map<String, Object>)((List<?>)project.get("contents")).getFirst()).get("text")).contains("individuals"));
	}


	/* ======================================================================
	 *                          The tools
	 * ====================================================================== */

	@Test
	@SuppressWarnings("unchecked")
	void theProjectIsDescribedWithoutNamingAnybody() throws Exception{
		final Map<String, Object> project = tool("describe_project", "{}");

		Assertions.assertEquals(10L, ((Map<String, Object>)project.get("records")).get("individuals"));
		Assertions.assertEquals(true, project.get("readOnly"));
		final Map<String, Object> privacy = (Map<String, Object>)project.get("privacy");
		Assertions.assertEquals("external", privacy.get("scope"));
		//Paolo, Anna and Mario may be living, and Luigia asked not to be given
		Assertions.assertEquals(4L, privacy.get("individualsThatMayBeLiving"));
		Assertions.assertEquals(1780L, ((Map<String, Object>)project.get("yearsCovered")).get("from"));
		Assertions.assertEquals(1915L, ((Map<String, Object>)project.get("yearsCovered")).get("to"));
		Assertions.assertTrue(((List<?>)project.get("tools")).contains("search"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void aSearchFindsWhoMayBeNamedAndNoQueryCanFindTheLiving() throws Exception{
		final Map<String, Object> rossi = tool("search", "{\"text\":\"rossi\"}");
		final List<String> ids = ((List<Object>)rossi.get("results")).stream()
			.map(entry -> (String)((Map<String, Object>)entry).get("id"))
			.toList();

		//Luigia is a Rossi who asked not to be given
		Assertions.assertEquals(List.of("flef:I1", "flef:I3", "flef:I5", "flef:I9"), ids);
		Assertions.assertEquals("Giovanni Rossi", ((Map<String, Object>)((List<?>)rossi.get("results")).getFirst()).get("name"));
		Assertions.assertEquals("1780–1840", ((Map<String, Object>)((List<?>)rossi.get("results")).getFirst()).get("lived"));

		//a search cannot tell whether a living person has a name, nor through a relative
		Assertions.assertEquals(0L, tool("search", "{\"text\":\"verdi\"}").get("total"));
		Assertions.assertEquals(0L, tool("search", "{\"text\":\"neri\"}").get("total"));
		Assertions.assertEquals(0L, tool("search", "{\"query\":{\"kind\":\"related\",\"relation\":\"parent\",\"query\":"
			+ "{\"kind\":\"name\",\"text\":\"verdi\"}}}").get("total"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void aStructuredQueryIsAnsweredInPages() throws Exception{
		final String query = "{\"query\":{\"kind\":\"event\",\"type\":\"birth\",\"to\":1849,\"place\":\"Treviso\"},\"limit\":2";

		final Map<String, Object> first = tool("search", query + "}");
		final Map<String, Object> second = tool("search", query + ",\"offset\":2}");

		Assertions.assertEquals(4L, first.get("total"));
		Assertions.assertEquals(true, first.get("hasMore"));
		Assertions.assertEquals(2, ((List<?>)first.get("results")).size());
		Assertions.assertEquals(false, second.get("hasMore"));
		Assertions.assertEquals(2, ((List<?>)second.get("results")).size());
	}

	@Test
	void aMistakeInTheQueryIsToldWithWhatToDo() throws Exception{
		final Map<String, Object> error = error(tool("search", "{\"query\":{\"kind\":\"colour\"}}"));
		final Map<String, Object> missing = error(tool("search", "{}"));

		Assertions.assertEquals("invalid_query", error.get("code"));
		Assertions.assertTrue(((String)error.get("message")).contains("colour"), error.toString());
		Assertions.assertFalse(((String)error.get("hint")).isBlank());
		Assertions.assertEquals("missing_argument", missing.get("code"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void aRecordIsReadWithItsFieldsAndWhatItPointsTo() throws Exception{
		final Map<String, Object> record = tool("get_record", "{\"id\":\"flef:E1\"}");

		Assertions.assertEquals("flef:E1", record.get("id"));
		Assertions.assertEquals("event", record.get("type"));
		final List<String> paths = ((List<Object>)record.get("fields")).stream()
			.map(field -> (String)((Map<String, Object>)field).get("path"))
			.toList();
		Assertions.assertTrue(paths.contains("type"), paths.toString());
		Assertions.assertTrue(paths.contains("date.value.point.value.full_date"), paths.toString());
		final List<String> references = ((List<Object>)record.get("references")).stream()
			.map(reference -> (String)((Map<String, Object>)reference).get("id"))
			.toList();
		Assertions.assertTrue(references.contains("flef:P1"), references.toString());
		Assertions.assertTrue(references.contains("flef:S1"), references.toString());
	}

	@Test
	@SuppressWarnings("unchecked")
	void whatMustNotBeGivenIsNotToldApartFromWhatIsNotThere() throws Exception{
		//Luigia (declared restricted), the birth of the living Paolo, the national identification number of Giovanni, a record that does not exist
		for(final String id : List.of("I4", "E10", "A14", "X99")){
			final Map<String, Object> error = error(tool("get_record", "{\"id\":\"" + id + "\"}"));

			Assertions.assertEquals("not_found", error.get("code"), id);
			Assertions.assertTrue(((String)error.get("message")).contains("or it may not be given"), id);
		}

		final Map<String, Object> living = tool("get_record", "{\"id\":\"I6\"}");
		Assertions.assertEquals("masked", living.get("exposure"));
		Assertions.assertEquals("Living", living.get("label"));
		Assertions.assertFalse(living.containsKey("fields"));
		Assertions.assertEquals("invalid_address", error(tool("get_record", "{\"id\":\"two words\"}")).get("code"));
		Assertions.assertEquals("missing_argument", error(tool("get_record", "{}")).get("code"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void theFreeTextOfARecordIsGivenOnlyIfTheUserAllowedIt() throws Exception{
		final Map<String, Object> without = tool("get_record", "{\"id\":\"I3\"}");
		running.stop();
		running = start(true, golden());
		final Map<String, Object> with = tool("get_record", "{\"id\":\"I3\"}");

		Assertions.assertTrue(MiniJson.write(without).contains("withheld"), MiniJson.write(without));
		Assertions.assertFalse(MiniJson.write(without).contains("farmer"));
		Assertions.assertTrue(MiniJson.write(with).contains("Worked as a farmer"), MiniJson.write(with));
	}

	@Test
	@SuppressWarnings("unchecked")
	void theContextsAreTheOnesOfTheContextBuilderAndNameNobodyWhoMayBeLiving() throws Exception{
		final Map<String, Object> person = tool("get_person_context", "{\"id\":\"I1\",\"max_tokens\":3000}");
		final Map<String, Object> family = tool("get_family_context", "{\"id\":\"flef:I3\"}");
		final Map<String, Object> research = tool("get_research_context", "{}");
		final Map<String, Object> living = tool("get_person_context", "{\"id\":\"I6\"}");

		Assertions.assertTrue(((String)person.get("markdown")).startsWith("# Person: Giovanni Rossi (flef:I1)"));
		Assertions.assertTrue(((String)family.get("markdown")).contains("spouse: Teresa Gallo (flef:I10)"));
		Assertions.assertTrue(((String)research.get("markdown")).startsWith("# Research of the file"));
		Assertions.assertTrue(((String)living.get("markdown")).contains("Living (flef:I6)"));
		for(final String secret : List.of("Paolo", "Verdi", "1930", "XYZ123"))
			for(final Map<String, Object> answer : List.of(person, family, research, living))
				Assertions.assertFalse(MiniJson.write(answer).contains(secret), secret);
		Assertions.assertEquals("not_found", error(tool("get_person_context", "{\"id\":\"I4\"}")).get("code"));
		Assertions.assertEquals("not_an_individual", error(tool("get_person_context", "{\"id\":\"E1\"}")).get("code"));
		Assertions.assertEquals("missing_argument", error(tool("get_family_context", "{}")).get("code"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void theTimelineIsOfThePersonOrOfTheFamily() throws Exception{
		final Map<String, Object> person = tool("get_timeline", "{\"id\":\"I1\"}");
		final Map<String, Object> family = tool("get_timeline", "{\"id\":\"I3\",\"scope\":\"family\"}");

		final List<Object> sections = (List<Object>)person.get("sections");
		Assertions.assertEquals(1, sections.size());
		Assertions.assertEquals("Timeline", ((Map<String, Object>)sections.getFirst()).get("title"));
		Assertions.assertEquals(3, ((List<?>)((Map<String, Object>)sections.getFirst()).get("lines")).size());
		Assertions.assertEquals(List.of("Chronology", "Movements"), ((List<Object>)family.get("sections")).stream()
			.map(section -> ((Map<String, Object>)section).get("title"))
			.toList());
	}

	@Test
	@SuppressWarnings("unchecked")
	void theEvidenceOfAnAssertionIsTracedWithItsVerdict() throws Exception{
		final Map<String, Object> birth = tool("trace_evidence", "{\"id\":\"E1\"}");
		final Map<String, Object> person = tool("trace_evidence", "{\"id\":\"I1\"}");

		final Map<String, Object> trace = (Map<String, Object>)((List<?>)birth.get("traces")).getFirst();
		Assertions.assertEquals("uncontested", trace.get("verdict"));
		Assertions.assertEquals(1L, trace.get("supportingCitations"));
		final Map<String, Object> citation = (Map<String, Object>)((List<?>)trace.get("citations")).getFirst();
		Assertions.assertEquals("flef:S1", citation.get("source"));
		Assertions.assertEquals("Parish register of Treviso", citation.get("title"));
		Assertions.assertTrue(((List<?>)person.get("traces")).size() > 1);
		Assertions.assertEquals("not_found", error(tool("trace_evidence", "{\"id\":\"E10\"}")).get("code"));
		Assertions.assertEquals("no_trace", error(tool("trace_evidence", "{\"id\":\"S1\"}")).get("code"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void theFindingsAboutWhoMayBeLivingAreCountedAndNotGiven() throws Exception{
		final Map<String, Object> all = tool("list_findings", "{}");
		final Map<String, Object> gaps = tool("list_findings", "{\"kind_prefix\":\"gap.\"}");
		final Map<String, Object> about = tool("list_findings", "{\"record_id\":\"I3\"}");
		final Map<String, Object> conflicts = tool("list_conflicts", "{}");

		Assertions.assertEquals(2L, all.get("total"));
		Assertions.assertEquals(1L, all.get("withheldForPrivacy"));
		Assertions.assertFalse(MiniJson.write(all).contains("Paolo"));
		Assertions.assertEquals(1L, gaps.get("total"));
		Assertions.assertEquals(2L, about.get("total"));
		Assertions.assertEquals(1L, conflicts.get("total"));
		Assertions.assertEquals("chronology.child_before_parent", ((Map<String, Object>)((List<?>)conflicts.get("findings")).getFirst()).get("kind"));
		Assertions.assertEquals("not_found", error(tool("list_findings", "{\"record_id\":\"I4\"}")).get("code"));
	}

	@Test
	void theSameCallGivesTheSameAnswer() throws Exception{
		for(final String call : List.of("describe_project|{}", "search|{\"text\":\"rossi\"}", "get_person_context|{\"id\":\"I3\"}",
				"get_family_context|{\"id\":\"I3\"}", "get_record|{\"id\":\"I1\"}", "trace_evidence|{\"id\":\"I1\"}")){
			final String name = call.substring(0, call.indexOf('|'));
			final String arguments = call.substring(call.indexOf('|') + 1);

			Assertions.assertEquals(MiniJson.write(tool(name, arguments)), MiniJson.write(tool(name, arguments)), name);
		}
	}


	/* ======================================================================
	 *                          The proposals
	 * ====================================================================== */

	@Test
	@SuppressWarnings("unchecked")
	void aProposalGoesToTheInboxWithWhoProposedItAndChangesNothingInTheFile() throws Exception{
		rpc("initialize", "{\"protocolVersion\":\"2025-06-18\",\"clientInfo\":{\"name\":\"Claude Desktop\",\"version\":\"1\"}}");
		final int before = served.getRecordCount();

		final Map<String, Object> task = tool("propose_task", "{\"description\":\"Search the baptism register of Treviso for 1806\","
			+ "\"rationale\":\"The birth of Antonio has no source\",\"record_ids\":[\"flef:I3\",\"E5\"],\"priority\":\"High\","
			+ "\"due_date\":\"2027-03-01\",\"_origin\":\"somebody else\"}");
		final Map<String, Object> note = tool("propose_note", "{\"record_id\":\"I1\",\"text\":\"Served as a captain\","
			+ "\"rationale\":\"The military rank is in an attribute but not explained\",\"kind\":\"research\"}");
		final Map<String, Object> conclusion = tool("propose_conclusion", "{\"issue\":\"birth_date\",\"narrative\":\"The register says 1806\","
			+ "\"rationale\":\"Two births\",\"record_ids\":[\"E5\",\"E6\"]}");

		Assertions.assertTrue(((String)task.get("proposal")).startsWith("PR"), task.toString());
		Assertions.assertTrue(((String)task.get("note")).contains("Nothing was changed"));
		Assertions.assertNotNull(note.get("proposal"));
		Assertions.assertNotNull(conclusion.get("proposal"));
		Assertions.assertEquals(before, served.getRecordCount());

		final List<Proposal> waiting = inbox.pending();
		Assertions.assertEquals(3, waiting.size());
		Assertions.assertEquals("high", waiting.getFirst().priority());
		Assertions.assertEquals("2027-03-01", waiting.getFirst().dueDate());
		Assertions.assertEquals(List.of("I3", "E5"), waiting.getFirst().recordIds());
		//who proposes is told by the server, not by the arguments
		Assertions.assertEquals("Claude Desktop", waiting.getFirst().origin());
		Assertions.assertEquals("research", waiting.get(1).noteKind());

		final Map<String, Object> list = tool("list_proposals", "{}");
		Assertions.assertEquals(3L, list.get("total"));
		Assertions.assertTrue(MiniJson.write(list).contains("flef:E5"));
		Assertions.assertFalse(MiniJson.write(list).contains("has no source"), "the list gives titles, not the rationale");
	}

	@Test
	void aProposalThatIsNotAcceptableIsRefusedWithWhatToDo() throws Exception{
		final String task = "{\"description\":\"Do it\",\"rationale\":\"Because\"";

		Assertions.assertEquals("missing_rationale", error(tool("propose_task", "{\"description\":\"Do it\"}")).get("code"));
		Assertions.assertEquals("missing_description", error(tool("propose_task", "{\"rationale\":\"Because\"}")).get("code"));
		Assertions.assertEquals("invalid_priority", error(tool("propose_task", task + ",\"priority\":\"urgent\"}")).get("code"));
		Assertions.assertEquals("invalid_due_date", error(tool("propose_task", task + ",\"due_date\":\"tomorrow\"}")).get("code"));
		Assertions.assertEquals("invalid_address", error(tool("propose_task", task + ",\"record_ids\":[\"two words\"]}")).get("code"));
		Assertions.assertEquals("invalid_argument", error(tool("propose_task", task + ",\"record_ids\":\"I1\"}")).get("code"));
		Assertions.assertEquals("not_found", error(tool("propose_task", task + ",\"record_ids\":[\"X99\"]}")).get("code"));
		Assertions.assertEquals("one_record", error(tool("propose_note", "{\"record_id\":\"I1\",\"text\":\"t\",\"rationale\":\"r\","
			+ "\"record_ids\":[\"I2\"]}")).get("code"));
		//an attribute cannot hold a note here
		Assertions.assertEquals("cannot_have_note", error(tool("propose_note", "{\"record_id\":\"A11\",\"text\":\"t\","
			+ "\"rationale\":\"r\"}")).get("code"));
		Assertions.assertEquals("invalid_note_kind", error(tool("propose_note", "{\"record_id\":\"I1\",\"text\":\"t\",\"rationale\":\"r\","
			+ "\"kind\":\"secret\"}")).get("code"));
		Assertions.assertEquals("records_needed", error(tool("propose_conclusion", "{\"issue\":\"x\",\"narrative\":\"n\","
			+ "\"rationale\":\"r\",\"record_ids\":[]}")).get("code"));
		Assertions.assertEquals(0, inbox.pending().size());
	}

	@Test
	void aRecordThatMayNotBeGivenCannotBeTheSubjectOfAProposalAndIsNotToldApartFromOneThatIsNotThere() throws Exception{
		//Luigia asked not to be given, the birth of the living Paolo is about him, and there is no X99
		for(final String id : List.of("I4", "E10", "X99")){
			final Map<String, Object> error = error(tool("propose_task", "{\"description\":\"d\",\"rationale\":\"r\",\"record_ids\":[\"" + id
				+ "\"]}"));

			Assertions.assertEquals("not_found", error.get("code"), id);
			Assertions.assertTrue(((String)error.get("message")).contains("or it may not be given"), id);
		}
		Assertions.assertEquals(0, inbox.pending().size());
	}

	@Test
	void theSameProposalTwiceAndAnInboxThatIsFullAreRefused() throws Exception{
		final String proposal = "{\"description\":\"Look\",\"rationale\":\"r\",\"title\":\"Same\",\"record_ids\":[\"I1\"]}";

		Assertions.assertNotNull(tool("propose_task", proposal).get("proposal"));
		Assertions.assertEquals("duplicate", error(tool("propose_task", proposal)).get("code"));

		for(int i = 0; i < ProposalInbox.MAX_PENDING; i ++)
			if(tool("propose_task", "{\"description\":\"d\",\"rationale\":\"r\",\"title\":\"T" + i + "\"}").containsKey("error"))
				break;
		Assertions.assertEquals("inbox_full", error(tool("propose_task", "{\"description\":\"d\",\"rationale\":\"r\",\"title\":\"last\"}"))
			.get("code"));
		Assertions.assertEquals(ProposalInbox.MAX_PENDING, inbox.pending().size());
	}

	@Test
	void withoutAnInboxTheServerOnlyReads() throws Exception{
		running.stop();
		running = new McpAccessServer().start(new ExternalAccessConfig(0, TOKEN, false, McpServerTest::golden, () -> FINDINGS, calls::add, null));

		Assertions.assertEquals("no_inbox", error(tool("propose_task", "{\"description\":\"d\",\"rationale\":\"r\"}")).get("code"));
		Assertions.assertEquals("no_inbox", error(tool("list_proposals", "{}")).get("code"));
		Assertions.assertEquals(10L, ((Map<String, Object>)((Map<String, Object>)tool("describe_project", "{}")).get("records")).get("individuals"));
	}

	@Test
	@SuppressWarnings("unchecked")
	void theConflictsAreTheOnesOfTheDashboardAndTheFindingsAboutThem() throws Exception{
		final Map<String, Object> conflicts = tool("list_conflicts", "{}");

		Assertions.assertEquals(1L, conflicts.get("total"));
		final Map<String, Object> dashboard = (Map<String, Object>)conflicts.get("dashboard");
		Assertions.assertTrue(dashboard.containsKey("available"));
		if(Boolean.TRUE.equals(dashboard.get("available")))
			Assertions.assertTrue(dashboard.containsKey("entries"));
	}

	/* ======================================================================
	 *                          The historical data
	 * ====================================================================== */

	/** A dataset of the test: Treviso, a state, an event and an archive. */
	private static final class TestHistory implements HistoricalKnowledge{

		private static final HistorySource SOURCE = new HistorySource("t.S1", "A history of Treviso", "https://example.org/treviso");
		private static final HistoricalFact STATE = new HistoricalFact("t.J1", "state", "Kingdom of Italy (Napoleonic)", "Napoleonic rule.", 1806, 1814,
			null, List.of("Treviso"), List.of(SOURCE));
		private static final HistoricalFact EVENT = new HistoricalFact("t.E1", "territorial_change", "Annexation", "The Veneto is annexed.", 1806, null,
			"30 March 1806", List.of("Treviso"), List.of(SOURCE));
		private static final HistoricalFact ARCHIVE = new HistoricalFact("t.A1", "archive", "Archivio di Stato di Treviso", "civil_registration: the "
			+ "registers.", 1806, 1815, null, List.of("Treviso"), List.of(SOURCE));


		private static boolean here(final String place){
			return (place != null && place.contains("Treviso"));
		}

		@Override
		public String description(){
			return "Test data, version 0";
		}

		@Override
		public List<HistoricalFact> jurisdictions(final String place, final int year){
			return (here(place) && year >= 1806 && year <= 1814? List.of(STATE): List.of());
		}

		@Override
		public List<HistoricalFact> events(final String place, final int fromYear, final int toYear){
			return (here(place) && fromYear <= 1806 && toYear >= 1806? List.of(EVENT): List.of());
		}

		@Override
		public List<HistoricalFact> archives(final String place, final int fromYear, final int toYear){
			return (here(place) && fromYear <= 1815 && toYear >= 1806? List.of(ARCHIVE): List.of());
		}

		@Override
		public java.util.Optional<HistoricalFact> find(final String id){
			return List.of(STATE, EVENT, ARCHIVE).stream()
				.filter(fact -> fact.id().equals(id))
				.findFirst();
		}

	}

	@Test
	@SuppressWarnings("unchecked")
	void theHistoryOfAPlaceIsGivenWithTheAddressesAndTheSourcesOfTheEntries() throws Exception{
		McpAccessServer.historyForTests = new TestHistory();
		running.stop();
		running = start(false, golden());

		final Map<String, Object> history = tool("get_historical_context", "{\"place\":\"Borgo, Treviso, Veneto\",\"year\":1806}");

		Assertions.assertEquals("Test data, version 0", history.get("dataset"));
		final Map<String, Object> state = (Map<String, Object>)((List<Object>)history.get("jurisdictions")).getFirst();
		Assertions.assertEquals("hist:t.J1", state.get("address"));
		Assertions.assertEquals("1806\u20131814", state.get("years"));
		Assertions.assertEquals("hist:t.S1", ((Map<String, Object>)((List<Object>)state.get("sources")).getFirst()).get("address"));
		Assertions.assertEquals("30 March 1806", ((Map<String, Object>)((List<Object>)history.get("events")).getFirst()).get("when"));
		Assertions.assertEquals(1, ((List<Object>)history.get("archives")).size());
		Assertions.assertEquals("missing_argument", error(tool("get_historical_context", "{\"place\":\"Treviso\"}")).get("code"));
		//a place or a year the data do not cover has nothing
		Assertions.assertEquals(List.of(), tool("get_historical_context", "{\"place\":\"Verona\",\"year\":1806}").get("jurisdictions"));
		Assertions.assertEquals(List.of(), tool("get_historical_context", "{\"place\":\"Treviso\",\"year\":1900}").get("jurisdictions"));
		//a span
		Assertions.assertEquals(1, ((List<Object>)tool("get_historical_context", "{\"place\":\"Treviso\",\"year\":1800,\"to_year\":1810}")
			.get("events")).size());
	}

	@Test
	void withoutHistoricalDataTheToolSaysSoAndTheContextsHaveNoHistoricalLine() throws Exception{
		Assertions.assertEquals("no_data", error(tool("get_historical_context", "{\"place\":\"Treviso\",\"year\":1806}")).get("code"));
		@SuppressWarnings("unchecked")
		final Map<String, Object> project = tool("describe_project", "{}");
		Assertions.assertTrue(((String)project.get("historicalData")).startsWith("none installed"));
		Assertions.assertFalse(((String)tool("get_person_context", "{\"id\":\"I3\"}").get("markdown")).contains("hist:"));
	}

	@Test
	void theContextsUseTheHistoricalDataAndTheOptionsOfTheFamilyAndOfTheResearch() throws Exception{
		McpAccessServer.historyForTests = new TestHistory();
		running.stop();
		running = start(false, golden());

		final String person = (String)tool("get_person_context", "{\"id\":\"I3\"}").get("markdown");
		final String plainFamily = (String)tool("get_family_context", "{\"id\":\"I5\"}").get("markdown");
		final String siblings = (String)tool("get_family_context", "{\"id\":\"I5\",\"siblings\":true}").get("markdown");
		final String plainResearch = (String)tool("get_research_context", "{\"id\":\"I3\"}").get("markdown");
		final String archives = (String)tool("get_research_context", "{\"id\":\"I3\",\"archives\":true}").get("markdown");

		Assertions.assertTrue(person.contains("under Kingdom of Italy (Napoleonic) (hist:t.J1)"), person);
		Assertions.assertTrue(person.contains("## Historical setting"));
		Assertions.assertFalse(plainFamily.contains("sibling:"));
		Assertions.assertTrue(siblings.contains("sibling: Carlo Rossi (flef:I9)"), siblings);
		Assertions.assertFalse(plainResearch.contains("Where to look"));
		Assertions.assertTrue(archives.contains("(hist:t.A1)"), archives);
		Assertions.assertEquals("Test data, version 0", tool("describe_project", "{}").get("historicalData"));
	}

	@Test
	void anAnswerThatCitesTheHistoricalDataIsCheckedAgainstIt() throws Exception{
		McpAccessServer.historyForTests = new TestHistory();
		running.stop();
		running = start(false, golden());

		final Map<String, Object> result = tool("check_answer", "{\"text\":\"Treviso was Napoleonic then (hist:t.J1) and annexed (hist:t.E1), "
			+ "with a source (hist:t.S9) that does not exist.\"}");

		Assertions.assertEquals(false, result.get("passed"));
		Assertions.assertEquals(List.of("hist:t.S9"), result.get("unresolved"));
	}

	/* ======================================================================
	 *                          The log, and the launcher
	 * ====================================================================== */

	@Test
	void everyCallIsLoggedWithWhatWasAskedAndNotWithTheAnswer() throws Exception{
		tool("get_person_context", "{\"id\":\"I1\"}");
		tool("search", "{\"query\":{\"kind\":\"colour\"}}");

		final ExternalAccessCall ok = calls.get(0);
		final ExternalAccessCall failed = calls.get(1);
		Assertions.assertEquals("get_person_context", ok.tool());
		Assertions.assertEquals(List.of("I1"), ok.recordIds());
		Assertions.assertTrue(ok.ok());
		Assertions.assertTrue(ok.arguments().contains("I1"));
		Assertions.assertFalse(ok.arguments().contains("Giovanni"));
		Assertions.assertFalse(failed.ok());
		Assertions.assertTrue(failed.message().contains("colour"), failed.message());
	}

	@Test
	void theLauncherForwardsTheMessagesAndKeepsQuietOnNotifications() throws Exception{
		final String input = "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"ping\"}\n\n"
			+ "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}\n"
			+ "{\"jsonrpc\":\"2.0\",\"id\":\"abc\",\"method\":\"tools/list\"}\n";
		final ByteArrayOutputStream out = new ByteArrayOutputStream();

		McpStdioBridge.run(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)), out, url(), TOKEN);

		final List<String> lines = List.of(out.toString(StandardCharsets.UTF_8).strip().split("\n"));
		Assertions.assertEquals(2, lines.size(), lines.toString());
		Assertions.assertEquals(7L, MiniJson.parseObject(lines.get(0)).get("id"));
		Assertions.assertEquals("abc", MiniJson.parseObject(lines.get(1)).get("id"));
	}

	@Test
	void theLauncherAnswersARequestWithAnErrorWhenTheApplicationIsNotThere() throws Exception{
		final String input = "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"ping\"}\n{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}\n";
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		final int port = running.port();
		running.stop();

		McpStdioBridge.run(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)), out,
			"http://127.0.0.1:" + port + McpAccessServer.PATH, TOKEN);

		final List<String> lines = List.of(out.toString(StandardCharsets.UTF_8).strip().split("\n"));
		Assertions.assertEquals(1, lines.size(), lines.toString());
		final Map<String, Object> answer = MiniJson.parseObject(lines.getFirst());
		Assertions.assertEquals(3L, answer.get("id"));
		Assertions.assertTrue(((String)((Map<?, ?>)answer.get("error")).get("message")).contains("not running"), answer.toString());
		running = start(false, golden());
	}

	@Test
	void theIdOfAMessageIsFoundWhereverItIsAndNotInsideItsContent(){
		Assertions.assertEquals("5", McpStdioBridge.idOf("{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"x\"}"));
		Assertions.assertEquals("\"a\\\"b\"", McpStdioBridge.idOf("{\"id\":\"a\\\"b\",\"method\":\"x\"}"));
		Assertions.assertEquals("9", McpStdioBridge.idOf("{\"method\":\"x\",\"params\":{\"id\":1},\"id\":9}"));
		Assertions.assertNull(McpStdioBridge.idOf("{\"method\":\"notifications/x\",\"params\":{\"id\":1}}"));
		Assertions.assertNull(McpStdioBridge.idOf("{\"method\":\"x\",\"params\":\"\\\"id\\\":4\"}"));
		Assertions.assertNull(McpStdioBridge.idOf("not json"));
	}

	@Test
	void theLauncherToStartIsDescribedWithoutTheSecrets(){
		final ExternalAccessServer.Launcher launcher = new McpAccessServer().launcher(1234, TOKEN);

		Assertions.assertNotNull(launcher);
		Assertions.assertTrue(launcher.command().contains(McpStdioBridge.class.getName()), launcher.command().toString());
		Assertions.assertFalse(launcher.command().contains(TOKEN));
		Assertions.assertEquals(TOKEN, launcher.token());
		Assertions.assertEquals(1234, launcher.port());
	}

}

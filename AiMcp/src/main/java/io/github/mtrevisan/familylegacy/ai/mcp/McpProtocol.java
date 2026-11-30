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

import io.github.mtrevisan.familylegacy.ai.context.AiContextProvider;
import io.github.mtrevisan.familylegacy.externalcontext.ContextKind;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessCall;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledges;
import io.github.mtrevisan.familylegacy.externalcontext.PromptInfo;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;


/**
 * The Model Context Protocol, as far as a read-only server needs it: JSON-RPC 2.0 messages, {@code initialize}, the tools, the resources
 * (the context of a person, of a family, of the research), and an empty list of prompts. A message is answered, or, if it is a
 * notification, not.
 * <p>
 * It knows nothing of HTTP: {@link #handle(String)} takes the text of a message and gives the text of the answer ({@code null} if there is
 * none), so that the same code serves the HTTP server and the tests.
 * </p>
 */
final class McpProtocol{

	private static final Logger LOGGER = LoggerFactory.getLogger(McpProtocol.class);

	/** The versions of the protocol that are spoken, the newest first. */
	static final List<String> VERSIONS = List.of("2025-06-18", "2025-03-26", "2024-11-05");
	static final int PARSE_ERROR = -32700;
	static final int INVALID_REQUEST = -32600;
	static final int METHOD_NOT_FOUND = -32601;
	static final int INVALID_PARAMS = -32602;
	static final int INTERNAL_ERROR = -32603;
	static final int RESOURCE_NOT_FOUND = -32002;
	private static final int MAX_LOGGED_ARGUMENTS = 300;
	private static final String RESOURCE_PREFIX = "flef://";
	private static final String INSTRUCTIONS = """
		This server reads a genealogy file (FLEF); it cannot change it. The only thing it accepts is a proposal (propose_task, propose_note, \
		propose_conclusion): it goes to an inbox, the user reviews it and decides, and nothing is in the file until then; say why you propose \
		it. The prompts are genealogy tasks with their rules: check your answer with check_answer before you finish. Start with describe_project, then search for individuals and read their \
		context (get_person_context, get_family_context, get_research_context). Every record is named by its address (flef:I12): cite the \
		addresses you rely on, say what is a fact (it comes from a record), what is an inference and what is a hypothesis, and say so when data \
		is missing. People who may be living are not given, and what the user marked private or confidential is left out.""";


	private final Supplier<McpSession> sessions;
	private final Consumer<ExternalAccessCall> listener;
	private final String version;
	private final List<McpTools.Tool> tools = McpTools.all();
	/** The name of the program that last said hello (the origin of its proposals); a server has one user at a time. */
	private volatile String client = "an AI program";


	/**
	 * @param sessions	Gives what the tools need of the file as it is now (it is asked at every call).
	 * @param listener	Told about the calls that read the file.
	 * @param version	The version of the application, for {@code serverInfo}.
	 */
	McpProtocol(final Supplier<McpSession> sessions, final Consumer<ExternalAccessCall> listener, final String version){
		this.sessions = sessions;
		this.listener = listener;
		this.version = version;
	}


	/**
	 * @param text	The text of a message (or of a batch of them).
	 * @return	The text of the answer, {@code null} if the message needs none (a notification).
	 */
	String handle(final String text){
		final Object parsed;
		try{
			parsed = MiniJson.parse(text);
		}
		catch(final IllegalArgumentException e){
			return MiniJson.write(error(null, PARSE_ERROR, "Not valid JSON: " + e.getMessage()));
		}

		if(parsed instanceof List<?> batch){
			if(batch.isEmpty())
				return MiniJson.write(error(null, INVALID_REQUEST, "An empty batch"));

			final List<Object> answers = new ArrayList<>();
			for(final Object message : batch){
				final Object answer = handleMessage(message);
				if(answer != null)
					answers.add(answer);
			}
			return (answers.isEmpty()? null: MiniJson.write(answers));
		}

		final Object answer = handleMessage(parsed);
		return (answer != null? MiniJson.write(answer): null);
	}

	private Object handleMessage(final Object message){
		if(!(message instanceof Map<?, ?> map) || !"2.0".equals(map.get("jsonrpc")) || !(map.get("method") instanceof String method))
			return error(idOf(message), INVALID_REQUEST, "Not a JSON-RPC 2.0 request");

		final Object id = map.get("id");
		final boolean notification = !map.containsKey("id");
		final Object params = map.get("params");
		try{
			final Object result = switch(method){
				case "initialize" -> initialize(params);
				case "ping" -> new LinkedHashMap<String, Object>();
				case "tools/list" -> toolList();
				case "tools/call" -> callTool(params);
				case "resources/list" -> resourceList();
				case "resources/templates/list" -> resourceTemplates();
				case "resources/read" -> readResource(params);
				case "prompts/list" -> promptList();
				case "prompts/get" -> getPrompt(params);
				default -> {
					if(notification || method.startsWith("notifications/"))
						yield null;
					throw new ProtocolException(METHOD_NOT_FOUND, "Method not found: " + method);
				}
			};
			if(notification)
				return null;

			final Map<String, Object> answer = new LinkedHashMap<>();
			answer.put("jsonrpc", "2.0");
			answer.put("id", id);
			answer.put("result", result);
			return answer;
		}
		catch(final ProtocolException e){
			return (notification? null: error(id, e.code, e.getMessage()));
		}
		catch(final RuntimeException e){
			LOGGER.warn("The MCP could not answer {}", method, e);
			return (notification? null: error(id, INTERNAL_ERROR, "The server failed: " + e.getClass().getSimpleName()));
		}
	}


	/* ======================================================================
	 *                          Lifecycle and listings
	 * ====================================================================== */

	private Object initialize(final Object params){
		String requested = null;
		if(params instanceof Map<?, ?> map){
			if(map.get("protocolVersion") instanceof String text)
				requested = text;
			if(map.get("clientInfo") instanceof Map<?, ?> info && info.get("name") instanceof String name && !name.isBlank())
				client = StringUtils.abbreviate(name.strip(), 60);
		}
		final Map<String, Object> capabilities = new LinkedHashMap<>();
		capabilities.put("tools", properties("listChanged", false));
		capabilities.put("resources", properties("subscribe", false, "listChanged", false));
		capabilities.put("prompts", properties("listChanged", false));

		final Map<String, Object> result = new LinkedHashMap<>();
		result.put("protocolVersion", (requested != null && VERSIONS.contains(requested)? requested: VERSIONS.getFirst()));
		result.put("capabilities", capabilities);
		result.put("serverInfo", properties("name", "familylegacy", "title", "FamilyLegacy", "version", version));
		result.put("instructions", INSTRUCTIONS);
		return result;
	}

	private Object toolList(){
		final List<Object> list = new ArrayList<>();
		for(final McpTools.Tool tool : tools)
			list.add(properties("name", tool.name(), "title", tool.title(), "description", tool.description(),
				"inputSchema", tool.inputSchema(), "annotations", properties("readOnlyHint", !tool.name().startsWith("propose_"),
					"destructiveHint", false, "idempotentHint", !tool.name().startsWith("propose_"), "openWorldHint", false)));
		return properties("tools", list);
	}

	/* ======================================================================
	 *                          Prompts
	 * ====================================================================== */

	/** The genealogy prompts: a task, the rules of how to answer, and the context the task needs. */
	private Object promptList(){
		final List<Object> list = new ArrayList<>();
		for(final PromptInfo info : new AiContextProvider(HistoricalKnowledges.first().orElse(null)).prompts())
			list.add(properties("name", info.id(), "title", info.title(), "description", info.description(), "arguments", List.of(
				properties("name", "id", "description", (info.needsIndividual()
					? "The address of the individual (flef:I12)": "The address of the individual; leave out for the whole file"),
					"required", info.needsIndividual()),
				properties("name", "focus", "description", "What you want to know in particular (optional)", "required", false),
				properties("name", "max_tokens", "description", "About how many tokens of context at most (optional, default "
					+ info.tokenBudget() + ")", "required", false))));
		return properties("prompts", list);
	}

	private Object getPrompt(final Object params){
		if(!(params instanceof Map<?, ?> map) || !(map.get("name") instanceof String name))
			throw new ProtocolException(INVALID_PARAMS, "prompts/get needs a name");

		final Map<String, Object> arguments = argumentsOf(map.get("arguments"));
		final long start = System.nanoTime();
		try{
			final McpSession session = sessions.get();
			final String id = (arguments.get("id") instanceof String text && !text.isBlank()? McpTools.individualOf(session, text): null);
			final String focus = (arguments.get("focus") instanceof String text && !text.isBlank()? text: null);
			int tokens = ContextRequest.DEFAULT_TOKEN_BUDGET;
			if(arguments.get("max_tokens") != null)
				try{
					tokens = Math.max(500, Math.min(McpTools.MAX_TOKENS, Integer.parseInt(String.valueOf(arguments.get("max_tokens")).strip())));
				}
				catch(final NumberFormatException e){
					throw new McpError("invalid_argument", "'max_tokens' must be a whole number", "For example 6000");
				}

			final ContextResult result = new AiContextProvider(session.history()).prompt(new ContextRequest(session.model(),
				(id != null? ContextKind.PERSON: ContextKind.RESEARCH), id, true, session.allowFreeText(), tokens, session.findings(),
				LocalDate.now()), name, focus);
			if(!result.isAvailable())
				throw new McpError("not_available", result.problem(), "Check the name of the prompt and the address of the individual");

			log("prompts/get " + name, arguments, null, start);
			final String description = new AiContextProvider(HistoricalKnowledges.first().orElse(null)).prompts().stream()
				.filter(info -> info.id().equals(name))
				.map(PromptInfo::description)
				.findFirst()
				.orElse(name);
			return properties("description", description, "messages", List.of(properties("role", "user",
				"content", properties("type", "text", "text", result.markdown()))));
		}
		catch(final McpError e){
			log("prompts/get " + name, arguments, e.getMessage(), start);
			throw new ProtocolException(INVALID_PARAMS, e.getMessage());
		}
	}


	private Object resourceList(){
		return properties("resources", List.of(properties("uri", RESOURCE_PREFIX + "project", "name", "project",
			"title", "Project overview", "description", "What the project holds and what the privacy rules hide",
			"mimeType", "application/json")));
	}

	private Object resourceTemplates(){
		final List<Object> templates = new ArrayList<>();
		templates.add(properties("uriTemplate", RESOURCE_PREFIX + "person/{id}", "name", "person-context", "title", "Context of a person",
			"description", "The curated context of an individual, as Markdown", "mimeType", "text/markdown"));
		templates.add(properties("uriTemplate", RESOURCE_PREFIX + "family/{id}", "name", "family-context", "title", "Context of a family",
			"description", "The curated context of the family of an individual, as Markdown", "mimeType", "text/markdown"));
		templates.add(properties("uriTemplate", RESOURCE_PREFIX + "research/{id}", "name", "research-context", "title", "Research about a person",
			"description", "What is open in the research about an individual (research/ alone is the whole file), as Markdown",
			"mimeType", "text/markdown"));
		return properties("resourceTemplates", templates);
	}


	/* ======================================================================
	 *                          Tools
	 * ====================================================================== */

	private Object callTool(final Object params){
		if(!(params instanceof Map<?, ?> map) || !(map.get("name") instanceof String name))
			throw new ProtocolException(INVALID_PARAMS, "tools/call needs a name");

		final McpTools.Tool tool = tools.stream()
			.filter(candidate -> candidate.name().equals(name))
			.findFirst()
			.orElseThrow(() -> new ProtocolException(INVALID_PARAMS, "Unknown tool: " + name));
		final Map<String, Object> arguments = new LinkedHashMap<>(argumentsOf(map.get("arguments")));
		//who proposes is told by the server, never by the arguments
		arguments.put(McpTools.ORIGIN, client);

		final long start = System.nanoTime();
		Map<String, Object> structured = null;
		String failure = null;
		try{
			@SuppressWarnings("unchecked")
			final Map<String, Object> answer = (Map<String, Object>)tool.handler().apply(sessions.get(), arguments);
			structured = answer;
		}
		catch(final McpError e){
			failure = e.getMessage();
			structured = properties("error", properties("code", e.code(), "message", e.getMessage(), "hint", e.hint()));
		}
		catch(final RuntimeException e){
			LOGGER.warn("The tool {} failed", name, e);
			failure = "The tool failed";
			structured = properties("error", properties("code", "internal_error", "message", "The tool failed", "hint",
				"Try again, or with a narrower request"));
		}

		String text = MiniJson.write(structured);
		if(failure == null && text.length() > McpTools.MAX_RESULT_CHARACTERS){
			failure = "The answer is too big";
			structured = properties("error", properties("code", "too_big", "message",
				"The answer would be " + text.length() + " characters", "hint", "Ask for less: a smaller limit, or fewer tokens"));
			text = MiniJson.write(structured);
		}
		log(name, arguments, failure, start);

		final Map<String, Object> result = new LinkedHashMap<>();
		result.put("content", List.of(properties("type", "text", "text", text)));
		result.put("structuredContent", structured);
		result.put("isError", failure != null);
		return result;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> argumentsOf(final Object arguments){
		if(arguments == null)
			return new LinkedHashMap<>();
		if(arguments instanceof Map<?, ?> map)
			return (Map<String, Object>)map;
		throw new ProtocolException(INVALID_PARAMS, "'arguments' must be an object");
	}


	/* ======================================================================
	 *                          Resources
	 * ====================================================================== */

	private Object readResource(final Object params){
		if(!(params instanceof Map<?, ?> map) || !(map.get("uri") instanceof String uri))
			throw new ProtocolException(INVALID_PARAMS, "resources/read needs a uri");
		if(!uri.startsWith(RESOURCE_PREFIX))
			throw new ProtocolException(RESOURCE_NOT_FOUND, "Unknown resource: " + uri);

		final String rest = uri.substring(RESOURCE_PREFIX.length());
		final String kind = StringUtils.substringBefore(rest, "/");
		final String id = StringUtils.substringAfter(rest, "/");
		final String toolName;
		final Map<String, Object> arguments = new LinkedHashMap<>();
		switch(kind){
			case "project" -> toolName = "describe_project";
			case "person" -> toolName = "get_person_context";
			case "family" -> toolName = "get_family_context";
			case "research" -> toolName = "get_research_context";
			default -> throw new ProtocolException(RESOURCE_NOT_FOUND, "Unknown resource: " + uri);
		}
		if(!id.isEmpty())
			arguments.put("id", id);

		final McpTools.Tool tool = tools.stream()
			.filter(candidate -> candidate.name().equals(toolName))
			.findFirst()
			.orElseThrow();
		final long start = System.nanoTime();
		try{
			@SuppressWarnings("unchecked")
			final Map<String, Object> answer = (Map<String, Object>)tool.handler().apply(sessions.get(), arguments);
			log("resources/read " + uri, arguments, null, start);
			final boolean markdown = answer.containsKey("markdown");
			return properties("contents", List.of(properties("uri", uri, "mimeType", (markdown? "text/markdown": "application/json"),
				"text", (markdown? (String)answer.get("markdown"): MiniJson.write(answer)))));
		}
		catch(final McpError e){
			log("resources/read " + uri, arguments, e.getMessage(), start);
			throw new ProtocolException(RESOURCE_NOT_FOUND, e.getMessage());
		}
	}


	/* ======================================================================
	 *                          Helpers
	 * ====================================================================== */

	private void log(final String name, final Map<String, Object> arguments, final String failure, final long startNanos){
		try{
			final Map<String, Object> logged = new LinkedHashMap<>(arguments);
			logged.remove(McpTools.ORIGIN);
			String text = MiniJson.write(logged);
			if(text.length() > MAX_LOGGED_ARGUMENTS)
				text = text.substring(0, MAX_LOGGED_ARGUMENTS) + "…";
			final List<String> ids = new ArrayList<>();
			for(final RecordAddress address : RecordAddress.findAll(text.replace("\"", " ")))
				ids.add(address.id());
			for(final String key : List.of("id", "record_id"))
				if(arguments.get(key) instanceof String value)
					RecordAddress.parse(value)
						.filter(address -> !ids.contains(address.id()))
						.ifPresent(address -> ids.add(address.id()));
			listener.accept(new ExternalAccessCall(Instant.now(), name, text, ids, failure == null, StringUtils.defaultString(failure),
				(System.nanoTime() - startNanos) / 1_000_000L));
		}
		catch(final RuntimeException e){
			LOGGER.debug("The call could not be logged: {}", e.toString());
		}
	}

	private static Map<String, Object> error(final Object id, final int code, final String message){
		final Map<String, Object> answer = new LinkedHashMap<>();
		answer.put("jsonrpc", "2.0");
		answer.put("id", id);
		answer.put("error", properties("code", code, "message", message));
		return answer;
	}

	private static Object idOf(final Object message){
		return (message instanceof Map<?, ?> map? map.get("id"): null);
	}

	private static Map<String, Object> properties(final Object... keyValues){
		final Map<String, Object> map = new LinkedHashMap<>();
		for(int i = 0; i < keyValues.length; i += 2)
			map.put((String)keyValues[i], keyValues[i + 1]);
		return map;
	}


	/** An error of the protocol (not of a tool): it is answered with a JSON-RPC error. */
	private static final class ProtocolException extends RuntimeException{

		private static final long serialVersionUID = 1L;


		private final int code;


		ProtocolException(final int code, final String message){
			super(message);

			this.code = code;
		}

	}

}

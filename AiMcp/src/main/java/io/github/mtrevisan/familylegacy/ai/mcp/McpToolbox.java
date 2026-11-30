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

import io.github.mtrevisan.familylegacy.ai.privacy.AiScope;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;


/**
 * The tools of the server, without the server: what the built-in assistant calls, so that the answers are the same as the ones of an
 * AI program that is connected through the protocol (one implementation of the tools, two front ends).
 * <p>
 * The tools read the file through the privacy gate of the scope: {@link AiScope#EXTERNAL} for a service outside this computer (the people
 * who may be living are masked), {@link AiScope#LOCAL_ONLY} for a model that runs on this computer.
 */
public final class McpToolbox{

	private static final Logger LOGGER = LoggerFactory.getLogger(McpToolbox.class);


	/** A tool as the model is told about it. */
	public record ToolInfo(String name, String description, Map<String, Object> schema){}

	/**
	 * What a tool answered.
	 *
	 * @param json	The answer, as the text a model reads (an error is an object with {@code error}).
	 * @param data	The answer as a structure.
	 * @param error	Whether the tool could not answer.
	 */
	public record Outcome(String json, Map<String, Object> data, boolean error){}


	private final McpSession session;
	private final List<McpTools.Tool> tools;
	private final String origin;


	/**
	 * @param model	The file.
	 * @param scope	Where the answers go.
	 * @param allowFreeText	Whether the free text (notes, descriptions) may go to an external destination.
	 * @param findings	The findings of the assistant about the file.
	 * @param proposals	Where the proposals of the assistant go, {@code null} if there is no inbox.
	 * @param origin	Who proposes (it is written in the proposals).
	 */
	public McpToolbox(final FLEFModel model, final AiScope scope, final boolean allowFreeText, final Supplier<List<ContextFinding>> findings,
			final ProposalSink proposals, final String origin){
		session = new McpSession(model, scope, allowFreeText, findings, proposals);
		tools = McpTools.all();
		this.origin = origin;
	}


	/** @return	The tools, in the order they are listed. */
	public List<ToolInfo> tools(){
		return tools.stream()
			.map(tool -> new ToolInfo(tool.name(), tool.description(), tool.inputSchema()))
			.toList();
	}

	/**
	 * Calls a tool.
	 *
	 * @param name	The name of the tool.
	 * @param arguments	The arguments (may be {@code null}).
	 * @param maxCharacters	The most the answer may be long: a longer one is replaced by an error that asks for less.
	 * @return	What the tool answered; it never throws.
	 */
	public Outcome call(final String name, final Map<String, Object> arguments, final int maxCharacters){
		final McpTools.Tool tool = tools.stream()
			.filter(candidate -> candidate.name().equals(name))
			.findFirst()
			.orElse(null);
		if(tool == null)
			return failure("unknown_tool", "There is no tool " + name, "Use one of the tools that were listed");

		final Map<String, Object> args = new LinkedHashMap<>();
		if(arguments != null)
			args.putAll(arguments);
		args.put(McpTools.ORIGIN, origin);
		try{
			@SuppressWarnings("unchecked")
			final Map<String, Object> answer = (Map<String, Object>)tool.handler().apply(session, args);
			final String json = MiniJson.write(answer);
			if(json.length() > maxCharacters)
				return failure("too_big", "The answer would be " + json.length() + " characters", "Ask for less: a smaller limit, or fewer tokens");
			return new Outcome(json, answer, false);
		}
		catch(final McpError e){
			return failure(e.code(), e.getMessage(), e.hint());
		}
		catch(final RuntimeException e){
			LOGGER.warn("The tool {} failed", name, e);
			return failure("internal_error", "The tool failed", "Try again, or with a narrower request");
		}
	}

	private static Outcome failure(final String code, final String message, final String hint){
		final Map<String, Object> error = new LinkedHashMap<>();
		error.put("code", code);
		error.put("message", message);
		error.put("hint", hint);
		final Map<String, Object> data = new LinkedHashMap<>();
		data.put("error", error);
		return new Outcome(MiniJson.write(data), data, true);
	}

	/** @return	The gate of the privacy of the scope (what may be said of a record). */
	public io.github.mtrevisan.familylegacy.ai.privacy.AiPrivacyGate gate(){
		return session.gate();
	}

	/** @return	The file. */
	public FLEFModel model(){
		return session.model();
	}

}

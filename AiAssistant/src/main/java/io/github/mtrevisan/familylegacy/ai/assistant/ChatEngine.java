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

import io.github.mtrevisan.familylegacy.ai.context.GenealogyPrompts;
import io.github.mtrevisan.familylegacy.ai.context.GroundingCheck;
import io.github.mtrevisan.familylegacy.ai.mcp.McpToolbox;
import io.github.mtrevisan.familylegacy.ai.privacy.AiScope;
import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.externalcontext.ChatLink;
import io.github.mtrevisan.familylegacy.externalcontext.ChatProviderInfo;
import io.github.mtrevisan.familylegacy.externalcontext.ChatReply;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSession;
import io.github.mtrevisan.familylegacy.externalcontext.ChatStep;
import io.github.mtrevisan.familylegacy.externalcontext.ChatUsage;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;


/**
 * A conversation: the model answers, and where it needs the file it calls the tools (the same ones of the server, through the same privacy
 * rules) until it has what it needs. The records of a search come from the tool, not from the model; every address in the answer is checked.
 */
final class ChatEngine implements ChatSession{

	/** How many times the model may call tools for one question before it must answer. */
	static final int MAX_ROUNDS = 8;
	/** The most characters of the answer of a tool that go back to the model. */
	static final int MAX_TOOL_CHARACTERS = 40_000;
	/** The most characters of the conversation that are kept (the oldest questions go first). */
	static final int MAX_HISTORY_CHARACTERS = 150_000;
	private static final String ORIGIN = "Ask AI";

	private static final String ASSISTANT_RULES = """
		## The assistant

		You are the research assistant of a genealogy application. The researcher asks about their own file; you read it only through the tools \
		you are given.

		- To find people, call the tool search with a structured query: the list of the records found comes from the file, not from you. Do not \
		list people from memory and do not invent them.
		- Turn the question into the query: names, sex, events (type, years, place), facts a person has or lacks (has), attributes and relatives \
		(related). Where the question has no exact structure (for example "the Napoleonic period"), choose the range of years yourself and say \
		in the answer which one you chose, so that the researcher can change it.
		- If a name matches several people, show the candidates (name, years, address) and ask which one is meant: never guess.
		- To explain a person, a family or the research call get_person_context, get_family_context or get_research_context; to see why \
		something is believed, trace_evidence; for what the application found, list_findings and list_conflicts.
		- If a tool answers with an error, read its hint and try again once, or tell the researcher what cannot be answered.
		- Answer in the language of the question, and be brief.""";


	private final ChatProviderInfo provider;
	private final Connection connection;
	private final Dialect dialect;
	private final McpToolbox toolbox;
	private final Http http = new Http();
	private final String system;
	private final List<Message> history = new ArrayList<>();

	private volatile boolean cancelled;
	private long requests;
	private long inputTokens;
	private long outputTokens;


	ChatEngine(final ChatProviderInfo provider, final Connection connection, final Dialect dialect, final FLEFModel model,
			final boolean allowFreeText, final Supplier<List<ContextFinding>> findings, final ProposalSink proposals){
		this.provider = provider;
		this.connection = connection;
		this.dialect = dialect;
		//a model that runs on this computer may be told of the living: nothing leaves it
		toolbox = new McpToolbox(model, (provider.local()? AiScope.LOCAL_ONLY: AiScope.EXTERNAL), allowFreeText, findings, proposals,
			ORIGIN + " (" + provider.name() + ")");
		system = ASSISTANT_RULES + "\n\n" + GenealogyPrompts.RULES;
	}


	@Override
	public ChatProviderInfo provider(){
		return provider;
	}

	@Override
	public String preview(final String question){
		final StringBuilder text = new StringBuilder();
		text.append("Sent to: ").append(connection.endpoint()).append('\n');
		text.append("Model: ").append(connection.model()).append('\n');
		text.append(provider.local()? "It stays on this computer.\n": "It leaves this computer: the living are masked, what is restricted or "
			+ "confidential is left out.\n");
		text.append("\n--- Instructions ---\n").append(system).append('\n');
		text.append("\n--- Tools the model may call ---\n");
		for(final McpToolbox.ToolInfo tool : toolbox.tools())
			text.append(tool.name()).append(": ").append(StringUtils.abbreviate(tool.description(), 100)).append('\n');
		text.append("\n--- The conversation ---\n");
		for(final Message message : history)
			if(message.role() == Message.Role.USER)
				text.append("You: ").append(message.text()).append('\n');
			else if(message.role() == Message.Role.ASSISTANT && StringUtils.isNotBlank(message.text()))
				text.append("Assistant: ").append(message.text()).append('\n');
		text.append("You: ").append(question).append('\n');
		text.append("\nWhen the model calls a tool, what the tool reads of your file (through the same privacy rules) is sent back to it.\n");
		return text.toString();
	}

	@Override
	public synchronized ChatReply ask(final String question) throws ChatException{
		if(StringUtils.isBlank(question))
			throw new ChatException("Write a question");

		cancelled = false;
		final int mark = history.size();
		history.add(Message.user(question));
		final List<ChatStep> steps = new ArrayList<>();
		try{
			for(int round = 0; round < MAX_ROUNDS; round ++){
				trim();
				final Completion completion = dialect.complete(connection, http, system, history, toolbox.tools());
				requests ++;
				inputTokens += completion.inputTokens();
				outputTokens += completion.outputTokens();
				if(cancelled)
					throw new ChatException("Cancelled");

				history.add(Message.assistant(completion.text(), completion.calls()));
				if(completion.calls().isEmpty()){
					final String text = completion.text().strip();
					final GroundingCheck.Result check = GroundingCheck.check(toolbox.model(), toolbox.gate(), text);
					return new ChatReply(text, steps, check.unresolved(), usage());
				}

				for(final ToolCall call : completion.calls()){
					final McpToolbox.Outcome outcome = toolbox.call(call.name(), call.arguments(), MAX_TOOL_CHARACTERS);
					steps.add(new ChatStep(call.name(), MiniJson.write(call.arguments()), outcome.error(),
						("search".equals(call.name()) && !outcome.error()? found(outcome.data()): List.of())));
					history.add(Message.tool(call.id(), outcome.json()));
				}
			}
			throw new ChatException("The model kept calling tools without answering: ask in a simpler way");
		}
		catch(final ChatException e){
			//a question that failed is not part of the conversation
			while(history.size() > mark)
				history.removeLast();
			throw e;
		}
	}

	@Override
	public List<ChatLink> search(final String queryJson){
		final Map<String, Object> arguments = new LinkedHashMap<>();
		try{
			arguments.put("query", MiniJson.parseObject(queryJson));
		}
		catch(final IllegalArgumentException e){
			return List.of();
		}
		final McpToolbox.Outcome outcome = toolbox.call("search", arguments, MAX_TOOL_CHARACTERS);
		return (outcome.error()? List.of(): found(outcome.data()));
	}

	@Override
	public void cancel(){
		cancelled = true;
		http.cancel();
	}

	@Override
	public synchronized ChatUsage usage(){
		return new ChatUsage(requests, inputTokens, outputTokens);
	}

	@Override
	public synchronized void reset(){
		history.clear();
	}


	private static List<ChatLink> found(final Map<String, Object> data){
		final List<ChatLink> links = new ArrayList<>();
		if(data.get("results") instanceof List<?> results)
			for(final Object item : results)
				if(item instanceof Map<?, ?> entry && entry.get("id") instanceof String id){
					final Object name = entry.get("name");
					final Object lived = entry.get("lived");
					links.add(new ChatLink(id, (name != null? name: id) + (lived != null? " (" + lived + ")": StringUtils.EMPTY)));
				}
		return links;
	}

	/** Forgets the oldest questions (with their tool calls and answers, that go together) when the conversation is too long to be sent. */
	private void trim(){
		while(length() > MAX_HISTORY_CHARACTERS){
			int next = 1;
			while(next < history.size() && history.get(next).role() != Message.Role.USER)
				next ++;
			//the question that is being answered stays, whatever its size
			if(next >= history.size())
				return;

			history.subList(0, next).clear();
		}
	}

	private int length(){
		int length = 0;
		for(final Message message : history)
			length += StringUtils.length(message.text());
		return length;
	}

}

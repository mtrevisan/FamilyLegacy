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

import io.github.mtrevisan.familylegacy.ai.mcp.McpToolbox;
import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/** The form of the messages of Anthropic (Claude). */
final class AnthropicDialect implements Dialect{

	static final String VERSION = "2023-06-01";
	private static final int MAX_TOKENS = 4096;


	@Override
	public Completion complete(final Connection connection, final Http http, final String system, final List<Message> history,
			final List<McpToolbox.ToolInfo> tools) throws ChatException{
		final Map<String, String> headers = new LinkedHashMap<>();
		headers.put("x-api-key", StringUtils.defaultString(connection.apiKey()));
		headers.put("anthropic-version", VERSION);
		final String answer = http.post(connection.endpoint() + "/messages", headers, MiniJson.write(request(connection, system, history, tools)));
		return parse(answer);
	}

	static Map<String, Object> request(final Connection connection, final String system, final List<Message> history,
			final List<McpToolbox.ToolInfo> tools){
		final List<Object> messages = new ArrayList<>();
		List<Object> results = null;
		for(final Message message : history){
			if(message.role() == Message.Role.TOOL){
				//all the answers of the tools of a turn go together in one message of the user
				if(results == null){
					results = new ArrayList<>();
					messages.add(OpenAiDialect.map("role", "user", "content", results));
				}
				results.add(OpenAiDialect.map("type", "tool_result", "tool_use_id", message.callId(), "content", message.text()));
				continue;
			}

			results = null;
			if(message.role() == Message.Role.USER)
				messages.add(OpenAiDialect.map("role", "user", "content", message.text()));
			else{
				final List<Object> blocks = new ArrayList<>();
				if(StringUtils.isNotBlank(message.text()))
					blocks.add(OpenAiDialect.map("type", "text", "text", message.text()));
				for(final ToolCall call : message.calls())
					blocks.add(OpenAiDialect.map("type", "tool_use", "id", call.id(), "name", call.name(), "input", call.arguments()));
				messages.add(OpenAiDialect.map("role", "assistant", "content", blocks));
			}
		}

		final Map<String, Object> body = OpenAiDialect.map("model", connection.model(), "max_tokens", MAX_TOKENS, "system", system, "messages", messages);
		if(!tools.isEmpty()){
			final List<Object> declared = new ArrayList<>();
			for(final McpToolbox.ToolInfo tool : tools)
				declared.add(OpenAiDialect.map("name", tool.name(), "description", tool.description(), "input_schema", tool.schema()));
			body.put("tools", declared);
		}
		return body;
	}

	static Completion parse(final String answer) throws ChatException{
		final Map<String, Object> root;
		try{
			root = MiniJson.parseObject(answer);
		}
		catch(final IllegalArgumentException e){
			throw new ChatException("The provider answered something that is not JSON: is the address the one of the messages service?");
		}
		if(!(root.get("content") instanceof List<?> blocks))
			throw new ChatException("The provider answered with no message");

		final StringBuilder text = new StringBuilder();
		final List<ToolCall> calls = new ArrayList<>();
		for(final Object item : blocks)
			if(item instanceof Map<?, ?> block){
				if("text".equals(block.get("type")) && block.get("text") instanceof String piece)
					text.append(piece);
				else if("tool_use".equals(block.get("type"))){
					@SuppressWarnings("unchecked")
					final Map<String, Object> input = (block.get("input") instanceof Map<?, ?> map? (Map<String, Object>)map: new LinkedHashMap<>());
					calls.add(new ToolCall(String.valueOf(block.get("id")), String.valueOf(block.get("name")), input));
				}
			}

		long input = 0;
		long output = 0;
		if(root.get("usage") instanceof Map<?, ?> usage){
			input = OpenAiDialect.number(usage.get("input_tokens"));
			output = OpenAiDialect.number(usage.get("output_tokens"));
		}
		return new Completion(text.toString(), calls, input, output);
	}

}

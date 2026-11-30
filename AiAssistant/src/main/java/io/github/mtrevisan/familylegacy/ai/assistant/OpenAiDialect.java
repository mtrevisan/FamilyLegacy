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


/**
 * The form of the chat completions of OpenAI, that many others speak: OpenAI, Ollama, LM Studio, DeepSeek, Gemini (on its compatible address),
 * GitHub Models.
 */
final class OpenAiDialect implements Dialect{

	@Override
	public Completion complete(final Connection connection, final Http http, final String system, final List<Message> history,
			final List<McpToolbox.ToolInfo> tools) throws ChatException{
		final Map<String, String> headers = new LinkedHashMap<>();
		if(StringUtils.isNotBlank(connection.apiKey()))
			headers.put("Authorization", "Bearer " + connection.apiKey());
		final String answer = http.post(connection.endpoint() + "/chat/completions", headers, MiniJson.write(request(connection, system, history, tools)));
		return parse(answer);
	}

	static Map<String, Object> request(final Connection connection, final String system, final List<Message> history,
			final List<McpToolbox.ToolInfo> tools){
		final List<Object> messages = new ArrayList<>();
		messages.add(map("role", "system", "content", system));
		for(final Message message : history)
			switch(message.role()){
				case USER -> messages.add(map("role", "user", "content", message.text()));
				case TOOL -> messages.add(map("role", "tool", "tool_call_id", message.callId(), "content", message.text()));
				case ASSISTANT -> {
					final Map<String, Object> entry = map("role", "assistant", "content", message.text());
					if(!message.calls().isEmpty()){
						final List<Object> calls = new ArrayList<>();
						for(final ToolCall call : message.calls())
							calls.add(map("id", call.id(), "type", "function", "function",
								map("name", call.name(), "arguments", MiniJson.write(call.arguments()))));
						entry.put("tool_calls", calls);
					}
					messages.add(entry);
				}
			}

		final Map<String, Object> body = map("model", connection.model(), "messages", messages);
		if(!tools.isEmpty()){
			final List<Object> declared = new ArrayList<>();
			for(final McpToolbox.ToolInfo tool : tools)
				declared.add(map("type", "function", "function", map("name", tool.name(), "description", tool.description(), "parameters", tool.schema())));
			body.put("tools", declared);
			body.put("tool_choice", "auto");
		}
		return body;
	}

	static Completion parse(final String answer) throws ChatException{
		final Map<String, Object> root;
		try{
			root = MiniJson.parseObject(answer);
		}
		catch(final IllegalArgumentException e){
			throw new ChatException("The provider answered something that is not JSON: is the address the one of the chat service?");
		}
		if(!(root.get("choices") instanceof List<?> choices) || choices.isEmpty() || !(choices.getFirst() instanceof Map<?, ?> choice)
				|| !(choice.get("message") instanceof Map<?, ?> message))
			throw new ChatException("The provider answered with no message" + describe(Http.detailOf(answer)));

		final List<ToolCall> calls = new ArrayList<>();
		if(message.get("tool_calls") instanceof List<?> declared)
			for(final Object item : declared)
				if(item instanceof Map<?, ?> call && call.get("function") instanceof Map<?, ?> function){
					Map<String, Object> arguments = new LinkedHashMap<>();
					if(function.get("arguments") instanceof String json && !json.isBlank())
						try{
							arguments = MiniJson.parseObject(json);
						}
						catch(final IllegalArgumentException e){
							//a model that writes arguments that are not JSON is told so by the tool (a missing argument)
							arguments = new LinkedHashMap<>();
						}
					calls.add(new ToolCall(String.valueOf(call.get("id")), String.valueOf(function.get("name")), arguments));
				}

		long input = 0;
		long output = 0;
		if(root.get("usage") instanceof Map<?, ?> usage){
			input = number(usage.get("prompt_tokens"));
			output = number(usage.get("completion_tokens"));
		}
		return new Completion(message.get("content") instanceof String text? text: StringUtils.EMPTY, calls, input, output);
	}

	private static String describe(final String detail){
		return (detail.isEmpty()? StringUtils.EMPTY: ": " + detail);
	}

	static long number(final Object value){
		return (value instanceof Number number? number.longValue(): 0L);
	}

	static Map<String, Object> map(final Object... keyValues){
		final Map<String, Object> map = new LinkedHashMap<>();
		for(int i = 0; i < keyValues.length; i += 2)
			map.put((String)keyValues[i], keyValues[i + 1]);
		return map;
	}

}

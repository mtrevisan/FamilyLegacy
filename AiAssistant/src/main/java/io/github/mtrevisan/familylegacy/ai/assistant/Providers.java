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

import io.github.mtrevisan.familylegacy.externalcontext.ChatProviderInfo;

import java.util.List;
import java.util.Map;


/**
 * The providers the user can choose from. Most speak the same form (the one of OpenAI), so a provider is an address, a model and the way to
 * give the key. The models change faster than the application: the one written here is where to start, the user can type another.
 */
final class Providers{

	static final String OPENAI = "openai";
	static final String ANTHROPIC = "anthropic";

	private static final Map<String, Dialect> DIALECTS = Map.of(ANTHROPIC, new AnthropicDialect());
	private static final Dialect DEFAULT_DIALECT = new OpenAiDialect();

	private static final List<ChatProviderInfo> ALL = List.of(
		new ChatProviderInfo(OPENAI, "OpenAI (ChatGPT)", false, true, "https://api.openai.com/v1", "gpt-4o", true, true, false,
			"It uses an API key of the OpenAI platform: a ChatGPT subscription does not include one."),
		new ChatProviderInfo(ANTHROPIC, "Anthropic (Claude)", false, true, "https://api.anthropic.com/v1", "claude-sonnet-5-5", true, true, false,
			"It uses an API key of the Anthropic console: a Claude subscription does not include one."),
		new ChatProviderInfo("gemini", "Google Gemini", false, true, "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.0-flash",
			true, true, false, "It uses an API key of Google AI Studio."),
		new ChatProviderInfo("deepseek", "DeepSeek", false, true, "https://api.deepseek.com", "deepseek-chat", true, false, false,
			"It uses an API key of the DeepSeek platform."),
		new ChatProviderInfo("github", "GitHub Models (Copilot)", false, true, "https://models.github.ai/inference", "openai/gpt-4o", true, false,
			false, "GitHub Copilot itself has no service that other programs can use: GitHub Models is the one of GitHub, with a GitHub token."),
		new ChatProviderInfo("ollama", "Ollama (on this computer)", true, false, "http://localhost:11434/v1", "llama3.1", true, false, false,
			"Nothing leaves this computer. The model must support tools (llama3.1 and others do)."),
		new ChatProviderInfo("lmstudio", "LM Studio (on this computer)", true, false, "http://localhost:1234/v1", "local-model", true, false, false,
			"Nothing leaves this computer. Start its local server, and load a model that supports tools."));


	private Providers(){}


	static List<ChatProviderInfo> all(){
		return ALL;
	}

	static ChatProviderInfo find(final String id){
		return ALL.stream()
			.filter(info -> info.id().equals(id))
			.findFirst()
			.orElse(null);
	}

	static Dialect dialectOf(final String id){
		return DIALECTS.getOrDefault(id, DEFAULT_DIALECT);
	}

}

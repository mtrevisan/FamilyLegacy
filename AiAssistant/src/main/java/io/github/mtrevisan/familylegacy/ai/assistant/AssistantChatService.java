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
import io.github.mtrevisan.familylegacy.externalcontext.ChatProviderInfo;
import io.github.mtrevisan.familylegacy.externalcontext.ChatService;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSession;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSettings;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.function.Supplier;


/** The built-in assistant: it talks to the provider the user chose, and reads the file through the tools of the server. */
public final class AssistantChatService implements ChatService{

	@Override
	public List<ChatProviderInfo> providers(){
		return Providers.all();
	}

	@Override
	public ChatSession open(final ChatSettings settings, final FLEFModel model, final Supplier<List<ContextFinding>> findings,
			final ProposalSink proposals) throws ChatException{
		final ChatProviderInfo provider = Providers.find(settings.providerId());
		if(provider == null)
			throw new ChatException("There is no provider " + settings.providerId());
		if(StringUtils.isBlank(settings.endpoint()))
			throw new ChatException("Give the address of the service");
		if(StringUtils.isBlank(settings.model()))
			throw new ChatException("Give the model");
		if(provider.needsKey() && StringUtils.isBlank(settings.apiKey()))
			throw new ChatException("Give the API key of " + provider.name());

		final String endpoint = StringUtils.stripEnd(settings.endpoint().strip(), "/");
		return new ChatEngine(provider, new Connection(endpoint, settings.model().strip(), settings.apiKey()), Providers.dialectOf(provider.id()),
			model, settings.allowFreeText(), findings, proposals);
	}

}

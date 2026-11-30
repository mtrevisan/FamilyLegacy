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
package io.github.mtrevisan.familylegacy.ui.aiassistant;

import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.externalcontext.ChatProviderInfo;
import io.github.mtrevisan.familylegacy.externalcontext.ChatService;
import io.github.mtrevisan.familylegacy.externalcontext.ChatServices;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSession;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSettings;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import io.github.mtrevisan.familylegacy.ui.aiaccess.AiAccessController;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;


/**
 * What the built-in assistant remembers between sessions, and how it gets its conversation: the provider, the address and the model of each
 * provider and, if the user asks for it, the API key (in the secure store of the system, never in the file, its metadata nor the preferences
 * in clear). The assistant itself is a plugin: without it {@link #isAvailable()} is false and the application has no trace of it.
 */
public final class AiAssistantController{

	private static final Logger LOGGER = LoggerFactory.getLogger(AiAssistantController.class);

	private static final String KEY_PROVIDER = "ai.assistant.provider";
	private static final String KEY_FREE_TEXT = "ai.assistant.free_text";
	private static final String KEY_REMEMBER = "ai.assistant.remember_key.";
	private static final String KEY_SEEN = "ai.assistant.sent_shown";
	private static final String SECRET_PREFIX = "ai-assistant-";

	private static final AiAssistantController SHARED = new AiAssistantController(new PreferencesStore(), OsSecretStore.system(),
		ChatServices::first, new Files());


	/** Where the choices are kept. */
	interface Store{

		String get(String key, String fallback);

		void set(String key, String value);

	}

	private static final class PreferencesStore implements Store{

		@Override
		public String get(final String key, final String fallback){
			return AppPreferences.getInstance().stringValue(key, fallback);
		}

		@Override
		public void set(final String key, final String value){
			AppPreferences.getInstance().setStringValue(key, value);
		}

	}


	private final Store store;
	private final SecretStore secrets;
	private final Supplier<Optional<ChatService>> service;
	private final Source source;
	private volatile ProposalSink proposals;


	/** Where the file the conversation is about comes from: the copy that the programs of the AI read, and what the assistant found in it. */
	interface Source{

		/** @return	The file as it is now (a copy that nobody changes), {@code null} if there is none. */
		FLEFModel snapshot();

		List<ContextFinding> findings(FLEFModel snapshot);

	}

	private static final class Files implements Source{

		@Override
		public FLEFModel snapshot(){
			return AiAccessController.shared().readSnapshot();
		}

		@Override
		public List<ContextFinding> findings(final FLEFModel snapshot){
			return AiAccessController.shared().findingsOf(snapshot);
		}

	}


	AiAssistantController(final Store store, final SecretStore secrets, final Supplier<Optional<ChatService>> service, final Source source){
		this.store = store;
		this.secrets = secrets;
		this.service = service;
		this.source = source;
	}

	/** @return	The one of the application. */
	public static AiAssistantController shared(){
		return SHARED;
	}


	/** @param sink	Where the proposals of the assistant go (the inbox the user reviews), {@code null} for none. */
	public void setProposalSink(final ProposalSink sink){
		proposals = sink;
	}

	/** @return	Whether the plugin of the assistant is installed. */
	public boolean isAvailable(){
		return service.get().isPresent();
	}

	/** @return	The providers the user can choose from, none if the plugin is not installed. */
	public List<ChatProviderInfo> providers(){
		return service.get()
			.map(ChatService::providers)
			.orElse(List.of());
	}

	/** @return	The provider the user used last, the first one if none. */
	public ChatProviderInfo lastProvider(){
		final List<ChatProviderInfo> providers = providers();
		final String id = store.get(KEY_PROVIDER, StringUtils.EMPTY);
		return providers.stream()
			.filter(provider -> provider.id().equals(id))
			.findFirst()
			.orElse(providers.isEmpty()? null: providers.getFirst());
	}

	/**
	 * @param provider	The provider.
	 * @return	What was chosen for it last time: the address and the model (the ones of the provider if none), the key if the user asked to keep it
	 * 	and the system still has it.
	 */
	public ChatSettings savedSettings(final ChatProviderInfo provider){
		final String endpoint = store.get(prefix(provider) + "endpoint", provider.endpoint());
		final String model = store.get(prefix(provider) + "model", provider.model());
		final boolean freeText = Boolean.parseBoolean(store.get(KEY_FREE_TEXT, "false"));
		final String key = (provider.needsKey() && keyRemembered(provider)? secrets.get(secretName(provider)).orElse(null): null);
		return new ChatSettings(provider.id(), StringUtils.defaultIfBlank(endpoint, provider.endpoint()),
			StringUtils.defaultIfBlank(model, provider.model()), key, freeText && !provider.local());
	}

	/** @return	Whether the system has a secure store, so that a key can be kept. */
	public boolean canKeepKey(){
		return secrets.isAvailable();
	}

	/** @return	Whether the user asked to keep the key of the provider. */
	public boolean keyRemembered(final ChatProviderInfo provider){
		return secrets.isAvailable() && Boolean.parseBoolean(store.get(KEY_REMEMBER + provider.id(), "false"));
	}

	/**
	 * Remembers the choices; the key only if asked (otherwise a key that was kept is forgotten).
	 *
	 * @param settings	What the user chose.
	 * @param keepKey	Whether to keep the key in the secure store of the system.
	 */
	public void remember(final ChatSettings settings, final boolean keepKey){
		final ChatProviderInfo provider = providers().stream()
			.filter(candidate -> candidate.id().equals(settings.providerId()))
			.findFirst()
			.orElse(null);
		if(provider == null)
			return;

		store.set(KEY_PROVIDER, provider.id());
		store.set(prefix(provider) + "endpoint", StringUtils.defaultString(settings.endpoint()));
		store.set(prefix(provider) + "model", StringUtils.defaultString(settings.model()));
		store.set(KEY_FREE_TEXT, Boolean.toString(settings.allowFreeText()));

		final boolean keep = (keepKey && provider.needsKey() && secrets.isAvailable() && StringUtils.isNotBlank(settings.apiKey()));
		if(keep)
			try{
				secrets.put(secretName(provider), settings.apiKey());
			}
			catch(final IOException e){
				LOGGER.warn("The key of {} could not be kept: {}", provider.id(), e.getMessage());
				store.set(KEY_REMEMBER + provider.id(), "false");
				return;
			}
		else
			secrets.remove(secretName(provider));
		store.set(KEY_REMEMBER + provider.id(), Boolean.toString(keep));
	}

	/** @return	Whether the user has seen what is sent to this provider (before the first time, the assistant shows it). */
	public boolean hasSeenWhatIsSent(final ChatProviderInfo provider){
		return provider.local() || seen().contains(provider.id());
	}

	public void markWhatIsSentSeen(final ChatProviderInfo provider){
		final Set<String> seen = seen();
		if(seen.add(provider.id()))
			store.set(KEY_SEEN, String.join(",", seen));
	}

	private Set<String> seen(){
		return new LinkedHashSet<>(Arrays.asList(StringUtils.split(store.get(KEY_SEEN, StringUtils.EMPTY), ',')));
	}


	/**
	 * Opens a conversation on the file as it is now (a copy that nobody changes: the questions are about what the user saw when they opened
	 * the window).
	 *
	 * @param settings	What the user chose.
	 * @return	The conversation.
	 * @throws ChatException	If there is no assistant, no file, or the settings cannot be used.
	 */
	public ChatSession open(final ChatSettings settings) throws ChatException{
		final ChatService chat = service.get()
			.orElseThrow(() -> new ChatException("The assistant is not installed"));
		final FLEFModel snapshot = source.snapshot();
		if(snapshot == null)
			throw new ChatException("There is no file to ask about");

		return chat.open(settings, snapshot, () -> source.findings(snapshot), proposals);
	}


	private static String prefix(final ChatProviderInfo provider){
		return "ai.assistant." + provider.id() + ".";
	}

	static String secretName(final ChatProviderInfo provider){
		return SECRET_PREFIX + provider.id();
	}

}

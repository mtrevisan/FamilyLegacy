package io.github.mtrevisan.familylegacy.ui.aiassistant;

import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.externalcontext.ChatLink;
import io.github.mtrevisan.familylegacy.externalcontext.ChatProviderInfo;
import io.github.mtrevisan.familylegacy.externalcontext.ChatReply;
import io.github.mtrevisan.familylegacy.externalcontext.ChatService;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSession;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSettings;
import io.github.mtrevisan.familylegacy.externalcontext.ChatStep;
import io.github.mtrevisan.familylegacy.externalcontext.ChatUsage;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;


/** An assistant of the tests: two providers (one on this computer, one in the cloud) and a conversation with a scripted answer. */
final class FakeChat implements ChatService{

	static final ChatProviderInfo LOCAL = new ChatProviderInfo("local1", "Local model", true, false, "http://localhost:1/v1", "m-local", true, false,
		false, "A note of the local one.");
	static final ChatProviderInfo CLOUD = new ChatProviderInfo("cloud1", "Cloud model", false, true, "https://cloud.example/v1", "m-cloud", true, true,
		false, "");

	final List<ChatSettings> opened = new ArrayList<>();
	final List<String> asked = new ArrayList<>();
	ChatReply reply = new ChatReply("Found **Anna** (flef:I1), and flef:I9.", List.of(new ChatStep("search", "{\"text\":\"anna\"}", false,
		List.of(new ChatLink("flef:I1", "Anna (1800–1850)")))), List.of("flef:I9"), new ChatUsage(2, 300, 30));
	ChatException failure;


	@Override
	public List<ChatProviderInfo> providers(){
		return List.of(LOCAL, CLOUD);
	}

	@Override
	public ChatSession open(final ChatSettings settings, final FLEFModel model, final Supplier<List<ContextFinding>> findings,
			final ProposalSink proposals) throws ChatException{
		final ChatProviderInfo provider = (CLOUD.id().equals(settings.providerId())? CLOUD: LOCAL);
		if(provider.needsKey() && (settings.apiKey() == null || settings.apiKey().isBlank()))
			throw new ChatException("Give the API key of " + provider.name());
		opened.add(settings);
		return new ChatSession(){

			@Override
			public ChatProviderInfo provider(){
				return provider;
			}

			@Override
			public String preview(final String question){
				return "PREVIEW " + question;
			}

			@Override
			public ChatReply ask(final String question) throws ChatException{
				asked.add(question);
				if(failure != null)
					throw failure;
				return reply;
			}

			@Override
			public List<ChatLink> search(final String queryJson){
				return List.of(new ChatLink("flef:I1", "Anna again"));
			}

			@Override
			public void cancel(){}

			@Override
			public ChatUsage usage(){
				return reply.usage();
			}

			@Override
			public void reset(){}

		};
	}

}

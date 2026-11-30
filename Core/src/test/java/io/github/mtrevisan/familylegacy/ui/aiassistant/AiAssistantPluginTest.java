package io.github.mtrevisan.familylegacy.ui.aiassistant;

import io.github.mtrevisan.familylegacy.externalcontext.ChatProviderInfo;
import io.github.mtrevisan.familylegacy.externalcontext.ChatService;
import io.github.mtrevisan.familylegacy.externalcontext.ChatServices;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSession;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSettings;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;


/**
 * The three plugins of the AI that the assistant needs (the context, the tools and the assistant), read from their jars as the application
 * reads them, by one class loader. Skipped if the jars are not built (the plugins are optional).
 */
class AiAssistantPluginTest{

	@Test
	void theInstalledAssistantIsFoundAndOpensAConversationOnTheToolsOfTheServer() throws Exception{
		Assumptions.assumeTrue(Files.exists(Path.of("plugins", "ai-context.jar")) && Files.exists(Path.of("plugins", "ai-mcp.jar"))
			&& Files.exists(Path.of("plugins", "ai-assistant.jar")), "The plugins are not built");

		final Optional<ChatService> chat = ChatServices.first();

		Assertions.assertTrue(chat.isPresent());
		Assertions.assertEquals(List.of("openai", "anthropic", "gemini", "deepseek", "github", "ollama", "lmstudio"), chat.get().providers().stream()
			.map(ChatProviderInfo::id)
			.toList());
		final ChatSession session = chat.get().open(new ChatSettings("ollama", "http://localhost:11434/v1", "llama3.1", null, false),
			new FLEFParser().parse("individual I1 {\n}\n"), List::of, null);
		//the tools of the server are the ones the model is told about
		Assertions.assertTrue(session.preview("Hello").contains("search:"), session.preview("Hello"));
		Assertions.assertTrue(session.preview("Hello").contains("It stays on this computer"));
	}

}

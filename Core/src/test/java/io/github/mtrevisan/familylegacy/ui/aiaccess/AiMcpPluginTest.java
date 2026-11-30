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
package io.github.mtrevisan.familylegacy.ui.aiaccess;

import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessConfig;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessServer;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessServers;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;


/**
 * The two plugins of the AI (the one that makes the context and the one that serves it), read from their jars as the application reads them,
 * by one class loader: the server is found, listens, and answers a call with a context made by the other plugin. Skipped if the jars are not
 * built (the plugins are optional: without them the application has no such feature, and that is fine).
 */
class AiMcpPluginTest{

	private static final Path CONTEXT_JAR = Path.of("plugins", "ai-context.jar");
	private static final Path MCP_JAR = Path.of("plugins", "ai-mcp.jar");
	private static final String TOKEN = "0123456789abcdef0123";


	@Test
	@SuppressWarnings("unchecked")
	void theInstalledServerIsFoundAndAnswersWithTheContextOfTheOtherPlugin() throws Exception{
		Assumptions.assumeTrue(Files.exists(CONTEXT_JAR) && Files.exists(MCP_JAR), "The plugins are not built");

		final List<ExternalAccessServer> servers = ExternalAccessServers.available();
		Assertions.assertEquals(List.of("mcp"), servers.stream()
			.map(ExternalAccessServer::id)
			.toList());
		final FLEFModel model = new FLEFParser().parse("""
			individual I1 {
				name.part {
					type given
					value Anna
				}
			}
			event E1 {
				type death
				date.value.point.value.full_date 1850-01-01
			}
			event_participation EP1 {
				event E1
				participant.individual I1
				role principal
			}
			""");

		final ExternalAccessServer.Running running = servers.getFirst().start(new ExternalAccessConfig(0, TOKEN, false, () -> model, List::of,
			call -> {}, null));
		try{
			final HttpResponse<String> response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"
					+ running.port() + servers.getFirst().path()))
				.header("Authorization", "Bearer " + TOKEN)
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":"
					+ "{\"name\":\"get_person_context\",\"arguments\":{\"id\":\"I1\"}}}"))
				.build(), HttpResponse.BodyHandlers.ofString());

			Assertions.assertEquals(200, response.statusCode(), response.body());
			final Map<String, Object> result = (Map<String, Object>)MiniJson.parseObject(response.body()).get("result");
			Assertions.assertEquals(false, result.get("isError"), response.body());
			final String markdown = (String)((Map<String, Object>)result.get("structuredContent")).get("markdown");
			Assertions.assertTrue(markdown.contains("Anna (flef:I1)"), markdown);

			final ExternalAccessServer.Launcher launcher = servers.getFirst().launcher(running.port(), TOKEN);
			Assertions.assertNotNull(launcher);
			Assertions.assertTrue(launcher.command().getLast().endsWith("McpStdioBridge"), launcher.command().toString());
		}
		finally{
			running.stop();
		}
	}

}

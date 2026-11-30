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

import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessCall;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessConfig;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessServer;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;


/** The access of the AI programs: off until the user turns it on, remembered, and restarted when what it depends on changes. */
class AiAccessControllerTest{

	/** A server that listens to nothing and remembers how it was started. */
	private static final class FakeServer implements ExternalAccessServer{

		private final List<ExternalAccessConfig> starts = new ArrayList<>();
		private final List<Running> stopped = new ArrayList<>();
		private boolean busy;


		@Override
		public String id(){
			return "fake";
		}

		@Override
		public String protocol(){
			return "FAKE";
		}

		@Override
		public String path(){
			return "/fake";
		}

		@Override
		public Running start(final ExternalAccessConfig config) throws IOException{
			if(busy)
				throw new IOException("Address already in use");

			starts.add(config);
			final int port = (config.port() != 0? config.port(): 50000 + starts.size());
			final Running running = new Running(){

				@Override
				public int port(){
					return port;
				}

				@Override
				public long calls(){
					return 0;
				}

				@Override
				public void stop(){
					stopped.add(this);
				}

			};
			return running;
		}

		@Override
		public Launcher launcher(final int port, final String token){
			return new Launcher(List.of("C:\\Program Files\\Java\\bin\\java.exe", "-cp", "plugins\\ai-mcp.jar", "Bridge"), port, token);
		}

	}


	private final Map<String, String> values = new HashMap<>();
	private final FakeServer server = new FakeServer();
	private final AiAccessController controller = new AiAccessController(new AiAccessController.Store(){

		@Override
		public String get(final String key, final String fallback){
			return values.getOrDefault(key, fallback);
		}

		@Override
		public void set(final String key, final String value){
			values.put(key, value);
		}

	}, () -> List.of(server));


	@Test
	void theAccessIsOffUntilTheUserTurnsItOnAndWithoutAPluginThereIsNone(){
		Assertions.assertTrue(controller.isAvailable());
		Assertions.assertFalse(controller.isEnabled());
		Assertions.assertFalse(controller.isRunning());
		Assertions.assertEquals(AiAccessController.DEFAULT_PORT, controller.port());
		Assertions.assertEquals(List.of(), server.starts);

		final AiAccessController none = new AiAccessController(new AiAccessController.Store(){

			@Override
			public String get(final String key, final String fallback){
				return fallback;
			}

			@Override
			public void set(final String key, final String value){}

		}, List::of);
		Assertions.assertFalse(none.isAvailable());
		none.restore();
		Assertions.assertFalse(none.isRunning());
		Assertions.assertThrows(IOException.class, none::start);
	}

	@Test
	void startingAndStoppingAreRememberedAndTheServerGetsWhatItNeeds() throws Exception{
		controller.start();

		Assertions.assertTrue(controller.isRunning());
		Assertions.assertTrue(controller.isEnabled());
		final ExternalAccessConfig config = server.starts.getFirst();
		Assertions.assertEquals(AiAccessController.DEFAULT_PORT, config.port());
		Assertions.assertEquals(controller.token(), config.token());
		Assertions.assertFalse(config.allowFreeText());

		controller.stop();

		Assertions.assertFalse(controller.isRunning());
		Assertions.assertFalse(controller.isEnabled());
		Assertions.assertEquals(1, server.stopped.size());
		//stopping twice, or starting twice, does nothing more
		controller.stop();
		controller.start();
		controller.start();
		Assertions.assertEquals(2, server.starts.size());
	}

	@Test
	void whatTheUserLeftOnStartsAgainAndAServerThatCannotStartIsSwitchedOff() throws Exception{
		controller.restore();
		Assertions.assertFalse(controller.isRunning());

		values.put(AiAccessController.KEY_ENABLED, "true");
		controller.restore();
		Assertions.assertTrue(controller.isRunning());
		controller.shutdown();
		Assertions.assertFalse(controller.isRunning());
		//shutting down with the application does not change what the user chose
		Assertions.assertTrue(controller.isEnabled());

		server.busy = true;
		controller.restore();
		Assertions.assertFalse(controller.isRunning());
		Assertions.assertFalse(controller.isEnabled());
	}

	@Test
	void theTokenIsMadeOnceIsLongAndANewOneEndsTheOldAccess() throws Exception{
		final String first = controller.token();

		Assertions.assertTrue(first.length() >= 32, first);
		Assertions.assertEquals(first, controller.token());
		controller.start();

		controller.regenerateToken();

		Assertions.assertNotEquals(first, controller.token());
		Assertions.assertEquals(2, server.starts.size());
		Assertions.assertEquals(controller.token(), server.starts.getLast().token());
		Assertions.assertEquals(1, server.stopped.size());
	}

	@Test
	void theChoicesAreAppliedByStartingTheServerAgainOnlyIfItRuns() throws Exception{
		controller.setPort(4000);
		controller.setAllowsFreeText(true);
		Assertions.assertEquals(List.of(), server.starts);

		controller.start();
		Assertions.assertEquals(4000, server.starts.getFirst().port());
		Assertions.assertTrue(server.starts.getFirst().allowFreeText());

		controller.setPort(4001);
		Assertions.assertEquals(2, server.starts.size());
		Assertions.assertEquals(4001, controller.port());
		Assertions.assertTrue(controller.isRunning());
		Assertions.assertThrows(IllegalArgumentException.class, () -> controller.setPort(70000));
	}

	@Test
	void theCallsAreCountedAndLoggedAndTheLogIsBounded() throws Exception{
		final AtomicInteger notified = new AtomicInteger();
		controller.addListener(notified::incrementAndGet);
		controller.start();
		final ExternalAccessConfig config = server.starts.getFirst();

		for(int i = 0; i < AiAccessController.MAX_LOG + 20; i ++)
			config.listener().accept(new ExternalAccessCall(Instant.now(), "search", "{}", List.of("I" + i), true, "", 1));

		Assertions.assertEquals(AiAccessController.MAX_LOG + 20, controller.calls());
		Assertions.assertEquals(AiAccessController.MAX_LOG, controller.log().size());
		//the oldest go first
		Assertions.assertEquals(List.of("I20"), controller.log().getFirst().recordIds());
		Assertions.assertTrue(notified.get() > AiAccessController.MAX_LOG);

		controller.clearLog();
		Assertions.assertEquals(List.of(), controller.log());
		//the count starts again when the access is started again
		controller.stop();
		controller.start();
		Assertions.assertEquals(0, controller.calls());
	}

	@Test
	void theServerReadsTheFileAsItIsNowAndTheFindingsOfThatCopy() throws Exception{
		final FLEFModel first = new FLEFParser().parse("individual I1 {\n}\n");
		final FLEFModel second = new FLEFParser().parse("individual I2 {\n}\n");
		final FLEFModel[] current = {first};
		final AtomicInteger computed = new AtomicInteger();
		controller.install(() -> current[0], (model, scope) -> {
			computed.incrementAndGet();
			return List.of(new ContextFinding("gap.x", "information", "T", "E", List.of(model.getRecordsByType("INDIVIDUAL").getFirst().getId())));
		}, () -> "tree.flef");
		controller.start();
		final ExternalAccessConfig config = server().starts.getFirst();

		Assertions.assertSame(first, config.model().get());
		final List<ContextFinding> findings = config.findings().get();
		Assertions.assertEquals(List.of("I1"), findings.getFirst().recordIds());
		//the findings are computed once for each copy
		config.findings().get();
		Assertions.assertEquals(1, computed.get());

		current[0] = second;
		Assertions.assertSame(second, config.model().get());
		Assertions.assertEquals(List.of("I2"), config.findings().get().getFirst().recordIds());
		Assertions.assertEquals(2, computed.get());
	}

	private FakeServer server(){
		return server;
	}

	@Test
	void whatToTypeInTheProgramsHasTheEndpointAndTheToken() throws Exception{
		controller.start();
		final String token = controller.token();

		Assertions.assertEquals("http://127.0.0.1:" + AiAccessController.DEFAULT_PORT + "/fake", controller.endpoint());
		Assertions.assertTrue(controller.claudeCodeCommand().startsWith("claude mcp add --transport http familylegacy http://127.0.0.1:"),
			controller.claudeCodeCommand());
		Assertions.assertTrue(controller.claudeCodeCommand().contains("Bearer " + token));

		//the configuration of the desktop program is JSON, with the backslashes of a Windows path written as they must be
		final Map<String, Object> servers = (Map<String, Object>)MiniJson.parseObject(controller.clientConfiguration()).get("mcpServers");
		final Map<String, Object> entry = (Map<String, Object>)servers.get("familylegacy");
		Assertions.assertEquals("C:\\Program Files\\Java\\bin\\java.exe", entry.get("command"));
		Assertions.assertEquals(List.of("-cp", "plugins\\ai-mcp.jar", "Bridge"), entry.get("args"));
		final Map<String, Object> environment = (Map<String, Object>)entry.get("env");
		Assertions.assertEquals(token, environment.get("FLEF_MCP_TOKEN"));
		Assertions.assertEquals(Integer.toString(AiAccessController.DEFAULT_PORT), environment.get("FLEF_MCP_PORT"));
	}

}

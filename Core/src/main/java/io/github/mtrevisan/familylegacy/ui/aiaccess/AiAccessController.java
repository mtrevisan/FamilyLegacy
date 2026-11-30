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
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessServers;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.Supplier;


/**
 * What the application does about the server that lets AI programs on this computer read the file: it is <b>off</b> until the user turns
 * it on, and it exists only if a server plugin ({@code ai-mcp.jar}) is installed. It keeps the choices of the user (on, port, token,
 * free text), starts and stops the server, gives it the file as it is now (a copy that nobody changes, taken on the thread that edits),
 * and keeps the count and the log of the calls that the window shows.
 * <p>
 * The token is a secret of this computer (in the preferences of the user, never in a file of the project); changing it ends the access of
 * every program that had the old one.
 * </p>
 */
public final class AiAccessController{

	private static final Logger LOGGER = LoggerFactory.getLogger(AiAccessController.class);

	static final String KEY_ENABLED = "ai.access.enabled";
	static final String KEY_PORT = "ai.access.port";
	static final String KEY_TOKEN = "ai.access.token";
	static final String KEY_FREE_TEXT = "ai.access.free_text";
	/** The port the server asks for the first time: the same one every time, so that what the user copied into a client keeps working. */
	public static final int DEFAULT_PORT = 47831;
	/** How many calls the log keeps. */
	public static final int MAX_LOG = 200;
	private static final int SNAPSHOT_TIMEOUT_SECONDS = 15;
	private static final int TOKEN_BYTES = 24;

	private static final AiAccessController SHARED = new AiAccessController(new PreferencesStore(), ExternalAccessServers::available);


	/** Where the choices of the user are kept. */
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
	private final Supplier<List<ExternalAccessServer>> servers;
	private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
	private final List<ExternalAccessCall> log = new ArrayList<>();
	private final AtomicLong calls = new AtomicLong();
	private Supplier<FLEFModel> snapshots = () -> null;
	private BiFunction<FLEFModel, String, List<ContextFinding>> findings = (model, scope) -> List.of();
	private Supplier<String> scope = () -> null;
	private ExternalAccessServer.Running running;
	private ExternalAccessServer runningServer;
	private ProposalSink proposalSink;
	private boolean hookInstalled;
	private volatile FLEFModel lastSnapshot;
	private FLEFModel findingsModel;
	private List<ContextFinding> findingsOfModel = List.of();


	AiAccessController(final Store store, final Supplier<List<ExternalAccessServer>> servers){
		this.store = store;
		this.servers = servers;
	}


	/** @return	The controller of the application. */
	public static AiAccessController shared(){
		return SHARED;
	}


	/**
	 * Tells where the file and its findings come from.
	 *
	 * @param snapshotSupplier	Gives a copy of the file that nobody changes; called on the thread that edits it.
	 * @param findingsFunction	Gives the findings of the Research Assistant about a copy of the file, and what identifies the file; called away
	 * 	from the thread that edits.
	 * @param scopeSupplier	Gives what identifies the file (its path), {@code null} if it has none.
	 */
	public void install(final Supplier<FLEFModel> snapshotSupplier, final BiFunction<FLEFModel, String, List<ContextFinding>> findingsFunction,
			final Supplier<String> scopeSupplier){
		snapshots = snapshotSupplier;
		findings = findingsFunction;
		scope = scopeSupplier;
		if(!hookInstalled){
			hookInstalled = true;
			//the server ends with the application, without changing what the user chose
			Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown, "flef-mcp-shutdown"));
		}
	}

	/**
	 * Tells where the programs may put their proposals (the inbox of the application); without one they can only read.
	 *
	 * @param sink	The inbox, {@code null} for none.
	 */
	public void setProposalSink(final ProposalSink sink){
		proposalSink = sink;
	}

	/** Starts the server again at the start of the application, if the user left it on. A server that cannot start is switched off. */
	public void restore(){
		if(isAvailable() && isEnabled() && !isRunning())
			try{
				start();
			}
			catch(final IOException | RuntimeException e){
				LOGGER.warn("The access of the AI programs could not start again: {}", e.toString());
				store.set(KEY_ENABLED, "false");
				notifyListeners();
			}
	}

	/** Stops the server when the application ends. */
	public void shutdown(){
		final ExternalAccessServer.Running current;
		synchronized(this){
			current = running;
			running = null;
		}
		if(current != null)
			current.stop();
	}


	/** @return	Whether a server plugin is installed: without one the application offers nothing of this. */
	public boolean isAvailable(){
		return !servers.get().isEmpty();
	}

	/** @return	Whether the user left it on. */
	public boolean isEnabled(){
		return "true".equals(store.get(KEY_ENABLED, "false"));
	}

	public synchronized boolean isRunning(){
		return (running != null);
	}

	/** @return	The port the server listens on if it runs, otherwise the one it will ask for. */
	public synchronized int port(){
		return (running != null? running.port(): configuredPort());
	}

	/** @return	The port the user chose ({@value #DEFAULT_PORT} if none); 0 asks for a free one. */
	public int configuredPort(){
		try{
			return Integer.parseInt(store.get(KEY_PORT, Integer.toString(DEFAULT_PORT)).trim());
		}
		catch(final NumberFormatException e){
			return DEFAULT_PORT;
		}
	}

	/** Sets the port the server will ask for; a running server is started again with it. */
	public void setPort(final int port) throws IOException{
		if(port < 0 || port > 65535)
			throw new IllegalArgumentException("Not a port: " + port);

		store.set(KEY_PORT, Integer.toString(port));
		restartIfRunning();
	}

	public boolean allowsFreeText(){
		return "true".equals(store.get(KEY_FREE_TEXT, "false"));
	}

	/** Lets the notes and the other free text go to the programs (the living never do); a running server is started again. */
	public void setAllowsFreeText(final boolean allow) throws IOException{
		store.set(KEY_FREE_TEXT, Boolean.toString(allow));
		restartIfRunning();
	}

	/** @return	The token the programs must send; made the first time it is asked for. */
	public synchronized String token(){
		String token = store.get(KEY_TOKEN, "");
		if(token == null || token.length() < 16){
			token = newToken();
			store.set(KEY_TOKEN, token);
		}
		return token;
	}

	/** Makes a new token: the programs that had the old one are refused from now on. */
	public void regenerateToken() throws IOException{
		synchronized(this){
			store.set(KEY_TOKEN, newToken());
		}
		restartIfRunning();
		notifyListeners();
	}

	private static String newToken(){
		final byte[] bytes = new byte[TOKEN_BYTES];
		new SecureRandom().nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}


	/**
	 * Starts the server and remembers that the user wants it.
	 *
	 * @throws IOException	If it cannot listen (the port is taken by another program).
	 */
	public void start() throws IOException{
		synchronized(this){
			if(running != null)
				return;

			final List<ExternalAccessServer> installed = servers.get();
			if(installed.isEmpty())
				throw new IOException("No server for AI programs is installed");

			runningServer = installed.getFirst();
			calls.set(0);
			running = runningServer.start(new ExternalAccessConfig(configuredPort(), token(), allowsFreeText(), this::readSnapshot,
				this::findingsOfSnapshot, this::onCall, proposalSink));
			store.set(KEY_ENABLED, "true");
		}
		notifyListeners();
	}

	/** Stops the server and remembers that the user does not want it. */
	public void stop(){
		final ExternalAccessServer.Running current;
		synchronized(this){
			current = running;
			running = null;
			store.set(KEY_ENABLED, "false");
		}
		if(current != null)
			current.stop();
		notifyListeners();
	}

	private void restartIfRunning() throws IOException{
		final boolean wasRunning;
		final ExternalAccessServer.Running current;
		synchronized(this){
			wasRunning = (running != null);
			current = running;
			running = null;
		}
		if(current != null)
			current.stop();
		if(wasRunning)
			start();
	}


	/* ======================================================================
	 *                          What the server reads
	 * ====================================================================== */

	/**
	 * @return	A copy of the file as it is now that nobody changes, {@code null} if there is none. Call it on the thread that edits the file.
	 */
	public FLEFModel currentSnapshot(){
		return snapshots.get();
	}

	/** @return	The findings of the assistant about a copy of the file (call it away from the thread that edits it). */
	public List<ContextFinding> findingsOf(final FLEFModel snapshot){
		return findings.apply(snapshot, scope.get());
	}

	/**
	 * @return	The file as it is now (a copy that nobody changes), taken on the thread that edits it; {@code null} if there is none, or it takes
	 * 	too long. Any thread may call it.
	 */
	public FLEFModel readSnapshot(){
		try{
			final FLEFModel model;
			if(SwingUtilities.isEventDispatchThread())
				model = snapshots.get();
			else{
				final FutureTask<FLEFModel> task = new FutureTask<>(snapshots::get);
				SwingUtilities.invokeLater(task);
				model = task.get(SNAPSHOT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
			}
			lastSnapshot = model;
			return model;
		}
		catch(final InterruptedException e){
			Thread.currentThread().interrupt();
			return null;
		}
		catch(final Exception e){
			LOGGER.warn("The file could not be read for an AI program: {}", e.toString());
			return null;
		}
	}

	/** The findings about the file the server last read, computed once for each copy. */
	private synchronized List<ContextFinding> findingsOfSnapshot(){
		final FLEFModel model = lastSnapshot;
		if(model == null)
			return List.of();

		if(model != findingsModel){
			findingsOfModel = findings.apply(model, scope.get());
			findingsModel = model;
		}
		return findingsOfModel;
	}

	private void onCall(final ExternalAccessCall call){
		calls.incrementAndGet();
		synchronized(log){
			log.add(call);
			while(log.size() > MAX_LOG)
				log.removeFirst();
		}
		notifyListeners();
	}


	/* ======================================================================
	 *                          What the window shows
	 * ====================================================================== */

	/** @return	How many calls the server answered or refused since it started. */
	public long calls(){
		return calls.get();
	}

	/** @return	The last calls, the oldest first. */
	public List<ExternalAccessCall> log(){
		synchronized(log){
			return List.copyOf(log);
		}
	}

	public void clearLog(){
		synchronized(log){
			log.clear();
		}
		notifyListeners();
	}

	/** Calls {@code listener} when something the window shows changes (from any thread). */
	public void addListener(final Runnable listener){
		listeners.add(listener);
	}

	public void removeListener(final Runnable listener){
		listeners.remove(listener);
	}

	private void notifyListeners(){
		for(final Runnable listener : listeners)
			listener.run();
	}


	/** @return	The address of the endpoint. */
	public String endpoint(){
		final ExternalAccessServer server = (runningServer != null? runningServer: servers.get().stream().findFirst().orElse(null));
		return "http://127.0.0.1:" + port() + (server != null? server.path(): "/mcp");
	}

	/** @return	The command that adds the server to Claude Code. */
	public String claudeCodeCommand(){
		return "claude mcp add --transport http familylegacy " + endpoint() + " --header \"Authorization: Bearer " + token() + "\"";
	}

	/**
	 * @return	The configuration to put in the file of Claude Desktop (and of the clients that read the same form): they start the launcher,
	 * 	which talks to the running application. {@code null} if the plugin has no launcher.
	 */
	public String clientConfiguration(){
		final ExternalAccessServer server = servers.get().stream().findFirst().orElse(null);
		final ExternalAccessServer.Launcher launcher = (server != null? server.launcher(port(), token()): null);
		if(launcher == null)
			return null;

		final StringBuilder text = new StringBuilder("{\n  \"mcpServers\": {\n    \"familylegacy\": {\n      \"command\": ")
			.append(quote(launcher.command().getFirst())).append(",\n      \"args\": [");
		for(int i = 1; i < launcher.command().size(); i ++)
			text.append(i > 1? ", ": "").append(quote(launcher.command().get(i)));
		text.append("],\n      \"env\": {\"FLEF_MCP_PORT\": ").append(quote(Integer.toString(launcher.port()))).append(", \"FLEF_MCP_TOKEN\": ")
			.append(quote(launcher.token())).append("}\n    }\n  }\n}\n");
		return text.toString();
	}

	private static String quote(final String text){
		final StringBuilder out = new StringBuilder("\"");
		for(int i = 0; i < text.length(); i ++){
			final char c = text.charAt(i);
			if(c == '"' || c == '\\')
				out.append('\\');
			out.append(c);
		}
		return out.append('"').toString();
	}

	/** @return	The name of the protocol the server speaks, for the window. */
	public String protocol(){
		return servers.get().stream().findFirst().map(ExternalAccessServer::protocol).orElse("MCP");
	}

}

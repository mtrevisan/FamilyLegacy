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
package io.github.mtrevisan.familylegacy.ai.mcp;

import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessCall;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessConfig;
import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessServer;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledges;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;


/**
 * The server of the Model Context Protocol that lets an AI client read the file: HTTP on the loopback address, at {@value #PATH}, with a
 * token that every request must carry. It reads, it never changes anything.
 * <p>
 * What is checked on every request, before anything is read: the {@code Host} is the loopback address (an attack that makes a browser
 * talk to a local server through a name of its own is refused), a page of a browser is refused ({@code Origin}), and the token is the
 * right one (compared in constant time).
 * </p>
 */
public final class McpAccessServer implements ExternalAccessServer{

	/** The path of the endpoint. */
	public static final String PATH = "/mcp";
	/** What a program that starts the launcher finds in the environment: the port and the token of the running application. */
	public static final String ENVIRONMENT_PORT = "FLEF_MCP_PORT";
	public static final String ENVIRONMENT_TOKEN = "FLEF_MCP_TOKEN";

	private static final String BEARER = "Bearer ";
	/** What the tests use instead of the dataset that is installed. */
	static volatile HistoricalKnowledge historyForTests;


	@Override
	public String id(){
		return "mcp";
	}

	@Override
	public String protocol(){
		return "MCP";
	}

	@Override
	public String path(){
		return PATH;
	}

	@Override
	public Running start(final ExternalAccessConfig config) throws IOException{
		return new RunningServer(config);
	}

	@Override
	public Launcher launcher(final int port, final String token){
		try{
			final Path jar = Path.of(McpAccessServer.class.getProtectionDomain().getCodeSource().getLocation().toURI());
			final Path java = Path.of(System.getProperty("java.home"), "bin", "java");
			return new Launcher(List.of(java.toString(), "-cp", jar.toString(), McpStdioBridge.class.getName()), port, token);
		}
		catch(final java.net.URISyntaxException | RuntimeException e){
			return null;
		}
	}


	/** The server while it listens. */
	private static final class RunningServer implements Running{

		private final ExternalAccessConfig config;
		private final byte[] token;
		private final AtomicLong calls = new AtomicLong();
		private final McpProtocol protocol;
		private final LoopbackHttpServer http;
		private McpSession session;


		RunningServer(final ExternalAccessConfig config) throws IOException{
			this.config = config;
			token = config.token().getBytes(StandardCharsets.UTF_8);
			final String version = McpAccessServer.class.getPackage().getImplementationVersion();
			protocol = new McpProtocol(this::session, config.listener(), (version != null? version: "1.0.0"));
			http = new LoopbackHttpServer(config.port(), this::handle);
		}


		@Override
		public int port(){
			return http.port();
		}

		@Override
		public long calls(){
			return calls.get();
		}

		@Override
		public void stop(){
			http.close();
		}


		/** The copy of the file the tools read: kept while the application hands out the same one. */
		private HistoricalKnowledge history(){
			final HistoricalKnowledge forTests = historyForTests;
			return (forTests != null? forTests: HistoricalKnowledges.first().orElse(null));
		}

		private synchronized McpSession session(){
			final FLEFModel model = config.model().get();
			if(model == null)
				throw new McpError("no_project", "No project is open", "Open a file in the application");

			if(session == null || session.model() != model)
				session = new McpSession(model, config.allowFreeText(), config.findings(), config.proposals(), history());
			return session;
		}

		private LoopbackHttpServer.Response handle(final LoopbackHttpServer.Request request){
			calls.incrementAndGet();

			if(!isLoopbackHost(request.header("host")) || !isLocalOrigin(request.header("origin"))){
				refuse(request, "the request does not come from a program on this computer");
				return error(403, "forbidden", "The request does not look like one from a program on this computer");
			}
			if(!PATH.equals(request.path()))
				return error(404, "not_found", "The endpoint is " + PATH);
			if(!isAuthorized(request.header("authorization"))){
				refuse(request, "wrong or missing token");
				return LoopbackHttpServer.Response.withHeader(error(401, "unauthorized",
					"Send the token of the application as 'Authorization: Bearer <token>'"), "WWW-Authenticate", "Bearer");
			}
			if(!"POST".equals(request.method()))
				return LoopbackHttpServer.Response.withHeader(error(405, "method_not_allowed", "Use POST"), "Allow", "POST");

			final String answer = protocol.handle(new String(request.body(), StandardCharsets.UTF_8));
			return (answer == null? LoopbackHttpServer.Response.empty(202): LoopbackHttpServer.Response.json(200, answer));
		}

		private boolean isAuthorized(final String header){
			if(header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length()))
				return false;

			final byte[] sent = header.substring(BEARER.length()).trim().getBytes(StandardCharsets.UTF_8);
			return MessageDigest.isEqual(sent, token);
		}

		private void refuse(final LoopbackHttpServer.Request request, final String why){
			config.listener().accept(new ExternalAccessCall(Instant.now(), "(refused)", request.method() + " " + request.path(), List.of(), false, why,
				0));
		}

		private static LoopbackHttpServer.Response error(final int status, final String code, final String message){
			return LoopbackHttpServer.Response.json(status, "{\"error\":{\"code\":\"" + code + "\",\"message\":\"" + message.replace("\"", "'")
				+ "\"}}");
		}

		/** The {@code Host} of a request made to this server is the loopback address (or {@code localhost}), with or without the port. */
		private static boolean isLoopbackHost(final String host){
			if(host == null)
				return false;

			final String name = (host.startsWith("[")? host.substring(0, host.indexOf(']') + 1): host.contains(":")
				? host.substring(0, host.indexOf(':')): host).toLowerCase(Locale.ROOT);
			return (name.equals("127.0.0.1") || name.equals("localhost") || name.equals("[::1]"));
		}

		/** A program sends no {@code Origin}; a page of a browser does, and it is not one of this computer unless it is local. */
		private static boolean isLocalOrigin(final String origin){
			if(origin == null || origin.isBlank())
				return true;

			try{
				final String host = URI.create(origin).getHost();
				return (host != null && (host.equals("127.0.0.1") || host.equalsIgnoreCase("localhost") || host.equals("[::1]")));
			}
			catch(final IllegalArgumentException e){
				return false;
			}
		}

	}

}

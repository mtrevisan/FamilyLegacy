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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;


/**
 * The launcher for the AI clients that start their MCP server themselves (Claude Desktop, for one): it speaks the {@code stdio} transport
 * (one JSON message per line on the standard input, the answers one per line on the standard output) and forwards every message to the
 * running application over HTTP, with its token. It holds no data and no logic: the application answers, with its own privacy rules.
 * <p>
 * It uses nothing but the JDK, so that it runs from its own jar, with no other library on the class path. The port and the token come from
 * the environment ({@value McpAccessServer#ENVIRONMENT_PORT}, {@value McpAccessServer#ENVIRONMENT_TOKEN}) or from {@code --port} and
 * {@code --token}.
 * </p>
 */
public final class McpStdioBridge{

	private static final int CONNECT_TIMEOUT_SECONDS = 5;
	private static final int REQUEST_TIMEOUT_SECONDS = 120;


	private McpStdioBridge(){}


	/**
	 * @param args	{@code --port <n>} and {@code --token <t>}, if not in the environment.
	 */
	public static void main(final String[] args) throws IOException{
		String port = System.getenv(McpAccessServer.ENVIRONMENT_PORT);
		String token = System.getenv(McpAccessServer.ENVIRONMENT_TOKEN);
		for(int i = 0; i + 1 < args.length; i += 2)
			if("--port".equals(args[i]))
				port = args[i + 1];
			else if("--token".equals(args[i]))
				token = args[i + 1];
		if(port == null || token == null){
			System.err.println("Give the port and the token of the application: " + McpAccessServer.ENVIRONMENT_PORT + " and "
				+ McpAccessServer.ENVIRONMENT_TOKEN + ", or --port and --token");
			System.exit(2);

			return;
		}

		final PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
		run(System.in, out, "http://127.0.0.1:" + port + McpAccessServer.PATH, token);
	}

	/**
	 * Forwards the messages until the input ends.
	 *
	 * @param in	The messages, one per line.
	 * @param out	Where the answers go, one per line.
	 * @param url	The endpoint of the application.
	 * @param token	Its token.
	 */
	static void run(final InputStream in, final OutputStream out, final String url, final String token) throws IOException{
		final HttpClient client = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
			.build();
		final PrintStream printer = (out instanceof PrintStream stream? stream: new PrintStream(out, true, StandardCharsets.UTF_8));
		try(final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))){
			String line;
			while((line = reader.readLine()) != null){
				if(line.isBlank())
					continue;

				final String answer = forward(client, url, token, line);
				if(answer != null && !answer.isBlank())
					printer.println(answer.replace("\r", "").replace("\n", " "));
			}
		}
	}

	/** @return	What the application answered, or an error message if it cannot be reached; {@code null} if nothing is to be answered. */
	private static String forward(final HttpClient client, final String url, final String token, final String message){
		try{
			final HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofSeconds(REQUEST_TIMEOUT_SECONDS))
				.header("Content-Type", "application/json")
				.header("Accept", "application/json")
				.header("Authorization", "Bearer " + token)
				.POST(HttpRequest.BodyPublishers.ofString(message, StandardCharsets.UTF_8))
				.build();
			final HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			if(response.statusCode() == 202 || response.body().isBlank())
				return null;
			if(response.statusCode() == 401)
				return failure(message, "The token is not the one of the application: copy it again from Settings > AI Access");
			return response.body();
		}
		catch(final IOException e){
			return failure(message, "FamilyLegacy is not running, or its AI access is switched off (Settings > AI Access)");
		}
		catch(final InterruptedException e){
			Thread.currentThread().interrupt();
			return failure(message, "Interrupted");
		}
	}

	/** An error for a request (a notification has no id and is not answered). */
	private static String failure(final String message, final String text){
		final String id = idOf(message);
		return (id == null? null: "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"error\":{\"code\":-32000,\"message\":\"" + text + "\"}}");
	}

	/**
	 * @param message	A JSON-RPC message.
	 * @return	The {@code id} of the message as written (a number or a string), {@code null} if it has none: it is a notification.
	 */
	static String idOf(final String message){
		int depth = 0;
		for(int i = 0; i < message.length(); i ++){
			final char c = message.charAt(i);
			if(c == '{' || c == '[')
				depth ++;
			else if(c == '}' || c == ']')
				depth --;
			else if(c == '"'){
				//a string: a key of the top level object, or a value (that is skipped as a whole)
				final int end = closingQuote(message, i);
				if(end < 0)
					return null;

				int colon = end + 1;
				while(colon < message.length() && Character.isWhitespace(message.charAt(colon)))
					colon ++;
				if(depth == 1 && colon < message.length() && message.charAt(colon) == ':' && "id".equals(message.substring(i + 1, end)))
					return valueAt(message, colon + 1);
				i = end;
			}
		}
		return null;
	}

	private static int closingQuote(final String text, final int open){
		for(int i = open + 1; i < text.length(); i ++){
			if(text.charAt(i) == '\\')
				i ++;
			else if(text.charAt(i) == '"')
				return i;
		}
		return -1;
	}

	/** @return	The scalar that starts at the position (a number, a string, {@code null}), as written. */
	private static String valueAt(final String text, final int from){
		int start = from;
		while(start < text.length() && Character.isWhitespace(text.charAt(start)))
			start ++;
		if(start >= text.length())
			return null;

		if(text.charAt(start) == '"'){
			final int end = closingQuote(text, start);
			return (end < 0? null: text.substring(start, end + 1));
		}
		int end = start;
		while(end < text.length() && ",}] \t".indexOf(text.charAt(end)) < 0)
			end ++;
		return text.substring(start, end);
	}

}

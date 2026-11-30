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

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;


/**
 * A small HTTP/1.1 server that listens on the loopback address only: one request per connection, a body of bounded size, a time limit to
 * read it. It exists because the module that holds {@code com.sun.net.httpserver} is not in the runtime of the installed application, and a
 * server of a few JSON messages needs nothing more than this.
 */
final class LoopbackHttpServer implements AutoCloseable{

	private static final Logger LOGGER = LoggerFactory.getLogger(LoopbackHttpServer.class);

	/** The most a request may carry in the head (the line and the headers). */
	static final int MAX_HEAD = 16 * 1024;
	/** The most a request may carry in the body: a JSON-RPC message is far smaller. */
	static final int MAX_BODY = 1024 * 1024;
	private static final int READ_TIMEOUT_MILLIS = 10_000;
	private static final int WORKERS = 4;


	/** A request: the method, the path (without the query), the headers (names in lower case) and the body. */
	record Request(String method, String path, Map<String, String> headers, byte[] body){

		String header(final String name){
			return headers.get(name.toLowerCase(Locale.ROOT));
		}

	}

	/** An answer. */
	record Response(int status, String contentType, byte[] body, Map<String, String> headers){

		static Response json(final int status, final String json){
			return new Response(status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8), Map.of());
		}

		static Response empty(final int status){
			return new Response(status, null, new byte[0], Map.of());
		}

		static Response withHeader(final Response response, final String name, final String value){
			final Map<String, String> headers = new HashMap<>(response.headers());
			headers.put(name, value);
			return new Response(response.status(), response.contentType(), response.body(), headers);
		}

	}

	/** What answers the requests. */
	@FunctionalInterface
	interface Handler{

		Response handle(Request request);

	}


	private final ServerSocket socket;
	private final ExecutorService workers;
	private final Handler handler;
	private volatile boolean closed;


	/**
	 * @param port	The port, 0 for a free one.
	 * @param handler	What answers.
	 * @throws IOException	If the port is taken.
	 */
	LoopbackHttpServer(final int port, final Handler handler) throws IOException{
		this.handler = handler;
		//the loopback address and nothing else: not reachable from another computer, whatever the firewall says
		socket = new ServerSocket(port, 50, InetAddress.getLoopbackAddress());
		final AtomicInteger counter = new AtomicInteger();
		final ThreadFactory factory = runnable -> {
			final Thread thread = new Thread(runnable, "flef-mcp-" + counter.incrementAndGet());
			thread.setDaemon(true);
			return thread;
		};
		workers = Executors.newFixedThreadPool(WORKERS, factory);
		final Thread acceptor = new Thread(this::acceptLoop, "flef-mcp-accept");
		acceptor.setDaemon(true);
		acceptor.start();
	}


	int port(){
		return socket.getLocalPort();
	}

	@Override
	public void close(){
		closed = true;
		try{
			socket.close();
		}
		catch(final IOException ignored){
			//closing
		}
		workers.shutdownNow();
	}


	private void acceptLoop(){
		while(!closed)
			try{
				final Socket client = socket.accept();
				try{
					workers.execute(() -> serve(client));
				}
				catch(final RejectedExecutionException e){
					closeQuietly(client);
				}
			}
			catch(final IOException e){
				if(!closed)
					LOGGER.warn("The server of the MCP cannot accept a connection: {}", e.toString());
			}
	}

	private void serve(final Socket client){
		try(client){
			client.setSoTimeout(READ_TIMEOUT_MILLIS);
			final Response response = read(client.getInputStream());
			write(client.getOutputStream(), (response != null? response: Response.json(400, "{\"error\":\"bad request\"}")));
		}
		catch(final SocketTimeoutException e){
			//a client that does not finish its request is dropped
			LOGGER.debug("A request of the MCP timed out");
		}
		catch(final IOException | RuntimeException e){
			LOGGER.debug("A request of the MCP failed: {}", e.toString());
		}
	}

	/** Reads one request and has it answered; {@code null} if it is not an HTTP request we understand. */
	private Response read(final InputStream in) throws IOException{
		final ByteArrayOutputStream head = new ByteArrayOutputStream();
		int matched = 0;
		while(matched < 4){
			final int b = in.read();
			if(b < 0)
				return null;

			head.write(b);
			if(head.size() > MAX_HEAD)
				return Response.json(431, "{\"error\":\"the request head is too long\"}");

			matched = ((b == '\r' && (matched == 0 || matched == 2)) || (b == '\n' && (matched == 1 || matched == 3))? matched + 1
				: (b == '\r'? 1: 0));
		}

		final String[] lines = StringUtils.splitByWholeSeparator(head.toString(StandardCharsets.ISO_8859_1), "\r\n");
		final String[] requestLine = StringUtils.split(lines[0], ' ');
		if(requestLine.length != 3 || !requestLine[2].startsWith("HTTP/"))
			return null;

		final Map<String, String> headers = new HashMap<>();
		for(int i = 1; i < lines.length; i ++){
			final int colon = lines[i].indexOf(':');
			if(colon > 0)
				headers.put(lines[i].substring(0, colon).trim().toLowerCase(Locale.ROOT), lines[i].substring(colon + 1).trim());
		}
		if(headers.containsKey("transfer-encoding"))
			return Response.json(411, "{\"error\":\"send a Content-Length\"}");

		int length = 0;
		final String declared = headers.get("content-length");
		if(declared != null)
			try{
				length = Integer.parseInt(declared);
			}
			catch(final NumberFormatException e){
				return null;
			}
		if(length < 0 || length > MAX_BODY)
			return Response.json(413, "{\"error\":\"the body is too big\"}");

		final byte[] body = in.readNBytes(length);
		if(body.length != length)
			return null;

		String path = requestLine[1];
		final int query = path.indexOf('?');
		if(query >= 0)
			path = path.substring(0, query);
		return handler.handle(new Request(requestLine[0].toUpperCase(Locale.ROOT), path, headers, body));
	}

	private static void write(final OutputStream out, final Response response) throws IOException{
		final StringBuilder head = new StringBuilder("HTTP/1.1 ").append(response.status()).append(' ').append(reason(response.status()))
			.append("\r\n");
		if(response.contentType() != null)
			head.append("Content-Type: ").append(response.contentType()).append("\r\n");
		head.append("Content-Length: ").append(response.body().length).append("\r\n");
		head.append("Cache-Control: no-store\r\n");
		head.append("Connection: close\r\n");
		for(final Map.Entry<String, String> header : response.headers().entrySet())
			head.append(header.getKey()).append(": ").append(header.getValue()).append("\r\n");
		head.append("\r\n");
		out.write(head.toString().getBytes(StandardCharsets.ISO_8859_1));
		out.write(response.body());
		out.flush();
	}

	private static String reason(final int status){
		return switch(status){
			case 200 -> "OK";
			case 202 -> "Accepted";
			case 400 -> "Bad Request";
			case 401 -> "Unauthorized";
			case 403 -> "Forbidden";
			case 404 -> "Not Found";
			case 405 -> "Method Not Allowed";
			case 411 -> "Length Required";
			case 413 -> "Payload Too Large";
			case 431 -> "Request Header Fields Too Large";
			default -> "Error";
		};
	}

	private static void closeQuietly(final Socket socket){
		try{
			socket.close();
		}
		catch(final IOException ignored){
			//closing
		}
	}

}

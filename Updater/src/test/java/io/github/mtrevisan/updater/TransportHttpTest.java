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
package io.github.mtrevisan.updater;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;


/** The network transport against a tiny local HTTP server: the status codes and the redirects. */
class TransportHttpTest{

	private ServerSocket server;
	private Thread thread;


	@BeforeEach
	void start() throws IOException{
		server = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
		thread = new Thread(() -> {
			while(!server.isClosed()){
				try(final Socket socket = server.accept()){
					answer(socket);
				}
				catch(final IOException ignored){
					//the server was closed, or the client went away
				}
			}
		}, "transport-test-server");
		thread.setDaemon(true);
		thread.start();
	}

	@AfterEach
	void stop() throws IOException{
		server.close();
	}

	private void answer(final Socket socket) throws IOException{
		final BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1));
		final String request = reader.readLine();
		String line;
		while((line = reader.readLine()) != null && !line.isEmpty()){
			//(the headers are not needed)
		}
		final String path = request.substring(request.indexOf(' ') + 1, request.lastIndexOf(' '));
		final String response = switch(path){
			case "/ok" -> response("200 OK", "", "hello");
			case "/missing" -> response("404 Not Found", "", "no");
			case "/error" -> response("500 Internal Server Error", "", "boom");
			case "/moved" -> response("302 Found", "Location: /ok\r\n", "");
			case "/moved-twice" -> response("301 Moved Permanently", "Location: /moved\r\n", "");
			case "/moved-to-missing" -> response("302 Found", "Location: /missing\r\n", "");
			case "/loop" -> response("302 Found", "Location: /loop\r\n", "");
			case "/no-content" -> response("204 No Content", "", "");
			default -> response("404 Not Found", "", "");
		};
		final OutputStream out = socket.getOutputStream();
		out.write(response.getBytes(StandardCharsets.ISO_8859_1));
		out.flush();
	}

	private static String response(final String status, final String headers, final String body){
		return "HTTP/1.1 " + status + "\r\n" + headers + "Content-Length: " + body.length() + "\r\nConnection: close\r\n\r\n" + body;
	}

	private URI uri(final String path){
		return URI.create("http://127.0.0.1:" + server.getLocalPort() + path);
	}

	private String read(final String path) throws IOException{
		try(final InputStream in = Transport.http().open(uri(path))){
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}


	@Test
	void aSuccessGivesTheContent() throws IOException{
		Assertions.assertEquals("hello", read("/ok"));
	}

	@Test
	void aStatusThatIsNotSuccessIsAnErrorWithTheStatus(){
		Assertions.assertEquals(404, Assertions.assertThrows(Transport.HttpStatusException.class, () -> read("/missing")).status());
		Assertions.assertEquals(500, Assertions.assertThrows(Transport.HttpStatusException.class, () -> read("/error")).status());
		//(a 2xx that is not 200 is not the content either)
		Assertions.assertEquals(204, Assertions.assertThrows(Transport.HttpStatusException.class, () -> read("/no-content")).status());
	}

	@Test
	void aRedirectIsFollowedAndTheStatusIsThatOfTheLastAddress() throws IOException{
		Assertions.assertEquals("hello", read("/moved"));
		Assertions.assertEquals("hello", read("/moved-twice"));
		Assertions.assertEquals(404, Assertions.assertThrows(Transport.HttpStatusException.class, () -> read("/moved-to-missing")).status());
	}

	@Test
	void aRedirectLoopFailsInsteadOfHanging(){
		Assertions.assertThrows(IOException.class, () -> read("/loop"));
	}

	@Test
	void aServerThatIsNotThereIsAnIOException() throws IOException{
		final int port;
		try(final ServerSocket closed = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())){
			port = closed.getLocalPort();
		}

		Assertions.assertThrows(IOException.class, () -> Transport.http().open(URI.create("http://127.0.0.1:" + port + "/ok")));
	}

}

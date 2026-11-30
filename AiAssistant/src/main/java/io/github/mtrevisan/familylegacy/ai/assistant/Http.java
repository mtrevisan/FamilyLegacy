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
package io.github.mtrevisan.familylegacy.ai.assistant;

import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;


/** The way to the provider: one request at a time, that can be cancelled, with the errors told in words the user can act on. */
final class Http{

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
	private static final Duration REQUEST_TIMEOUT = Duration.ofMinutes(5);
	private static final int MAX_DETAIL = 300;


	private final HttpClient client = HttpClient.newBuilder()
		.connectTimeout(CONNECT_TIMEOUT)
		.build();
	private volatile CompletableFuture<HttpResponse<String>> current;


	/**
	 * @param url	The address.
	 * @param headers	The headers (the key is one of them: it is never written in a message).
	 * @param body	The JSON to send.
	 * @return	The JSON answer.
	 * @throws ChatException	If the provider did not answer, or refused.
	 */
	String post(final String url, final Map<String, String> headers, final String body) throws ChatException{
		final URI uri;
		try{
			uri = URI.create(url);
		}
		catch(final IllegalArgumentException e){
			throw new ChatException("The address is not valid: " + url);
		}
		if(uri.getHost() == null || !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())))
			throw new ChatException("The address is not valid: " + url);

		final HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
			.timeout(REQUEST_TIMEOUT)
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
		headers.forEach(builder::header);

		final CompletableFuture<HttpResponse<String>> future = client.sendAsync(builder.build(),
			HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
		current = future;
		try{
			final HttpResponse<String> response = future.get();
			if(response.statusCode() / 100 == 2)
				return response.body();
			throw refused(response.statusCode(), response.body());
		}
		catch(final CancellationException e){
			throw new ChatException("Cancelled", e);
		}
		catch(final InterruptedException e){
			Thread.currentThread().interrupt();
			future.cancel(true);
			throw new ChatException("Cancelled", e);
		}
		catch(final ExecutionException e){
			throw unreachable(uri, e.getCause());
		}
		finally{
			current = null;
		}
	}

	/** Stops the request that is going on. */
	void cancel(){
		final CompletableFuture<HttpResponse<String>> future = current;
		if(future != null)
			future.cancel(true);
	}


	private static ChatException refused(final int status, final String body){
		final String detail = detailOf(body);
		final String why = switch(status){
			case 401, 403 -> "The provider refused the key (" + status + "): check it, and that it may use this model";
			case 404 -> "The provider does not know this address or this model (404): check both";
			case 429 -> "Too many requests, or the quota is over (429): try again later";
			default -> (status / 100 == 5? "The provider has a problem (" + status + "): try again later": "The provider refused the request (" + status + ")");
		};
		return new ChatException(why + (detail.isEmpty()? StringUtils.EMPTY: ": " + detail));
	}

	private static ChatException unreachable(final URI uri, final Throwable cause){
		if(cause instanceof CancellationException)
			return new ChatException("Cancelled", cause);
		if(cause instanceof ConnectException || cause instanceof HttpConnectTimeoutException)
			return new ChatException("Cannot reach " + uri.getHost() + (uri.getPort() > 0? ":" + uri.getPort(): StringUtils.EMPTY)
				+ ": is the service running, and is the address right?", cause);
		if(cause instanceof IOException)
			return new ChatException("The connection to " + uri.getHost() + " failed: " + StringUtils.defaultString(cause.getMessage()), cause);
		return new ChatException("The request failed: " + cause, cause);
	}

	/** @return	The message the provider gives for the error, empty if none. */
	static String detailOf(final String body){
		if(StringUtils.isBlank(body))
			return StringUtils.EMPTY;

		try{
			if(MiniJson.parse(body) instanceof Map<?, ?> map){
				Object error = map.get("error");
				if(error instanceof Map<?, ?> inner)
					error = inner.get("message");
				if(error instanceof String message)
					return StringUtils.abbreviate(StringUtils.normalizeSpace(message), MAX_DETAIL);
			}
		}
		catch(final IllegalArgumentException ignored){
			//not JSON: say nothing of it
		}
		return StringUtils.EMPTY;
	}

}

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
package io.github.mtrevisan.familylegacy.ui.helpers;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;


/**
 * Generic asynchronous loader with caching.
 * <p>
 * Runs a {@link Callable} off the EDT, caches its result under a given key, and always resolves
 * the callback on the EDT — whether the value came from cache or was just computed. Knows
 * nothing about what {@code T} is: images, documents, parsed files, anything with a natural
 * string key can go through the same instance.
 * <p>
 * A failure (the {@code Callable} throwing) resolves the callback with {@code fallback} and is
 * never cached, so a transient error on one call does not poison later calls for the same key.
 *
 * @param <T> the type of value being loaded and cached
 */
public final class AsyncResourceLoader<T>{

	private static final Logger LOGGER = LoggerFactory.getLogger(AsyncResourceLoader.class);

	private final Map<String, T[]> cache;
	private final Map<String, CompletableFuture<T[]>> inFlight = new ConcurrentHashMap<>();


	/**
	 * @param maxEntries	how many values to keep: the least recently used one is dropped to make room for a new one, so that the
	 * 	cache (images, usually) cannot grow with the size of the file
	 */
	public AsyncResourceLoader(final int maxEntries){
		cache = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true){
			@Override
			protected boolean removeEldestEntry(final Map.Entry<String, T[]> eldest){
				return (size() > maxEntries);
			}
		});
	}

	/** @return	How many values are cached. */
	int cacheSize(){
		return cache.size();
	}


	/**
	 * Loads (or retrieves from cache) the value for {@code key}, calling {@code callback} on the
	 * EDT with the result.
	 *
	 * @param key      cache key; a cache hit skips {@code task} entirely
	 * @param task     work to run off the EDT if {@code key} is not already cached
	 * @param callback invoked on the EDT with the cached/computed value, or {@code null} if the task fails or yields nothing (the
	 *                 callback is always called, and has to expect {@code null})
	 */
	public void load(final String key, final Callable<T[]> task, final Consumer<T[]> callback){
		load(key, task, null, callback);
	}

	/**
	 * Loads (or retrieves from cache) the value for {@code key}, calling {@code callback} on the
	 * EDT with the result; if the task fails (or yields nothing), {@code fallback} is passed instead and nothing is cached.
	 *
	 * @param key      cache key; a cache hit skips {@code task} entirely
	 * @param task     work to run off the EDT if {@code key} is not already cached
	 * @param fallback value handed to the callback when the task fails
	 * @param callback invoked on the EDT with the cached/computed value, or {@code fallback}
	 */
	public void load(final String key, final Callable<T[]> task, final T[] fallback, final Consumer<T[]> callback){
		final T[] cached = cache.get(key);
		if(cached != null){
			SwingUtilities.invokeLater(() -> callback.accept(cached));

			return;
		}

		// If there is already a task running for this key, it hooks into it.
		inFlight.computeIfAbsent(key, k -> {
			final CompletableFuture<T[]> future = new CompletableFuture<>();
			new SwingWorker<T[], Void>(){
				@Override
				protected T[] doInBackground() throws Exception{
					return task.call();
				}

				@Override
				protected void done(){
					try{
						final T[] result = get();
						if(result != null)
							cache.put(key, result);
						future.complete(result);
					}
					catch(final Exception e){
						LOGGER.warn("Cannot load the resource '{}': {}", key, e.toString());
						future.complete(null);
					}
					finally{
						inFlight.remove(key);
					}
				}
			}.execute();
			return future;
		}).thenAccept(result -> SwingUtilities.invokeLater(() -> callback.accept(result != null? result: fallback)));
	}

	/**
	 * Drops every cached value. Does not affect loads already in flight.
	 */
	public void clearCache(){
		cache.clear();
	}

	/**
	 * Drops the cached value for {@code key}, if any, so the next {@link #load} for it recomputes.
	 */
	public void invalidate(final String key){
		cache.remove(key);
	}

}

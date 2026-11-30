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
package io.github.mtrevisan.familylegacy.externalcontext;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.Optional;
import java.util.ServiceLoader;


/** Finds the built-in assistant: the plugin {@code ai-assistant.jar}, if it is installed. */
public final class ChatServices{

	private static final Logger LOGGER = LoggerFactory.getLogger(ChatServices.class);


	private ChatServices(){}


	/** @return	The assistant, empty if no plugin is there. */
	public static Optional<ChatService> first(){
		final Optional<ChatService> onClassPath = find(ServiceLoader.load(ChatService.class));
		return (onClassPath.isPresent()? onClassPath: PluginHolder.SERVICE);
	}

	private static Optional<ChatService> find(final ServiceLoader<ChatService> loader){
		return loader.stream()
			.map(provider -> {
				try{
					return provider.get();
				}
				catch(final Exception | LinkageError e){
					//a plugin that lacks a library or was made for another version of the application is skipped, not fatal
					LOGGER.warn("Cannot load the assistant {}", provider.type().getName(), e);
					return null;
				}
			})
			.filter(Objects::nonNull)
			.findFirst();
	}


	private static final class PluginHolder{

		private static final Optional<ChatService> SERVICE = load();


		private PluginHolder(){}


		private static Optional<ChatService> load(){
			final ClassLoader loader = AiPlugins.classLoader();
			return (loader != null? find(ServiceLoader.load(ChatService.class, loader)): Optional.empty());
		}

	}

}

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

import io.github.mtrevisan.familylegacy.util.PluginLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;


/**
 * The providers of context for an AI that are installed: plugins ({@code ai-*.jar} in the {@code plugins} directory, read by a class loader of
 * their own), as the importers are. Without them the application has no AI features at all, and nothing else changes.
 */
public final class ContextProviders{

	private static final Logger LOGGER = LoggerFactory.getLogger(ContextProviders.class);

	private static final String PLUGIN_PREFIX = "ai-";


	private ContextProviders(){}


	/** @return	The installed providers (none if no plugin is there). */
	public static List<ContextProvider> available(){
		final Map<String, ContextProvider> providers = new LinkedHashMap<>();
		collect(ServiceLoader.load(ContextProvider.class), providers);
		for(final ContextProvider provider : PluginHolder.PROVIDERS)
			providers.putIfAbsent(provider.id(), provider);
		return new ArrayList<>(providers.values());
	}

	/** @return	Whether a provider is installed. */
	public static boolean isAvailable(){
		return !available().isEmpty();
	}

	private static void collect(final ServiceLoader<ContextProvider> loader, final Map<String, ContextProvider> providers){
		//a provider that cannot be created (a different version of the API) is skipped, not fatal
		loader.stream()
			.forEach(provider -> {
				try{
					final ContextProvider instance = provider.get();
					providers.putIfAbsent(instance.id(), instance);
				}
				catch(final Exception | LinkageError e){
					LOGGER.warn("Cannot load the context provider {}", provider.type().getName(), e);
				}
			});
	}


	/** The plugins are read once: they are in a directory that does not change while the application runs. */
	private static final class PluginHolder{

		private static final List<ContextProvider> PROVIDERS = loadPlugins();


		private PluginHolder(){}


		private static List<ContextProvider> loadPlugins(){
			final ClassLoader loader = PluginLoader.classLoader(PLUGIN_PREFIX, "ai-plugins", ContextProviders.class.getClassLoader());
			if(loader == null)
				return List.of();

			final Map<String, ContextProvider> providers = new LinkedHashMap<>();
			collect(ServiceLoader.load(ContextProvider.class, loader), providers);
			return List.copyOf(providers.values());
		}

	}

}

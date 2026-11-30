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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;


/** The servers for AI clients that are installed (plugins, {@code ai-*.jar}). Without them the application has no such feature. */
public final class ExternalAccessServers{

	private static final Logger LOGGER = LoggerFactory.getLogger(ExternalAccessServers.class);


	private ExternalAccessServers(){}


	/** @return	The installed servers (none if no plugin is there). */
	public static List<ExternalAccessServer> available(){
		final Map<String, ExternalAccessServer> servers = new LinkedHashMap<>();
		collect(ServiceLoader.load(ExternalAccessServer.class), servers);
		for(final ExternalAccessServer server : PluginHolder.SERVERS)
			servers.putIfAbsent(server.id(), server);
		return new ArrayList<>(servers.values());
	}

	private static void collect(final ServiceLoader<ExternalAccessServer> loader, final Map<String, ExternalAccessServer> servers){
		loader.stream()
			.forEach(provider -> {
				try{
					final ExternalAccessServer instance = provider.get();
					servers.putIfAbsent(instance.id(), instance);
				}
				catch(final Exception | LinkageError e){
					//a plugin that lacks a library or was made for another version of the application is skipped, not fatal
					LOGGER.warn("Cannot load the server {}", provider.type().getName(), e);
				}
			});
	}


	private static final class PluginHolder{

		private static final List<ExternalAccessServer> SERVERS = loadPlugins();


		private PluginHolder(){}


		private static List<ExternalAccessServer> loadPlugins(){
			final ClassLoader loader = AiPlugins.classLoader();
			if(loader == null)
				return List.of();

			final Map<String, ExternalAccessServer> servers = new LinkedHashMap<>();
			collect(ServiceLoader.load(ExternalAccessServer.class, loader), servers);
			return List.copyOf(servers.values());
		}

	}

}

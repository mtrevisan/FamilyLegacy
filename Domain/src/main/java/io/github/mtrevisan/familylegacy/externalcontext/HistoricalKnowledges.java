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
import java.util.List;
import java.util.Optional;
import java.util.ServiceLoader;


/** The historical datasets that are installed (plugins, {@code ai-*.jar}). Without one the contexts simply have no historical lines. */
public final class HistoricalKnowledges{

	private static final Logger LOGGER = LoggerFactory.getLogger(HistoricalKnowledges.class);


	private HistoricalKnowledges(){}


	/** @return	The installed datasets (none if no plugin is there). */
	public static List<HistoricalKnowledge> available(){
		final List<HistoricalKnowledge> list = new ArrayList<>();
		collect(ServiceLoader.load(HistoricalKnowledge.class), list);
		for(final HistoricalKnowledge knowledge : PluginHolder.KNOWLEDGE)
			if(list.stream().noneMatch(known -> known.description().equals(knowledge.description())))
				list.add(knowledge);
		return list;
	}

	/** @return	The first dataset installed, if any. */
	public static Optional<HistoricalKnowledge> first(){
		return available().stream().findFirst();
	}

	private static void collect(final ServiceLoader<HistoricalKnowledge> loader, final List<HistoricalKnowledge> list){
		loader.stream()
			.forEach(provider -> {
				try{
					list.add(provider.get());
				}
				catch(final Exception | LinkageError e){
					//a dataset that cannot be read is skipped, not fatal
					LOGGER.warn("Cannot load the historical dataset {}", provider.type().getName(), e);
				}
			});
	}


	private static final class PluginHolder{

		private static final List<HistoricalKnowledge> KNOWLEDGE = loadPlugins();


		private PluginHolder(){}


		private static List<HistoricalKnowledge> loadPlugins(){
			final ClassLoader loader = AiPlugins.classLoader();
			if(loader == null)
				return List.of();

			final List<HistoricalKnowledge> list = new ArrayList<>();
			collect(ServiceLoader.load(HistoricalKnowledge.class, loader), list);
			return List.copyOf(list);
		}

	}

}

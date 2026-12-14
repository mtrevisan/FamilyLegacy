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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.util.PluginLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;


/**
 * The exporters that write a file format, found as {@link ServiceLoader} providers of {@link FileExporter}.
 * <p>
 * They are all plugins, as the importers and the report formats are: a jar {@code exporter-<pluginId>.jar} in the {@code plugins}
 * directory, loaded by a class loader of its own, so that a format is available only if its jar is there.
 * </p>
 */
public final class FileExporters{

	private static final Logger LOGGER = LoggerFactory.getLogger(FileExporters.class);


	/** A format the application knows, with the plugin that gives it. */
	public record Known(String id, String pluginId, String labelKey){}


	/** The formats the application knows, in the order of the menu: the ones without an exporter are offered as not available. */
	public static final List<Known> KNOWN = List.of(
		new Known("gedcom551", "gedcom", "export.format.gedcom551"),
		new Known("gedcom7", "gedcom", "export.format.gedcom7"),
		new Known("gramps", "gramps", "export.format.gramps"));

	private static final String PLUGIN_PREFIX = "exporter-";
	private static final String PLUGIN_SUFFIX = ".jar";


	private FileExporters(){}


	/** @return	The available exporters, in the order of the menu (the ones of the plugins that are not known come last). */
	public static List<FileExporter> available(){
		//(the providers are created once: a provider that cannot be loaded is reported once, not at every menu)
		final Map<String, FileExporter> exporters = new LinkedHashMap<>(ClasspathHolder.EXPORTERS);
		for(final FileExporter exporter : PluginHolder.EXPORTERS)
			exporters.putIfAbsent(exporter.id(), exporter);

		final List<FileExporter> result = new ArrayList<>(exporters.values());
		result.sort(Comparator.comparingInt((FileExporter exporter) -> {
				for(int i = 0; i < KNOWN.size(); i ++)
					if(KNOWN.get(i).id().equals(exporter.id()))
						return i;
				return KNOWN.size();
			})
			.thenComparing(FileExporter::id));
		return result;
	}

	/** @return	The name of the jar of the plugin that provides the format. */
	public static String pluginFileName(final String pluginId){
		return PLUGIN_PREFIX + pluginId + PLUGIN_SUFFIX;
	}

	private static void collect(final ServiceLoader<FileExporter> loader, final Map<String, FileExporter> exporters){
		//a provider that cannot be created (a plugin that lacks a library, a different version of the API) is skipped, not fatal
		loader.stream()
			.forEach(provider -> {
				try{
					final FileExporter exporter = provider.get();
					exporters.putIfAbsent(exporter.id(), exporter);
				}
				catch(final Exception | LinkageError e){
					LOGGER.warn("Cannot load the exporter {}", provider.type().getName(), e);
				}
			});
	}


	/** The providers on the class path are read once: the class path does not change while the application runs. */
	private static final class ClasspathHolder{

		private static final Map<String, FileExporter> EXPORTERS = load();


		private ClasspathHolder(){}


		private static Map<String, FileExporter> load(){
			final Map<String, FileExporter> exporters = new LinkedHashMap<>();
			collect(ServiceLoader.load(FileExporter.class), exporters);
			return exporters;
		}

	}

	/** The plugins are read once: they are in a directory that does not change while the application runs. */
	private static final class PluginHolder{

		private static final List<FileExporter> EXPORTERS = loadPlugins();


		private PluginHolder(){}


		private static List<FileExporter> loadPlugins(){
			//the model and the libraries of the application come from the parent: a plugin brings only its own code
			final ClassLoader loader = PluginLoader.classLoader(PLUGIN_PREFIX, "exporter-plugins", FileExporters.class.getClassLoader());
			if(loader == null)
				return List.of();

			final Map<String, FileExporter> exporters = new LinkedHashMap<>();
			collect(ServiceLoader.load(FileExporter.class, loader), exporters);
			return List.copyOf(exporters.values());
		}

	}

}

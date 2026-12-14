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
package io.github.mtrevisan.familylegacy.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;


/**
 * Finds the plugins of the application: the jars {@code <prefix>*.jar} in the {@code plugins} directory (the report formats are
 * {@code report-*.jar}, the importers {@code importer-*.jar}), each family read by a class loader of its own whose parent is the one of the
 * application, so that the API and the libraries of the application are not repeated in a plugin, which brings only its own library.
 * <p>
 * A plugin is read as a class path (its {@code module-info} is not used) and found as a {@link java.util.ServiceLoader} provider: it
 * lists its providers in {@code META-INF/services}.
 * </p>
 * <p>
 * The class loaders live as long as the providers they gave (the application keeps them), so they cannot be closed before the end: they are
 * closed when the application ends, after the tasks given to {@link #onShutdown(Runnable)}, so that the jars are not left open (on Windows an
 * open jar cannot be replaced or deleted, for instance by an installer that runs just after).
 * </p>
 */
public final class PluginLoader{

	private static final Logger LOGGER = LoggerFactory.getLogger(PluginLoader.class);


	private static final String PLUGINS_DIR = "plugins";
	/** System property that sets the location of the plugins' directory (the one the packaged application sets for the other plugins). */
	private static final String PLUGINS_DIR_PROPERTY = "calendars.plugins.dir";
	private static final String PLUGIN_SUFFIX = ".jar";
	private static final String FONTS_DIR = "fonts";
	/** System property that sets the location of the fonts' directory (the PDF report format reads the same one). */
	public static final String FONTS_DIR_PROPERTY = "familylegacy.fonts.dir";


	/** The class loaders given, and what has to run before they are closed. */
	private static final List<URLClassLoader> OPEN_LOADERS = new ArrayList<>();
	private static final List<Runnable> SHUTDOWN_TASKS = new ArrayList<>();
	private static boolean shutdownHookRegistered;


	private PluginLoader(){}


	/**
	 * Asks to run something when the application ends, before the class loaders of the plugins are closed (the code of a plugin is still
	 * loadable).
	 *
	 * @param task	What to run; a failure is logged and does not stop the others.
	 */
	public static synchronized void onShutdown(final Runnable task){
		SHUTDOWN_TASKS.add(task);
		registerShutdownHook();
	}

	/** Runs the tasks and closes the class loaders given so far; it is what runs at the end of the application (a second call does nothing). */
	public static synchronized void closeAll(){
		for(final Runnable task : SHUTDOWN_TASKS){
			try{
				task.run();
			}
			catch(final RuntimeException | LinkageError e){
				LOGGER.warn("A task of the plugins failed at shutdown", e);
			}
		}
		SHUTDOWN_TASKS.clear();
		for(final URLClassLoader loader : OPEN_LOADERS){
			try{
				loader.close();
			}
			catch(final IOException | RuntimeException e){
				LOGGER.warn("Cannot close the class loader {}", loader.getName(), e);
			}
		}
		OPEN_LOADERS.clear();
	}

	private static void registerShutdownHook(){
		if(!shutdownHookRegistered){
			shutdownHookRegistered = true;
			Runtime.getRuntime()
				.addShutdownHook(new Thread(PluginLoader::closeAll, "plugin-loaders-close"));
		}
	}


	/**
	 * @param prefix  how the jars of the family start (for instance {@code "report-"})
	 * @param name    the name of the class loader
	 * @param parent  the class loader of the application, that gives the API and the libraries
	 * @return	The class loader of the jars of the family, or {@code null} if there is none (no plugins directory, or no jar of the family).
	 */
	public static ClassLoader classLoader(final String prefix, final String name, final ClassLoader parent){
		final Path directory = resolvePluginsDirectory();
		if(directory == null)
			return null;

		final URL[] jars;
		try(final Stream<Path> files = Files.list(directory)){
			jars = files
				.filter(file -> {
					final String fileName = file.getFileName().toString();
					return (fileName.startsWith(prefix) && fileName.endsWith(PLUGIN_SUFFIX));
				})
				.sorted()
				.map(PluginLoader::toUrl)
				.toArray(URL[]::new);
		}
		catch(final IOException ioe){
			LOGGER.warn("Cannot read the plugins directory {}", directory, ioe);
			return null;
		}
		if(jars.length == 0)
			return null;

		final URLClassLoader loader = new URLClassLoader(name, jars, parent);
		synchronized(PluginLoader.class){
			OPEN_LOADERS.add(loader);
			registerShutdownHook();
		}
		return loader;
	}

	private static URL toUrl(final Path file){
		try{
			return file.toUri().toURL();
		}
		catch(final MalformedURLException mue){
			throw new IllegalStateException(mue);
		}
	}

	/**
	 * @return	The directory of the fonts that the PDF reports use: {@code fonts}, beside the {@code plugins} directory (or the one the
	 * 	{@code familylegacy.fonts.dir} system property names); it may not exist, the fonts are optional. {@code null} if the application cannot tell
	 * 	where the plugins are.
	 */
	public static Path fontsDirectory(){
		final String explicit = System.getProperty(FONTS_DIR_PROPERTY);
		if(explicit != null && !explicit.isBlank())
			return Paths.get(explicit);

		final Path plugins = resolvePluginsDirectory();
		final Path parent = (plugins != null? plugins.toAbsolutePath().getParent(): null);
		return (parent != null? parent.resolve(FONTS_DIR): null);
	}

	/** @return	The directory of the plugins, or {@code null} if the application cannot tell where it is. */
	public static Path pluginsDirectory(){
		return resolvePluginsDirectory();
	}

	/** Looks where the other plugins are: the property of the packaged application, beside the jar, the development folders. */
	private static Path resolvePluginsDirectory(){
		final String explicit = System.getProperty(PLUGINS_DIR_PROPERTY);
		if(explicit != null){
			final Path path = Paths.get(explicit);
			if(Files.isDirectory(path))
				return path;
		}

		try{
			final Path location = Paths.get(PluginLoader.class.getProtectionDomain().getCodeSource().getLocation().toURI())
				.getParent();
			if(location != null && Files.isDirectory(location.resolve(PLUGINS_DIR)))
				return location.resolve(PLUGINS_DIR);
		}
		catch(final URISyntaxException | RuntimeException ignored){
			//fall back to the development folders
		}

		return Stream.of(Paths.get(PLUGINS_DIR), Paths.get("Core", PLUGINS_DIR))
			.filter(Files::isDirectory)
			.findFirst()
			.orElse(null);
	}

}

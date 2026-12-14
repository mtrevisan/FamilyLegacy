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
package io.github.mtrevisan.calendars.astronomy;

import java.lang.module.Configuration;
import java.lang.module.FindException;
import java.lang.module.ModuleFinder;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;


public final class EphemerisEngineFactory{

	private static final System.Logger LOGGER = System.getLogger(EphemerisEngineFactory.class.getName());

	private static final String PLUGINS_DIR = "plugins";
	/** System property that overrides the location of the plugins' directory. */
	private static final String PLUGINS_DIR_PROPERTY = "calendars.plugins.dir";

	/** Why the plugin that was found could not be loaded (kept for the fallback engine), or {@code null}. */
	private static String loadFailure;

	private static final EphemerisEngine ENGINE;
	static{
		ENGINE = loadEngine();
	}


	private EphemerisEngineFactory(){}


	/**
	 * @return the engine, chosen once when the class is initialised (a plugin installed later needs a restart of the application)
	 */
	public static EphemerisEngine getEngine(){
		return ENGINE;
	}


	private static EphemerisEngine loadEngine(){
		final Path pluginsPath = resolvePluginsDirectory();
		if(pluginsPath == null){
			LOGGER.log(System.Logger.Level.WARNING, "The plugins directory was not found (working directory: {0}), the Ephemeris plugin is not loaded",
				Paths.get("").toAbsolutePath());

			return loadFromClasspath();
		}

		try(final Stream<Path> stream = Files.list(pluginsPath)){
			//the other plugins of the application (report formats, importers) live in the same directory: a jar that cannot be read as a
			//module (for instance its name is not a valid name of a module) is left out, it must not take the engine down with it
			final Path[] jarPaths = stream
				.filter(p -> p.toString().endsWith(".jar"))
				.filter(EphemerisEngineFactory::isReadableModule)
				.toArray(Path[]::new);

			if(jarPaths.length == 0)
				return loadFromClasspath();

			// Locate JPMS modules within target plugin JARs
			final ModuleFinder finder = ModuleFinder.of(jarPaths);
			final Set<String> pluginModules = finder.findAll().stream()
				.map(reference -> reference.descriptor().name())
				.collect(Collectors.toSet());

			if(pluginModules.isEmpty())
				return loadFromClasspath();

			// Retrieve host module layer
			final ModuleLayer parentLayer = EphemerisEngineFactory.class.getModule().getLayer() != null
				? EphemerisEngineFactory.class.getModule().getLayer()
				: ModuleLayer.boot();

			// Resolve child module configuration
			final Configuration configuration = parentLayer.configuration()
				.resolve(finder, ModuleFinder.of(), pluginModules);

			// Define child layer using Core class loader context
			final ClassLoader coreClassLoader = EphemerisEngineFactory.class.getClassLoader();
			final ModuleLayer pluginLayer = parentLayer.defineModulesWithOneLoader(configuration, coreClassLoader);

			// Discover SPI provider implementations inside the dynamic layer
			final ServiceLoader<EphemerisEngine> loader = ServiceLoader.load(pluginLayer, EphemerisEngine.class);
			final List<ServiceLoader.Provider<EphemerisEngine>> providers = loader.stream()
				.toList();
			for(final ServiceLoader.Provider<EphemerisEngine> provider : providers){
				final EphemerisEngine engine = provider.get();
				if(engine.isAvailable()){
					LOGGER.log(System.Logger.Level.INFO, "Ephemeris engine {0} loaded from the plugins in ''{1}''",
						engine.getClass().getName(), pluginsPath.toAbsolutePath());
					return engine;
				}
			}
			loadFailure = (providers.isEmpty()
				? "the plugin in '" + pluginsPath.toAbsolutePath() + "' provides no engine"
				: "the engine of the plugin in '" + pluginsPath.toAbsolutePath() + "' is not available");
		}
		catch(final Exception e){
			LOGGER.log(System.Logger.Level.WARNING, "The Ephemeris plugin in '" + pluginsPath.toAbsolutePath() + "' could not be loaded", e);
			loadFailure = "the plugin in '" + pluginsPath.toAbsolutePath() + "' could not be loaded (" + e + ")";
		}

		return loadFromClasspath();
	}

	private static boolean isReadableModule(final Path jar){
		try{
			//only the jars that provide the engine are resolved: the other plugins (report formats, importers) embed libraries that
			//clash with each other (the same package exported by two modules), and resolving them together fails
			final String service = EphemerisEngine.class.getName();
			return ModuleFinder.of(jar).findAll().stream()
				.anyMatch(reference -> reference.descriptor().provides().stream()
					.anyMatch(provides -> provides.service().equals(service)));
		}
		catch(final FindException ignored){
			return false;
		}
	}

	/**
	 * Resolves the plugins directory across IDE, development, and production environments.
	 *
	 * @return The resolved Path to the plugins directory, or null if not found.
	 */
	private static Path resolvePluginsDirectory(){
		// 0. An explicit location (e.g. for the tests of a module that does not own the plugins' directory)
		final String explicitPlugins = System.getProperty(PLUGINS_DIR_PROPERTY);
		if(explicitPlugins != null){
			final Path explicitPath = Paths.get(explicitPlugins);
			if(Files.isDirectory(explicitPath))
				return explicitPath;
		}

		// 1. Try resolving relative to application installation location at runtime
		try{
			final Path jarLocation = Paths.get(EphemerisEngineFactory.class.getProtectionDomain()
				.getCodeSource().getLocation().toURI()).getParent();
			if(jarLocation != null){
				final Path appPlugins = jarLocation.resolve(PLUGINS_DIR);
				if(Files.exists(appPlugins) && Files.isDirectory(appPlugins))
					return appPlugins;
			}
		}
		catch(final URISyntaxException | RuntimeException ignored){
			// Fallback to relative paths if protection domain resolution fails (no code source, a location that is not a path, ...)
		}

		// 2. Fallback candidate locations for development and IDE execution
		final List<Path> candidatePaths = List.of(
			Paths.get(PLUGINS_DIR),
			Paths.get("Core", PLUGINS_DIR)
		);

		return candidatePaths.stream()
			.filter(p -> Files.exists(p) && Files.isDirectory(p))
			.findFirst()
			.orElse(null);
	}

	private static EphemerisEngine loadFromClasspath(){
		final ServiceLoader<EphemerisEngine> loader = ServiceLoader.load(EphemerisEngine.class,
			EphemerisEngineFactory.class.getClassLoader());
		for(final EphemerisEngine engine : loader)
			if(engine.isAvailable()){
				LOGGER.log(System.Logger.Level.INFO, "Ephemeris engine {0} loaded from the classpath", engine.getClass().getName());
				return engine;
			}

		LOGGER.log(System.Logger.Level.WARNING, "No Ephemeris engine is available: the calendars that need the position of the Sun or of the Moon are not supported");
		return new FallbackEphemerisEngine(loadFailure);
	}

}

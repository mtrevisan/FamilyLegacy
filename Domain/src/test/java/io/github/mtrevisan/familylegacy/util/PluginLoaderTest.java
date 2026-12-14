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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;


/** Which jars a family of plugins gets, from where, and where the fonts are looked for. */
class PluginLoaderTest{

	private static final String PLUGINS_DIR_PROPERTY = "calendars.plugins.dir";

	private String savedPluginsDir;
	private String savedFontsDir;


	@BeforeEach
	void saveProperties(){
		savedPluginsDir = System.getProperty(PLUGINS_DIR_PROPERTY);
		savedFontsDir = System.getProperty(PluginLoader.FONTS_DIR_PROPERTY);
	}

	@AfterEach
	void restoreProperties(){
		restore(PLUGINS_DIR_PROPERTY, savedPluginsDir);
		restore(PluginLoader.FONTS_DIR_PROPERTY, savedFontsDir);
	}

	private static void restore(final String key, final String value){
		if(value == null)
			System.clearProperty(key);
		else
			System.setProperty(key, value);
	}

	private static void jar(final Path file) throws IOException{
		try(final OutputStream out = Files.newOutputStream(file);
				final JarOutputStream jar = new JarOutputStream(out)){
			jar.putNextEntry(new ZipEntry("META-INF/placeholder.txt"));
			jar.closeEntry();
		}
	}

	private static List<String> jarNames(final ClassLoader loader){
		return Arrays.stream(((URLClassLoader)loader).getURLs())
			.map(URL::getPath)
			.map(path -> path.substring(path.lastIndexOf('/') + 1))
			.toList();
	}


	@Test
	void onlyTheJarsOfTheFamilyAreLoadedInOrder(@TempDir final Path plugins) throws IOException{
		jar(plugins.resolve("report-pdf.jar"));
		jar(plugins.resolve("report-docx.jar"));
		jar(plugins.resolve("importer-gedcom.jar"));
		jar(plugins.resolve("report-notes.txt"));
		System.setProperty(PLUGINS_DIR_PROPERTY, plugins.toString());

		final ClassLoader loader = PluginLoader.classLoader("report-", "reports", PluginLoaderTest.class.getClassLoader());

		Assertions.assertNotNull(loader);
		Assertions.assertEquals("reports", loader.getName());
		Assertions.assertEquals(List.of("report-docx.jar", "report-pdf.jar"), jarNames(loader));
		Assertions.assertSame(PluginLoaderTest.class.getClassLoader(), loader.getParent());
	}

	@Test
	void theLoadersAreClosedAtTheEndAfterTheShutdownTasks(@TempDir final Path plugins) throws IOException{
		jar(plugins.resolve("report-pdf.jar"));
		System.setProperty(PLUGINS_DIR_PROPERTY, plugins.toString());
		final java.net.URLClassLoader loader = (java.net.URLClassLoader)PluginLoader.classLoader("report-", "reports",
			PluginLoaderTest.class.getClassLoader());
		final boolean[] stillOpenWhenTheTaskRan = {false};
		final int[] ran = {0};
		PluginLoader.onShutdown(() -> {
			ran[0] ++;
			stillOpenWhenTheTaskRan[0] = (loader.findResource("META-INF/placeholder.txt") != null);
		});

		PluginLoader.closeAll();
		PluginLoader.closeAll();

		Assertions.assertEquals(1, ran[0]);
		Assertions.assertTrue(stillOpenWhenTheTaskRan[0]);
		Assertions.assertNull(loader.findResource("META-INF/placeholder.txt"), "the jar is closed");
	}

	@Test
	void aFamilyWithoutJarsHasNoClassLoader(@TempDir final Path plugins) throws IOException{
		jar(plugins.resolve("importer-gedcom.jar"));
		System.setProperty(PLUGINS_DIR_PROPERTY, plugins.toString());

		Assertions.assertNull(PluginLoader.classLoader("report-", "reports", PluginLoaderTest.class.getClassLoader()));
	}

	@Test
	void thePluginsDirectoryIsTheOneOfTheProperty(@TempDir final Path plugins){
		System.setProperty(PLUGINS_DIR_PROPERTY, plugins.toString());

		Assertions.assertEquals(plugins, PluginLoader.pluginsDirectory());
	}

	@Test
	void aPropertyThatIsNotADirectoryIsIgnored(@TempDir final Path directory) throws IOException{
		final Path file = directory.resolve("not-a-directory");
		Files.writeString(file, "x");
		System.setProperty(PLUGINS_DIR_PROPERTY, file.toString());

		final Path resolved = PluginLoader.pluginsDirectory();

		Assertions.assertNotEquals(file, resolved);
	}

	@Test
	void theFontsDirectoryOfTheSystemPropertyWins(@TempDir final Path plugins, @TempDir final Path fonts){
		System.setProperty(PLUGINS_DIR_PROPERTY, plugins.toString());
		System.setProperty(PluginLoader.FONTS_DIR_PROPERTY, fonts.toString());

		Assertions.assertEquals(fonts, PluginLoader.fontsDirectory());
	}

	@Test
	void aBlankFontsPropertyFallsBackBesideThePlugins(@TempDir final Path root) throws IOException{
		final Path plugins = Files.createDirectory(root.resolve("plugins"));
		System.setProperty(PLUGINS_DIR_PROPERTY, plugins.toString());
		System.setProperty(PluginLoader.FONTS_DIR_PROPERTY, "  ");

		Assertions.assertEquals(root.toAbsolutePath().resolve("fonts"), PluginLoader.fontsDirectory());
	}

	@Test
	void theFontsDirectoryIsBesideThePluginsWhenNotSet(@TempDir final Path root) throws IOException{
		final Path plugins = Files.createDirectory(root.resolve("plugins"));
		System.clearProperty(PluginLoader.FONTS_DIR_PROPERTY);
		System.setProperty(PLUGINS_DIR_PROPERTY, plugins.toString());

		final Path fonts = PluginLoader.fontsDirectory();

		Assertions.assertEquals(root.toAbsolutePath().resolve("fonts"), fonts);
		//the fonts are optional: the directory is not created
		Assertions.assertFalse(Files.exists(fonts));
	}

}

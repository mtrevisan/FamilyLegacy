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
package io.github.mtrevisan.familylegacy.importer;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.function.Supplier;
import java.util.stream.Stream;


/**
 * The importers found as plugins: the order of the menu (the known formats first), the first provider of an identifier wins, and a
 * provider that cannot be created is skipped. The providers are faked: a class of a named module is never a provider of a class path.
 */
class FileImportersTest{

	private static ServiceLoader.Provider<FileImporter> provider(final Supplier<FileImporter> supplier){
		return new ServiceLoader.Provider<>(){
			@Override
			public Class<? extends FileImporter> type(){
				return StubImporter.class;
			}

			@Override
			public FileImporter get(){
				return supplier.get();
			}
		};
	}

	private static Map<String, FileImporter> collect(final List<ServiceLoader.Provider<FileImporter>> providers){
		final Map<String, FileImporter> importers = new LinkedHashMap<>();
		FileImporters.collect(providers.stream(), importers);
		return importers;
	}

	private static List<String> ids(final Iterable<FileImporter> importers){
		final List<String> ids = new ArrayList<>();
		for(final FileImporter importer : importers)
			ids.add(importer.id());
		return ids;
	}


	@Test
	void theKnownFormatsComeFirstThenTheOthersByIdentifier(){
		final List<FileImporter> sorted = FileImporters.inMenuOrder(List.of(new StubImporter("zzz"), new StubImporter("gramps"),
			new StubImporter("abc"), new StubImporter("gedcom")));

		Assertions.assertEquals(List.of("gedcom", "gramps", "abc", "zzz"), ids(sorted));
	}

	@Test
	void theOrderDoesNotDependOnTheOrderOfDiscovery(){
		final List<FileImporter> sorted = FileImporters.inMenuOrder(List.of(new StubImporter("gramps"), new StubImporter("gedcom")));

		Assertions.assertEquals(List.of("gedcom", "gramps"), ids(sorted));
	}

	@Test
	void everyProviderThatWorksIsCollected(){
		final Map<String, FileImporter> importers = collect(List.of(provider(() -> new StubImporter("a")),
			provider(() -> new StubImporter("b"))));

		Assertions.assertEquals(List.of("a", "b"), List.copyOf(importers.keySet()));
	}

	@Test
	void theFirstProviderOfAnIdentifierWins(){
		final StubImporter first = new StubImporter("gedcom");
		final StubImporter second = new StubImporter("gedcom");

		final Map<String, FileImporter> importers = collect(List.of(provider(() -> first), provider(() -> second)));

		Assertions.assertEquals(1, importers.size());
		Assertions.assertSame(first, importers.get("gedcom"));
	}

	@Test
	void aProviderThatThrowsIsSkipped(){
		final Map<String, FileImporter> importers = collect(List.of(
			provider(() -> new StubImporter("a")),
			provider(() -> {
				throw new IllegalStateException("a library of the plugin is missing");
			}),
			provider(() -> new StubImporter("c"))));

		Assertions.assertEquals(List.of("a", "c"), List.copyOf(importers.keySet()));
	}

	@Test
	void aProviderThatCannotBeInstantiatedIsSkipped(){
		//what ServiceLoader gives when the constructor of the provider throws, or the class is not of this version of the API
		final Map<String, FileImporter> importers = collect(List.of(
			provider(() -> {
				throw new ServiceConfigurationError("Provider could not be instantiated");
			}),
			provider(() -> {
				throw new NoClassDefFoundError("org/missing/Library");
			}),
			provider(() -> new StubImporter("ok"))));

		Assertions.assertEquals(List.of("ok"), List.copyOf(importers.keySet()));
	}

	@Test
	void noProviderGivesNoImporter(){
		Assertions.assertTrue(collect(List.of()).isEmpty());
		final Map<String, FileImporter> importers = new LinkedHashMap<>();
		FileImporters.collect(Stream.empty(), importers);
		Assertions.assertTrue(importers.isEmpty());
	}

	@Test
	void theAvailableImportersAreSortedAndWithoutDuplicates(){
		final List<String> ids = ids(FileImporters.available());

		Assertions.assertEquals(ids.stream().distinct().toList(), ids);
		Assertions.assertEquals(ids, ids(FileImporters.inMenuOrder(FileImporters.available())));
	}

	@Test
	void theKnownFormatsAreGedcomThenGramps(){
		Assertions.assertEquals(List.of("gedcom", "gramps"), FileImporters.KNOWN_IDS);
	}

	@Test
	void theNameOfThePluginJarFollowsTheIdentifier(){
		Assertions.assertEquals("importer-gedcom.jar", FileImporters.pluginFileName("gedcom"));
		Assertions.assertEquals("importer-xyz.jar", FileImporters.pluginFileName("xyz"));
	}


	private record StubImporter(String id) implements FileImporter{

		@Override
		public String menuLabel(){
			return id;
		}

		@Override
		public String dialogTitle(){
			return id;
		}

		@Override
		public String fileDescription(){
			return id;
		}

		@Override
		public List<String> fileExtensions(){
			return List.of(id);
		}

		@Override
		public String invalidFileMessage(){
			return id;
		}

		@Override
		public FLEFModel read(final Path file, final ProgressListener progress){
			return new FLEFModel();
		}

	}

}

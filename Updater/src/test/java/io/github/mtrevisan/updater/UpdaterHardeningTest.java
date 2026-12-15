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
package io.github.mtrevisan.updater;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;


/** The hardening of the updater: duplicate entries, the cap on a file of unknown size, the stall guard, the registry of the components. */
class UpdaterHardeningTest{

	private static final String CATALOG = "https://example.org/catalog.json";
	private static final String JAR_URL = "https://github.com/mtrevisan/FamilyLegacy/releases/download/components/report-x.jar";


	private static byte[] zip(final String... namesAndContents) throws IOException{
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try(final ZipOutputStream zos = new ZipOutputStream(bytes)){
			for(int i = 0; i < namesAndContents.length; i += 2){
				zos.putNextEntry(new ZipEntry(namesAndContents[i]));
				zos.write(namesAndContents[i + 1].getBytes(StandardCharsets.UTF_8));
				zos.closeEntry();
			}
		}
		return bytes.toByteArray();
	}

	private static byte[] text(final String text){
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static String sha256(final byte[] bytes) throws Exception{
		return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
	}

	private static ComponentManager managerOf(final byte[] jar, final Path plugins) throws Exception{
		final Map<String, byte[]> content = Map.of(
			CATALOG, text("{\"components\":[{\"id\":\"x\",\"name\":\"X\",\"target\":\"plugins\",\"url\":\"" + JAR_URL + "\",\"sha256\":\""
				+ sha256(jar) + "\"}]}"),
			JAR_URL, jar);
		final Transport transport = uri -> {
			final byte[] bytes = content.get(uri.toString());
			if(bytes == null)
				throw new Transport.HttpStatusException(404, uri);
			return new ByteArrayInputStream(bytes);
		};
		return new ComponentManager(new GitHubReleases("mtrevisan/FamilyLegacy", transport, name -> -1), transport,
			Map.of("fonts", plugins.resolveSibling("fonts"), "plugins", plugins), URI.create(CATALOG));
	}


	@Test
	void aZipWithTheSameNameTwiceIsRefusedWhole(@TempDir final Path directory) throws Exception{
		final byte[] bytes = zip("a.ttf", "first", "b.ttf", "second");
		//(the writer refuses duplicates: the second name is rewritten, in the local header and in the central directory)
		final byte[] second = text("b.ttf");
		final byte[] same = text("a.ttf");
		for(int i = 0; i <= bytes.length - second.length; i ++){
			boolean match = true;
			for(int j = 0; match && j < second.length; j ++)
				match = (bytes[i + j] == second[j]);
			if(match)
				System.arraycopy(same, 0, bytes, i, same.length);
		}
		final Path zip = directory.resolve("fonts.zip");
		Files.write(zip, bytes);
		final Path fonts = directory.resolve("fonts");

		final IOException e = Assertions.assertThrows(IOException.class,
			() -> ComponentManager.unpack(zip, fonts, Set.of("ttf"), "fonts.zip"));

		Assertions.assertTrue(e.getMessage().contains("Duplicate"), e.getMessage());
		Assertions.assertFalse(Files.exists(fonts.resolve("a.ttf")));
	}

	@Test
	void unpackingReplacesTheFilesAndTellsTheirNames(@TempDir final Path directory) throws Exception{
		final Path fonts = directory.resolve("fonts");
		Files.createDirectories(fonts);
		Files.writeString(fonts.resolve("a.ttf"), "old");
		final Path zip = directory.resolve("fonts.zip");
		Files.write(zip, zip("a.ttf", "new", "b.ttf", "other"));

		final List<String> names = ComponentManager.unpack(zip, fonts, Set.of("ttf"), "fonts.zip");

		Assertions.assertEquals(List.of("a.ttf", "b.ttf"), names);
		Assertions.assertEquals("new", Files.readString(fonts.resolve("a.ttf")));
		try(final Stream<Path> list = Files.list(fonts)){
			Assertions.assertEquals(2, list.count(), "no staging leftovers");
		}
	}

	@Test
	void aFileOfUnknownSizeBeyondTheCapIsRefused(@TempDir final Path directory) throws Exception{
		final byte[] content = new byte[10_000];
		final ReleaseAsset asset = new ReleaseAsset("big.jar", URI.create(JAR_URL), -1, sha256(content));
		final Transport transport = uri -> new ByteArrayInputStream(content);

		Assertions.assertThrows(IOException.class, () -> new InstallerDownloader(transport, 4_096).download(asset, directory, null, null));
		Assertions.assertFalse(Files.exists(directory.resolve("big.jar")));

		final Path file = new InstallerDownloader(transport, 10_000).download(asset, directory, null, null);
		Assertions.assertEquals(10_000, Files.size(file));
	}

	@Test
	void theStallGuardDoesNotKeepTheGuardsOfTheReadsThatEnded() throws Exception{
		try(final InputStream in = new StallGuardInputStream(new ByteArrayInputStream(new byte[2_000]), Duration.ofMinutes(5))){
			while(in.read() >= 0){
				//(each read arms a guard and cancels it)
			}
		}

		Assertions.assertEquals(0, StallGuardInputStream.pendingGuards());
	}

	@Test
	void aStalledReadFailsInsteadOfBlocking() throws Exception{
		final CountDownLatch closed = new CountDownLatch(1);
		final InputStream stalled = new InputStream(){
			@Override
			public int read() throws IOException{
				try{
					closed.await();
				}
				catch(final InterruptedException e){
					Thread.currentThread().interrupt();
				}
				throw new IOException("closed");
			}

			@Override
			public void close(){
				closed.countDown();
			}
		};

		try(final InputStream in = new StallGuardInputStream(stalled, Duration.ofMillis(100))){
			Assertions.assertThrows(InterruptedIOException.class, in::read);
		}
	}

	@Test
	void anInstalledComponentRemembersItsFilesAndAnOldRegistryStillLoads(@TempDir final Path directory) throws Exception{
		final byte[] jar = text("a jar");
		final Path plugins = directory.resolve("app/plugins");
		final ComponentManager manager = managerOf(jar, plugins);

		manager.install(manager.list("1.0.0").getFirst(), null, null);
		final Path registry = directory.resolve("app").resolve(ComponentManager.REGISTRY);
		final String written = Files.readString(registry);
		Assertions.assertTrue(written.contains(sha256(jar) + ";report-x.jar"), written);
		Assertions.assertEquals(ComponentManager.State.INSTALLED, manager.list("1.0.0").getFirst().state());

		//(the format of the older versions: the SHA-256 alone)
		Files.writeString(registry, "plugins.x=" + sha256(jar) + "\n");
		Assertions.assertEquals(ComponentManager.State.INSTALLED, manager.list("1.0.0").getFirst().state());
		Files.writeString(registry, "plugins.x=" + "0".repeat(64) + "\n");
		Assertions.assertEquals(ComponentManager.State.OUTDATED, manager.list("1.0.0").getFirst().state());

		//(a recorded file that is gone)
		Files.writeString(registry, "plugins.x=" + sha256(jar) + ";report-x.jar\n");
		Files.delete(plugins.resolve("report-x.jar"));
		Assertions.assertEquals(ComponentManager.State.AVAILABLE, manager.list("1.0.0").getFirst().state());
	}

	@Test
	void aFileThatIsThereButNotInTheRegistryIsAdoptedByItsHash(@TempDir final Path directory) throws Exception{
		final byte[] jar = text("a jar");
		final Path plugins = directory.resolve("app/plugins");
		Files.createDirectories(plugins);
		Files.write(plugins.resolve("report-x.jar"), jar);
		final ComponentManager manager = managerOf(jar, plugins);

		final List<ComponentManager.Entry> entries = manager.list("1.0.0");
		Assertions.assertEquals(ComponentManager.State.INSTALLED, entries.getFirst().state());
		Assertions.assertFalse(Files.exists(directory.resolve("app").resolve(ComponentManager.REGISTRY)), "listing only reads");
		manager.adopt(entries);
		Assertions.assertTrue(Files.readString(directory.resolve("app").resolve(ComponentManager.REGISTRY)).contains(sha256(jar)));

		Files.writeString(plugins.resolve("report-x.jar"), "an older jar");
		Files.delete(directory.resolve("app").resolve(ComponentManager.REGISTRY));
		Assertions.assertEquals(ComponentManager.State.OUTDATED, manager.list("1.0.0").getFirst().state());
	}

	@Test
	void aNameWithTheSeparatorSurvivesTheRegistryAndOldValuesStillRead() throws Exception{
		final String sha256 = "a".repeat(64);
		final List<String> names = List.of("plain.ttf", "a;b.ttf", ";lead.ttf", "trail;.ttf", "x;;y.ttf");

		final String value = ComponentManager.entryValue(sha256, names);

		Assertions.assertEquals(names, ComponentManager.filesOf(value));
		//(the separator inside a name is escaped: the fields are not split)
		Assertions.assertTrue(value.contains("a\\;b.ttf"), value);
		//(the format of the older versions)
		Assertions.assertEquals(List.of("a.ttf", "b.ttf"), ComponentManager.filesOf(sha256 + ";a.ttf;b.ttf"));
		Assertions.assertEquals(List.of(), ComponentManager.filesOf(sha256));
	}

	@Test
	void aFileWithTheSeparatorInItsNameIsInstalledAndRemembered(@TempDir final Path directory) throws Exception{
		final Path fonts = directory.resolve("fonts");
		final Path zip = directory.resolve("fonts.zip");
		Files.write(zip, zip("a;b.ttf", "x"));

		final List<String> names = ComponentManager.unpack(zip, fonts, Set.of("ttf"), "fonts.zip");

		Assertions.assertEquals(List.of("a;b.ttf"), names);
		Assertions.assertEquals(names, ComponentManager.filesOf(ComponentManager.entryValue("b".repeat(64), names)));
	}

}

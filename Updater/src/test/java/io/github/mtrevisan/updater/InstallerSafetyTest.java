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
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;


/** The checks around the installer: hash re-check before the launch, signature check, and the checksum that is fetched only when needed. */
class InstallerSafetyTest{

	private static final String RELEASE_API = "https://api.github.com/repos/mtrevisan/FamilyLegacy/releases/latest";
	private static final String INSTALLER_URL = "https://github.com/mtrevisan/FamilyLegacy/releases/download/v1.2.0/FamilyLegacy-1.2.0.exe";
	private static final String CHECKSUM_URL = INSTALLER_URL + ".sha256";


	@Test
	void theInstallerStartsWhenItIsTheVerifiedOne(@TempDir final Path directory) throws Exception{
		final Path installer = directory.resolve("a.exe");
		Files.writeString(installer, "installer");
		final String verified = InstallerLauncher.sha256Of(installer);
		final List<Path> started = new ArrayList<>();

		InstallerLauncher.launch(installer, verified.toUpperCase(java.util.Locale.ROOT), started::add);

		Assertions.assertEquals(List.of(installer), started);
	}

	@Test
	void anInstallerThatChangedAfterTheVerificationIsRefused(@TempDir final Path directory) throws Exception{
		final Path installer = directory.resolve("a.exe");
		Files.writeString(installer, "installer");
		final String verified = InstallerLauncher.sha256Of(installer);
		//(the user took time to answer the dialog: someone replaced the file)
		Files.writeString(installer, "something else");
		final List<Path> started = new ArrayList<>();

		Assertions.assertThrows(InstallerLauncher.InstallerChangedException.class,
			() -> InstallerLauncher.launch(installer, verified, started::add));
		Assertions.assertTrue(started.isEmpty());
		Assertions.assertThrows(InstallerLauncher.InstallerChangedException.class,
			() -> InstallerLauncher.launch(installer, null, started::add));
	}

	@Test
	void theSignatureCheckIsInjectedAndItsFailureIsOnlyUnverifiable(@TempDir final Path directory){
		final Path installer = directory.resolve("a.exe");

		Assertions.assertEquals(SignatureCheck.Kind.VALID,
			InstallerLauncher.checkSignature(installer, file -> new SignatureCheck.Verdict(SignatureCheck.Kind.VALID, "Valid")).kind());
		final SignatureCheck.Verdict failed = InstallerLauncher.checkSignature(installer, file -> {
			throw new IOException("no PowerShell");
		});
		Assertions.assertEquals(SignatureCheck.Kind.UNVERIFIABLE, failed.kind());
		Assertions.assertEquals("no PowerShell", failed.detail());
	}

	@Test
	void thePowerShellStatusesAreMapped(){
		Assertions.assertEquals(SignatureCheck.Kind.VALID, SignatureCheck.fromStatus("Valid").kind());
		Assertions.assertEquals(SignatureCheck.Kind.NOT_SIGNED, SignatureCheck.fromStatus("NotSigned").kind());
		for(final String bad : List.of("HashMismatch", "NotTrusted", "UnknownError", "Incompatible", "NotSupportedFileFormat", "Anything"))
			Assertions.assertEquals(SignatureCheck.Kind.REJECTED, SignatureCheck.fromStatus(bad).kind(), bad);
		Assertions.assertEquals(SignatureCheck.Kind.UNVERIFIABLE, SignatureCheck.fromStatus("").kind());
	}

	@Test
	void theChecksumFileIsFetchedOnlyWhenTheInstallStartsAndOnce() throws Exception{
		final byte[] installer = "an installer".getBytes(StandardCharsets.UTF_8);
		final String sha256 = InstallerLauncher.sha256Of(write(installer));
		final String json = "{\"tag_name\":\"v1.2.0\",\"draft\":false,\"assets\":["
			+ "{\"name\":\"FamilyLegacy-1.2.0.exe\",\"browser_download_url\":\"" + INSTALLER_URL + "\",\"size\":" + installer.length + "},"
			+ "{\"name\":\"FamilyLegacy-1.2.0.exe.sha256\",\"browser_download_url\":\"" + CHECKSUM_URL + "\",\"size\":100}]}";
		final AtomicInteger checksumRequests = new AtomicInteger();
		final Map<String, byte[]> content = Map.of(RELEASE_API, json.getBytes(StandardCharsets.UTF_8),
			CHECKSUM_URL, (sha256 + "  FamilyLegacy-1.2.0.exe\n").getBytes(StandardCharsets.UTF_8));
		final Transport transport = uri -> {
			if(CHECKSUM_URL.equals(uri.toString()))
				checksumRequests.incrementAndGet();
			final byte[] bytes = content.get(uri.toString());
			if(bytes == null)
				throw new Transport.HttpStatusException(404, uri);
			return new ByteArrayInputStream(bytes);
		};
		final GitHubReleases releases = new GitHubReleases("mtrevisan/FamilyLegacy", transport, name -> InstallerLauncher.installerRank(name, true));

		final ReleaseInfo release = releases.latest().orElseThrow();
		final UpdateCheck check = new UpdateChecker(releases).check("1.0.0");

		Assertions.assertTrue(release.isInstallable(), "known to be published without reading it");
		Assertions.assertEquals(UpdateCheck.Status.UPDATE_AVAILABLE, check.status());
		Assertions.assertEquals(0, checksumRequests.get(), "a check does not fetch the checksum");
		Assertions.assertEquals(sha256, release.sha256());
		Assertions.assertEquals(sha256, release.sha256());
		Assertions.assertEquals(1, checksumRequests.get(), "fetched once, then remembered");
	}

	@Test
	void aReleaseWithoutAChecksumIsNotInstallable() throws Exception{
		final String json = "{\"tag_name\":\"v1.2.0\",\"draft\":false,\"assets\":["
			+ "{\"name\":\"FamilyLegacy-1.2.0.exe\",\"browser_download_url\":\"" + INSTALLER_URL + "\",\"size\":5}]}";
		final Transport transport = uri -> new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
		final ReleaseInfo release = new GitHubReleases("mtrevisan/FamilyLegacy", transport, name -> InstallerLauncher.installerRank(name, true))
			.latest().orElseThrow();

		Assertions.assertFalse(release.isInstallable());
		Assertions.assertNull(release.sha256());
	}

	@Test
	void aChecksumThatCannotBeReadIsTriedAgain(){
		final AtomicInteger calls = new AtomicInteger();
		final Checksum checksum = Checksum.lazy(() -> (calls.incrementAndGet() == 1? null: "a".repeat(64)));

		Assertions.assertTrue(checksum.isPublished());
		Assertions.assertNull(checksum.sha256());
		Assertions.assertEquals("a".repeat(64), checksum.sha256());
		Assertions.assertEquals("a".repeat(64), checksum.sha256());
		Assertions.assertEquals(2, calls.get());
	}

	@Test
	void listingDoesNotHashTheSameInstalledFileTwiceNorWriteTheRegistry(@TempDir final Path directory) throws Exception{
		final Path plugins = directory.resolve("app/plugins");
		Files.createDirectories(plugins);
		Files.writeString(plugins.resolve("report-x.jar"), "a jar");
		final String catalogUrl = "https://example.org/catalog.json";
		final String catalog = "{\"components\":[{\"id\":\"x\",\"name\":\"X\",\"target\":\"plugins\",\"url\":\"https://github.com/mtrevisan/"
			+ "FamilyLegacy/releases/download/components/report-x.jar\",\"sha256\":\"" + "0".repeat(64) + "\"}]}";
		final Transport transport = uri -> {
			if(!catalogUrl.equals(uri.toString()))
				throw new Transport.HttpStatusException(404, uri);
			return new ByteArrayInputStream(catalog.getBytes(StandardCharsets.UTF_8));
		};
		final ComponentManager manager = new ComponentManager(new GitHubReleases("mtrevisan/FamilyLegacy", transport, name -> -1), transport,
			Map.of("plugins", plugins), URI.create(catalogUrl));

		final List<ComponentManager.Entry> first = manager.list("1.0.0");
		Assertions.assertEquals(ComponentManager.State.OUTDATED, first.getFirst().state());
		Assertions.assertEquals(ComponentManager.State.OUTDATED, manager.list("1.0.0").getFirst().state());
		Assertions.assertFalse(Files.exists(directory.resolve("app").resolve(ComponentManager.REGISTRY)), "a listing only reads");

		//(the registry cannot be written: a non-empty folder is where its file should be; the failure is logged, nothing throws)
		Files.createDirectories(directory.resolve("app").resolve(ComponentManager.REGISTRY));
		Files.writeString(directory.resolve("app").resolve(ComponentManager.REGISTRY).resolve("keep"), "x");
		manager.adopt(first);
		manager.adopt(first);
		Assertions.assertEquals(ComponentManager.State.OUTDATED, manager.list("1.0.0").getFirst().state());
	}

	private static Path write(final byte[] bytes) throws IOException{
		final Path file = Files.createTempFile("installer-safety", ".bin");
		file.toFile().deleteOnExit();
		return Files.write(file, bytes);
	}

}

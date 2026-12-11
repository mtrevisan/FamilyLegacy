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
package io.github.mtrevisan.reports;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;


class ReportImagesTest{

	private static final Set<String> EXTENSIONS = Set.of("png", "svg");


	@Test
	void sameFileIsRegisteredOnce(@TempDir final Path folder) throws IOException{
		final Path a = write(folder, "a.png", "AAA");
		final ReportImages images = new ReportImages("images", EXTENSIONS, false);
		final List<String> copied = new ArrayList<>();

		final ReportImages.Image first = images.register(a, image -> copied.add(image.href()));
		final ReportImages.Image second = images.register(folder.resolve("./a.png"), image -> copied.add(image.href()));

		Assertions.assertEquals("images/image-1.png", first.href());
		Assertions.assertSame(first, second);
		Assertions.assertEquals(List.of("images/image-1.png"), copied);
	}

	@Test
	void sameBytesInTwoFilesAreOneImageOnlyWhenDedupedByContent(@TempDir final Path folder) throws IOException{
		final Path a = write(folder, "a.png", "AAA");
		final Path b = write(folder, "b.png", "AAA");

		final ReportImages byContent = new ReportImages("img", EXTENSIONS, true);
		Assertions.assertSame(byContent.register(a, null), byContent.register(b, null));
		Assertions.assertEquals(1, byContent.all().size());
		Assertions.assertEquals(1, byContent.digests().size());

		final ReportImages byPath = new ReportImages("img", EXTENSIONS, false);
		Assertions.assertEquals("img/image-1.png", byPath.register(a, null).href());
		Assertions.assertEquals("img/image-2.png", byPath.register(b, null).href());
		Assertions.assertTrue(byPath.digests().isEmpty());
	}

	@Test
	void extensionWhitelistUnsafeSvgMissingAndNullAreRejected(@TempDir final Path folder) throws IOException{
		final ReportImages images = new ReportImages("images", EXTENSIONS, true);

		Assertions.assertNull(images.register(null, null));
		Assertions.assertNull(images.register(write(folder, "a.bmp", "x"), null));
		Assertions.assertNull(images.register(write(folder, "noextension", "x"), null));
		Assertions.assertNull(images.register(folder.resolve("missing.png"), null));
		Assertions.assertNull(images.register(write(folder, "bad.svg", "<svg><script>alert(1)</script></svg>"), null));
		Assertions.assertNotNull(images.register(write(folder, "ok.SVG", "<svg viewBox=\"0 0 1 1\"/>"), null));
		Assertions.assertEquals("images/image-1.svg", images.all().iterator().next().href());
	}

	@Test
	void failedCopyIsNotRegistered(@TempDir final Path folder) throws IOException{
		final Path a = write(folder, "a.png", "AAA");
		final ReportImages images = new ReportImages("images", EXTENSIONS, false);

		Assertions.assertNull(images.register(a, image -> {
			throw new IOException("disk full");
		}));
		Assertions.assertTrue(images.all().isEmpty());
		Assertions.assertEquals("images/image-1.png", images.register(a, null).href());
	}

	@Test
	void sha256IsHexadecimalOfTheContent(@TempDir final Path folder) throws IOException{
		Assertions.assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
			ReportImages.sha256(write(folder, "abc.png", "abc")));
	}


	private static Path write(final Path folder, final String name, final String content) throws IOException{
		return Files.write(folder.resolve(name), content.getBytes(StandardCharsets.UTF_8));
	}

}

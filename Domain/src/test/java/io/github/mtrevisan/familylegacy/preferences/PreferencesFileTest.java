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
package io.github.mtrevisan.familylegacy.preferences;

import io.github.mtrevisan.familylegacy.util.AtomicFileWriter;
import io.github.mtrevisan.familylegacy.util.LocaleHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;


class PreferencesFileTest{

	@Test
	void aMalformedEscapeReadsAsNoPreferences(@TempDir final Path directory) throws IOException{
		final Path file = directory.resolve("preferences.properties");
		Files.writeString(file, "a=1\nb=\\u12G4\n", StandardCharsets.ISO_8859_1);
		final Properties properties = new Properties();

		AppPreferences.load(file, properties);

		Assertions.assertTrue(properties.isEmpty());
	}

	@Test
	void aMissingFileReadsAsNoPreferences(@TempDir final Path directory){
		final Properties properties = new Properties();

		AppPreferences.load(directory.resolve("missing.properties"), properties);

		Assertions.assertTrue(properties.isEmpty());
	}

	@Test
	void theSamePropertiesAreAlwaysTheSameBytesWithTheKeysInOrder(){
		final Properties first = new Properties();
		final Properties second = new Properties();
		for(final String key : List.of("zeta", "alpha", "mid", "beta", "omega", "kappa"))
			first.setProperty(key, key + "1");
		for(final String key : List.of("kappa", "omega", "beta", "mid", "alpha", "zeta"))
			second.setProperty(key, key + "1");

		final String bytes = new String(ProjectMeta.stableBytes(first, "test"), StandardCharsets.ISO_8859_1);

		Assertions.assertEquals(bytes, new String(ProjectMeta.stableBytes(second, "test"), StandardCharsets.ISO_8859_1));
		Assertions.assertTrue(bytes.indexOf("alpha") < bytes.indexOf("beta") && bytes.indexOf("beta") < bytes.indexOf("zeta"));
		//the comment is kept, the time is not
		Assertions.assertEquals(1, bytes.chars().filter(c -> c == '#').count());
	}

	@Test
	void aWriteThatChangesNothingDoesNotTouchTheFile(@TempDir final Path directory) throws IOException{
		final Path file = directory.resolve("meta.properties");
		Assertions.assertTrue(AtomicFileWriter.writeIfChanged(file, "a=1", StandardCharsets.ISO_8859_1));
		final var before = Files.getLastModifiedTime(file);

		Assertions.assertFalse(AtomicFileWriter.writeIfChanged(file, "a=1", StandardCharsets.ISO_8859_1));
		Assertions.assertEquals(before, Files.getLastModifiedTime(file));
		Assertions.assertTrue(AtomicFileWriter.writeIfChanged(file, "a=2", StandardCharsets.ISO_8859_1));
		Assertions.assertEquals("a=2", Files.readString(file, StandardCharsets.ISO_8859_1));
	}

	@Test
	void theLanguageTagsAreImmutable(){
		Assertions.assertThrows(UnsupportedOperationException.class, () -> LocaleHelper.getAvailableLanguageTags().add("x"));
	}

}

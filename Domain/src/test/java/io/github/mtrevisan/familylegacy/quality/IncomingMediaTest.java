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
package io.github.mtrevisan.familylegacy.quality;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;


/** The media of another file are seen from the folder of the open one: the relative paths keep leading to the same files. */
class IncomingMediaTest{

	private static FLEFModel withMedia(final String uri){
		return new FLEFParser().parse("""
			header {
				protocol {
					name Family LEgacy Format
					version 0.2.0
				}
				date 2026-01-01T00:00:00Z
			}
			media M1 {
				uri %s
				kind image
				audit.creation.date 2020-01-01T00:00:00Z
			}
			""".formatted(uri));
	}

	private static String uriOf(final FLEFModel model){
		final FLEFRecord media = model.getRecordById("M1");
		return MediaReader.extractUri(media);
	}


	@Test
	void aRelativePathLeadsToTheSameFileFromTheOtherFolder(@TempDir final Path folder) throws IOException{
		final Path cousin = Files.createDirectories(folder.resolve("cousin"));
		final Path mine = Files.createDirectories(folder.resolve("mine"));
		Files.createDirectories(cousin.resolve("photos"));
		Files.writeString(cousin.resolve("photos").resolve("a.jpg"), "x");
		final FLEFModel incoming = withMedia("photos/a.jpg");

		Assertions.assertEquals(1, IncomingMedia.rebase(incoming, cousin, mine));

		Assertions.assertEquals("../cousin/photos/a.jpg", uriOf(incoming));
		Assertions.assertTrue(Files.exists(mine.resolve(uriOf(incoming))));
	}

	@Test
	void theSameFolderAndTheFilesThatAreNotThereAreLeftAlone(@TempDir final Path folder) throws IOException{
		final Path cousin = Files.createDirectories(folder.resolve("cousin"));
		final Path mine = Files.createDirectories(folder.resolve("mine"));

		final FLEFModel missing = withMedia("photos/gone.jpg");
		Assertions.assertEquals(0, IncomingMedia.rebase(missing, cousin, mine));
		Assertions.assertEquals("photos/gone.jpg", uriOf(missing));

		Files.writeString(mine.resolve("a.jpg"), "x");
		final FLEFModel same = withMedia("a.jpg");
		Assertions.assertEquals(0, IncomingMedia.rebase(same, mine, mine));
		Assertions.assertEquals("a.jpg", uriOf(same));

		final FLEFModel web = withMedia("https://example.org/a.jpg");
		Assertions.assertEquals(0, IncomingMedia.rebase(web, cousin, mine));
	}

}

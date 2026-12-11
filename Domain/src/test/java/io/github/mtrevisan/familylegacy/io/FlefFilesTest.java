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
package io.github.mtrevisan.familylegacy.io;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;


/** A {@code .flefz} file is the {@code .flef} text as a GZIP: written by name, read by content, the same model both ways. */
class FlefFilesTest{

	private static final String TEXT = "header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion 0\n\t}\n}\n"
		+ "place P1 {\n\tname {\n\t\tvalue Verona\n\t}\n}\n";


	@Test
	void names(){
		Assertions.assertTrue(FlefFiles.isFlefName("a.flef"));
		Assertions.assertTrue(FlefFiles.isFlefName("a.FLEFZ"));
		Assertions.assertFalse(FlefFiles.isFlefName("a.zip"));
		Assertions.assertTrue(FlefFiles.isCompressedName("a.flefz"));
		Assertions.assertFalse(FlefFiles.isCompressedName("a.flef"));
	}

	@Test
	void flefzIsGzipAndFlefIsText(@TempDir final Path dir) throws IOException{
		final Path plain = dir.resolve("t.flef");
		final Path packed = dir.resolve("t.flefz");
		FlefFiles.write(plain, writer -> writer.write(TEXT));
		FlefFiles.write(packed, writer -> writer.write(TEXT));

		Assertions.assertEquals(TEXT, Files.readString(plain, StandardCharsets.UTF_8));
		final byte[] bytes = Files.readAllBytes(packed);
		Assertions.assertEquals((byte)0x1F, bytes[0]);
		Assertions.assertEquals((byte)0x8B, bytes[1]);

		final FLEFModel fromPlain = new FLEFParser().parse(plain);
		final FLEFModel fromPacked = new FLEFParser().parse(packed);
		Assertions.assertEquals(FLEFWriter.create().writeToString(fromPlain), FLEFWriter.create().writeToString(fromPacked));
	}

}

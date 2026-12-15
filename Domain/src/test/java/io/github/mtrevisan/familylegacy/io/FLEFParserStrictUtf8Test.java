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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;


/** A file that is not UTF-8 is refused, not opened with its characters replaced by U+FFFD (the next autosave would keep the damage). */
class FLEFParserStrictUtf8Test{

	private static byte[] latin1(){
		return ("header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion 0\n\t}\n}\n"
			+ "place P1 {\n\tname {\n\t\tvalue Città\n\t}\n}\n").getBytes(StandardCharsets.ISO_8859_1);
	}

	@Test
	void fileInLatin1IsRefused(@TempDir final Path directory) throws IOException{
		final Path file = directory.resolve("latin1.flef");
		Files.write(file, latin1());

		Assertions.assertThrows(IOException.class, () -> new FLEFParser().parse(file));
	}

	@Test
	void streamInLatin1IsRefused(){
		Assertions.assertThrows(IOException.class, () -> new FLEFParser().parse(new ByteArrayInputStream(latin1())));
	}

}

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
package io.github.mtrevisan.familylegacy.gedcom;

import io.github.mtrevisan.familylegacy.importer.gramps.GrampsPackageReader;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;


class GrampsPackageReaderTest{

	private static final String XML = "<?xml version=\"1.0\"?><database/>";


	/** A tar entry: the header of one block, the content padded to whole blocks. */
	private static void entry(final ByteArrayOutputStream out, final String name, final String prefix, final char type, final byte[] content,
			final boolean binarySize) throws IOException{
		final byte[] header = new byte[512];
		put(header, 0, name);
		if(binarySize){
			header[124] = (byte)0x80;
			long size = content.length;
			for(int i = 11; i > 0; i --){
				header[124 + i] = (byte)size;
				size >>= 8;
			}
		}
		else
			put(header, 124, String.format("%011o", content.length));
		header[156] = (byte)type;
		put(header, 257, "ustar");
		put(header, 345, prefix);
		out.write(header);
		out.write(content);
		out.write(new byte[(512 - content.length % 512) % 512]);
	}

	private static void put(final byte[] header, final int offset, final String text){
		final byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		System.arraycopy(bytes, 0, header, offset, bytes.length);
	}

	private static byte[] bytes(final String text){
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static byte[] pack(final ByteArrayOutputStream out) throws IOException{
		out.write(new byte[1024]);
		return out.toByteArray();
	}


	@Test
	void theXmlOfAPackageIsRead() throws IOException{
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		entry(out, "data.gramps", "", '0', bytes(XML), false);

		Assertions.assertEquals(XML, new String(GrampsPackageReader.readXml(new ByteArrayInputStream(pack(out))), StandardCharsets.UTF_8));
	}

	@Test
	void aGnuLongNameIsTheNameOfTheNextEntry(@TempDir final Path directory) throws IOException{
		final String longName = "photos/" + "a".repeat(120) + ".jpg";
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		entry(out, "././@LongLink", "", 'L', bytes(longName + "\0"), false);
		entry(out, "truncated-name", "", '0', bytes("image"), false);
		entry(out, "data.gramps", "", '0', bytes(XML), false);

		GrampsPackageReader.readXml(new ByteArrayInputStream(pack(out)), directory);

		Assertions.assertEquals("image", Files.readString(directory.resolve(longName)));
		Assertions.assertFalse(Files.exists(directory.resolve("truncated-name")));
	}

	@Test
	void aPaxPathIsTheNameOfTheNextEntry(@TempDir final Path directory) throws IOException{
		final String record = " path=media/picture one.jpg\n";
		final String pax = (record.length() + 2) + record;
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		entry(out, "PaxHeader/picture", "", 'x', bytes(pax), false);
		entry(out, "picture", "", '0', bytes("image"), false);
		entry(out, "data.gramps", "", '0', bytes(XML), false);

		GrampsPackageReader.readXml(new ByteArrayInputStream(pack(out)), directory);

		Assertions.assertEquals("image", Files.readString(directory.resolve("media/picture one.jpg")));
	}

	@Test
	void aNameKeepsItsSpaces(@TempDir final Path directory) throws IOException{
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		entry(out, " lead.jpg", "", '0', bytes("image"), false);
		entry(out, "data.gramps", "", '0', bytes(XML), false);

		GrampsPackageReader.readXml(new ByteArrayInputStream(pack(out)), directory);

		Assertions.assertTrue(Files.exists(directory.resolve(" lead.jpg")));
	}

	@Test
	void aSizeInBase256IsRead() throws IOException{
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		entry(out, "data.gramps", "", '0', bytes(XML), true);

		Assertions.assertEquals(XML, new String(GrampsPackageReader.readXml(new ByteArrayInputStream(pack(out))), StandardCharsets.UTF_8));
	}

	@Test
	void anEntryOutsideTheDirectoryIsSkipped(@TempDir final Path directory) throws IOException{
		final Path media = Files.createDirectory(directory.resolve("media"));
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		entry(out, "../outside.jpg", "", '0', bytes("image"), false);
		entry(out, "data.gramps", "", '0', bytes(XML), false);

		GrampsPackageReader.readXml(new ByteArrayInputStream(pack(out)), media);

		Assertions.assertFalse(Files.exists(directory.resolve("outside.jpg")));
	}

}

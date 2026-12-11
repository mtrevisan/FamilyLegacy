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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.zip.GZIPOutputStream;


/**
 * The size that a gzip file declares in its trailer is only a hint for the buffer (the cap is 256 MB, and it cannot be more than about
 * 1100 times the compressed size): a wrong one (damaged file, more than one member) must never ask for a huge array, and a damaged file is
 * refused with an {@link IOException}, never read as if it were right.
 */
class FLEFParserGzipTrailerTest{

	private static String records(final int from, final int to){
		final StringBuilder text = new StringBuilder();
		for(int i = from; i < to; i ++)
			text.append("place P").append(i).append(" {\n\tname {\n\t\tvalue Place").append(i).append("\n\t}\n}\n");
		return text.toString();
	}

	private static String text(final int places){
		return "header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion 0\n\t}\n}\n" + records(0, places);
	}

	private static byte[] gzip(final String text) throws IOException{
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		try(final GZIPOutputStream gzip = new GZIPOutputStream(out)){
			gzip.write(text.getBytes(StandardCharsets.UTF_8));
		}
		return out.toByteArray();
	}

	/** Overwrites the declared size (the last four bytes, little endian). */
	private static void declare(final byte[] gzip, final long size){
		for(int i = 0; i < 4; i ++)
			gzip[gzip.length - 4 + i] = (byte)(size >>> (8 * i));
	}

	private static FLEFModel parse(final Path directory, final byte[] data) throws IOException{
		final Path file = directory.resolve("family.flefz");
		Files.write(file, data);
		return new FLEFParser().parse(file);
	}

	private static void assertRefused(final Path directory, final long declared) throws IOException{
		final byte[] data = gzip(text(50));
		declare(data, declared);

		//refused at once, and without allocating the declared size
		Assertions.assertTimeoutPreemptively(Duration.ofSeconds(10),
			() -> Assertions.assertThrows(IOException.class, () -> parse(directory, data)));
	}


	@Test
	void aCorrectTrailerIsRead(@TempDir final Path directory) throws IOException{
		Assertions.assertEquals(50, parse(directory, gzip(text(50))).getRecordsByType("place").size());
	}

	@Test
	void aTrailerSmallerThanTheContentIsRefused(@TempDir final Path directory) throws IOException{
		assertRefused(directory, 10);
	}

	@Test
	void aTrailerLargerThanTheContentIsRefused(@TempDir final Path directory) throws IOException{
		assertRefused(directory, text(50).getBytes(StandardCharsets.UTF_8).length + 500L);
	}

	@Test
	void aTrailerOfZeroIsRefused(@TempDir final Path directory) throws IOException{
		assertRefused(directory, 0);
	}

	@Test
	void aTrailerOverTheCapDoesNotAskForAHugeArray(@TempDir final Path directory) throws IOException{
		//over 256 MB but positive as an int, then negative as an int (about 4 GB)
		assertRefused(directory, (256L << 20) + 1);
		assertRefused(directory, 0xFFFF_FFF0L);
		assertRefused(directory, Integer.MAX_VALUE);
	}

	@Test
	void aFileWithTwoMembersIsReadWhole(@TempDir final Path directory) throws IOException{
		//the trailer (the one of the last member) is smaller than the whole content: the buffer is not enough, and the rest is read too
		final ByteArrayOutputStream both = new ByteArrayOutputStream();
		both.write(gzip(text(30)));
		both.write(gzip(records(30, 60)));

		Assertions.assertEquals(60, parse(directory, both.toByteArray()).getRecordsByType("place").size());
	}

	@Test
	void aTruncatedFileIsRefused(@TempDir final Path directory) throws IOException{
		final byte[] data = gzip(text(500));
		final byte[] truncated = Arrays.copyOf(data, data.length / 2);

		Assertions.assertThrows(IOException.class, () -> parse(directory, truncated));
	}

	@Test
	void aPlainTextFileIsReadAsIs(@TempDir final Path directory) throws IOException{
		Assertions.assertEquals(7, parse(directory, text(7).getBytes(StandardCharsets.UTF_8)).getRecordsByType("place").size());
	}

}

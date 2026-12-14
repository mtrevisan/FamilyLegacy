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
package io.github.mtrevisan.familylegacy.util;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Arrays;
import java.util.Set;
import java.util.zip.GZIPOutputStream;


/**
 * Writes a file without ever leaving it half written: the content goes first into a temporary file in the same directory, which
 * is forced to the disk and then moved over the target. If anything fails, the target is exactly as it was and the temporary file
 * is removed.
 */
public final class AtomicFileWriter{

	private static final String TEMPORARY_SUFFIX = ".tmp";


	private AtomicFileWriter(){}


	/**
	 * Writes the text to the file, replacing it if it exists.
	 *
	 * @param target	The file to write (its directory must exist).
	 * @param content	The text.
	 * @param charset	The encoding of the text.
	 * @throws IOException	If the content cannot be written or the file replaced; the target is not touched in that case.
	 */
	public static void write(final Path target, final String content, final Charset charset) throws IOException{
		write(target, charset, writer -> writer.write(content));
	}

	/**
	 * As {@link #write(Path, String, Charset)}, but a file that already has exactly that content is left alone (no write, no flush to
	 * the disk).
	 *
	 * @return	Whether the file was written.
	 */
	public static boolean writeIfChanged(final Path target, final String content, final Charset charset) throws IOException{
		if(Files.isRegularFile(target) && Arrays.equals(Files.readAllBytes(target), content.getBytes(charset)))
			return false;

		write(target, content, charset);
		return true;
	}

	/** What is written to the file: it is given the writer, and is called once. */
	@FunctionalInterface
	public interface Content{

		void writeTo(Writer writer) throws IOException;

	}

	/**
	 * Writes the text to the file, replacing it if it exists, without ever holding the whole text in memory (a big file is as big as the
	 * text, and a string of it is one more copy of it).
	 *
	 * @param target	The file to write (its directory must exist).
	 * @param charset	The encoding of the text.
	 * @param content	Writes the text.
	 * @throws IOException	If the content cannot be written or the file replaced; the target is not touched in that case.
	 */
	public static void write(final Path target, final Charset charset, final Content content) throws IOException{
		write(target, charset, false, content);
	}

	/**
	 * As {@link #write(Path, Charset, Content)}, optionally with the text compressed (GZIP) on its way to the file.
	 *
	 * @param gzip	Whether the file is a GZIP of the text.
	 */
	public static void write(final Path target, final Charset charset, final boolean gzip, final Content content) throws IOException{
		final Path absolute = target.toAbsolutePath();
		final Path directory = absolute.getParent();
		final Path temporary = Files.createTempFile(directory, absolute.getFileName().toString() + ".", TEMPORARY_SUFFIX);
		try{
			//(the stream is a resource of its own: if the GZIP header cannot be written, it is closed and the temporary file can be removed)
			try(final OutputStream stream = Files.newOutputStream(temporary);
					final Writer writer = new BufferedWriter(new OutputStreamWriter((gzip? new GZIPOutputStream(stream, 1 << 16): stream),
					charset), 1 << 16)){
				content.writeTo(writer);
			}
			keepPermissions(absolute, temporary);
			replace(temporary, absolute);
		}
		catch(final IOException | RuntimeException e){
			Files.deleteIfExists(temporary);
			throw e;
		}
	}

	/**
	 * The temporary file is created readable by its owner only: the file that replaces the target must keep the permissions of the
	 * target (a file of mode 644 does not become 600 at the first save). Where the file system has no POSIX permissions nothing is done.
	 */
	private static void keepPermissions(final Path target, final Path temporary){
		if(!Files.exists(target))
			return;

		try{
			final Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(target);
			Files.setPosixFilePermissions(temporary, permissions);
		}
		catch(final UnsupportedOperationException | IOException ignored){
			//(Windows: the permissions are the ones of the folder)
		}
	}

	/**
	 * Forces the content of a file to the disk, then moves it over the target (atomically where the file system can), so that after a
	 * power loss the target is either the old file or the complete new one, never an empty one.
	 *
	 * @param temporary	The complete file, in the same directory as the target.
	 * @param target	The file to replace.
	 */
	public static void replace(final Path temporary, final Path target) throws IOException{
		//the bytes must be on the disk before the old file disappears
		try(final FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)){
			channel.force(true);
		}

		try{
			Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		}
		catch(final AtomicMoveNotSupportedException ignored){
			//the file system cannot move atomically: still replace the file in a single call
			Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

}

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
package io.github.mtrevisan.familylegacy.importer.gramps;

import org.apache.commons.lang3.StringUtils;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;


/**
 * Extracts the XML of a Gramps file.
 * <p>
 * A {@code .gramps} file is an XML document, usually compressed with gzip; a {@code .gpkg} file is a tar archive (itself usually
 * compressed with gzip) that holds the XML as {@code data.gramps}, together with the media files.
 * <p>
 * A package is read as a stream, entry by entry: only the XML is kept in memory, the media files are written straight to disk.
 */
public final class GrampsPackageReader{

	private static final int GZIP_MAGIC_FIRST = 0x1F;
	private static final int GZIP_MAGIC_SECOND = 0x8B;
	private static final int TAR_BLOCK = 512;
	private static final int TAR_NAME_LENGTH = 100;
	private static final int TAR_SIZE_OFFSET = 124;
	private static final int TAR_SIZE_LENGTH = 12;
	private static final int TAR_TYPE_OFFSET = 156;
	private static final int TAR_MAGIC_OFFSET = 257;
	private static final String TAR_MAGIC = "ustar";
	private static final int TAR_PREFIX_OFFSET = 345;
	private static final int TAR_PREFIX_LENGTH = 155;
	private static final byte TYPE_GNU_LONG_NAME = 'L';
	private static final byte TYPE_PAX_HEADER = 'x';
	private static final String PACKAGE_DATA_NAME = "data.gramps";
	/** The biggest content that is read, once decompressed (2 GiB less a bit, the limit of an array). */
	private static final int MAX_SIZE = Integer.MAX_VALUE - 8;
	/** The biggest name extension (GNU long name, pax header) that is read. */
	private static final int MAX_EXTENSION_SIZE = 1 << 20;
	private static final int COPY_BUFFER_SIZE = 1 << 16;


	private GrampsPackageReader(){}


	/**
	 * @param in	The content of a {@code .gramps} or {@code .gpkg} file.
	 * @return	The XML document.
	 * @throws IOException	If the content cannot be read, or the package has no data.
	 */
	public static byte[] readXml(final InputStream in) throws IOException{
		return readXml(in, null);
	}

	/**
	 * @param in	The content of a {@code .gramps} or {@code .gpkg} file.
	 * @param mediaDirectory	Where the media files of a package are extracted ({@code null} to not extract them). A file that is
	 * 	already there with the same content is left alone, one with a different content is replaced; the entries that would end
	 * 	outside the directory are skipped. If the package is not valid, the files that this call created are removed.
	 * @return	The XML document.
	 * @throws IOException	If the content cannot be read, or the package has no data.
	 */
	public static byte[] readXml(final InputStream in, final Path mediaDirectory) throws IOException{
		final InputStream content = decompressed(in);
		final byte[] first = peek(content, TAR_BLOCK);
		if(!isTar(first)){
			final byte[] bytes = content.readNBytes(MAX_SIZE + 1);
			if(bytes.length > MAX_SIZE)
				throw new IOException("The file is too big");
			return bytes;
		}

		final List<Path> created = new ArrayList<>(0);
		boolean valid = false;
		try{
			final byte[] xml = readPackage(content, mediaDirectory, created);
			valid = true;
			return xml;
		}
		finally{
			//what is not a valid package leaves no file behind
			if(!valid)
				for(final Path path : created)
					Files.deleteIfExists(path);
		}
	}

	/** Wraps the stream with a decompression for each gzip layer (a file can be compressed twice, as the package and its data). */
	private static InputStream decompressed(final InputStream in) throws IOException{
		InputStream current = new BufferedInputStream(in);
		while(startsWithGzip(current))
			current = new BufferedInputStream(new GZIPInputStream(current));
		return current;
	}

	private static boolean startsWithGzip(final InputStream in) throws IOException{
		final byte[] magic = peek(in, 2);
		return (magic.length == 2 && (magic[0] & 0xFF) == GZIP_MAGIC_FIRST && (magic[1] & 0xFF) == GZIP_MAGIC_SECOND);
	}

	/** @return	The first bytes of the stream (that is left where it was; it must support mark). */
	private static byte[] peek(final InputStream in, final int length) throws IOException{
		in.mark(length);
		try{
			return in.readNBytes(length);
		}
		finally{
			in.reset();
		}
	}

	/** Walks the entries of the archive, with the names that the long-name extensions (GNU and pax) and the ustar prefix give. */
	private static byte[] readPackage(final InputStream in, final Path mediaDirectory, final List<Path> created) throws IOException{
		final Path root = (mediaDirectory != null? mediaDirectory.toAbsolutePath().normalize(): null);
		final byte[] header = new byte[TAR_BLOCK];
		byte[] xml = null;
		String longName = null;
		while(in.readNBytes(header, 0, TAR_BLOCK) == TAR_BLOCK){
			final String shortName = cString(header, 0, TAR_NAME_LENGTH);
			if(shortName.isEmpty())
				break;

			final long size = sizeOf(header);
			final byte type = header[TAR_TYPE_OFFSET];
			if(type == TYPE_GNU_LONG_NAME || type == TYPE_PAX_HEADER){
				if(size > MAX_EXTENSION_SIZE)
					throw new IOException("The package is not valid");

				final byte[] extension = readExactly(in, (int)size);
				if(type == TYPE_GNU_LONG_NAME)
					longName = cString(extension, 0, extension.length);
				else{
					final String path = paxPath(extension);
					if(path != null)
						longName = path;
				}
			}
			else{
				String name = shortName;
				if(longName != null)
					name = longName;
				else{
					final String prefix = cString(header, TAR_PREFIX_OFFSET, TAR_PREFIX_LENGTH);
					if(!prefix.isEmpty() && TAR_MAGIC.equals(new String(header, TAR_MAGIC_OFFSET, TAR_MAGIC.length(),
							StandardCharsets.US_ASCII)))
						name = prefix + "/" + shortName;
				}
				longName = null;

				if(xml == null && isData(name)){
					if(size > MAX_SIZE)
						throw new IOException("The file is too big");

					xml = gunzip(readExactly(in, (int)size));
					//what is not an XML document leaves no file behind
					if(!looksLikeXml(xml))
						throw new IOException("The package has no valid " + PACKAGE_DATA_NAME);
				}
				else if(root != null && (type == '0' || type == 0) && !isData(name))
					extract(in, size, root, name, created);
				else
					skipExactly(in, size);
			}

			//the content is padded to a whole block
			final long padding = (TAR_BLOCK - size % TAR_BLOCK) % TAR_BLOCK;
			if(in.readNBytes((int)padding).length < padding)
				break;
		}
		if(xml == null)
			throw new IOException("The package has no " + PACKAGE_DATA_NAME);
		return xml;
	}

	private static byte[] readExactly(final InputStream in, final int size) throws IOException{
		final byte[] bytes = in.readNBytes(size);
		if(bytes.length < size)
			throw new IOException("The package is truncated");
		return bytes;
	}

	private static void skipExactly(final InputStream in, final long size) throws IOException{
		long remaining = size;
		final byte[] buffer = new byte[(int)Math.min(COPY_BUFFER_SIZE, Math.max(size, 1))];
		while(remaining > 0){
			final int read = in.read(buffer, 0, (int)Math.min(buffer.length, remaining));
			if(read < 0)
				throw new IOException("The package is truncated");

			remaining -= read;
		}
	}

	/**
	 * Writes the content of an entry to the directory, through a temporary file: an existing file with the same content is kept, one
	 * with another content (a stale one) is replaced.
	 */
	private static void extract(final InputStream in, final long size, final Path root, final String name, final List<Path> created)
			throws IOException{
		final Path target;
		try{
			target = root.resolve(name)
				.normalize();
		}
		catch(final InvalidPathException ignored){
			//a name that this system cannot have
			skipExactly(in, size);
			return;
		}
		if(!target.startsWith(root) || target.equals(root)){
			skipExactly(in, size);
			return;
		}

		//a link already in the directory must not take the file elsewhere
		Files.createDirectories(target.getParent());
		if(Files.isSymbolicLink(target) || !target.getParent().toRealPath().startsWith(root.toRealPath())){
			skipExactly(in, size);
			return;
		}

		final Path temporary = Files.createTempFile(target.getParent(), "import", ".part");
		try{
			try(final OutputStream out = Files.newOutputStream(temporary)){
				final byte[] buffer = new byte[COPY_BUFFER_SIZE];
				long remaining = size;
				while(remaining > 0){
					final int read = in.read(buffer, 0, (int)Math.min(buffer.length, remaining));
					if(read < 0)
						throw new IOException("The package is truncated");

					out.write(buffer, 0, read);
					remaining -= read;
				}
			}

			if(Files.isRegularFile(target) && Files.mismatch(temporary, target) == -1L)
				return;

			final boolean existed = Files.exists(target);
			Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
			if(!existed)
				created.add(target);
		}
		finally{
			Files.deleteIfExists(temporary);
		}
	}

	private static boolean looksLikeXml(final byte[] content){
		int i = 0;
		//the byte order mark of UTF-8
		if(content.length >= 3 && (content[0] & 0xFF) == 0xEF && (content[1] & 0xFF) == 0xBB && (content[2] & 0xFF) == 0xBF)
			i = 3;
		while(i < content.length && Character.isWhitespace(content[i]))
			i ++;
		return (i < content.length && content[i] == '<');
	}

	/** @return	The {@code path} record of a pax header ({@code length key=value\n}), {@code null} if it has none. */
	private static String paxPath(final byte[] content){
		final String text = new String(content, StandardCharsets.UTF_8);
		for(final String line : StringUtils.split(text, '\n')){
			final int space = line.indexOf(' ');
			if(space > 0 && line.startsWith("path=", space + 1))
				return line.substring(space + 1 + "path=".length());
		}
		return null;
	}

	private static boolean isData(final String entryName){
		return (PACKAGE_DATA_NAME.equals(entryName) || entryName.endsWith("/" + PACKAGE_DATA_NAME));
	}

	/** Decompresses the content while it is compressed (a file can be compressed twice, as the package and its data). */
	private static byte[] gunzip(final byte[] content) throws IOException{
		byte[] current = content;
		while(current.length > 2 && (current[0] & 0xFF) == GZIP_MAGIC_FIRST && (current[1] & 0xFF) == GZIP_MAGIC_SECOND)
			try(final InputStream gzip = new GZIPInputStream(new ByteArrayInputStream(current))){
				//a bounded read, so that a bomb does not fill the memory
				current = gzip.readNBytes(MAX_SIZE + 1);
				if(current.length > MAX_SIZE)
					throw new IOException("The file is too big");
			}
		return current;
	}

	private static boolean isTar(final byte[] content){
		return content.length >= TAR_BLOCK && TAR_MAGIC.equals(new String(content, TAR_MAGIC_OFFSET, TAR_MAGIC.length(),
			StandardCharsets.US_ASCII));
	}

	private static String cString(final byte[] content, final int offset, final int length){
		int end = offset;
		while(end < offset + length && content[end] != 0)
			end ++;
		//(a name is kept as it is: a file name may begin or end with a space)
		return new String(content, offset, end - offset, StandardCharsets.UTF_8);
	}

	/** @return	The size of the entry: octal digits, or (the size is too big for them) a big-endian number after a first byte with the high bit set. */
	private static long sizeOf(final byte[] header) throws IOException{
		if((header[TAR_SIZE_OFFSET] & 0x80) == 0)
			return octal(cString(header, TAR_SIZE_OFFSET, TAR_SIZE_LENGTH).trim());

		long size = header[TAR_SIZE_OFFSET] & 0x7F;
		for(int i = 1; i < TAR_SIZE_LENGTH; i ++){
			if(size > (Long.MAX_VALUE >> 8))
				throw new IOException("The package is not valid");

			size = (size << 8) | (header[TAR_SIZE_OFFSET + i] & 0xFF);
		}
		return size;
	}

	private static long octal(final String text) throws IOException{
		try{
			return (text.isEmpty()? 0: Long.parseLong(text, 8));
		}
		catch(final NumberFormatException nfe){
			throw new IOException("The package is not valid", nfe);
		}
	}

}

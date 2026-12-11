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

import io.github.mtrevisan.familylegacy.util.AtomicFileWriter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;


/**
 * The two forms of a FLEF file: {@code .flef} (the text) and {@code .flefz} (the same text, as a GZIP). Reading does not need to know
 * which one a file is ({@link FLEFParser} recognises the GZIP by its first bytes); writing follows the extension of the name.
 */
public final class FlefFiles{

	/** The extension of the text form (without the dot). */
	public static final String EXTENSION = "flef";
	/** The extension of the compressed form (without the dot). */
	public static final String COMPRESSED_EXTENSION = "flefz";


	private FlefFiles(){}


	/** @return	Whether the name is that of a FLEF file, in either form. */
	public static boolean isFlefName(final String name){
		return (name != null && (hasExtension(name, EXTENSION) || hasExtension(name, COMPRESSED_EXTENSION)));
	}

	/** @return	Whether the name is that of a compressed FLEF file. */
	public static boolean isCompressedName(final String name){
		return (name != null && hasExtension(name, COMPRESSED_EXTENSION));
	}

	private static boolean hasExtension(final String name, final String extension){
		return name.toLowerCase(Locale.ROOT)
			.endsWith("." + extension);
	}

	/**
	 * Writes a file atomically, compressed if its name says so ({@code .flefz}).
	 *
	 * @throws IOException	If the file cannot be written; it is left as it was.
	 */
	public static void write(final Path target, final AtomicFileWriter.Content content) throws IOException{
		AtomicFileWriter.write(target, StandardCharsets.UTF_8, isCompressedName(target.getFileName().toString()), content);
	}

}

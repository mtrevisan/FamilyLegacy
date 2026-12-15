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

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;


/**
 * A temporary directory that is emptied when the program ends: one hook for the whole directory, instead of a
 * {@code deleteOnExit} entry (kept by the JVM for as long as it runs) for each file created in it.
 */
public final class TempDirectory{

	private TempDirectory(){}


	public static Path create(final String prefix) throws IOException{
		final Path directory = Files.createTempDirectory(prefix);
		Runtime.getRuntime().addShutdownHook(new Thread(() -> delete(directory)));
		return directory;
	}

	private static void delete(final Path directory){
		try(final Stream<Path> paths = Files.walk(directory)){
			paths.sorted(Comparator.reverseOrder())
				.forEach(path -> {
					try{
						Files.deleteIfExists(path);
					}
					catch(final IOException ignored){
						//(the operating system cleans the temporary folder sooner or later)
					}
				});
		}
		catch(final IOException | UncheckedIOException ignored){
			//(same)
		}
	}

}

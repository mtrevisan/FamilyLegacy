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
package io.github.mtrevisan.reports;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;


/**
 * The files that the renderers write aside, and then move in place of the report.
 */
public final class ReportFiles{

	/** What a file that a user creates has on a POSIX system (the umask is not known here). */
	private static final String SHARED_PERMISSIONS = "rw-r--r--";


	private ReportFiles(){}


	/**
	 * Creates the file a report is written to before it is moved in place. {@link Files#createTempFile(Path, String, String, java.nio.file.attribute.FileAttribute[])}
	 * is readable only by its owner on a POSIX system, and the moved file would keep it: the report would not be readable by the others, as
	 * any other file of the folder is.
	 *
	 * @param folder	The folder of the report.
	 * @param prefix	The prefix of the name.
	 * @param suffix	The suffix of the name.
	 * @return	The path of the new, empty file.
	 * @throws IOException	If the file cannot be created.
	 */
	public static Path createTempFile(final Path folder, final String prefix, final String suffix) throws IOException{
		final Path file = Files.createTempFile(folder, prefix, suffix);
		try{
			Files.setPosixFilePermissions(file, PosixFilePermissions.fromString(SHARED_PERMISSIONS));
		}
		catch(final UnsupportedOperationException | IOException ignored){
			//(not a POSIX file system: there are no such permissions to set)
		}
		return file;
	}

}

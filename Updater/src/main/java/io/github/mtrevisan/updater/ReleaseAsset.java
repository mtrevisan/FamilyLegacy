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
package io.github.mtrevisan.updater;

import java.net.URI;


/**
 * A file attached to a release on GitHub (not the installer: the data the application downloads by itself, such as the fonts).
 *
 * @param name	The file name.
 * @param url	Where to download it from (HTTPS).
 * @param size	The size in bytes, or -1 if unknown.
 * @param checksum	The SHA-256 of the file, that may be read only when needed.
 */
public record ReleaseAsset(String name, URI url, long size, Checksum checksum){

	/** With a SHA-256 that is already known ({@code null} if the release does not publish it). */
	public ReleaseAsset(final String name, final URI url, final long size, final String sha256){
		this(name, url, size, Checksum.known(sha256));
	}

	/** @return	The SHA-256 in hexadecimal lower case; {@code null} if the release does not publish it (may read it from the network the first time). */
	public String sha256(){
		return checksum.sha256();
	}

	/** @return	Whether the file can be downloaded and checked: it has a published SHA-256 (not read by this call). */
	public boolean isDownloadable(){
		return checksum.isPublished();
	}

}

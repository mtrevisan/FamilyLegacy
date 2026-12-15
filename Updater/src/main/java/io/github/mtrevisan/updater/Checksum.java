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

import java.util.function.Supplier;


/**
 * The SHA-256 of a file of a release: known, or published in a file of the release that is read only when the value is needed (and once).
 * <p>
 * The value comes from the same release as the file (the digest of the GitHub API, or a {@code .sha256} asset), so it protects against a
 * corrupted download, not against a compromised release.
 * </p>
 */
public final class Checksum{

	private static final Checksum NONE = new Checksum(null, null);

	private final Supplier<String> source;
	private String value;


	private Checksum(final String value, final Supplier<String> source){
		this.value = value;
		this.source = source;
	}

	/** @return	The checksum of a release that does not publish it. */
	public static Checksum none(){
		return NONE;
	}

	/** @param sha256	The SHA-256 in hexadecimal; {@code null} if it is not published. */
	public static Checksum known(final String sha256){
		return (sha256 != null? new Checksum(sha256, null): NONE);
	}

	/**
	 * @param source	Reads the SHA-256 (may do network I/O); returns {@code null} if it cannot be read. It is called until it gives a value.
	 * @return	A checksum that is published, and is read the first time {@link #sha256()} is called.
	 */
	public static Checksum lazy(final Supplier<String> source){
		return new Checksum(null, source);
	}

	/** @return	Whether the release publishes the SHA-256 (it may still turn out to be unreadable); does not read it. */
	public boolean isPublished(){
		return (value != null || source != null);
	}

	/** @return	The SHA-256 in hexadecimal lower case; {@code null} if it is not published or cannot be read. May do network I/O the first time. */
	public synchronized String sha256(){
		if(value == null && source != null)
			value = source.get();
		return value;
	}

}

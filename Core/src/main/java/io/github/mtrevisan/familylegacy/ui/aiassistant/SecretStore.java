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
package io.github.mtrevisan.familylegacy.ui.aiassistant;

import java.io.IOException;
import java.util.Optional;


/**
 * Where a secret (the API key of a provider) is kept between sessions: the secure store of the operating system, never the file, its
 * metadata, the preferences in clear nor a log.
 */
public interface SecretStore{

	/** @return	Whether the system has a secure store the application can use (if not, a key is asked for in every session). */
	boolean isAvailable();

	/**
	 * @param name	The name of the secret (letters, digits, hyphen and underscore).
	 * @return	The secret, empty if there is none or it cannot be read.
	 */
	Optional<String> get(String name);

	/**
	 * @param name	The name of the secret.
	 * @param secret	The secret.
	 * @throws IOException	If the system could not keep it.
	 */
	void put(String name, String secret) throws IOException;

	/** @param name	The name of the secret to forget. */
	void remove(String name);

}

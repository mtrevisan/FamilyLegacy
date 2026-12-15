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
package io.github.mtrevisan.familylegacy.ui.helpers;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;


/**
 * The answer to "is there a file?" for a few seconds: a menu asks it for each of its items at every change of the document, and on a slow
 * or network disk each question stalls the event dispatch thread.
 */
public final class ExistenceCache{

	private static final long VALID_NANOS = 3_000_000_000L;
	private static final int MAX_ENTRIES = 64;

	private record Answer(boolean exists, long at){}

	private static final Map<String, Answer> ANSWERS = new ConcurrentHashMap<>();


	private ExistenceCache(){}


	/**
	 * @param key	What is asked (a path and what is looked for in it).
	 * @param check	Asks the disk.
	 * @return	The answer given in the last seconds for the key, or the one of the disk.
	 */
	public static boolean exists(final String key, final BooleanSupplier check){
		final long now = System.nanoTime();
		final Answer known = ANSWERS.get(key);
		if(known != null && now - known.at() < VALID_NANOS)
			return known.exists();

		final boolean exists = check.getAsBoolean();
		if(ANSWERS.size() >= MAX_ENTRIES)
			ANSWERS.clear();
		ANSWERS.put(key, new Answer(exists, now));
		return exists;
	}

	/** Forgets the answers (a file was just written or deleted). */
	public static void clear(){
		ANSWERS.clear();
	}

}

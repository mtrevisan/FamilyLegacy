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
package io.github.mtrevisan.familylegacy.quickentry;

import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.Map;


/**
 * The people that the records of a series have named already: the same name, typed again, means the same individual, so the form does not
 * ask for it again (the father of the children of a register, the head of a household met in two censuses). It remembers the individual that
 * the user chose, or the one that the entry created, for each name, ignoring case and accents.
 * <p>
 * The memory lives as long as the series: the user can forget it, and a name that is not remembered is asked as always.
 */
public final class SeriesMemory{

	private final Map<String, String> idByName = new HashMap<>();


	/**
	 * Remembers that a name means an individual.
	 *
	 * @param name	The name as it was typed (blank: nothing is remembered).
	 * @param individualId	The id of the individual ({@code null}: nothing is remembered).
	 */
	public void remember(final String name, final String individualId){
		final String key = NameLookup.fold(name);
		if(!key.isEmpty() && individualId != null)
			idByName.put(key, individualId);
	}

	/**
	 * @param name	The name as it was typed.
	 * @return	The id of the individual that the name meant before, {@code null} if it is not remembered.
	 */
	public String recall(final String name){
		final String key = NameLookup.fold(name);
		return (key.isEmpty()? null: idByName.get(key));
	}

	/** Forgets one individual (it is not in the file any more). */
	public void forget(final String individualId){
		idByName.values()
			.removeIf(id -> StringUtils.equals(id, individualId));
	}

	/** Forgets everybody. */
	public void clear(){
		idByName.clear();
	}

	/** @return	How many names are remembered. */
	public int size(){
		return idByName.size();
	}

}

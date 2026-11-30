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
package io.github.mtrevisan.familylegacy.search.query;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.util.List;


/**
 * A search kept with a name, to be run again: a <em>saved group</em> is such a search whose members are computed when they are needed,
 * so that it follows the data (an individual that is born before 1800 enters the group the moment its birth is written).
 *
 * @param name	The name, unique in a file (the case does not count).
 * @param query	The search.
 */
public record SavedSearch(String name, QueryNode query){

	public SavedSearch{
		if(name == null || name.isBlank())
			throw new IllegalArgumentException("A saved search needs a name");
		if(query == null)
			throw new IllegalArgumentException("A saved search needs a query");

		name = name.strip();
	}


	/**
	 * @param model	The file.
	 * @return	The identifiers of the individuals that satisfy the search now, in the order of the file.
	 */
	public List<String> members(final FLEFModel model){
		return QueryEvaluator.evaluate(model, query);
	}

}

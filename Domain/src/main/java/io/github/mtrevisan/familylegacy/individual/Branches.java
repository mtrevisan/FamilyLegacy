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
package io.github.mtrevisan.familylegacy.individual;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;


/**
 * Parts of the tree around an individual, as sets of identifiers: the ancestors, the descendants, a family. They are what "mark this
 * branch" marks. The privacy policy is not applied here (the commands that use the marks apply it).
 */
public final class Branches{

	private Branches(){}


	/** @return	The individual and all its ancestors (empty if the individual is not in the file). */
	public static Set<String> ancestors(final FLEFModel model, final String id){
		return walk(model, id, IndividualIndex.Entry::parents);
	}

	/** @return	The individual and all its descendants (empty if the individual is not in the file). */
	public static Set<String> descendants(final FLEFModel model, final String id){
		return walk(model, id, IndividualIndex.Entry::children);
	}

	/** @return	The individual, its partners and its children (empty if the individual is not in the file). */
	public static Set<String> family(final FLEFModel model, final String id){
		final Set<String> ids = new LinkedHashSet<>();
		final IndividualIndex.Entry entry = IndividualIndex.of(model)
			.get(id);
		if(entry != null){
			ids.add(id);
			ids.addAll(entry.partners());
			ids.addAll(entry.children());
		}
		return ids;
	}


	private static Set<String> walk(final FLEFModel model, final String id, final Function<IndividualIndex.Entry, java.util.List<String>> next){
		final IndividualIndex index = IndividualIndex.of(model);
		final Set<String> ids = new LinkedHashSet<>();
		if(index.get(id) == null)
			return ids;

		final Deque<String> queue = new ArrayDeque<>();
		queue.add(id);
		while(!queue.isEmpty()){
			final String current = queue.poll();
			if(!ids.add(current))
				continue;

			final IndividualIndex.Entry entry = index.get(current);
			if(entry != null)
				for(final String relative : next.apply(entry))
					if(!ids.contains(relative))
						queue.add(relative);
		}
		return ids;
	}

}

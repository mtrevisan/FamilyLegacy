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
package io.github.mtrevisan.familylegacy.io.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;


/**
 * The <em>marked people</em>: a set of individuals the user ticked, that lives for the session (it is not written to the file) and that the
 * commands can take as their input (tag them, export only them...). It belongs to a model, as the {@link RecordTags} do, and is shared by the
 * read-only views of it.
 */
public final class MarkedPeople{

	private final Set<String> ids = new LinkedHashSet<>();
	private final List<Runnable> listeners = new ArrayList<>();


	/** @return	The identifiers of the marked individuals, in the order they were marked. */
	public List<String> ids(){
		return List.copyOf(ids);
	}

	public boolean contains(final String id){
		return ids.contains(id);
	}

	public int size(){
		return ids.size();
	}

	public boolean isEmpty(){
		return ids.isEmpty();
	}

	/** Marks the individuals. */
	public void add(final Collection<String> toMark){
		if(ids.addAll(toMark))
			fireChanged();
	}

	/** Takes the mark off the individuals. */
	public void remove(final Collection<String> toUnmark){
		if(ids.removeAll(toUnmark))
			fireChanged();
	}

	/** Marks the individual if it is not, takes the mark off if it is. */
	public void toggle(final String id){
		if(!ids.remove(id))
			ids.add(id);
		fireChanged();
	}

	/**
	 * Marks the ones of the universe that are not marked and takes the mark off the ones that are.
	 *
	 * @param universe	The individuals the inversion is about (the marked ones that are not in it stay marked).
	 */
	public void invert(final Collection<String> universe){
		for(final String id : new LinkedHashSet<>(universe))
			if(!ids.remove(id))
				ids.add(id);
		fireChanged();
	}

	/** Takes every mark off. */
	public void clear(){
		if(!ids.isEmpty()){
			ids.clear();
			fireChanged();
		}
	}

	/** Forgets the marks of the individuals that are not there any more. */
	public void retainOnly(final Predicate<String> exists){
		if(ids.removeIf(id -> !exists.test(id)))
			fireChanged();
	}

	public void addChangeListener(final Runnable listener){
		listeners.add(listener);
	}

	private void fireChanged(){
		for(final Runnable listener : List.copyOf(listeners))
			listener.run();
	}

}

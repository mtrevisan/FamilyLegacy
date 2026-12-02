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
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.ProjectMeta;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;


/**
 * The saved searches of a file: a name and a {@link QueryNode}. A saved search is also a dynamic group: its members are not kept, they are
 * the individuals that hold the query now ({@link #members(FLEFModel, String)}), so the group follows the data.
 * <p>
 * The searches are not in the FLEF file (the protocol does not know them): they are in {@code <file>.flef.meta/searches.properties}, next to
 * the file, so that they travel with it. A file that was never saved has no place for them, and keeps them in memory only. A search
 * that cannot be read (edited by hand, or by a newer version) is left out of the list and kept in the file as it is.
 * <p>
 * Not thread-safe: use it from the thread that edits the file (the event dispatch thread).
 */
public final class SavedSearchStore{

	private static final Logger LOGGER = LoggerFactory.getLogger(SavedSearchStore.class);

	private static final String FILE_NAME = "searches.properties";
	private static final String WHAT = "saved searches";
	/** The longest name of a saved search. */
	public static final int MAX_NAME_LENGTH = 100;


	/**
	 * A saved search.
	 *
	 * @param name	Its name.
	 * @param query	The question.
	 */
	public record SavedSearch(String name, QueryNode query){

		public SavedSearch{
			name = StringUtils.normalizeSpace(name);
			if(StringUtils.isEmpty(name) || name.length() > MAX_NAME_LENGTH)
				throw new IllegalArgumentException("The name of a saved search must have from 1 to " + MAX_NAME_LENGTH + " characters");
			if(query == null)
				throw new IllegalArgumentException("A saved search needs a query");
		}

	}


	/** The searches of the file that was never saved: in memory only, shared until the file has a name. */
	private static final SavedSearchStore UNSAVED_DOCUMENT = new SavedSearchStore(null);

	/** The path of the file, {@code null} to keep the searches in memory only. */
	private final Path file;
	/** By the name in lower case: two names that differ only by case are the same search. */
	private final Map<String, SavedSearch> searches = new TreeMap<>();
	/** The JSON of the searches that could not be read, to write them back untouched. */
	private final Map<String, String> unreadable = new TreeMap<>();


	/**
	 * The store to use for a file, wherever it is asked (the search dialog, the export): a file that was never saved has no place on disk, so
	 * its searches are kept in one store shared by everybody until the file is saved; the searches of the file saved are then written next to it.
	 *
	 * @param documentPath	The path of the FLEF file, {@code null} for a file that was never saved.
	 * @return	The store of the file.
	 */
	public static SavedSearchStore forDocument(final String documentPath){
		if(documentPath == null)
			return UNSAVED_DOCUMENT;

		final SavedSearchStore store = new SavedSearchStore(documentPath);
		//what was kept in memory while the file had no name now belongs to the file
		for(final SavedSearch search : UNSAVED_DOCUMENT.list())
			if(store.get(search.name()) == null)
				store.save(search);
		UNSAVED_DOCUMENT.searches.clear();
		return store;
	}


	/**
	 * @param documentPath	The path of the FLEF file, {@code null} for a file that was never saved.
	 */
	public SavedSearchStore(final String documentPath){
		file = (documentPath != null? ProjectMeta.file(documentPath, FILE_NAME): null);
		load();
	}


	private void load(){
		if(file == null)
			return;

		final Properties props = ProjectMeta.read(file);
		for(final String name : props.stringPropertyNames()){
			final String json = props.getProperty(name);
			try{
				final SavedSearch search = new SavedSearch(name, QueryJson.fromJson(json));
				searches.put(key(search.name()), search);
			}
			catch(final IllegalArgumentException e){
				LOGGER.warn("Ignoring the saved search '{}': {}", name, e.getMessage());
				unreadable.put(name, json);
			}
		}
	}

	private static String key(final String name){
		return StringUtils.normalizeSpace(name)
			.toLowerCase(Locale.ROOT);
	}


	/** @return	The saved searches, by name. */
	public List<SavedSearch> list(){
		return new ArrayList<>(searches.values());
	}

	/** @return	The saved search with that name (without regard to case), {@code null} if there is none. */
	public SavedSearch get(final String name){
		return (name != null? searches.get(key(name)): null);
	}

	/**
	 * Saves a search; one with the same name is replaced.
	 *
	 * @return	Whether it is now also in the file (always {@code true} for a store that is in memory only).
	 */
	public boolean save(final SavedSearch search){
		searches.put(key(search.name()), search);
		unreadable.remove(search.name());
		return write();
	}

	/**
	 * @param name	The name of a search.
	 * @return	Whether the search was there (and is gone now, also from the file).
	 */
	public boolean delete(final String name){
		final boolean removed = (name != null && searches.remove(key(name)) != null);
		if(removed)
			write();
		return removed;
	}

	/**
	 * @param model	The model.
	 * @param name	The name of a saved search.
	 * @return	The individuals that are in the group now (none if there is no such search), in the order of the file.
	 */
	public List<FLEFRecord> members(final FLEFModel model, final String name){
		final SavedSearch search = get(name);
		return (search != null? QueryEvaluator.evaluate(model, search.query()): List.of());
	}


	private boolean write(){
		if(file == null)
			return true;

		final Properties props = new Properties();
		unreadable.forEach(props::setProperty);
		for(final SavedSearch search : searches.values())
			props.setProperty(search.name(), QueryJson.toJson(search.query()));
		return ProjectMeta.write(file, props, WHAT);
	}

}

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

import io.github.mtrevisan.familylegacy.preferences.ProjectMeta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;


/**
 * Keeps the saved searches of a file next to it, in {@code <file>.flef.meta/saved_searches.properties} (they are not genealogy, so they
 * are not in the FLEF file, and travel with it as the tags and the bookmarks do). A search that cannot be read is skipped, never a
 * reason not to open the file.
 */
public final class SavedSearchStore{

	private static final Logger LOGGER = LoggerFactory.getLogger(SavedSearchStore.class);

	private static final String FILE_NAME = "saved_searches.properties";
	private static final String NAME = "search.%d.name";
	private static final String QUERY = "search.%d.query";


	private SavedSearchStore(){}


	/** @return	The file that keeps the searches of the document (that may not exist). */
	public static Path file(final String documentPath){
		return ProjectMeta.file(documentPath, FILE_NAME);
	}

	/**
	 * @param documentPath	The path of the FLEF file, {@code null} for a document that has none.
	 * @return	The saved searches, in the order they were saved.
	 */
	public static List<SavedSearch> load(final String documentPath){
		final List<SavedSearch> searches = new ArrayList<>();
		if(documentPath == null)
			return searches;

		final Properties props = ProjectMeta.read(file(documentPath));
		final Set<String> names = new TreeSet<>();
		for(int i = 0; props.containsKey(NAME.formatted(i)); i ++){
			final String name = props.getProperty(NAME.formatted(i));
			try{
				final SavedSearch search = new SavedSearch(name, QueryJson.fromJson(props.getProperty(QUERY.formatted(i), "")));
				if(names.add(search.name().toLowerCase(Locale.ROOT)))
					searches.add(search);
			}
			catch(final IllegalArgumentException e){
				LOGGER.warn("Skipped the saved search '{}': {}", name, e.getMessage());
			}
		}
		return searches;
	}

	/**
	 * Writes the searches, replacing the ones that were there.
	 *
	 * @param documentPath	The path of the FLEF file; nothing is written for a document that has none.
	 * @return	Whether the file was written.
	 */
	public static boolean save(final String documentPath, final List<SavedSearch> searches){
		if(documentPath == null)
			return false;

		final Path file = file(documentPath);
		//nothing to keep and nothing kept: no folder is created to say so
		if(searches.isEmpty() && !Files.exists(file))
			return false;

		final Properties props = new Properties();
		int i = 0;
		final Set<String> names = new TreeSet<>();
		for(final SavedSearch search : searches)
			if(names.add(search.name().toLowerCase(Locale.ROOT))){
				props.setProperty(NAME.formatted(i), search.name());
				props.setProperty(QUERY.formatted(i), QueryJson.toJson(search.query()));
				i ++;
			}
		return ProjectMeta.write(file, props, "saved searches");
	}

}

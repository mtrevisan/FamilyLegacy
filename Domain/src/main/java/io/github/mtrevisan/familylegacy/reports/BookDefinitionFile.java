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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;


/**
 * Saves a {@link BookDefinition} to a text file (a UTF-8 properties file, one line per value) and reads it back.
 * <p>
 * The privacy policy of each report is not saved, as in {@link ReportPreferences}: a book always starts from the safest one, so that a
 * file passed to somebody else cannot carry a permissive choice. A report that is about a record whose identifier is no longer in the file
 * is kept anyway: it is the dialog that tells the user.
 * </p>
 */
public final class BookDefinitionFile{

	private static final int MAX_ENTRIES = 10_000;
	private static final String KEY_TITLE = "title";
	private static final String KEY_SUBTITLE = "subtitle";
	private static final String KEY_AUTHOR = "author";
	private static final String KEY_LANGUAGE = "language";
	private static final String KEY_COVER_PAGE = "coverPage";
	private static final String KEY_TITLE_PAGE = "titlePage";
	private static final String KEY_PREFACE_TITLE = "prefaceTitle";
	private static final String KEY_PREFACE_TEXT = "prefaceText";
	private static final String KEY_INDEXES = "indexes";
	private static final String KEY_ENTRIES = "entries";
	private static final String KEY_ENTRY = "entry.";
	private static final String SUFFIX_TYPE = ".type";
	private static final String SUFFIX_SUBJECT = ".subject";
	private static final String SUFFIX_OPTIONS = ".options";
	private static final String COMMENT = "FamilyLegacy book definition";


	private BookDefinitionFile(){}


	public static void write(final BookDefinition book, final Path file) throws IOException{
		final Properties properties = toProperties(book);
		try(final Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)){
			properties.store(writer, COMMENT);
		}
	}

	/**
	 * @param file	The file written by {@link #write(BookDefinition, Path)}.
	 * @param defaults	The configuration an option the file does not have starts from (and the privacy policy, that is never saved).
	 * @return	The book. An entry of a type that no longer exists is skipped.
	 * @throws IOException	If the file cannot be read, or has no usable language.
	 */
	public static BookDefinition read(final Path file, final ReportConfig defaults) throws IOException{
		final Properties properties = new Properties();
		try(final Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)){
			properties.load(reader);
		}
		return fromProperties(properties, defaults);
	}


	static Properties toProperties(final BookDefinition book){
		final Properties properties = new Properties();
		properties.setProperty(KEY_TITLE, book.title());
		properties.setProperty(KEY_SUBTITLE, book.subtitle());
		properties.setProperty(KEY_AUTHOR, book.author());
		properties.setProperty(KEY_LANGUAGE, book.language().locale().toLanguageTag());
		properties.setProperty(KEY_COVER_PAGE, String.valueOf(book.coverPage()));
		properties.setProperty(KEY_TITLE_PAGE, String.valueOf(book.titlePage()));
		properties.setProperty(KEY_PREFACE_TITLE, book.prefaceTitle());
		properties.setProperty(KEY_PREFACE_TEXT, book.prefaceText());
		properties.setProperty(KEY_INDEXES, String.join(",", book.indexes().stream().map(BookIndex::name).sorted().toList()));

		final List<BookEntry> entries = book.entries();
		properties.setProperty(KEY_ENTRIES, String.valueOf(entries.size()));
		for(int i = 0; i < entries.size(); i ++){
			final BookEntry entry = entries.get(i);
			final String prefix = KEY_ENTRY + i;
			properties.setProperty(prefix + SUFFIX_TYPE, entry.type().name());
			if(entry.subjectId() != null)
				properties.setProperty(prefix + SUFFIX_SUBJECT, entry.subjectId());
			properties.setProperty(prefix + SUFFIX_OPTIONS, ReportPreferences.serialize(entry.config(), Arrays.asList(ReportOption.values())));
		}
		return properties;
	}

	static BookDefinition fromProperties(final Properties properties, final ReportConfig defaults) throws IOException{
		final ReportLanguage language = ReportLanguage.withTag(properties.getProperty(KEY_LANGUAGE), ReportLanguage.available());
		if(language == null)
			throw new IOException(I18N.tf("error.book.unknown_language", properties.getProperty(KEY_LANGUAGE)));

		final Set<BookIndex> indexes = EnumSet.noneOf(BookIndex.class);
		for(final String name : StringUtils.split(properties.getProperty(KEY_INDEXES, ""), ','))
			for(final BookIndex index : BookIndex.values())
				if(index.name().equals(name.strip()))
					indexes.add(index);

		final int count = integer(properties.getProperty(KEY_ENTRIES));
		final List<BookEntry> entries = new ArrayList<>(count);
		for(int i = 0; i < count; i ++){
			final String prefix = KEY_ENTRY + i;
			final ReportType type = typeNamed(properties.getProperty(prefix + SUFFIX_TYPE));
			if(type == null)
				continue;

			final ReportConfig config = ReportPreferences.withStored(properties.getProperty(prefix + SUFFIX_OPTIONS), defaults);
			entries.add(new BookEntry(type, properties.getProperty(prefix + SUFFIX_SUBJECT), config));
		}

		return new BookDefinition(properties.getProperty(KEY_TITLE), properties.getProperty(KEY_SUBTITLE), properties.getProperty(KEY_AUTHOR),
			language, !"false".equalsIgnoreCase(properties.getProperty(KEY_COVER_PAGE)),
			!"false".equalsIgnoreCase(properties.getProperty(KEY_TITLE_PAGE)),
			properties.getProperty(KEY_PREFACE_TITLE), properties.getProperty(KEY_PREFACE_TEXT), indexes, entries);
	}

	private static int integer(final String text){
		try{
			//(a count written in a damaged or hand-edited file must not ask for billions of entries)
			return (text != null? Math.min(MAX_ENTRIES, Math.max(0, Integer.parseInt(text.strip()))): 0);
		}
		catch(final NumberFormatException ignored){
			return 0;
		}
	}

	private static ReportType typeNamed(final String name){
		for(final ReportType type : ReportType.values())
			if(type.name().equals(name))
				return type;
		return null;
	}

}

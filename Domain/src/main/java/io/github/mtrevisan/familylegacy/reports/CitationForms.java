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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateService;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.familylegacy.sources.SourceHelper;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;


/**
 * The form of a citation written from the fields of its source, by a template for each kind of source (the footnote, the short
 * footnote and the bibliography entry).
 * <p>
 * A template is a text with fields between braces and optional parts between brackets:
 * <ul>
 *   <li>{@code {author}}, {@code {title}}, {@code {publisher}}, {@code {date}}, {@code {year}}, {@code {place}}, {@code {repository}}
 *   (the first repository of the source), {@code {locator}} (where in the source: only the footnote and the short footnote have it);</li>
 *   <li>{@code [ ... ]} is written only if the fields in it (not counting the ones in a part inside it) are all known, and at least one of
 *   the fields in it, parts inside included, is not empty;</li>
 *   <li>anything else (punctuation, {@code *italic*}) is written as it is.</li>
 * </ul>
 * The user adds a template (or replaces a common one) in the file {@code citation-forms.properties}, in the folder of the preferences; for
 * a kind of source ({@code book}, {@code census}, ... the values of the kind of a source) or a family of kinds ({@code register},
 * {@code certificate}, {@code website}, {@code manuscript}):
 * <pre>
 * cite.&lt;kind&gt;.footnote=...
 * cite.&lt;kind&gt;.short=...
 * cite.&lt;kind&gt;.bibliography=...
 * </pre>
 * A source of a kind that has no template (and is not of a family that has one) is written as the reports always did.
 */
public final class CitationForms{

	private static final Logger LOGGER = LoggerFactory.getLogger(CitationForms.class);

	/** The name of the file of the user, in the folder of the preferences. */
	public static final String FILE_NAME = "citation-forms.properties";

	public static final String FIELD_AUTHOR = "author";
	public static final String FIELD_TITLE = "title";
	public static final String FIELD_PUBLISHER = "publisher";
	public static final String FIELD_DATE = "date";
	public static final String FIELD_YEAR = "year";
	public static final String FIELD_PLACE = "place";
	public static final String FIELD_REPOSITORY = "repository";
	public static final String FIELD_LOCATOR = "locator";

	private static final String PREFIX = "cite.";
	private static final long RECHECK_MILLIS = 2_000L;

	/** The families of kinds: the kinds that share a template. */
	private static final Map<String, String> FAMILY = new HashMap<>();
	private static final Map<String, Forms> BUILT_IN = new LinkedHashMap<>();

	static{
		for(final String kind : new String[]{SourceReader.ENUM_KIND_CHURCH_REGISTER, SourceReader.ENUM_KIND_CIVIL_REGISTRATION,
				SourceReader.ENUM_KIND_CEMETERY_RECORD})
			FAMILY.put(kind, "register");
		for(final String kind : new String[]{SourceReader.ENUM_KIND_DEED, SourceReader.ENUM_KIND_WILL_PROBATE, SourceReader.ENUM_KIND_COURT_RECORD,
				SourceReader.ENUM_KIND_MILITARY_RECORD, SourceReader.ENUM_KIND_SCHOOL_RECORD, SourceReader.ENUM_KIND_IMMIGRATION,
				SourceReader.ENUM_KIND_IDENTIFICATION})
			FAMILY.put(kind, "certificate");
		for(final String kind : new String[]{SourceReader.ENUM_KIND_MANUSCRIPT, SourceReader.ENUM_KIND_DIARY, SourceReader.ENUM_KIND_CORRESPONDENCE})
			FAMILY.put(kind, "manuscript");
		FAMILY.put(SourceReader.ENUM_KIND_BOOK, "book");
		FAMILY.put(SourceReader.ENUM_KIND_COMPILATION, "book");
		FAMILY.put(SourceReader.ENUM_KIND_CENSUS, "census");
		FAMILY.put(SourceReader.ENUM_KIND_WEBSITE, "website");

		BUILT_IN.put("book", new Forms("[{author}, ]*{title}*[ ({place}: {publisher}, {year})][, {locator}].",
			"[{author}, ]*{title}*[, {locator}].",
			"[{author}. ]*{title}*.[ {place}.][ {publisher}.][ {year}.]"));
		BUILT_IN.put("register", new Forms("*{title}*[, {place}][ ({date})][, {locator}][; {repository}].",
			"*{title}*[, {locator}].",
			"*{title}*.[ {place}.][ {repository}.]"));
		BUILT_IN.put("census", new Forms("*{title}*[, {place}][, {year}][, {locator}][; {repository}].",
			"*{title}*[ {year}][, {locator}].",
			"*{title}*.[ {place}.][ {year}.][ {repository}.]"));
		BUILT_IN.put("certificate", new Forms("[{author}, ]{title}[, {date}][, {place}][, {locator}][; {repository}].",
			"{title}[, {date}][, {locator}].",
			"[{author}. ]{title}.[ {date}.][ {repository}.]"));
		BUILT_IN.put("website", new Forms("[{author}, ]\"{title}\"[, {publisher}][, {date}][, {locator}].",
			"[{author}, ]\"{title}\"[, {locator}].",
			"[{author}. ]\"{title}\".[ {publisher}.][ {date}.]"));
		BUILT_IN.put("manuscript", new Forms("[{author}, ]*{title}*[, {date}][, {place}][, {locator}][; {repository}].",
			"*{title}*[, {date}][, {locator}].",
			"[{author}. ]*{title}*.[ {date}.][ {repository}.]"));
	}

	private static final Object LOCK = new Object();
	private static CitationForms cached;
	private static long checkedAt;
	private static long fileStamp;


	private final Map<String, Forms> userForms;


	/**
	 * The three forms of a kind of source.
	 *
	 * @param footnote	The footnote (the first citation of a source in a text), {@code null} if the kind has none.
	 * @param shortNote	The short footnote (the next ones).
	 * @param bibliography	The entry of the bibliography.
	 */
	public record Forms(String footnote, String shortNote, String bibliography){}

	/** The form asked. */
	public enum Form{
		FOOTNOTE, SHORT_FOOTNOTE, BIBLIOGRAPHY
	}


	private CitationForms(final Map<String, Forms> userForms){
		this.userForms = userForms;
	}


	/** @return	The common templates only. */
	public static CitationForms builtIn(){
		return new CitationForms(Map.of());
	}

	/** @return	The templates, with the ones of the file of the user (read again when the file changes). */
	public static CitationForms current(){
		synchronized(LOCK){
			final long now = System.currentTimeMillis();
			if(cached != null && now - checkedAt < RECHECK_MILLIS)
				return cached;

			final Path file = AppPreferences.filePath()
				.resolveSibling(FILE_NAME);
			final long stamp = stampOf(file);
			if(cached == null || stamp != fileStamp){
				cached = load(file);
				fileStamp = stamp;
			}
			checkedAt = now;
			return cached;
		}
	}

	private static long stampOf(final Path file){
		try{
			return (Files.isRegularFile(file)? Files.getLastModifiedTime(file).toMillis(): -1L);
		}
		catch(final IOException ignored){
			return -1L;
		}
	}

	/**
	 * @param file	The file of the user (it does not need to exist).
	 * @return	The common templates and the ones in the file.
	 */
	public static CitationForms load(final Path file){
		if(file == null || !Files.isRegularFile(file))
			return builtIn();

		final Properties properties = new Properties();
		try(final InputStream stream = Files.newInputStream(file); final Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)){
			properties.load(reader);
		}
		catch(final IOException | IllegalArgumentException ignored){
			return builtIn();
		}
		return parse(properties);
	}

	/** @return	The templates the properties describe, over the common ones. */
	public static CitationForms parse(final Properties properties){
		final Map<String, String[]> user = new LinkedHashMap<>();
		for(final String key : properties.stringPropertyNames()){
			if(!key.startsWith(PREFIX))
				continue;

			final String rest = key.substring(PREFIX.length());
			final int dot = rest.lastIndexOf('.');
			if(dot <= 0)
				continue;

			final String id = rest.substring(0, dot).toLowerCase(java.util.Locale.ROOT);
			final int slot = switch(rest.substring(dot + 1).toLowerCase(java.util.Locale.ROOT)){
				case "footnote" -> 0;
				case "short" -> 1;
				case "bibliography" -> 2;
				default -> -1;
			};
			final String value = StringUtils.trimToNull(properties.getProperty(key));
			if(slot >= 0 && value != null)
				user.computeIfAbsent(id, k -> new String[3])[slot] = value;
		}

		final Map<String, Forms> forms = new LinkedHashMap<>();
		for(final Map.Entry<String, String[]> entry : user.entrySet()){
			//(a form the user does not give is the common one of the family, if there is)
			final Forms base = BUILT_IN.get(entry.getKey());
			final String[] v = entry.getValue();
			forms.put(entry.getKey(), new Forms(
				(v[0] != null? v[0]: (base != null? base.footnote(): null)),
				(v[1] != null? v[1]: (base != null? base.shortNote(): null)),
				(v[2] != null? v[2]: (base != null? base.bibliography(): null))));
		}
		return new CitationForms(forms);
	}


	/**
	 * @param source	A source.
	 * @return	The templates of its kind (the kind of the source, else the one its media type says), {@code null} if the kind has none.
	 */
	public Forms formsOf(final FLEFRecord source){
		final String kind = StringUtils.defaultString(SourceReader.extractKind(source)).strip().toLowerCase(java.util.Locale.ROOT);
		Forms forms = lookup(kind);
		if(forms == null && kind.isEmpty())
			forms = lookup(switch(StringUtils.defaultString(FLEFRecordHelper.getChildValue(source, SourceReader.TAG_MEDIA_TYPE)).strip()
					.toLowerCase(java.util.Locale.ROOT)){
				case SourceReader.ENUM_MEDIA_TYPE_BOOK -> "book";
				case SourceReader.ENUM_MEDIA_TYPE_ELECTRONIC -> "website";
				case SourceReader.ENUM_MEDIA_TYPE_MANUSCRIPT -> "manuscript";
				default -> StringUtils.EMPTY;
			});
		return forms;
	}

	private Forms lookup(final String kind){
		if(kind.isEmpty())
			return null;

		final String family = FAMILY.get(kind);
		Forms forms = userForms.get(kind);
		if(forms == null && family != null)
			forms = userForms.get(family);
		if(forms == null)
			forms = BUILT_IN.get(family != null? family: kind);
		return forms;
	}

	/**
	 * @param source	A source.
	 * @param form	The form.
	 * @param locator	Where in the source (may be {@code null}).
	 * @param model	The model (to name the repository), {@code null} to leave the repository out.
	 * @return	The citation written as the template of the kind of the source says, in the markup of the reports; {@code null} if the kind
	 * 	has no template for the form.
	 */
	public String render(final FLEFRecord source, final Form form, final String locator, final FLEFModel model){
		return render(source, form, locator, model, null);
	}

	/** As {@link #render(FLEFRecord, Form, String, FLEFModel)}, with the year given (it can have a letter: {@code 1850a}). */
	public String render(final FLEFRecord source, final Form form, final String locator, final FLEFModel model, final String year){
		final Forms forms = formsOf(source);
		if(forms == null)
			return null;

		final String template = switch(form){
			case FOOTNOTE -> forms.footnote();
			case SHORT_FOOTNOTE -> forms.shortNote();
			case BIBLIOGRAPHY -> forms.bibliography();
		};
		if(template == null)
			return null;

		final Map<String, String> values = new HashMap<>();
		values.put(FIELD_AUTHOR, ReportFormatters.firstValue(source, SourceReader.TAG_AUTHOR));
		values.put(FIELD_TITLE, StringUtils.defaultIfBlank(SourceReader.extractPrimaryTitle(source), source.getId()));
		values.put(FIELD_PUBLISHER, FLEFRecordHelper.getChildValue(source, SourceReader.TAG_PUBLISHER));
		values.put(FIELD_DATE, DateService.getDateDisplayText(source));
		values.put(FIELD_YEAR, (year != null? year: DateService.getYearDisplayText(source)));
		values.put(FIELD_PLACE, placeOf(source, model));
		values.put(FIELD_REPOSITORY, repositoryOf(source, model));
		values.put(FIELD_LOCATOR, (form == Form.BIBLIOGRAPHY? null: locator));
		return fill(template, values);
	}

	private static String placeOf(final FLEFRecord source, final FLEFModel model){
		try{
			return (model != null? io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader.extractPlace(source, model): null);
		}
		catch(final RuntimeException e){
			LOGGER.debug("The place of the citation of {} cannot be read: {}", source.getId(), e.toString());
			return null;
		}
	}

	private static String repositoryOf(final FLEFRecord source, final FLEFModel model){
		if(model == null)
			return null;

		for(final FLEFRecord citation : FLEFRecordHelper.findChildren(source, SourceReader.TAG_REPOSITORY)){
			final FLEFRecord repository = model.getRecordById(FLEFRecordHelper.getChildValue(citation, RepositoryCitationReader.TAG_REPOSITORY));
			if(repository != null)
				return StringUtils.trimToNull(SourceHelper.repositoryName(repository));
		}
		return null;
	}


	/**
	 * @param template	A template.
	 * @param values	The values of the fields (a missing or blank one is empty).
	 * @return	The text the template makes.
	 */
	public static String fill(final String template, final Map<String, String> values){
		final int[] position = {0};
		return StringUtils.normalizeSpace(part(template, position, values, false).text());
	}

	/** What a part of a template wrote, and whether a field was in it and whether one was empty. */
	private record Written(String text, boolean hasField, boolean anyFilled, boolean missing){}

	private static Written part(final String template, final int[] position, final Map<String, String> values, final boolean inGroup){
		final StringBuilder sb = new StringBuilder(template.length() + 32);
		boolean hasField = false;
		boolean anyFilled = false;
		boolean missing = false;
		while(position[0] < template.length()){
			final char c = template.charAt(position[0]);
			if(c == ']' && inGroup){
				position[0] ++;
				break;
			}
			if(c == '['){
				position[0] ++;
				final Written inner = part(template, position, values, true);
				hasField |= inner.hasField();
				anyFilled |= inner.anyFilled();
				//(an optional part that has no field is plain text, and always written)
				if(!inner.hasField() || (!inner.missing() && inner.anyFilled()))
					sb.append(inner.text());
			}
			else if(c == '{'){
				final int end = template.indexOf('}', position[0]);
				if(end < 0){
					sb.append(template, position[0], template.length());
					position[0] = template.length();
					break;
				}

				final String name = template.substring(position[0] + 1, end).strip().toLowerCase(java.util.Locale.ROOT);
				final String value = StringUtils.trimToNull(values.get(name));
				hasField = true;
				if(value == null)
					missing = true;
				else{
					anyFilled = true;
					sb.append(value);
				}
				position[0] = end + 1;
			}
			else{
				sb.append(c);
				position[0] ++;
			}
		}
		return new Written(sb.toString(), hasField, anyFilled, missing);
	}

}

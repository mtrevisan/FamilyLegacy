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
package io.github.mtrevisan.familylegacy.search.strategies;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import io.github.mtrevisan.familylegacy.search.SearchStrategy;
import org.apache.commons.lang3.StringUtils;

import java.util.Set;
import java.util.function.Predicate;


/**
 * Search strategy for Extract records: the transcriptions, translations, summaries and excerpts of a source.
 * <p>
 * Supports filtering by the source the extract belongs to, by its type (verbatim, summarized, ...) and by its locale. The text typed
 * in the search box is matched against the whole text and the remarks of the extract, and against the titles of its source (see
 * {@code SearchService}), not only against the shortened text that the list shows.
 */
public class ExtractSearchStrategy implements SearchStrategy{

	/** The longest text of an extract shown in the list. */
	private static final int MAX_SHOWN_TEXT = 100;


	@Override
	public Predicate<FLEFRecord> buildPredicate(final SearchCriteria criteria, final FLEFModel model){
		final String source = criteria.getFilterFor(ExtractReader.TAG_SOURCE);
		final String type = criteria.getFilterFor(ExtractReader.TAG_TYPE);
		final String locale = criteria.getFilterFor(ExtractReader.TAG_LOCALE);
		final Set<SearchMode> modes = criteria.modes();

		return extract -> {
			if(StringUtils.isNotEmpty(source)){
				final FLEFRecord sourceRecord = model.getRecordById(ExtractReader.extractSource(extract));
				if(sourceRecord == null || !SearchHelper.matches(RecordDisplay.describe(sourceRecord, model), source, modes))
					return false;
			}

			if(StringUtils.isNotEmpty(type)){
				final String extractType = ExtractReader.extractType(extract);
				if(extractType == null || !SearchHelper.matches(extractType + ' ' + I18N.t("enum.extract_type." + extractType, extractType), type, modes))
					return false;
			}

			if(StringUtils.isNotEmpty(locale)){
				final String extractLocale = ExtractReader.extractLocale(extract);
				return (extractLocale != null && SearchHelper.matches(extractLocale, locale, modes));
			}

			return true;
		};
	}

	/** The locale, the start of the text, the type and the source of the extract: {@code [la] Anno domini 1723 ... (verbatim) – Parish register}. */
	@Override
	public String getDisplayText(final FLEFRecord record, final FLEFModel model){
		final StringBuilder sb = new StringBuilder();
		final String locale = ExtractReader.extractLocale(record);
		if(StringUtils.isNotEmpty(locale))
			sb.append('[')
				.append(locale)
				.append("] ");

		final String text = ExtractReader.extractText(record);
		sb.append(StringUtils.isNotEmpty(text)
			? StringUtils.abbreviate(StringUtils.normalizeSpace(text), MAX_SHOWN_TEXT)
			: '[' + StringUtils.defaultString(record.getId()) + ']');

		final String type = ExtractReader.extractType(record);
		if(StringUtils.isNotEmpty(type))
			sb.append(" (")
				.append(I18N.t("enum.extract_type." + type, type))
				.append(')');

		final FLEFRecord source = model.getRecordById(ExtractReader.extractSource(record));
		if(source != null)
			sb.append(" – ")
				.append(RecordDisplay.describe(source, model));
		return sb.toString();
	}

}

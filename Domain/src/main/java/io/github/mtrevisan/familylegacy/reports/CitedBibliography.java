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
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateService;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * The bibliography at the end of a report: the sources that the texts of the report cite (a note that links to the record of a source), one
 * entry for each. Two styles, the {@linkplain CitationStyle style of the citations} of the report:
 * <ul>
 *   <li>numbered: the entries are numbered as the texts number them (in the order of the first citation), and have the author, the title (in
 *   italics), the publisher and the date; the citation in the text is {@code [3]};</li>
 *   <li>author and year: the entries are in alphabetical order, and have the author, the year, the title (in italics) and the publisher; the
 *   citation in the text is {@code (Rossi 1850)}, with a letter after the year ({@code 1850a}, {@code 1850b}) when two sources of the same author
 *   are of the same year.</li>
 * </ul>
 * An entry is a heading of the last level that carries its anchor ({@code [B1]}, at the end as the record identifiers are in the headings), so that
 * the citation in the text is a link to it (the brackets are outside the link, as the renderers that share the markup do not take a bracket
 * inside the text of a link). Under an entry, the records whose notes cite the source ({@code Cited in: ...}), with a link to their section where
 * the report has one, and the places of their texts that cite it (links to the paragraphs: {@code (1, 2)}). A report whose texts cite no source
 * has none. (The bibliography of the whole file is {@link FullBibliographyGenerator}.)
 */
final class CitedBibliography{

	/** The level of an entry: the deepest, that has the smallest type and is not in a table of contents. */
	private static final int ENTRY_LEVEL = 6;
	/** The identifier of a record in a heading: {@code [I12]}. */
	private static final Pattern RECORD_ID = Pattern.compile("\\[([A-Za-z]+\\d+)\\]");
	/** A link to an entry of the bibliography: the text of the link is the first group, the number of the entry the second. */
	private static final Pattern ENTRY_LINK = Pattern.compile("\\[([^\\[\\]]*)\\]\\(@B(\\d{1,9})@\\)");


	private CitedBibliography(){}


	/**
	 * What a source is in the bibliography: the author and the year of the citation (author and year style) and the number of its citation.
	 *
	 * @param number	The number of the source: the order it was first cited.
	 * @param source	The record.
	 * @param author	What stands for the author: the author, else the title, else the identifier.
	 * @param hasAuthor	Whether the author is the author of the source (the title stands for it otherwise).
	 * @param year	The year with a letter if two sources of the author are of the same year ({@code 1850a}), {@code n.d.} if it has none.
	 */
	private record Entry(int number, FLEFRecord source, String author, boolean hasAuthor, String year){

		/** @return	The citation in the author and year style: {@code Rossi 1850a}. */
		String label(){
			return author + " " + year;
		}

	}


	/**
	 * @param document	The report.
	 * @param cited	The sources its texts cite (only the ones the privacy policy shows were collected), and who cites them.
	 * @param model	The model.
	 * @param config	The options of the report.
	 * @return	The report followed by its bibliography, or the report as it is if it cites no source.
	 */
	static ReportDocument appendTo(final ReportDocument document, final CitedSources.Scope cited, final FLEFModel model, final ReportConfig config){
		final CitationStyle style = config.citationStyle();
		//(the sources are numbered in the order of the pages: the numbers written while the texts were written follow the order they were found)
		final List<ReportSection> ordered = renumbered(document.sections(), cited, style);
		final ReportLabels labels = new ReportLabels(config.language(), config.dateFormat());
		final List<ReportSection> bibliography = sectionsOf(cited, model, labels, anchorsOf(ordered), style);
		if(bibliography.isEmpty())
			return document;

		final List<ReportSection> sections = new ArrayList<>(relabel(ordered, cited, model, style, labels));
		sections.addAll(bibliography);
		return new ReportDocument(document.title(), document.subtitle(), sections, document.language(), document.contentsTitle());
	}

	/**
	 * @param anchors	The identifiers of the records that have a section in the report (see {@link #anchorsOf(List)}): the entry links to the ones of
	 * 	the records that cite the source, and only names the others.
	 * @return	The heading and the entries of the bibliography of the sources, in the language of the labels; none if no source is.
	 */
	static List<ReportSection> sectionsOf(final CitedSources.Scope cited, final FLEFModel model, final ReportLabels labels, final Set<String> anchors,
			final CitationStyle style){
		final List<Entry> entries = entriesOf(cited.ids(), model, labels.sections().noYear());
		if(style == CitationStyle.AUTHOR_YEAR)
			entries.sort(Comparator.comparing(Entry::label, ReportCollation.of(labels.language().locale()))
				.thenComparing(entry -> StringUtils.defaultString(SourceReader.extractPrimaryTitle(entry.source())))
				.thenComparingInt(Entry::number));

		final List<ReportSection> sections = new ArrayList<>(entries.size() + 1);
		for(final Entry entry : entries){
			final String text = (style == CitationStyle.AUTHOR_YEAR? entryOf(entry): numberOf(entry.number()) + " " + entryOf(entry.source()));
			sections.add(new ReportSection.Heading(ENTRY_LEVEL, text + " [" + anchorOf(entry.number()) + "]"));
			final String citedIn = citedIn(cited.ownersOf(entry.source().getId()), anchors);
			if(!citedIn.isEmpty())
				sections.add(new ReportSection.Paragraph("*" + labels.sections().citedIn() + ":* " + citedIn));
		}
		if(sections.isEmpty())
			return List.of();

		sections.addFirst(new ReportSection.Heading(1, labels.sections().fullBibliographyTitle()));
		return sections;
	}

	/**
	 * Numbers the sources in the order they are cited in the sections, that is the order of the pages (the numbers of the texts were given while they were
	 * written, that can be in another order: a note that goes to a section of the end is written before the text that follows it).
	 *
	 * @param cited	The sources cited: they are put in the new order.
	 * @return	The sections with the links to the entries that have the new numbers (and, in the numbered style, the number as the text of the link).
	 */
	static List<ReportSection> renumbered(final List<ReportSection> sections, final CitedSources.Scope cited, final CitationStyle style){
		final Set<String> appearance = new LinkedHashSet<>();
		for(final ReportSection section : sections)
			for(final String text : textsOf(section)){
				final Matcher matcher = ENTRY_LINK.matcher(text);
				while(matcher.find()){
					final int number = Integer.parseInt(matcher.group(2));
					if(number >= 1 && number <= cited.ids().size())
						appearance.add(cited.ids().get(number - 1));
				}
			}

		final Map<Integer, Integer> changed = cited.reorder(new ArrayList<>(appearance));
		if(changed.isEmpty())
			return sections;

		final List<ReportSection> renumbered = new ArrayList<>(sections.size());
		for(final ReportSection section : sections)
			renumbered.add(mapTexts(section, text -> renumber(text, changed, style)));
		return renumbered;
	}

	private static String renumber(final String text, final Map<Integer, Integer> changed, final CitationStyle style){
		if(!text.contains("(@B"))
			return text;

		final Matcher matcher = ENTRY_LINK.matcher(text);
		final StringBuilder sb = new StringBuilder(text.length());
		while(matcher.find()){
			final int number = Integer.parseInt(matcher.group(2));
			final Integer now = changed.get(number);
			final String label = (now != null && style == CitationStyle.NUMBERED? String.valueOf(now): matcher.group(1));
			matcher.appendReplacement(sb, Matcher.quoteReplacement(now != null? "[" + label + "](@B" + now + "@)": matcher.group()));
		}
		matcher.appendTail(sb);
		return sb.toString();
	}

	/** @return	The texts of a section where a citation can be. */
	static List<String> textsOf(final ReportSection section){
		return switch(section){
			case ReportSection.Paragraph paragraph -> List.of(paragraph.text());
			case ReportSection.BulletList list -> list.items();
			case ReportSection.NumberedList list -> list.items();
			case ReportSection.Quote quote -> List.of(quote.text());
			case ReportSection.Heading heading -> List.of(heading.text());
			case ReportSection.Footnotes footnotes -> footnotes.notes();
			case ReportSection.Table table -> table.rows().stream()
				.flatMap(List::stream)
				.toList();
			default -> List.of();
		};
	}

	/** @return	The section with its texts changed by the function (the other sections as they are). */
	private static ReportSection mapTexts(final ReportSection section, final UnaryOperator<String> change){
		return switch(section){
			case ReportSection.Paragraph paragraph -> new ReportSection.Paragraph(change.apply(paragraph.text()));
			case ReportSection.BulletList list -> new ReportSection.BulletList(list.items().stream()
				.map(change)
				.toList());
			case ReportSection.NumberedList list -> new ReportSection.NumberedList(list.items().stream()
				.map(change)
				.toList(), list.start());
			case ReportSection.Quote quote -> new ReportSection.Quote(change.apply(quote.text()));
			case ReportSection.Footnotes footnotes -> new ReportSection.Footnotes(footnotes.heading(), footnotes.notes().stream()
				.map(change)
				.toList());
			case ReportSection.Table table -> new ReportSection.Table(table.headers(), table.rows().stream()
				.map(row -> row.stream()
					.map(change)
					.toList())
				.toList(), table.alignments());
			default -> section;
		};
	}

	/**
	 * @return	The sections with the citations of the sources written as the bibliography has them: in the author and year style the letter that tells two
	 * 	sources of the same author and year apart is known only when every source is (the texts were written with the author and the year alone); the
	 * 	numbered style needs nothing, and the sections are as they were.
	 */
	static List<ReportSection> relabel(final List<ReportSection> sections, final CitedSources.Scope cited, final FLEFModel model, final CitationStyle style,
			final ReportLabels reportLabels){
		if(style != CitationStyle.AUTHOR_YEAR)
			return sections;

		final Map<Integer, String> labels = new LinkedHashMap<>();
		for(final Entry entry : entriesOf(cited.ids(), model, reportLabels.sections().noYear()))
			labels.put(entry.number(), entry.label());

		final List<ReportSection> relabeled = new ArrayList<>(sections.size());
		for(final ReportSection section : sections)
			relabeled.add(mapTexts(section, text -> relabel(text, labels)));
		return relabeled;
	}

	private static String relabel(final String text, final Map<Integer, String> labels){
		if(!text.contains("(@B"))
			return text;

		final Matcher matcher = ENTRY_LINK.matcher(text);
		final StringBuilder sb = new StringBuilder(text.length());
		while(matcher.find()){
			final String label = labels.get(Integer.parseInt(matcher.group(2)));
			matcher.appendReplacement(sb, Matcher.quoteReplacement(label != null? "[" + label + "](@B" + matcher.group(2) + "@)": matcher.group()));
		}
		matcher.appendTail(sb);
		return sb.toString();
	}

	/** @return	The sources cited, in the order they were cited, with what the author and year style needs of each. */
	private static List<Entry> entriesOf(final List<String> sourceIds, final FLEFModel model, final String noYear){
		final List<Entry> entries = new ArrayList<>(sourceIds.size());
		final Map<String, List<Integer>> sameAuthorAndYear = new LinkedHashMap<>();
		for(int i = 0; i < sourceIds.size(); i ++){
			final FLEFRecord source = model.getRecordById(sourceIds.get(i));
			//(the number is the one of the texts, also if a source is no more there)
			if(source == null)
				continue;

			final String author = ReportFormatters.firstValue(source, SourceReader.TAG_AUTHOR);
			final String title = SourceReader.extractPrimaryTitle(source);
			final boolean hasAuthor = StringUtils.isNotBlank(author);
			final String name = ReportFormatters.escape((hasAuthor? author: StringUtils.defaultIfBlank(title, source.getId())).strip());
			final String year = DateService.getYearDisplayText(source);
			final String shownYear = (StringUtils.isNotBlank(year)? year.strip(): noYear);
			entries.add(new Entry(i + 1, source, name, hasAuthor, shownYear));
			if(StringUtils.isNotBlank(year))
				sameAuthorAndYear.computeIfAbsent(name + " " + shownYear, key -> new ArrayList<>())
					.add(entries.size() - 1);
		}

		//two sources of the same author and year are told apart by a letter after the year, in the order of their titles
		for(final List<Integer> group : sameAuthorAndYear.values()){
			if(group.size() < 2)
				continue;

			group.sort(Comparator.comparing(index -> StringUtils.defaultString(SourceReader.extractPrimaryTitle(entries.get(index).source())).toLowerCase(Locale.ROOT)));
			for(int i = 0; i < group.size(); i ++){
				final Entry entry = entries.get(group.get(i));
				entries.set(group.get(i), new Entry(entry.number(), entry.source(), entry.author(), entry.hasAuthor(), entry.year() + letters(i)));
			}
		}
		return entries;
	}

	/** @return	The letters that tell the sources of the same author and year apart: a, b, ... z, aa, ab, ... (never repeated). */
	private static String letters(final int index){
		final StringBuilder sb = new StringBuilder();
		int n = index;
		do{
			sb.insert(0, (char)('a' + n % 26));
			n = n / 26 - 1;
		}while(n >= 0);
		return sb.toString();
	}

	/** @return	The records whose notes cite a source: a link to their section where the report has one, their name where it has not. */
	private static String citedIn(final Map<String, CitedSources.Citing> owners, final Set<String> anchors){
		final List<String> items = new ArrayList<>(owners.size());
		for(final Map.Entry<String, CitedSources.Citing> owner : owners.entrySet()){
			final String name = ReportFormatters.escape(owner.getValue().label());
			final String record = (anchors.contains(owner.getKey())? "[" + name + "](@" + owner.getKey() + "@)": name);
			items.add(record + places(owner.getValue().anchors()));
		}
		return String.join(", ", items);
	}

	/** @return	The places of the texts of a record that cite the source, as links ({@code  (1, 2)}); nothing if the record has none. */
	private static String places(final List<String> anchors){
		if(anchors.isEmpty())
			return StringUtils.EMPTY;

		final List<String> links = new ArrayList<>(anchors.size());
		for(int i = 0; i < anchors.size(); i ++)
			links.add("[" + (i + 1) + "](@" + anchors.get(i) + "@)");
		return " (" + String.join(", ", links) + ")";
	}

	/** @return	The identifiers of the records that have a section in the sections: the ones the headings carry ({@code Name [I12]}), where the links point. */
	static Set<String> anchorsOf(final List<ReportSection> sections){
		final Set<String> anchors = new HashSet<>();
		for(final ReportSection section : sections)
			if(section instanceof ReportSection.Heading(int level, String text)){
				final Matcher matcher = RECORD_ID.matcher(text);
				while(matcher.find())
					anchors.add(matcher.group(1));
			}
		return anchors;
	}

	/** @return	The number of a citation as the bibliography writes it: {@code [3]}. */
	static String numberOf(final int number){
		return "[" + number + "]";
	}

	/** @return	The name of the anchor of an entry: {@code B3} (a record identifier is a letter and a number, so is it; no record has the letters {@code B}). */
	static String anchorOf(final int number){
		return "B" + number;
	}

	/**
	 * @param number	The number of the source.
	 * @param source	The source.
	 * @param labels	The labels of the language of the report (for the text of a source with no year).
	 * @return	The citation of a source as the texts write it: a link to its entry, {@code [[3](@B3@)]} (numbered) or {@code ([Rossi 1850](@B3@))} (author
	 * 	and year, before the letter after the year is known).
	 */
	static String markerOf(final CitationStyle style, final int number, final FLEFRecord source, final ReportLabels labels){
		if(style == CitationStyle.AUTHOR_YEAR)
			return "([" + shortLabelOf(source, labels.sections().noYear()) + "](@" + anchorOf(number) + "@))";
		return "[[" + number + "](@" + anchorOf(number) + "@)]";
	}

	/** @return	The author and the year of a source, as the texts cite it before the sources that need a letter are known. */
	private static String shortLabelOf(final FLEFRecord source, final String noYear){
		final String author = ReportFormatters.firstValue(source, SourceReader.TAG_AUTHOR);
		final String title = SourceReader.extractPrimaryTitle(source);
		final String name = (StringUtils.isNotBlank(author)? author: StringUtils.defaultIfBlank(title, source.getId())).strip();
		final String year = DateService.getYearDisplayText(source);
		return ReportFormatters.escape(name) + " " + (StringUtils.isNotBlank(year)? year.strip(): noYear);
	}

	/** @return	The entry of a source in the numbered style: {@code Author. *Title*. Publisher. Date.} (what the source has). */
	static String entryOf(final FLEFRecord source){
		final String form = CitationForms.current()
			.render(source, CitationForms.Form.BIBLIOGRAPHY, null, null);
		if(form != null)
			return form;

		final List<String> parts = new ArrayList<>(4);
		addIfPresent(parts, ReportFormatters.firstValue(source, SourceReader.TAG_AUTHOR), false);
		final String title = SourceReader.extractPrimaryTitle(source);
		addIfPresent(parts, (title != null? title: source.getId()), true);
		addIfPresent(parts, FLEFRecordHelper.getChildValue(source, SourceReader.TAG_PUBLISHER), false);
		addIfPresent(parts, DateService.getDateDisplayText(source), false);
		return String.join(" ", parts);
	}

	/** @return	The entry of a source in the author and year style: {@code Author. 1850a. *Title*. Publisher.} (what the source has). */
	private static String entryOf(final Entry entry){
		final String form = CitationForms.current()
			.render(entry.source(), CitationForms.Form.BIBLIOGRAPHY, null, null, entry.year());
		if(form != null)
			return form;

		final List<String> parts = new ArrayList<>(4);
		addIfPresent(parts, entry.author(), false);
		addIfPresent(parts, entry.year(), false);
		final String title = SourceReader.extractPrimaryTitle(entry.source());
		//(when the title stands for the author it is not said twice)
		if(entry.hasAuthor())
			addIfPresent(parts, (title != null? title: entry.source().getId()), true);
		addIfPresent(parts, FLEFRecordHelper.getChildValue(entry.source(), SourceReader.TAG_PUBLISHER), false);
		return String.join(" ", parts);
	}

	private static void addIfPresent(final List<String> parts, final String value, final boolean italic){
		if(StringUtils.isBlank(value))
			return;

		final String text = ReportFormatters.escape(value.strip());
		final String sentence = (italic? "*" + text + "*": text);
		parts.add(Strings.CS.endsWithAny(text, ".", "!", "?")? sentence: sentence + ".");
	}

}

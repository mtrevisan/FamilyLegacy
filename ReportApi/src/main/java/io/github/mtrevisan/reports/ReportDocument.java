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
package io.github.mtrevisan.reports;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;


/**
 * A report: its title, the sections, and the language it is written in.
 * <p>
 * In the formats that have pages (PDF, Word), the title (with the subtitle and the cover text of the layout) is at the top of the first
 * page and the table of contents follows it; a {@link ReportSection.PageBreak} as the very first section puts the title alone on the
 * first page (a cover), and the table of contents starts on the next one.
 * </p>
 *
 * @param title	The title.
 * @param subtitle	The subtitle (can be {@code null}).
 * @param sections	The sections, in order.
 * @param language	The language of the text, as a BCP 47 tag ({@code "it"}, {@code "zh-CN"}); {@code "en"} if {@code null} or blank.
 * @param contentsTitle	The title of the table of contents, in that language; {@code "Contents"} if {@code null} or blank.
 */
public record ReportDocument(String title, String subtitle, List<ReportSection> sections, String language, String contentsTitle){

	public static final String DEFAULT_LANGUAGE = "en";
	private static final String DEFAULT_CONTENTS_TITLE = "Contents";
	/** The languages that are written from right to left. */
	private static final Set<String> RIGHT_TO_LEFT = Set.of("ar", "he", "fa", "ur", "yi", "ps", "sd", "ug", "dv", "ckb", "syr", "ks");
	/** The scripts that are written from right to left, for a language that has more than one ({@code "pa-Arab"}). */
	private static final Set<String> RIGHT_TO_LEFT_SCRIPTS = Set.of("Arab", "Hebr", "Thaa", "Syrc", "Nkoo", "Adlm", "Rohg");


	public ReportDocument{
		sections = (sections == null? List.of(): List.copyOf(sections));
		language = (language == null || language.isBlank()? DEFAULT_LANGUAGE: language.strip());
		contentsTitle = (contentsTitle == null || contentsTitle.isBlank()? DEFAULT_CONTENTS_TITLE: contentsTitle.strip());
	}

	/** A report in English. */
	public ReportDocument(final String title, final String subtitle, final List<ReportSection> sections){
		this(title, subtitle, sections, DEFAULT_LANGUAGE, DEFAULT_CONTENTS_TITLE);
	}


	/**
	 * @return	The document with its footnotes written as sections where they are (for the formats that have no foot of a page); the document itself
	 * 	if it has none.
	 */
	public ReportDocument withFootnotesListed(){
		if(sections.stream().noneMatch(ReportSection.Footnotes.class::isInstance))
			return this;

		final List<ReportSection> listed = new ArrayList<>(sections.size() + 8);
		for(final ReportSection section : sections)
			if(section instanceof ReportSection.Footnotes footnotes)
				listed.addAll(footnotes.listed());
			else
				listed.add(section);
		return new ReportDocument(title, subtitle, listed, language, contentsTitle);
	}

	/** @return	Whether the language is written from right to left. */
	public boolean isRightToLeft(){
		return isRightToLeft(Locale.forLanguageTag(language));
	}

	/** @return	Whether the locale is written from right to left. */
	public static boolean isRightToLeft(final Locale locale){
		if(RIGHT_TO_LEFT_SCRIPTS.contains(locale.getScript()))
			return true;
		//a language written from right to left in its usual script, unless the tag says another one
		return (locale.getScript().isEmpty() && RIGHT_TO_LEFT.contains(locale.getLanguage()));
	}

}

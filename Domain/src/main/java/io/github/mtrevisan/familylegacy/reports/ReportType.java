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

import java.util.Locale;


/**
 * Enumerates all supported report types along with their human-readable title; what each one does is in its {@link ReportDefinition}
 * (the table is {@link ReportDefinitions}).
 */
public enum ReportType{

	ANCESTOR,
	DESCENDANT,
	GROUP,
	FAMILY_GROUP_SHEET,
	END_OF_LINE,
	INDIVIDUAL,
	RELATIONSHIP,
	PLACE,
	SOURCE,
	RESEARCH_QUESTION,
	GPS_PROOF,
	BIBLIOGRAPHY,
	RESEARCH_PROGRESS,
	FULL_BIBLIOGRAPHY,
	FAMILY_BOOK,
	TO_VERIFY,
	TAGGED_RECORDS,
	CONFLICTS,
	SURNAMES,
	IDENTITY_HYPOTHESES,
	PEDIGREE_COLLAPSE,
	KINSHIP,
	FAN,
	STORIES_BOOK,
	DATABASE_SUMMARY;


	/** @return	Everything that makes the report what it is: what it is about, its generator, its options. */
	public ReportDefinition definition(){
		return ReportDefinitions.of(this);
	}

	/** @return	What the report is about: the kind of record it needs as subject, or the whole file. */
	public ReportSubject subject(){
		return definition().subject();
	}

	/** @return	Whether the report is about the whole file, not about a record. */
	public boolean isGlobal(){
		return (subject() == ReportSubject.WHOLE_FILE);
	}

	/** @return	Whether the report can be about a record but does not need one (without it, it is about the whole file). */
	public boolean isSubjectOptional(){
		return (subject() == ReportSubject.OPTIONAL_RECORD);
	}

	public String getTitle(){
		return I18N.t("enum.report.type." + name().toLowerCase(Locale.ROOT));
	}

}

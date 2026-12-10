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


/**
 * What a {@link ReportType} is about: the kind of record it needs as subject, or none.
 * <p>
 * It is the one place that tells it: the dialogs of the application (the one of a report, the one of a book) ask for the subject from it, so a new
 * report type only says its subject here, in {@link ReportType}.
 * </p>
 */
public enum ReportSubject{

	/** The whole file: there is no subject. */
	WHOLE_FILE,
	INDIVIDUAL,
	GROUP,
	PLACE,
	SOURCE,
	RESEARCH_QUESTION,
	/** The whole file, or only what is about one record (an individual, a group, a place, an event or a source) if one is given. */
	OPTIONAL_RECORD,
	/** Any record the report can make a bibliography or a research progress of (a person, a group or a source). */
	ANY_RECORD

}

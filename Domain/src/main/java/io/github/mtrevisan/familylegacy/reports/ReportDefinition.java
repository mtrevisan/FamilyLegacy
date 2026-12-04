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
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.reports.ReportDocument;

import java.util.Set;
import java.util.function.UnaryOperator;


/**
 * Everything that makes a {@link ReportType} what it is, in one place (the table is {@link ReportDefinitions}): what it is about, which generator
 * writes it, how the options of the user are adapted to it, which options mean something for it.
 *
 * @param subject	What the report is about.
 * @param generator	Writes the document.
 * @param tailoring	Adapts the options chosen by the user to the perspective of the report (the narrative flags it forces).
 * @param notApplicable	Tells the options that change nothing in the report.
 * @param listsSources	Whether the report lists the sources itself, so that it needs no bibliography of the sources its notes cite.
 */
public record ReportDefinition(ReportSubject subject, Generator generator, UnaryOperator<ReportConfig> tailoring, NotApplicable notApplicable,
		boolean listsSources){

	/** Writes the document of a report. */
	@FunctionalInterface
	public interface Generator{

		/**
		 * @param type	The type of the report.
		 * @param model	The model to report on.
		 * @param root	The record the report is about; {@code null} for a report on the whole file.
		 * @param config	The options, already tailored.
		 * @param listener	Told how far the generation is.
		 * @return	The document.
		 */
		ReportDocument generate(ReportType type, FLEFModel model, FLEFRecord root, ReportConfig config, ReportProgressListener listener);

	}


	/** Tells the options that change nothing in a report. */
	@FunctionalInterface
	public interface NotApplicable{

		/**
		 * @param type	The type of the report.
		 * @param root	The record the report is about; {@code null} if not chosen yet.
		 * @return	The options that change nothing in the report.
		 */
		Set<ReportOption> of(ReportType type, FLEFRecord root);

	}

}

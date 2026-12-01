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
package io.github.mtrevisan.familylegacy.ui.tools.reports;

import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.reports.ReportOption;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class ReportOptionLevelsTest{

	@Test
	void theResearchAndContextContentsAreOfferedFromTheirLevel(){
		Assertions.assertEquals(UxLevel.STANDARD, ReportOptionsPanel.minimumLevel(ReportOption.CONTEXT_AND_RESEARCH));
		Assertions.assertEquals(UxLevel.ADVANCED, ReportOptionsPanel.minimumLevel(ReportOption.CULTURAL_NORMS));
		Assertions.assertEquals(UxLevel.ADVANCED, ReportOptionsPanel.minimumLevel(ReportOption.HISTORIC_EVENTS));
		Assertions.assertEquals(UxLevel.ADVANCED, ReportOptionsPanel.minimumLevel(ReportOption.EVIDENCE));
		Assertions.assertEquals(UxLevel.STANDARD, ReportOptionsPanel.minimumLevel(ReportOption.RESEARCH_NOTES));
		Assertions.assertEquals(UxLevel.STANDARD, ReportOptionsPanel.minimumLevel(ReportOption.STORIES));
		Assertions.assertEquals(UxLevel.STANDARD, ReportOptionsPanel.minimumLevel(ReportOption.CITATION_STYLE));
		Assertions.assertEquals(UxLevel.BASIC, ReportOptionsPanel.minimumLevel(ReportOption.NOTES));
		Assertions.assertEquals(UxLevel.BASIC, ReportOptionsPanel.minimumLevel(ReportOption.SOURCES));
	}

}

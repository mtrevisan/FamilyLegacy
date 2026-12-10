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
package io.github.mtrevisan.familylegacy.ui.components.markdown;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class TimecodeTest{

	@Test
	void parse(){
		Assertions.assertEquals(750., Timecode.parse("00:12:30"), 1e-9);
		Assertions.assertEquals(750., Timecode.parse("12:30"), 1e-9);
		Assertions.assertEquals(5025.5, Timecode.parse("1:23:45.5"), 1e-9);
		Assertions.assertEquals(0., Timecode.parse("0:00"), 1e-9);
	}

	@Test
	void parseRejects(){
		for(final String invalid : new String[]{null, "", "12", "12:", ":30", "1:75", "1:75:00", "1:2:3:4", "a:b", "12:30.", "12:30.x", "-1:30"})
			Assertions.assertTrue(Double.isNaN(Timecode.parse(invalid)), invalid);
	}

	@Test
	void format(){
		Assertions.assertEquals("0:12:30", Timecode.format(750.9));
		Assertions.assertEquals("1:23:45", Timecode.format(5025.5));
	}

	@Test
	void atFindsTheLastTimeBeforeThePosition(){
		final String text = "[00:00:05] Hello there.\n[00:12:30] My father came in 1921. [00:13:10] He was a baker.";
		Assertions.assertEquals(5., Timecode.at(text, 12), 1e-9);
		Assertions.assertEquals(750., Timecode.at(text, text.indexOf("father")), 1e-9);
		Assertions.assertEquals(790., Timecode.at(text, text.indexOf("baker")), 1e-9);
		//inside the brackets
		Assertions.assertEquals(750., Timecode.at(text, text.indexOf("12:30")), 1e-9);
	}

	@Test
	void atIgnoresOtherLinesAndLinks(){
		final String text = "[00:00:05] first\nno time here\n[see](x) [12:30](y) [a]";
		Assertions.assertTrue(Double.isNaN(Timecode.at(text, text.indexOf("no time"))));
		Assertions.assertTrue(Double.isNaN(Timecode.at(text, text.length())));
		Assertions.assertTrue(Double.isNaN(Timecode.at(null, 0)));
		Assertions.assertTrue(Double.isNaN(Timecode.at(text, -1)));
	}

	@Test
	void timecodeEnd(){
		Assertions.assertEquals(10, Timecode.timecodeEnd("[00:12:30] x", 0));
		Assertions.assertEquals(-1, Timecode.timecodeEnd("[00:12:30](a)", 0));
		Assertions.assertEquals(-1, Timecode.timecodeEnd("[00:12:30][a]", 0));
		Assertions.assertEquals(-1, Timecode.timecodeEnd("[12]", 0));
	}

	@Test
	void previewLinksTheTimes(){
		final String html = MarkdownToHtml.convert("[00:12:30] Said **it**. See [x](y) and 12:30:45.", null, true);
		Assertions.assertTrue(html.contains("<a href=\"time:750.0\">[00:12:30]</a>"), html);
		Assertions.assertTrue(html.contains("<a href=\"y\">x</a>"), html);
		Assertions.assertTrue(html.contains("12:30:45"), html);
	}

	@Test
	void previewWithoutTimecodesLeavesTheText(){
		final String html = MarkdownToHtml.convert("[00:12:30] Said it.");
		Assertions.assertFalse(html.contains("time:"), html);
		Assertions.assertTrue(html.contains("[00:12:30]"), html);
	}

}

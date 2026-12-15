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
package io.github.mtrevisan.familylegacy.ui.tools.reports.operations;

import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportLayout;
import io.github.mtrevisan.reports.ReportRenderer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;


/** A report is put in place only when complete: a failure or a cancel keeps the previous file and leaves no partial one. */
class ReportTargetsRenderTest{

	private static ReportRenderer renderer(final String content, final boolean fail){
		return new ReportRenderer(){
			@Override
			public String id(){
				return "txt";
			}

			@Override
			public String displayName(){
				return "Text";
			}

			@Override
			public String extension(){
				return ".txt";
			}

			@Override
			public void render(final ReportDocument doc, final Path target) throws IOException{
				Files.writeString(target, content, StandardCharsets.UTF_8);
				if(fail)
					throw new IOException("disk full");
			}
		};
	}


	@Test
	void completeReportReplacesThePreviousOne(@TempDir final Path dir) throws IOException{
		final Path target = dir.resolve("r.txt");
		Files.writeString(target, "old");

		ReportTargets.render(renderer("new", false), null, target, null, (ReportLayout)null, () -> false);

		Assertions.assertEquals("new", Files.readString(target));
		Assertions.assertEquals(1, Files.list(dir).count());
	}

	@Test
	void failureKeepsThePreviousReportAndLeavesNoPartialFile(@TempDir final Path dir) throws IOException{
		final Path target = dir.resolve("r.txt");
		Files.writeString(target, "old");

		Assertions.assertThrows(IOException.class,
			() -> ReportTargets.render(renderer("partial", true), null, target, null, (ReportLayout)null, () -> false));

		Assertions.assertEquals("old", Files.readString(target));
		Assertions.assertEquals(1, Files.list(dir).count());
	}

	@Test
	void cancelKeepsThePreviousReport(@TempDir final Path dir) throws IOException{
		final Path target = dir.resolve("r.txt");
		Files.writeString(target, "old");

		ReportTargets.render(renderer("new", false), null, target, null, (ReportLayout)null, () -> true);

		Assertions.assertEquals("old", Files.readString(target));
		Assertions.assertEquals(1, Files.list(dir).count());
	}

}

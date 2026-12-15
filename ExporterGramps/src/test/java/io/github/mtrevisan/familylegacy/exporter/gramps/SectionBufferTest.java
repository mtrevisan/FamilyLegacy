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
package io.github.mtrevisan.familylegacy.exporter.gramps;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringWriter;


class SectionBufferTest{

	@Test
	void aShortTextStaysInMemory() throws IOException{
		try(final SectionBuffer buffer = new SectionBuffer()){
			Assertions.assertTrue(buffer.isEmpty());
			buffer.append("<a>").append('x').append(new StringBuilder("</a>")).append(5);
			Assertions.assertFalse(buffer.isEmpty());

			final StringWriter out = new StringWriter();
			buffer.copyTo(out);
			Assertions.assertEquals("<a>x</a>5", out.toString());
		}
	}

	@Test
	void aLongTextCanBeCopiedTwice() throws IOException{
		try(final SectionBuffer buffer = new SectionBuffer()){
			for(int i = 0; i < 20_000; i ++)
				buffer.append("<a>x</a>\n");

			final StringWriter first = new StringWriter();
			buffer.copyTo(first);
			final StringWriter second = new StringWriter();
			buffer.copyTo(second);
			Assertions.assertEquals(first.toString(), second.toString());
		}
	}

	@Test
	void aLongTextGoesToAFileAndComesBackWhole()throws IOException{
		final String line = "<person handle=\"_p1\">caf\u00E9 \uD83D\uDE00</person>\n";
		final StringBuilder expected = new StringBuilder();
		try(final SectionBuffer buffer = new SectionBuffer()){
			for(int i = 0; i < 20_000; i ++){
				buffer.append(line);
				expected.append(line);
			}

			final StringWriter out = new StringWriter();
			buffer.copyTo(out);
			Assertions.assertEquals(expected.toString(), out.toString());
		}
	}

}

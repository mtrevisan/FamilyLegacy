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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;


class ReportSvgTest{

	private static final String PLAIN = "<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" viewBox=\"0 0 10 10\">"
		+ "<defs><linearGradient id=\"g\"/></defs><rect width=\"10\" height=\"10\" fill=\"url(#g)\" style=\"stroke:#000\"/>"
		+ "<use xlink:href=\"#g\"/><image href=\"data:image/png;base64,AAAA\"/><text>Citt&#224;</text></svg>";


	@Test
	void aPlainDrawingIsSafe(){
		Assertions.assertTrue(ReportSvg.isSafe(PLAIN));
	}

	@Test
	void aScriptAForeignObjectOrAnEmbeddedDocumentIsNotSafe(){
		Assertions.assertFalse(ReportSvg.isSafe("<svg><script>alert(1)</script></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><SCRIPT>alert(1)</SCRIPT></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><foreignObject><body/></foreignObject></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><iframe src=\"#a\"/></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><animate attributeName=\"href\" to=\"x\"/></svg>"));
	}

	@Test
	void theSetElementIsNotSafeButAnElementThatOnlyStartsWithItIs(){
		Assertions.assertFalse(ReportSvg.isSafe("<svg><set attributeName=\"href\" to=\"x\"/></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><svg:set attributeName=\"href\" to=\"x\"/></svg>"));
		Assertions.assertTrue(ReportSvg.isSafe("<svg><settings><item/></settings><text>a</text></svg>"));
	}

	@Test
	void aHandlerOfEventsIsNotSafe(){
		Assertions.assertFalse(ReportSvg.isSafe("<svg onload=\"alert(1)\"/>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><rect width='1' onclick = 'x()'/></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><rect/ onmouseover=x()/></svg>"));
	}

	@Test
	void aJavascriptAddressIsNotSafeAlsoWhenWrittenWithCharacterReferences(){
		Assertions.assertFalse(ReportSvg.isSafe("<svg><a href=\"javascript:alert(1)\"><rect/></a></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><a href=\"&#106;avascript:alert(1)\"><rect/></a></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><a href=\"&#x6A;avascript:alert(1)\"><rect/></a></svg>"));
	}

	@Test
	void aReferenceToTheOutsideIsNotSafe(){
		Assertions.assertFalse(ReportSvg.isSafe("<svg><image href=\"https://example.org/a.png\"/></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><image xlink:href='//example.org/a.png'/></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><image href=\"other.svg\"/></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><rect style=\"fill:url(http://example.org/x#a)\"/></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><style>@import url(x.css);</style></svg>"));
		Assertions.assertFalse(ReportSvg.isSafe("<svg><image href=\"data:text/html;base64,AAAA\"/></svg>"));
	}

	@Test
	void nothingIsNotSafe(){
		Assertions.assertFalse(ReportSvg.isSafe((String)null));
	}

	@Test
	void aFileIsCheckedAsItsText(@TempDir final Path directory) throws IOException{
		final Path good = directory.resolve("good.svg");
		final Path bad = directory.resolve("bad.svg");
		Files.writeString(good, PLAIN, StandardCharsets.UTF_8);
		Files.writeString(bad, "<svg onload=\"x()\"/>", StandardCharsets.UTF_8);

		Assertions.assertTrue(ReportSvg.isSafe(good));
		Assertions.assertFalse(ReportSvg.isSafe(bad));
		Assertions.assertFalse(ReportSvg.isSafe(directory.resolve("missing.svg")));
	}

	@Test
	void anSvgInUtf16IsNotExamined(@TempDir final Path directory) throws IOException{
		final Path file = directory.resolve("wide.svg");
		Files.writeString(file, "<svg/>", StandardCharsets.UTF_16);

		Assertions.assertFalse(ReportSvg.isSafe(file));
	}

}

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
package io.github.mtrevisan.ephemeris.readers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;


/** A truncated or corrupted coefficient file must fail, not give a wrong Moon or Sun. */
class ReadersTruncationTest{

	private static final String PERT_LINE = "0 0 0 0 0 0 0 0 0 0 0 0 1 0.5 0.25";
	private static final String MAIN_LINE = "0 1 0 0 1.0 0. 0. 0. 0. 0. 0.";


	@Test
	void perturbationFileWithAllTheTermsIsRead() throws IOException{
		Assertions.assertEquals(2, ElpSeriesReader.readPert(stream("2\n" + PERT_LINE + "\n" + PERT_LINE + "\n")).size());
	}

	@Test
	void perturbationFileWithFewerTermsThanTheHeaderFails(){
		Assertions.assertThrows(IOException.class, () -> ElpSeriesReader.readPert(stream("3\n" + PERT_LINE + "\n" + PERT_LINE + "\n")));
	}

	@Test
	void perturbationFileWithABlankOrShortLineFails(){
		Assertions.assertThrows(IOException.class, () -> ElpSeriesReader.readPert(stream("2\n" + PERT_LINE + "\n\n")));
		Assertions.assertThrows(IOException.class, () -> ElpSeriesReader.readPert(stream("2\n" + PERT_LINE + "\n0 0 0\n")));
	}

	@Test
	void mainFileWithFewerTermsThanTheHeaderFails() throws IOException{
		Assertions.assertThrows(IOException.class,
			() -> ElpSeriesReader.readMain(stream("2\n" + MAIN_LINE + "\n"), ElpParameters.LLR));
		Assertions.assertThrows(IOException.class,
			() -> ElpSeriesReader.readMain(stream("2\n" + MAIN_LINE + "\n0 1 0\n"), ElpParameters.LLR));
		Assertions.assertEquals(1, ElpSeriesReader.readMain(stream("1\n" + MAIN_LINE + "\n"), ElpParameters.LLR).size());
	}

	@Test
	void nutationFileWithFewerTermsThanTheHeaderFails(){
		Assertions.assertThrows(IOException.class, () -> NutationReader.readIau2000a("nutation-truncated.txt"));
	}

	@Test
	void vsopFileWithAShortLineFails(){
		Assertions.assertThrows(IOException.class, () -> ResourceReader.readData("vsop-truncated.dat"));
	}


	private static ByteArrayInputStream stream(final String text){
		return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
	}

}

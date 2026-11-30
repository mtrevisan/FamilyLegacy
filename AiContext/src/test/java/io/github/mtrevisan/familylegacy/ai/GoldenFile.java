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
package io.github.mtrevisan.familylegacy.ai;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;


/**
 * The file that the tests of the AI layer share: ten people of a family of Treviso, with a living one (born in 1930, and his daughter),
 * one of whom nothing is known, one with a declared restriction, a national identification number, sources on some births, a note that
 * names a living person, and the questions with the answers that are known ({@code golden/questions.json}). The same file will measure
 * the prompts and the tools of the next phases.
 */
public final class GoldenFile{

	/** The date the privacy is evaluated on in the tests (so that who may be living does not change with the years). */
	public static final LocalDate TODAY = LocalDate.of(2026, 11, 30);


	private GoldenFile(){}


	/** @return	A new copy of the golden file. */
	public static FLEFModel model(){
		return new FLEFParser().parse(resource("/golden/golden.flef"));
	}

	/** @return	The text of a resource of the tests. */
	public static String resource(final String name){
		try(final InputStream is = GoldenFile.class.getResourceAsStream(name)){
			if(is == null)
				throw new IllegalStateException("Missing test resource " + name);
			return new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch(final IOException e){
			throw new IllegalStateException(e);
		}
	}

}

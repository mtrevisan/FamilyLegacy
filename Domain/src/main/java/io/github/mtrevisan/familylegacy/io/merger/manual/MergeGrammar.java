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
package io.github.mtrevisan.familylegacy.io.merger.manual;

import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarParser;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;


/**
 * Lazy holder of the grammar used by the merge tools: to plan and apply a merge, to validate its result, and to drive the
 * autocomplete.
 * <p>
 * The grammar file is fixed and never changes at runtime, so it is read and parsed once and shared (the parsed grammar by
 * {@link #instance()}, its text by {@link #text()}). It is read from the classpath ({@link FLEFGrammar#CURRENT_RESOURCE}).
 */
public final class MergeGrammar{

	private static final Logger LOGGER = LoggerFactory.getLogger(MergeGrammar.class);


	private static final String TEXT = readText();
	private static final FLEFGrammar INSTANCE = parse();


	private MergeGrammar(){}


	/**
	 * @return the grammar, or {@code null} if it cannot be read
	 */
	public static FLEFGrammar instance(){
		return INSTANCE;
	}

	/**
	 * @return the text of the grammar, or {@code null} if it cannot be read
	 */
	public static String text(){
		return TEXT;
	}

	private static String readText(){
		try(final InputStream is = MergeGrammar.class.getResourceAsStream(FLEFGrammar.CURRENT_RESOURCE)){
			if(is != null)
				return new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch(final IOException ioe){
			LOGGER.warn("Unable to read the FLEF grammar", ioe);
			return null;
		}

		LOGGER.warn("FLEF grammar not found: merging is disabled, autocomplete returns no suggestions, schema validation is skipped");
		return null;
	}

	private static FLEFGrammar parse(){
		if(TEXT == null)
			return null;

		try{
			return FLEFGrammarParser.parse(TEXT);
		}
		catch(final Exception ex){
			LOGGER.warn("Unable to load the FLEF grammar", ex);
			return null;
		}
	}

}

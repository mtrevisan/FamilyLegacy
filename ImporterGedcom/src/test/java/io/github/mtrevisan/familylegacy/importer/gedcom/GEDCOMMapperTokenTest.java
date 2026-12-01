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
package io.github.mtrevisan.familylegacy.importer.gedcom;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;


class GEDCOMMapperTokenTest{

	private static final Pattern CUSTOM = Pattern.compile("([a-z][a-z0-9_]*:)?[a-z][a-z0-9_]*");


	@Test
	void everyTokenMatchesTheCustomValueGrammar(){
		for(final String type : new String[]{"Military Service", "1940 Census", "  42  ", "Élan Vital", "_x_", "9th Regiment"}){
			final String token = GEDCOMMapper.toTypeToken(type);
			Assertions.assertNotNull(token, type);
			Assertions.assertTrue(CUSTOM.matcher(token).matches(), token);
		}
	}

	@Test
	void aTokenStartingWithADigitGetsAPrefix(){
		Assertions.assertEquals("x_1940_census", GEDCOMMapper.toTypeToken("1940 Census"));
		Assertions.assertEquals("military_service", GEDCOMMapper.toTypeToken("Military Service"));
	}

	@Test
	void nothingUsableGivesNull(){
		Assertions.assertNull(GEDCOMMapper.toTypeToken("  "));
		Assertions.assertNull(GEDCOMMapper.toTypeToken("!!!"));
	}

}

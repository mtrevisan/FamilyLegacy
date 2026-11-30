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
package io.github.mtrevisan.familylegacy.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/** The small JSON reader and writer. */
class MiniJsonTest{

	@Test
	void valuesSurviveTheRoundTrip(){
		final Map<String, Object> map = new LinkedHashMap<>();
		map.put("text", "a \"quoted\" line\nwith a tab\t and a backslash \\ and an accent \u00e8 and a control \u0001");
		map.put("number", 42L);
		map.put("decimal", 1.5);
		map.put("flag", true);
		map.put("nothing", null);
		map.put("list", List.of(1L, "two", List.of(), Map.of()));

		final Object back = MiniJson.parse(MiniJson.write(map));

		Assertions.assertEquals(map, back);
	}

	@Test
	void theOrderOfTheKeysIsTheOneWritten(){
		Assertions.assertEquals(List.of("b", "a", "c"), List.copyOf(MiniJson.parseObject("{\"b\":1,\"a\":2,\"c\":3}").keySet()));
	}

	@Test
	void unicodeEscapesAndSpacesAreRead(){
		Assertions.assertEquals("\u00e8!", MiniJson.parse(" \"\\u00e8\\u0021\" "));
		Assertions.assertEquals(List.of(1L, -2L, 3.0), MiniJson.parse("[ 1 , -2 , 3e0 ]"));
	}

	@Test
	void whatIsNotJsonIsRefusedWithAPosition(){
		for(final String bad : new String[]{"", "{", "{\"a\"}", "[1,]", "{\"a\":1} x", "\"open", "tru", "{\"a\":\"\\q\"}"}){
			final IllegalArgumentException e = Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(bad), bad);
			Assertions.assertTrue(e.getMessage().contains("position"), e.getMessage());
		}
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parseObject("[1]"));
	}

	@Test
	void aTooDeepNestingIsRefusedInsteadOfOverflowingTheStack(){
		final String deep = "[".repeat(5000) + "]".repeat(5000);

		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(deep));
	}

	@Test
	void whatCannotBeWrittenIsRefused(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.write(new Object()));
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.write(Double.NaN));
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.write(Map.of(1, "x")));
	}

}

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
	void everyKindOfValueIsRead(){
		final Object value = MiniJson.parse("""
			{"text": "a\\"b\\\\c\\n\\u00e8", "year": 1850, "negative": -3, "ratio": 1.5, "yes": true, "no": false, "none": null,
			 "list": [1, "two", [3], {}], "empty": {}}
			""");

		final Map<?, ?> map = (Map<?, ?>)value;
		Assertions.assertEquals("a\"b\\c\n\u00e8", map.get("text"));
		Assertions.assertEquals(1850L, map.get("year"));
		Assertions.assertEquals(-3L, map.get("negative"));
		Assertions.assertEquals(1.5, map.get("ratio"));
		Assertions.assertEquals(Boolean.TRUE, map.get("yes"));
		Assertions.assertEquals(Boolean.FALSE, map.get("no"));
		Assertions.assertTrue(map.containsKey("none"));
		Assertions.assertNull(map.get("none"));
		Assertions.assertEquals(List.of(1L, "two", List.of(3L), Map.of()), map.get("list"));
		Assertions.assertEquals(Map.of(), map.get("empty"));
	}

	@Test
	void theKeysKeepTheOrderOfTheText(){
		final Map<?, ?> map = (Map<?, ?>)MiniJson.parse("{\"b\":1,\"a\":2,\"c\":3}");

		Assertions.assertEquals(List.of("b", "a", "c"), List.copyOf(map.keySet()));
	}

	@Test
	void whatIsWrittenIsReadBack(){
		final Map<String, Object> original = new LinkedHashMap<>();
		original.put("text", "tab\there \"quoted\" back\\slash \u0001 line\nend");
		original.put("year", 1850L);
		original.put("list", List.of(true, false, Map.of("k", "v")));
		original.put("none", null);

		final String json = MiniJson.write(original);

		Assertions.assertEquals(original, MiniJson.parse(json));
		Assertions.assertFalse(json.contains("\n"), "one line");
	}

	@Test
	void aNumberMustFollowTheGrammarOfJson(){
		for(final String bad : new String[]{"007", "1.", "-.5", "1e", "+1", "-", "1.5.2"})
			Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse("[" + bad + "]"), bad);
		Assertions.assertEquals(List.of(0L, -12L, 1.5, 2e3, -1.25e-2), MiniJson.parse("[0,-12,1.5,2E3,-1.25e-2]"));
	}

	@Test
	void aUnicodeEscapeNeedsFourHexDigits(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse("\"\\u-001\""));
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse("\"\\u+0e1\""));
		Assertions.assertEquals("\u00e8", MiniJson.parse("\"\\u00E8\""));
	}

	@Test
	void aStructureThatContainsItselfIsRefusedNotAStackOverflow(){
		final List<Object> loop = new java.util.ArrayList<>();
		loop.add(loop);

		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.write(loop));
	}

	@Test
	void anIntegerIsWrittenAsANumber(){
		Assertions.assertEquals("[1,2.5,\"x\"]", MiniJson.write(List.of(1, 2.5, "x")));
	}

	@Test
	void whatIsNotJsonIsRefusedWithThePlace(){
		for(final String bad : new String[]{"", "{", "{\"a\"}", "{\"a\":1,}", "[1 2]", "{'a':1}", "tru", "\"open", "1 2", "{\"a\":1} x",
				"\"\\x\"", "\"\\u12\"", "--1", "[1,]", "{1:2}"})
			Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(bad), bad);
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(null));
		final IllegalArgumentException error = Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse("[1, x]"));
		Assertions.assertTrue(error.getMessage().contains("4"), error.getMessage());
	}

	@Test
	void aTextThatIsNestedTooDeepIsRefused(){
		final String deep = "[".repeat(200) + "]".repeat(200);

		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.parse(deep));
	}

	@Test
	void whatIsNotAJsonValueIsNotWritten(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.write(new Object()));
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.write(Double.NaN));
		Assertions.assertThrows(IllegalArgumentException.class, () -> MiniJson.write(Map.of(1, 2)));
	}

}

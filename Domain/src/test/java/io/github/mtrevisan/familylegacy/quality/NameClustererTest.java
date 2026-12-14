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
package io.github.mtrevisan.familylegacy.quality;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


class NameClustererTest{

	@Test
	void spellingsOfTheSameSurnameAreOneGroupWithTheMostCommonAsCanonical(){
		final Map<String, Integer> counts = new LinkedHashMap<>();
		counts.put("trevisan", 10);
		counts.put("trevisani", 3);
		counts.put("trevisano", 2);

		final List<Statistics.NameGroup> groups = NameClusterer.cluster(counts);

		Assertions.assertEquals(1, groups.size());
		Assertions.assertEquals("trevisan", groups.getFirst().canonical());
		Assertions.assertEquals(15, groups.getFirst().count());
	}

	@Test
	void unrelatedAndTooDifferentInLengthSurnamesStayApart(){
		final Map<String, Integer> counts = new LinkedHashMap<>();
		counts.put("rossi", 5);
		counts.put("bianchi", 4);
		counts.put("ro", 1);

		Assertions.assertEquals(3, NameClusterer.cluster(counts).size());
	}

	@Test
	void shortNamesAreComparedByEditDistance(){
		final Map<String, Integer> counts = new LinkedHashMap<>();
		counts.put("li", 4);
		counts.put("lu", 1);
		counts.put("wang", 3);

		Assertions.assertEquals(2, NameClusterer.cluster(counts).size());
	}

}

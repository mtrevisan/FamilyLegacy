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
package io.github.mtrevisan.familylegacy.io.merger;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The trees of a file: groups of people connected by a relationship, the biggest first, each told by its oldest person. */
class UnconnectedTreesTest{

	private static final String HEADER = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		""";

	private static String person(final String id){
		return "individual " + id + " {\n\tname {\n\t\tpart {\n\t\t\ttype given\n\t\t\tvalue " + id + "\n\t\t}\n\t}\n"
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n}\n";
	}

	private static String child(final String id, final String childId, final String parentId){
		return "relationship " + id + " {\n\tsubject.individual " + childId + "\n\ttarget.individual " + parentId
			+ "\n\ttype biological_child\n\taudit.creation.date 2020-01-01T00:00:00Z\n}\n";
	}


	@Test
	void theIslandsAreSeparateTreesAndTheBiggestIsFirst(){
		final FLEFModel model = new FLEFParser().parse(HEADER + person("I1") + person("I2") + person("I3") + person("I4") + person("I5")
			+ person("I6") + child("R1", "I2", "I1") + child("R2", "I3", "I2") + child("R3", "I5", "I4"));

		final List<UnconnectedTrees.Tree> trees = UnconnectedTrees.of(model);

		Assertions.assertEquals(3, trees.size());
		Assertions.assertEquals(List.of("I1", "I2", "I3"), trees.get(0).people());
		//told by the person that has no known parents in it
		Assertions.assertEquals("I1", trees.get(0).rootId());
		Assertions.assertEquals("I4", trees.get(1).rootId());
		Assertions.assertEquals(List.of("I6"), trees.get(2).people());
	}

	@Test
	void aLinkBetweenTwoTreesJoinsThem(){
		final FLEFModel model = new FLEFParser().parse(HEADER + person("I1") + person("I2") + person("I3") + child("R1", "I2", "I1")
			+ child("R2", "I3", "I2"));

		Assertions.assertEquals(1, UnconnectedTrees.of(model).size());
	}

}

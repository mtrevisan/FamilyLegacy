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
package io.github.mtrevisan.familylegacy.io.grammar;

import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarChecks;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.StructType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.TypeDefinition;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;


class AliasAndAlternationTest{

	private static final String GRAMMAR = """
		file F {
		  Record+
		}
		Record = oneof {
		  note: NoteRecord
		}
		record NoteRecord {
		  text: string
		}
		alias A = B
		alias B = C
		alias C = struct {
		  x: string
		}
		alias P = Q
		alias Q = P
		""";


	@Test
	@Timeout(10)
	void anAliasOfAnAliasIsFollowedToTheTypeThatHasABody(){
		final FLEFGrammar grammar = FLEFGrammarParser.parseStandalone(GRAMMAR);

		final TypeDefinition resolved = grammar.dereference(new ScalarType("A"));
		Assertions.assertInstanceOf(StructType.class, resolved);
	}

	@Test
	@Timeout(10)
	void aCycleOfAliasesEnds(){
		final FLEFGrammar grammar = FLEFGrammarParser.parseStandalone(GRAMMAR);

		final ScalarType cycle = new ScalarType("P");
		Assertions.assertSame(cycle, grammar.dereference(cycle));
	}

	@Test
	void theCoordinatesWithMinutesOrSecondsOverTheLimitAreNotCoordinates(){
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, "+9030+01200/"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, "+4560+01200/"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, "+4530+01200/"));
	}

}

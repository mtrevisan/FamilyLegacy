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
package io.github.mtrevisan.familylegacy.search.query;

import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** A search definition is kept as JSON and read back as it was; what is not a valid definition is refused with a reason. */
class QueryJsonTest{

	private static QueryNode everyKindOfNode(){
		return new QueryNode.Group(QueryNode.Operator.AND, List.of(
			new QueryNode.Group(QueryNode.Operator.OR, List.of(new QueryNode.Name("rossi"), new QueryNode.Sex(SexType.FEMALE))),
			new QueryNode.Not(new QueryNode.Tag("to verify")),
			new QueryNode.EventDate("birth", 1700, 1799, QueryNode.DateMatch.OVERLAPS),
			new QueryNode.EventDate(null, null, 1800, QueryNode.DateMatch.WITHIN),
			new QueryNode.EventPlace("death", "treviso"),
			new QueryNode.EventPlace(null, "venezia"),
			new QueryNode.Has(QueryNode.Fact.BIRTH_SOURCE),
			new QueryNode.Attribute("occupation", "soldier"),
			new QueryNode.Attribute("military_rank", null),
			new QueryNode.Relative(QueryNode.Relation.PARTNER, new QueryNode.Relative(QueryNode.Relation.FATHER,
				new QueryNode.Has(QueryNode.Fact.NAME)))));
	}


	@Test
	void everyKindOfNodeIsReadBackAsItWas(){
		final QueryNode query = everyKindOfNode();

		Assertions.assertEquals(query, QueryJson.fromJson(QueryJson.toJson(query)));
	}

	@Test
	void theTextIsTheOneThatIsDocumented(){
		Assertions.assertEquals("{\"type\":\"event_date\",\"event\":\"birth\",\"to\":1799}",
			QueryJson.toJson(new QueryNode.EventDate("Birth", null, 1799, QueryNode.DateMatch.WITHIN)));
		Assertions.assertEquals("{\"type\":\"event_date\",\"from\":1700,\"match\":\"overlaps\"}",
			QueryJson.toJson(new QueryNode.EventDate(null, 1700, null, QueryNode.DateMatch.OVERLAPS)));
		Assertions.assertEquals("{\"type\":\"not\",\"item\":{\"type\":\"has\",\"fact\":\"birth_source\"}}",
			QueryJson.toJson(new QueryNode.Not(new QueryNode.Has(QueryNode.Fact.BIRTH_SOURCE))));
		Assertions.assertEquals("{\"type\":\"sex\",\"sex\":\"male\"}", QueryJson.toJson(new QueryNode.Sex(SexType.MALE)));
	}

	@Test
	void theNamesAreReadWithoutRegardToCase(){
		Assertions.assertEquals(new QueryNode.Has(QueryNode.Fact.BIRTH_SOURCE), QueryJson.fromJson("{\"type\":\"has\",\"fact\":\"BIRTH_SOURCE\"}"));
		Assertions.assertEquals(new QueryNode.Sex(SexType.FEMALE), QueryJson.fromJson("{\"type\":\"sex\",\"sex\":\"Female\"}"));
		Assertions.assertEquals(new QueryNode.EventDate("birth", 1700, null, QueryNode.DateMatch.OVERLAPS),
			QueryJson.fromJson("{\"type\":\"event_date\",\"event\":\"BIRTH\",\"from\":1700,\"match\":\"Overlaps\"}"));
	}

	@Test
	void aNodeThatIsNotValidIsRefusedWithAReason(){
		final String[] bad = {
			"[]",
			"{}",
			"{\"type\":\"unknown\"}",
			"{\"type\":\"and\"}",
			"{\"type\":\"and\",\"items\":{}}",
			"{\"type\":\"and\",\"items\":[{\"type\":\"name\"}]}",
			"{\"type\":\"not\"}",
			"{\"type\":\"name\",\"text\":\"  \"}",
			"{\"type\":\"name\",\"text\":5}",
			"{\"type\":\"sex\",\"sex\":\"robot\"}",
			"{\"type\":\"tag\",\"tag\":\"\"}",
			"{\"type\":\"event_date\"}",
			"{\"type\":\"event_date\",\"from\":\"1700\"}",
			"{\"type\":\"event_date\",\"from\":1800,\"to\":1700}",
			"{\"type\":\"event_date\",\"from\":99999}",
			"{\"type\":\"event_date\",\"from\":1700.5}",
			"{\"type\":\"event_date\",\"from\":1700,\"match\":\"near\"}",
			"{\"type\":\"event_place\",\"place\":\"\"}",
			"{\"type\":\"has\",\"fact\":\"shoe_size\"}",
			"{\"type\":\"attribute\"}",
			"{\"type\":\"relative\",\"relation\":\"cousin\",\"item\":{\"type\":\"has\",\"fact\":\"name\"}}",
			"{\"type\":\"relative\",\"relation\":\"partner\"}",
			"not json"
		};
		for(final String json : bad){
			final IllegalArgumentException error = Assertions.assertThrows(IllegalArgumentException.class, () -> QueryJson.fromJson(json), json);
			Assertions.assertFalse(error.getMessage().isBlank(), json);
		}
	}

	@Test
	void aQueryNestedTooDeepIsRefused(){
		final String deep = "{\"type\":\"not\",\"item\":".repeat(100) + "{\"type\":\"has\",\"fact\":\"name\"}" + "}".repeat(100);

		Assertions.assertThrows(IllegalArgumentException.class, () -> QueryJson.fromJson(deep));
	}

	@Test
	void theWordsAreKeptAsTheyAreWrittenButTrimmed(){
		Assertions.assertEquals("rossi bianchi", new QueryNode.Name("  rossi   bianchi ").text());
		Assertions.assertEquals("occupation", new QueryNode.Attribute(" Occupation ", " ").attribute());
		Assertions.assertNull(new QueryNode.Attribute("occupation", " ").value());
	}

}

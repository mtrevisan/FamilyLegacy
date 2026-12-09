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
import io.github.mtrevisan.familylegacy.util.MiniJson;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


/**
 * A {@link QueryNode} as JSON, to keep it in a file (a saved search) or to hand it to whoever asks questions with it.
 * <p>
 * Every node is an object with a {@code type}:
 * <pre>
 * {"type":"and","items":[...]}                      {"type":"or","items":[...]}
 * {"type":"not","item":{...}}
 * {"type":"name","text":"rossi"}                    {"type":"sex","sex":"male"}
 * {"type":"tag","tag":"to verify"}
 * {"type":"event_date","event":"birth","from":1700,"to":1799,"match":"within"}      (event, from, to and match are optional; at least a year)
 * {"type":"event_place","event":"death","place":"treviso"}                           (event is optional)
 * {"type":"has","fact":"birth_source"}
 * {"type":"attribute","attribute":"occupation","value":"soldier"}                    (value is optional)
 * {"type":"cites","source":"SOU1"}
 * {"type":"relative","relation":"partner","item":{...}}
 * </pre>
 * What is not valid (an unknown type, a missing field, a year out of range) is an {@link IllegalArgumentException} that says what and where.
 */
public final class QueryJson{

	private static final int MAX_DEPTH = 32;


	private QueryJson(){}


	/** @return	The JSON text of the query, on one line. */
	public static String toJson(final QueryNode query){
		return MiniJson.write(toValue(query));
	}

	/**
	 * @param json	The JSON text of a query.
	 * @return	The query.
	 * @throws IllegalArgumentException	If the text is not a valid query.
	 */
	public static QueryNode fromJson(final String json){
		return fromValue(MiniJson.parse(json), 0);
	}


	/** @return	The query as a value for {@link MiniJson} (maps, lists, texts and numbers). */
	public static Map<String, Object> toValue(final QueryNode query){
		final Map<String, Object> value = new LinkedHashMap<>();
		switch(query){
			case QueryNode.Group group -> {
				value.put("type", group.operator().name().toLowerCase(Locale.ROOT));
				final List<Object> items = new ArrayList<>(group.items().size());
				for(final QueryNode item : group.items())
					items.add(toValue(item));
				value.put("items", items);
			}
			case QueryNode.Not not -> {
				value.put("type", "not");
				value.put("item", toValue(not.item()));
			}
			case QueryNode.Name name -> {
				value.put("type", "name");
				value.put("text", name.text());
			}
			case QueryNode.Sex sex -> {
				value.put("type", "sex");
				value.put("sex", sex.sex().getRawSex());
			}
			case QueryNode.Tag tag -> {
				value.put("type", "tag");
				value.put("tag", tag.tag());
			}
			case QueryNode.EventDate date -> {
				value.put("type", "event_date");
				putIfPresent(value, "event", date.event());
				putIfPresent(value, "from", date.fromYear());
				putIfPresent(value, "to", date.toYear());
				if(date.match() != QueryNode.DateMatch.WITHIN)
					value.put("match", date.match().name().toLowerCase(Locale.ROOT));
			}
			case QueryNode.EventPlace place -> {
				value.put("type", "event_place");
				putIfPresent(value, "event", place.event());
				value.put("place", place.place());
			}
			case QueryNode.Has has -> {
				value.put("type", "has");
				value.put("fact", has.fact().name().toLowerCase(Locale.ROOT));
			}
			case QueryNode.Attribute attribute -> {
				value.put("type", "attribute");
				value.put("attribute", attribute.attribute());
				putIfPresent(value, "value", attribute.value());
			}
			case QueryNode.Cites cites -> {
				value.put("type", "cites");
				value.put("source", cites.sourceId());
			}
			case QueryNode.Relative relative -> {
				value.put("type", "relative");
				value.put("relation", relative.relation().name().toLowerCase(Locale.ROOT));
				value.put("item", toValue(relative.item()));
			}
		}
		return value;
	}

	/**
	 * @param value	A value read by {@link MiniJson}.
	 * @return	The query it describes.
	 * @throws IllegalArgumentException	If it is not a valid query.
	 */
	public static QueryNode fromValue(final Object value){
		return fromValue(value, 0);
	}


	private static void putIfPresent(final Map<String, Object> map, final String key, final Object value){
		if(value != null)
			map.put(key, value);
	}

	private static QueryNode fromValue(final Object value, final int depth){
		if(depth > MAX_DEPTH)
			throw new IllegalArgumentException("The query is nested too deep");
		if(!(value instanceof Map<?, ?> map))
			throw new IllegalArgumentException("A condition must be an object");

		final String type = text(map, "type", true);
		try{
			return switch(type){
				case "and" -> new QueryNode.Group(QueryNode.Operator.AND, items(map, depth));
				case "or" -> new QueryNode.Group(QueryNode.Operator.OR, items(map, depth));
				case "not" -> new QueryNode.Not(fromValue(map.get("item"), depth + 1));
				case "name" -> new QueryNode.Name(text(map, "text", true));
				case "sex" -> new QueryNode.Sex(sex(text(map, "sex", true)));
				case "tag" -> new QueryNode.Tag(text(map, "tag", true));
				case "event_date" -> new QueryNode.EventDate(text(map, "event", false), year(map, "from"), year(map, "to"),
					(map.containsKey("match")? enumOf(QueryNode.DateMatch.class, text(map, "match", true)): QueryNode.DateMatch.WITHIN));
				case "event_place" -> new QueryNode.EventPlace(text(map, "event", false), text(map, "place", true));
				case "has" -> new QueryNode.Has(enumOf(QueryNode.Fact.class, text(map, "fact", true)));
				case "attribute" -> new QueryNode.Attribute(text(map, "attribute", true), text(map, "value", false));
				case "cites" -> new QueryNode.Cites(text(map, "source", true));
				case "relative" -> new QueryNode.Relative(enumOf(QueryNode.Relation.class, text(map, "relation", true)),
					fromValue(map.get("item"), depth + 1));
				default -> throw new IllegalArgumentException("Unknown type of condition: " + type);
			};
		}
		catch(final IllegalArgumentException | NullPointerException e){
			throw new IllegalArgumentException("Invalid '" + type + "' condition: " + e.getMessage(), e);
		}
	}

	private static List<QueryNode> items(final Map<?, ?> map, final int depth){
		if(!(map.get("items") instanceof List<?> list))
			throw new IllegalArgumentException("'items' must be a list");

		final List<QueryNode> items = new ArrayList<>(list.size());
		for(final Object item : list)
			items.add(fromValue(item, depth + 1));
		return items;
	}

	private static String text(final Map<?, ?> map, final String key, final boolean required){
		final Object value = map.get(key);
		if(value == null){
			if(required)
				throw new IllegalArgumentException("'" + key + "' is missing");

			return null;
		}
		if(!(value instanceof String string))
			throw new IllegalArgumentException("'" + key + "' must be a text");
		return string;
	}

	private static Integer year(final Map<?, ?> map, final String key){
		final Object value = map.get(key);
		if(value == null)
			return null;
		if(!(value instanceof Long number) || number < Integer.MIN_VALUE || number > Integer.MAX_VALUE)
			throw new IllegalArgumentException("'" + key + "' must be a year");
		return number.intValue();
	}

	private static SexType sex(final String text){
		final SexType sex = SexType.fromRaw(text);
		if(sex == SexType.UNKNOWN && !SexType.UNKNOWN.getRawSex().equalsIgnoreCase(text))
			throw new IllegalArgumentException("Unknown sex: " + text);

		return sex;
	}

	private static <E extends Enum<E>> E enumOf(final Class<E> type, final String text){
		for(final E constant : type.getEnumConstants())
			if(constant.name().equalsIgnoreCase(text))
				return constant;
		throw new IllegalArgumentException("Unknown " + type.getSimpleName().toLowerCase(Locale.ROOT) + ": " + text);
	}

}

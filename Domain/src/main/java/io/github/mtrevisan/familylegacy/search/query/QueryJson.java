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
 * A {@link QueryNode} as JSON, to save it and to exchange it (an AI writes a search this way; what it writes is read strictly, and a
 * mistake is told in words it can act upon).
 * <p>
 * A group is {@code {"kind":"group","operator":"and","not":false,"nodes":[...]}}, a condition has the {@code kind} {@code name},
 * {@code sex}, {@code tags}, {@code event}, {@code has}, {@code attribute} or {@code related}:
 * </p>
 * <pre>
 * {"kind":"name","text":"gallinaro"}
 * {"kind":"sex","sex":"male"}
 * {"kind":"tags","tags":["Brick Wall"]}
 * {"kind":"event","type":"birth","from":1700,"to":1799,"place":"Treviso"}
 * {"kind":"has","fact":"birth_source"}
 * {"kind":"attribute","type":"occupation","value":"soldier"}
 * {"kind":"related","relation":"parent","query":{...}}
 * </pre>
 * Absent fields mean "any" (and a group without {@code operator} is an AND).
 */
public final class QueryJson{

	private static final String KIND = "kind";
	private static final int MAX_DEPTH = 16;


	private QueryJson(){}


	/** @return	The node as compact JSON. */
	public static String toJson(final QueryNode node){
		return MiniJson.write(toMap(node));
	}

	/**
	 * @param json	A JSON text.
	 * @return	The node it holds.
	 * @throws IllegalArgumentException	If the text is not a valid search: the message says what is wrong.
	 */
	public static QueryNode fromJson(final String json){
		return fromMap(MiniJson.parseObject(json), 0);
	}


	/** @return	The node as a structure of maps and lists, ready to be written. */
	public static Map<String, Object> toMap(final QueryNode node){
		final Map<String, Object> map = new LinkedHashMap<>();
		switch(node){
			case QueryGroup group -> {
				map.put(KIND, "group");
				map.put("operator", group.operator().name().toLowerCase(Locale.ROOT));
				if(group.negated())
					map.put("not", true);
				final List<Object> nodes = new ArrayList<>(group.children().size());
				for(final QueryNode child : group.children())
					nodes.add(toMap(child));
				map.put("nodes", nodes);
			}
			case QueryCondition.NameContains name -> {
				map.put(KIND, "name");
				map.put("text", name.text());
			}
			case QueryCondition.SexIs sex -> {
				map.put(KIND, "sex");
				map.put("sex", sex.sex().getRawSex());
			}
			case QueryCondition.HasTags tags -> {
				map.put(KIND, "tags");
				map.put("tags", tags.tags());
			}
			case QueryCondition.EventMatches event -> {
				map.put(KIND, "event");
				putIfPresent(map, "type", event.eventType());
				putIfPresent(map, "from", event.fromYear());
				putIfPresent(map, "to", event.toYear());
				putIfPresent(map, "place", event.placeContains());
			}
			case QueryCondition.Has has -> {
				map.put(KIND, "has");
				map.put("fact", has.fact().name().toLowerCase(Locale.ROOT));
			}
			case QueryCondition.AttributeMatches attribute -> {
				map.put(KIND, "attribute");
				map.put("type", attribute.type());
				putIfPresent(map, "value", attribute.valueContains());
			}
			case QueryCondition.Related related -> {
				map.put(KIND, "related");
				map.put("relation", related.relation().name().toLowerCase(Locale.ROOT));
				map.put("query", toMap(related.query()));
			}
		}
		return map;
	}

	private static void putIfPresent(final Map<String, Object> map, final String key, final Object value){
		if(value != null)
			map.put(key, value);
	}

	/**
	 * @param map	A structure as {@link MiniJson} reads it.
	 * @return	The node it describes.
	 * @throws IllegalArgumentException	If it is not a valid search.
	 */
	public static QueryNode fromMap(final Map<String, Object> map){
		return fromMap(map, 0);
	}

	private static QueryNode fromMap(final Map<String, Object> map, final int depth){
		if(depth > MAX_DEPTH)
			throw new IllegalArgumentException("The search is nested too deeply (more than " + MAX_DEPTH + " levels)");

		final String kind = string(map, KIND, true);
		return switch(kind.toLowerCase(Locale.ROOT)){
			case "group" -> {
				final String operator = (map.containsKey("operator")? string(map, "operator", true): "and");
				final List<QueryNode> children = new ArrayList<>();
				final Object nodes = map.get("nodes");
				if(nodes != null){
					if(!(nodes instanceof List<?> list))
						throw new IllegalArgumentException("'nodes' must be a list");

					for(final Object item : list)
						children.add(fromMap(asMap(item, "a node of 'nodes'"), depth + 1));
				}
				yield new QueryGroup(enumOf(QueryGroup.Operator.class, operator, "operator"), Boolean.TRUE.equals(map.get("not")),
					children);
			}
			case "name" -> new QueryCondition.NameContains(string(map, "text", true));
			case "sex" -> new QueryCondition.SexIs(enumOf(SexType.class, string(map, "sex", true), "sex"));
			case "tags" -> {
				final Object tags = map.get("tags");
				if(!(tags instanceof List<?> list) || list.isEmpty())
					throw new IllegalArgumentException("'tags' must be a non empty list of texts");

				final List<String> names = new ArrayList<>(list.size());
				for(final Object tag : list)
					names.add(String.valueOf(tag));
				yield new QueryCondition.HasTags(names);
			}
			case "event" -> new QueryCondition.EventMatches(string(map, "type", false), integer(map, "from"), integer(map, "to"),
				string(map, "place", false));
			case "has" -> new QueryCondition.Has(enumOf(QueryCondition.Fact.class, string(map, "fact", true), "fact"));
			case "attribute" -> new QueryCondition.AttributeMatches(string(map, "type", true), string(map, "value", false));
			case "related" -> new QueryCondition.Related(enumOf(QueryCondition.Relation.class, string(map, "relation", true), "relation"),
				fromMap(asMap(map.get("query"), "'query'"), depth + 1));
			default -> throw new IllegalArgumentException("Unknown kind '" + kind
				+ "': use group, name, sex, tags, event, has, attribute or related");
		};
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> asMap(final Object value, final String what){
		if(value instanceof Map<?, ?> map)
			return (Map<String, Object>)map;
		throw new IllegalArgumentException(what + " must be an object");
	}

	private static String string(final Map<String, Object> map, final String key, final boolean required){
		final Object value = map.get(key);
		if(value == null){
			if(required)
				throw new IllegalArgumentException("'" + key + "' is missing");
			return null;
		}
		if(!(value instanceof String text))
			throw new IllegalArgumentException("'" + key + "' must be a text");
		if(text.isBlank()){
			if(required)
				throw new IllegalArgumentException("'" + key + "' is empty");
			return null;
		}
		return text;
	}

	private static Integer integer(final Map<String, Object> map, final String key){
		final Object value = map.get(key);
		if(value == null)
			return null;
		if(value instanceof Long number && number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE)
			return number.intValue();
		throw new IllegalArgumentException("'" + key + "' must be a whole number (a year)");
	}

	private static <E extends Enum<E>> E enumOf(final Class<E> type, final String text, final String key){
		for(final E constant : type.getEnumConstants())
			if(constant.name().equalsIgnoreCase(text))
				return constant;

		final List<String> allowed = new ArrayList<>();
		for(final E constant : type.getEnumConstants())
			allowed.add(constant.name().toLowerCase(Locale.ROOT));
		throw new IllegalArgumentException("'" + key + "' is '" + text + "': use one of " + allowed);
	}

}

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
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.Objects;


/**
 * A question to ask to the individuals of a file, as data: conditions joined by AND and OR, groups inside groups, negations, and conditions
 * about the relatives (the spouse, the parents...) that are questions in their turn.
 * <p>
 * It is the structured search definition: the search dialog builds it, a saved search keeps it ({@link QueryJson}) and
 * {@link QueryEvaluator} answers it. It says nothing about how it is shown, so it has no text of its own to translate.
 */
public sealed interface QueryNode{

	/** How the items of a group are joined. */
	enum Operator{
		/** All the items hold. */
		AND,
		/** At least one item holds. */
		OR
	}

	/** How the date of an event is compared with a range of years. */
	enum DateMatch{
		/** Every day the date can be falls in the range ("born before 1800" is a birth that cannot be in 1800 or later). */
		WITHIN,
		/** Some day the date can be falls in the range (a birth that may be before 1800). */
		OVERLAPS
	}

	/** What an individual can have, or lack. */
	enum Fact{
		NAME,
		BIRTH,
		BIRTH_DATE,
		BIRTH_PLACE,
		BIRTH_SOURCE,
		DEATH,
		DEATH_DATE,
		DEATH_PLACE,
		DEATH_SOURCE,
		/** A source cited by the individual or by one of its events. */
		SOURCE,
		NOTE,
		FATHER,
		MOTHER,
		/** At least one parent. */
		PARENT,
		/** At least one spouse or partner. */
		PARTNER,
		CHILD,
		OCCUPATION
	}

	/** Which relatives a condition on the relatives is about. */
	enum Relation{
		/** The parents (father and mother, and the ones that are neither). */
		PARENT,
		FATHER,
		MOTHER,
		/** The spouses and the partners. */
		PARTNER,
		CHILD
	}


	/**
	 * Items joined by AND or by OR. A group with no items asks nothing: everyone matches.
	 *
	 * @param operator	How the items are joined.
	 * @param items	The items.
	 */
	record Group(Operator operator, List<QueryNode> items) implements QueryNode{

		public Group{
			Objects.requireNonNull(operator, "operator");
			items = List.copyOf(items);
		}

	}

	/**
	 * The opposite of a condition.
	 *
	 * @param item	The condition.
	 */
	record Not(QueryNode item) implements QueryNode{

		public Not{
			Objects.requireNonNull(item, "item");
		}

	}

	/**
	 * Every word of the text is in a name of the individual (without regard to case and accents).
	 *
	 * @param text	The words.
	 */
	record Name(String text) implements QueryNode{

		public Name{
			text = StringUtils.normalizeSpace(text);
			if(StringUtils.isEmpty(text))
				throw new IllegalArgumentException("A name condition needs some text");
		}

	}

	/**
	 * The sex of the individual.
	 *
	 * @param sex	The sex.
	 */
	record Sex(SexType sex) implements QueryNode{

		public Sex{
			Objects.requireNonNull(sex, "sex");
		}

	}

	/**
	 * A free tag of the individual (without regard to case).
	 *
	 * @param tag	The tag.
	 */
	record Tag(String tag) implements QueryNode{

		public Tag{
			tag = StringUtils.normalizeSpace(tag);
			if(StringUtils.isEmpty(tag))
				throw new IllegalArgumentException("A tag condition needs a tag");
		}

	}

	/**
	 * The individual has an event whose date is in a range of years.
	 *
	 * @param event	The type of the event ({@code birth}, {@code death}, {@code marriage}...), {@code null} for any.
	 * @param fromYear	The first year of the range, {@code null} if it has no start.
	 * @param toYear	The last year of the range, {@code null} if it has no end.
	 * @param match	How the date is compared with the range.
	 */
	record EventDate(String event, Integer fromYear, Integer toYear, DateMatch match) implements QueryNode{

		/** The years that can be asked for (the dates of the calendars the file can hold are well inside). */
		public static final int MIN_YEAR = -9999;
		public static final int MAX_YEAR = 9999;


		public EventDate{
			event = normalizeType(event);
			Objects.requireNonNull(match, "match");
			if(fromYear == null && toYear == null)
				throw new IllegalArgumentException("A date condition needs at least one year");
			if(fromYear != null && (fromYear < MIN_YEAR || fromYear > MAX_YEAR) || toYear != null && (toYear < MIN_YEAR || toYear > MAX_YEAR))
				throw new IllegalArgumentException("A year must be between " + MIN_YEAR + " and " + MAX_YEAR);
			if(fromYear != null && toYear != null && fromYear > toYear)
				throw new IllegalArgumentException("The range of years ends before it starts: " + fromYear + " > " + toYear);
		}

	}

	/**
	 * The individual has an event that took place in a place.
	 *
	 * @param event	The type of the event, {@code null} for any.
	 * @param place	Words of the name of the place (without regard to case and accents).
	 */
	record EventPlace(String event, String place) implements QueryNode{

		public EventPlace{
			event = normalizeType(event);
			place = StringUtils.normalizeSpace(place);
			if(StringUtils.isEmpty(place))
				throw new IllegalArgumentException("A place condition needs some text");
		}

	}

	/**
	 * The individual has something (put it in a {@link Not} to ask for what is missing).
	 *
	 * @param fact	What it has.
	 */
	record Has(Fact fact) implements QueryNode{

		public Has{
			Objects.requireNonNull(fact, "fact");
		}

	}

	/**
	 * The individual has an attribute of a type, possibly with a value.
	 *
	 * @param attribute	The type of the attribute ({@code occupation}, {@code military_rank}...).
	 * @param value	Words of its value (without regard to case and accents), {@code null} for any value.
	 */
	record Attribute(String attribute, String value) implements QueryNode{

		public Attribute{
			attribute = normalizeType(attribute);
			if(attribute == null)
				throw new IllegalArgumentException("An attribute condition needs the type of the attribute");
			value = StringUtils.defaultIfBlank(StringUtils.normalizeSpace(value), null);
		}

	}

	/**
	 * The individual cites a source, itself or through one of its events.
	 *
	 * @param sourceId	The identifier of the source.
	 */
	record Cites(String sourceId) implements QueryNode{

		public Cites{
			sourceId = StringUtils.trimToNull(sourceId);
			if(sourceId == null)
				throw new IllegalArgumentException("A source condition needs the identifier of the source");
		}

	}

	/**
	 * At least one of the relatives is an individual that holds a condition ("a spouse born after 1800").
	 *
	 * @param relation	Which relatives.
	 * @param item	The condition the relative must hold.
	 */
	record Relative(Relation relation, QueryNode item) implements QueryNode{

		public Relative{
			Objects.requireNonNull(relation, "relation");
			Objects.requireNonNull(item, "item");
		}

	}


	/** @return	The type of an event or of an attribute in the form the file keeps it (lower case, trimmed), {@code null} if there is none. */
	private static String normalizeType(final String type){
		final String trimmed = StringUtils.trimToNull(type);
		return (trimmed != null? trimmed.toLowerCase(Locale.ROOT): null);
	}

}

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

import java.util.List;


/**
 * A condition on an individual: what it is called, its sex, its tags, an event it took part in as the principal (type, years, place), a
 * fact it has or lacks, an attribute it has, or the individuals related to it (parents, spouses, children) that satisfy another node.
 */
public sealed interface QueryCondition extends QueryNode{

	/**
	 * The names of the individual contain all the words (the capitals and the accents do not count; {@code "..."} is a phrase, {@code *}
	 * and {@code ?} stand for any run of characters and for one character in a word).
	 *
	 * @param text	What to look for, as typed in the search box.
	 */
	record NameContains(String text) implements QueryCondition{}


	/**
	 * The individual has the sex.
	 *
	 * @param sex	The sex.
	 */
	record SexIs(SexType sex) implements QueryCondition{

		public SexIs{
			if(sex == null)
				throw new IllegalArgumentException("A sex is needed");
		}

	}


	/**
	 * The individual has all the free tags (see {@code RecordTags}).
	 *
	 * @param tags	The tags.
	 */
	record HasTags(List<String> tags) implements QueryCondition{

		public HasTags{
			tags = List.copyOf(tags);
		}

	}


	/**
	 * The individual was the principal of an event of the type (any, if {@code null}), whose date may fall between the years (an open
	 * bound if {@code null}; a date that is not precise enough to be sure counts as a possible one) and whose place contains the text.
	 * A date that is unknown never matches a year limit.
	 *
	 * @param eventType	The type of the event ({@code birth}, {@code death}, {@code marriage}...), {@code null} for any.
	 * @param fromYear	The first year, {@code null} for no limit.
	 * @param toYear	The last year, {@code null} for no limit.
	 * @param placeContains	A part of the full name of the place, {@code null} for any place.
	 */
	record EventMatches(String eventType, Integer fromYear, Integer toYear, String placeContains) implements QueryCondition{

		public EventMatches{
			if(fromYear != null && toYear != null && fromYear > toYear)
				throw new IllegalArgumentException("The first year (" + fromYear + ") is after the last one (" + toYear + ")");
		}

	}


	/** What an individual may have or lack. */
	enum Fact{

		/** A birth event as principal. */
		BIRTH,
		/** A death event as principal. */
		DEATH,
		/** A marriage event as principal. */
		MARRIAGE,
		/** At least one parent. */
		PARENTS,
		/** At least one spouse. */
		SPOUSE,
		/** At least one child. */
		CHILDREN,
		/** A source cited by the individual itself. */
		SOURCES,
		/** A birth event that cites a source. */
		BIRTH_SOURCE,
		/** A death event that cites a source. */
		DEATH_SOURCE,
		/** A note. */
		NOTES

	}


	/**
	 * The individual has the fact (use a negated group for "has not").
	 *
	 * @param fact	The fact.
	 */
	record Has(Fact fact) implements QueryCondition{

		public Has{
			if(fact == null)
				throw new IllegalArgumentException("A fact is needed");
		}

	}


	/**
	 * The individual has an attribute of the type (occupation, religion, military_rank...), whose value contains the text.
	 *
	 * @param type	The type of the attribute.
	 * @param valueContains	A part of the value, {@code null} for any.
	 */
	record AttributeMatches(String type, String valueContains) implements QueryCondition{

		public AttributeMatches{
			if(type == null || type.isBlank())
				throw new IllegalArgumentException("An attribute type is needed");
		}

	}


	/** The relatives an individual is looked at through. */
	enum Relation{

		/** The parents (biological, adoptive, foster, guardians). */
		PARENT,
		/** The spouses (any kind of marriage). */
		SPOUSE,
		/** The children (biological, adoptive, foster, wards). */
		CHILD

	}


	/**
	 * At least one of the relatives satisfies the node.
	 *
	 * @param relation	Which relatives.
	 * @param query	What they must satisfy.
	 */
	record Related(Relation relation, QueryNode query) implements QueryCondition{

		public Related{
			if(relation == null || query == null)
				throw new IllegalArgumentException("A relation and a query are needed");
		}

	}

}

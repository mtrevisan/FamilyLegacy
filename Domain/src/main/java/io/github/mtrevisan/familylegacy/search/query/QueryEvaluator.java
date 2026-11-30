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

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.individual.IndividualIndex;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.search.SearchQuery;
import org.apache.commons.lang3.StringUtils;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.temporal.JulianFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * Evaluates a {@link QueryNode} on the individuals of a file.
 * <p>
 * It is a snapshot: the first use reads the events, the relationships and the attributes of the file once, and a change of the file is
 * not seen (create a new evaluator, or use {@link #evaluate(FLEFModel, QueryNode)}). It reads, and never changes, the model.
 * </p>
 * <p>
 * It does not look at the privacy of the individuals: whoever shows the result decides what may be shown.
 * </p>
 */
public final class QueryEvaluator{

	private static final String TAG_SOURCE = SourceCitationReader.TAG_SOURCE;


	private final FLEFModel model;
	private final IndividualIndex index;
	private final Map<String, FLEFRecord> individuals;
	private final Map<String, String> namesOf = new HashMap<>();
	/** Event id -> its span, {@code null} if it has no valid date. */
	private final Map<String, TemporalSpan> spans = new HashMap<>();
	private final Set<String> spansRead = new HashSet<>();


	public QueryEvaluator(final FLEFModel model){
		this.model = model;
		index = new IndividualIndex(model);
		individuals = index.individuals();
	}


	/** @return	The identifiers of the individuals of the file that satisfy the query, in the order of the file. */
	public static List<String> evaluate(final FLEFModel model, final QueryNode query){
		return new QueryEvaluator(model).evaluate(query);
	}

	/** @return	The identifiers of the individuals of the file that satisfy the query, in the order of the file. */
	public List<String> evaluate(final QueryNode query){
		final List<String> ids = new ArrayList<>();
		for(final String id : individuals.keySet())
			if(matches(query, id))
				ids.add(id);
		return ids;
	}

	/** @return	Whether the individual satisfies the query ({@code false} if there is no such individual). */
	public boolean matches(final QueryNode query, final String individualId){
		final FLEFRecord individual = individuals.get(individualId);
		return (individual != null && test(query, individual));
	}


	private boolean test(final QueryNode node, final FLEFRecord individual){
		return switch(node){
			case QueryGroup group -> testGroup(group, individual);
			case QueryCondition.NameContains name -> nameContains(individual, name.text());
			case QueryCondition.SexIs sex -> (PreferredSex.of(individual, model) == sex.sex());
			case QueryCondition.HasTags tags -> model.tags().hasAll(individual.getId(), tags.tags());
			case QueryCondition.EventMatches event -> eventMatches(individual, event);
			case QueryCondition.Has has -> has(individual, has.fact());
			case QueryCondition.AttributeMatches attribute -> attributeMatches(individual, attribute);
			case QueryCondition.Related related -> related(individual, related);
		};
	}

	private boolean testGroup(final QueryGroup group, final FLEFRecord individual){
		boolean result;
		if(group.children().isEmpty())
			result = true;
		else if(group.operator() == QueryGroup.Operator.AND){
			result = true;
			for(final QueryNode child : group.children())
				if(!test(child, individual)){
					result = false;

					break;
				}
		}
		else{
			result = false;
			for(final QueryNode child : group.children())
				if(test(child, individual)){
					result = true;

					break;
				}
		}
		return (group.negated() != result);
	}


	/* ======================================================================
	 *                          Name
	 * ====================================================================== */

	private boolean nameContains(final FLEFRecord individual, final String text){
		final SearchQuery query = SearchQuery.parse(text);
		if(query.isEmpty())
			return true;

		final String names = namesOf.computeIfAbsent(individual.getId(), id -> fold(String.join(" | ",
			IndividualReader.extractFullNames(individual))));
		for(final SearchQuery.Term term : query.terms()){
			final boolean found = switch(term.kind()){
				case WORD, PHRASE -> names.contains(fold(term.text()));
				case WILDCARD -> anyWordMatches(names, fold(term.display()));
			};
			if(!found)
				return false;
		}
		return true;
	}

	private static String fold(final String text){
		return StringUtils.stripAccents(text)
			.toLowerCase(Locale.ROOT);
	}

	private static boolean anyWordMatches(final String text, final String pattern){
		int start = -1;
		for(int i = 0, length = text.length(); i <= length; i ++){
			final boolean inWord = (i < length && Character.isLetterOrDigit(text.charAt(i)));
			if(inWord && start < 0)
				start = i;
			else if(!inWord && start >= 0){
				if(glob(text, start, i, pattern, 0))
					return true;
				start = -1;
			}
		}
		return false;
	}

	/** @return	Whether the pattern ({@code *} any run, {@code ?} one character) matches the text between the positions. */
	private static boolean glob(final String text, final int from, final int to, final String pattern, final int patternPosition){
		int t = from;
		int p = patternPosition;
		while(p < pattern.length()){
			final char c = pattern.charAt(p);
			if(c == '*'){
				for(int skip = t; skip <= to; skip ++)
					if(glob(text, skip, to, pattern, p + 1))
						return true;
				return false;
			}
			if(t >= to || (c != '?' && c != text.charAt(t)))
				return false;
			t ++;
			p ++;
		}
		return (t == to);
	}


	/* ======================================================================
	 *                          Events
	 * ====================================================================== */

	private boolean eventMatches(final FLEFRecord individual, final QueryCondition.EventMatches criterion){
		for(final FLEFRecord event : index.principalEvents(individual.getId())){
			if(criterion.eventType() != null && !criterion.eventType().equalsIgnoreCase(EventHelper.eventType(event)))
				continue;
			if((criterion.fromYear() != null || criterion.toYear() != null) && !inYears(event, criterion.fromYear(), criterion.toYear()))
				continue;
			if(criterion.placeContains() != null){
				final String place = EventSummary.placeName(event, model);
				if(place == null || !fold(place).contains(fold(criterion.placeContains())))
					continue;
			}
			return true;
		}
		return false;
	}

	private boolean inYears(final FLEFRecord event, final Integer fromYear, final Integer toYear){
		final TemporalSpan span = spanOf(event);
		if(span == null)
			return false;

		final long first = (span.start() != null? span.start().jdn(): Long.MIN_VALUE);
		final long last = (span.isPoint()
			? span.start().jdn() + span.start().precisionSpanInDays() - 1
			: (span.end() != null? span.end().jdn(): Long.MAX_VALUE));
		return ((fromYear == null || last >= jdn(fromYear, 1, 1)) && (toYear == null || first <= jdn(toYear, 12, 31)));
	}

	private static long jdn(final int year, final int month, final int day){
		return LocalDate.of(year, month, day)
			.getLong(JulianFields.JULIAN_DAY);
	}

	private TemporalSpan spanOf(final FLEFRecord event){
		if(spansRead.add(event.getId())){
			final FLEFRecord date = FLEFRecordHelper.findChild(event, EventReader.TAG_DATE);
			if(date != null)
				try{
					spans.put(event.getId(), DateNormalizer.normalize(date));
				}
				catch(final IllegalArgumentException | DateTimeException ignored){
					//an invalid date is no evidence
				}
		}
		return spans.get(event.getId());
	}


	/* ======================================================================
	 *                          Facts, attributes, relatives
	 * ====================================================================== */

	private boolean has(final FLEFRecord individual, final QueryCondition.Fact fact){
		final String id = individual.getId();
		return switch(fact){
			case BIRTH -> hasEvent(id, EventReader.ENUM_TYPE_BIRTH, false);
			case DEATH -> hasEvent(id, EventReader.ENUM_TYPE_DEATH, false);
			case MARRIAGE -> hasEvent(id, EventReader.ENUM_TYPE_MARRIAGE, false);
			case BIRTH_SOURCE -> hasEvent(id, EventReader.ENUM_TYPE_BIRTH, true);
			case DEATH_SOURCE -> hasEvent(id, EventReader.ENUM_TYPE_DEATH, true);
			case PARENTS -> !index.parents(id).isEmpty();
			case SPOUSE -> !index.spouses(id).isEmpty();
			case CHILDREN -> !index.children(id).isEmpty();
			case SOURCES -> !FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_SOURCE).isEmpty();
			case NOTES -> !FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NOTE).isEmpty();
		};
	}

	private boolean hasEvent(final String individualId, final String type, final boolean cited){
		for(final FLEFRecord event : index.principalEvents(individualId))
			if(type.equalsIgnoreCase(EventHelper.eventType(event))
					&& (!cited || !FLEFRecordHelper.findChildren(event, TAG_SOURCE).isEmpty()))
				return true;
		return false;
	}

	private boolean attributeMatches(final FLEFRecord individual, final QueryCondition.AttributeMatches criterion){
		for(final FLEFRecord attribute : index.attributes(individual.getId())){
			if(!criterion.type().equalsIgnoreCase(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_TYPE)))
				continue;
			if(criterion.valueContains() == null)
				return true;

			final String value = FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_VALUE);
			if(value != null && fold(value).contains(fold(criterion.valueContains())))
				return true;
		}
		return false;
	}

	private boolean related(final FLEFRecord individual, final QueryCondition.Related related){
		final Set<String> relatives = switch(related.relation()){
			case PARENT -> index.parents(individual.getId());
			case SPOUSE -> index.spouses(individual.getId());
			case CHILD -> index.children(individual.getId());
		};
		for(final String relativeId : relatives){
			final FLEFRecord relative = individuals.get(relativeId);
			if(relative != null && test(related.query(), relative))
				return true;
		}
		return false;
	}

}

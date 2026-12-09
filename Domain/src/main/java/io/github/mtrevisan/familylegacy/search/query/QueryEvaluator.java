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

import io.github.mtrevisan.familylegacy.events.EventTimeline;
import io.github.mtrevisan.familylegacy.individual.IndividualIndex;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;


/**
 * Answers a {@link QueryNode} over the individuals of a file: which of them hold the conditions.
 * <p>
 * The individuals that the privacy policy hides are never in the answer, and are not counted as relatives either (a hidden spouse is not a
 * spouse that holds a condition): a saved search cannot be used to find out what the policy keeps from the views.
 * <p>
 * A birth or a death is any event of that type of the individual: when a file holds several births for one person (the sources disagree), the
 * individual matches if any of them does.
 */
public final class QueryEvaluator{

	private QueryEvaluator(){}


	/**
	 * @param model	The model.
	 * @param query	The question.
	 * @return	The individuals that hold it, in the order of the file.
	 */
	public static List<FLEFRecord> evaluate(final FLEFModel model, final QueryNode query){
		final Evaluation evaluation = new Evaluation(model);
		final List<FLEFRecord> result = new ArrayList<>();
		for(final IndividualIndex.Entry entry : evaluation.index.all())
			if(evaluation.isShown(entry) && evaluation.matches(entry, query))
				result.add(entry.record());
		return result;
	}

	/**
	 * @param model	The model.
	 * @param query	The question.
	 * @param individual	An individual.
	 * @return	Whether it holds the question (an individual that is hidden, or that is not in the file, does not).
	 */
	public static boolean matches(final FLEFModel model, final QueryNode query, final FLEFRecord individual){
		final Evaluation evaluation = new Evaluation(model);
		final IndividualIndex.Entry entry = (individual != null? evaluation.index.get(individual.getId()): null);
		return (entry != null && evaluation.isShown(entry) && evaluation.matches(entry, query));
	}


	private static final class Evaluation{

		private final FLEFModel model;
		private final IndividualIndex index;


		private Evaluation(final FLEFModel model){
			this.model = model;
			index = IndividualIndex.of(model);
		}


		private boolean isShown(final IndividualIndex.Entry entry){
			return !PrivacyService.isHidden(model, entry.record());
		}

		private boolean matches(final IndividualIndex.Entry entry, final QueryNode node){
			return switch(node){
				case QueryNode.Group group -> matchesGroup(entry, group);
				case QueryNode.Not not -> !matches(entry, not.item());
				case QueryNode.Name name -> containsWords(entry.name(), name.text());
				case QueryNode.Sex sex -> (entry.sex() == sex.sex());
				case QueryNode.Tag tag -> model.tags()
					.has(entry.id(), tag.tag());
				case QueryNode.EventDate date -> matchesDate(entry, date);
				case QueryNode.EventPlace place -> matchesPlace(entry, place);
				case QueryNode.Has has -> has(entry, has.fact());
				case QueryNode.Attribute attribute -> matchesAttribute(entry, attribute);
				case QueryNode.Cites cites -> cites(entry, cites.sourceId());
				case QueryNode.Relative relative -> matchesRelative(entry, relative);
			};
		}

		private boolean matchesGroup(final IndividualIndex.Entry entry, final QueryNode.Group group){
			//(a group that asks nothing is held by everyone)
			if(group.items().isEmpty())
				return true;

			if(group.operator() == QueryNode.Operator.AND){
				for(final QueryNode item : group.items())
					if(!matches(entry, item))
						return false;
				return true;
			}

			for(final QueryNode item : group.items())
				if(matches(entry, item))
					return true;
			return false;
		}

		private static boolean matchesDate(final IndividualIndex.Entry entry, final QueryNode.EventDate query){
			final long from = (query.fromYear() != null? EventTimeline.toJdn(LocalDate.of(query.fromYear(), 1, 1)): Long.MIN_VALUE);
			final long to = (query.toYear() != null? EventTimeline.toJdn(LocalDate.of(query.toYear(), 12, 31)): Long.MAX_VALUE);
			for(final IndividualIndex.EventFact event : entry.eventsOf(query.event())){
				final EventTimeline.DayRange range = event.range();
				if(range == null)
					continue;

				final boolean hit = (query.match() == QueryNode.DateMatch.OVERLAPS
					? range.overlaps(from, to)
					//(an open end of the date is not inside a closed end of the range)
					: range.first() >= from && range.last() <= to);
				if(hit)
					return true;
			}
			return false;
		}

		private static boolean matchesPlace(final IndividualIndex.Entry entry, final QueryNode.EventPlace query){
			for(final IndividualIndex.EventFact event : entry.eventsOf(query.event()))
				if(event.place() != null && containsWords(normalize(event.place()), query.place()))
					return true;
			return false;
		}

		private static boolean matchesAttribute(final IndividualIndex.Entry entry, final QueryNode.Attribute query){
			for(final IndividualIndex.AttributeFact attribute : entry.attributes())
				if(query.attribute().equals(attribute.type()) && (query.value() == null || containsWords(normalize(attribute.value()), query.value())))
					return true;
			return false;
		}

		/** @return	Whether the individual, or one of its events, cites the source. */
		private static boolean cites(final IndividualIndex.Entry entry, final String sourceId){
			if(citesSource(entry.record(), sourceId))
				return true;
			for(final IndividualIndex.EventFact event : entry.events())
				if(citesSource(event.event(), sourceId))
					return true;
			return false;
		}

		private static boolean citesSource(final FLEFRecord record, final String sourceId){
			for(final FLEFRecord citation : FLEFRecordHelper.findChildren(record, SourceCitationReader.TAG_SOURCE))
				if(sourceId.equals(SourceCitationReader.extractSource(citation)))
					return true;
			return false;
		}

		private boolean matchesRelative(final IndividualIndex.Entry entry, final QueryNode.Relative query){
			final List<String> ids = switch(query.relation()){
				case PARENT -> entry.parents();
				case FATHER -> entry.fathers();
				case MOTHER -> entry.mothers();
				case PARTNER -> entry.partners();
				case CHILD -> entry.children();
			};
			for(final String id : ids){
				final IndividualIndex.Entry relative = index.get(id);
				if(relative != null && isShown(relative) && matches(relative, query.item()))
					return true;
			}
			return false;
		}

		private boolean has(final IndividualIndex.Entry entry, final QueryNode.Fact fact){
			return switch(fact){
				case NAME -> !entry.name().isEmpty();
				case BIRTH -> !entry.eventsOf(EventReader.ENUM_TYPE_BIRTH).isEmpty();
				case BIRTH_DATE -> hasEvent(entry, EventReader.ENUM_TYPE_BIRTH, event -> event.range() != null);
				case BIRTH_PLACE -> hasEvent(entry, EventReader.ENUM_TYPE_BIRTH, event -> StringUtils.isNotBlank(event.place()));
				case BIRTH_SOURCE -> hasEvent(entry, EventReader.ENUM_TYPE_BIRTH, IndividualIndex.EventFact::hasSource);
				case DEATH -> !entry.eventsOf(EventReader.ENUM_TYPE_DEATH).isEmpty();
				case DEATH_DATE -> hasEvent(entry, EventReader.ENUM_TYPE_DEATH, event -> event.range() != null);
				case DEATH_PLACE -> hasEvent(entry, EventReader.ENUM_TYPE_DEATH, event -> StringUtils.isNotBlank(event.place()));
				case DEATH_SOURCE -> hasEvent(entry, EventReader.ENUM_TYPE_DEATH, IndividualIndex.EventFact::hasSource);
				case SOURCE -> entry.hasSource();
				case NOTE -> entry.hasNote();
				case FATHER -> hasShown(entry.fathers());
				case MOTHER -> hasShown(entry.mothers());
				case PARENT -> hasShown(entry.parents());
				case PARTNER -> hasShown(entry.partners());
				case CHILD -> hasShown(entry.children());
				case OCCUPATION -> entry.attributes().stream()
					.anyMatch(attribute -> IndividualAttributeReader.ENUM_TYPE_OCCUPATION.equals(attribute.type()));
			};
		}

		private static boolean hasEvent(final IndividualIndex.Entry entry, final String type,
				final Predicate<IndividualIndex.EventFact> test){
			return entry.eventsOf(type).stream()
				.anyMatch(test);
		}

		/** @return	Whether some of the individuals exists in the file and is not hidden. */
		private boolean hasShown(final List<String> ids){
			for(final String id : ids){
				final IndividualIndex.Entry relative = index.get(id);
				if(relative != null && isShown(relative))
					return true;
			}
			return false;
		}

	}


	/** @return	The text as it is compared: without accents, in lower case. */
	private static String normalize(final String text){
		return StringUtils.stripAccents(StringUtils.defaultString(text))
			.toLowerCase(Locale.ROOT);
	}

	/**
	 * @param normalizedText	A text, already normalized.
	 * @param words	Words to look for, in any form: they are normalized here.
	 * @return	Whether every word is in the text.
	 */
	private static boolean containsWords(final String normalizedText, final String words){
		for(final String word : StringUtils.split(normalize(words)))
			if(!normalizedText.contains(word))
				return false;
		return true;
	}

}

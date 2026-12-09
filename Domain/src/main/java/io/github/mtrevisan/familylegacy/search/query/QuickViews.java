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
import io.github.mtrevisan.familylegacy.io.model.readers.Name;
import io.github.mtrevisan.familylegacy.io.model.readers.NameAnatomyService;
import io.github.mtrevisan.familylegacy.io.model.readers.NamePart;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;


/**
 * The <em>quick views</em>: the "who else..." questions that can be asked about an individual (who has the same surname, was born in the
 * same place or in the same year, is cited in the same source). Each is built as an ordinary {@link QueryNode}, so the advanced search
 * answers it and the user can refine it: there is no engine of its own.
 * <p>
 * The individual itself holds the condition it was built from, so it is in the answer too.
 */
public final class QuickViews{

	/** The questions. */
	public enum Kind{
		/** Same surname (the family name of its names). */
		SAME_SURNAME,
		/** Born in the same place. */
		SAME_BIRTH_PLACE,
		/** Born in the same year. */
		SAME_BIRTH_YEAR,
		/** Cited in one of the sources the individual is cited in. */
		SAME_SOURCE
	}


	private QuickViews(){}


	/**
	 * @param model	The model.
	 * @param individual	The individual the question is about.
	 * @param kind	The question.
	 * @return	The query that answers it, {@code null} if the individual has nothing to ask it with (no surname, no birth place...).
	 */
	public static QueryNode of(final FLEFModel model, final FLEFRecord individual, final Kind kind){
		if(individual == null)
			return null;

		final IndividualIndex.Entry entry = IndividualIndex.of(model)
			.get(individual.getId());
		if(entry == null)
			return null;

		try{
			return switch(kind){
				case SAME_SURNAME -> sameSurname(individual);
				case SAME_BIRTH_PLACE -> sameBirthPlace(entry);
				case SAME_BIRTH_YEAR -> sameBirthYear(entry);
				case SAME_SOURCE -> sameSource(entry);
			};
		}
		catch(final IllegalArgumentException ignored){
			//(a value the conditions do not accept: a year out of range...)
			return null;
		}
	}


	private static QueryNode sameSurname(final FLEFRecord individual){
		for(final Name name : NameAnatomyService.extractForIndividual(individual))
			for(final NamePart part : name.parts())
				if(NameReader.ENUM_PART_TYPE_FAMILY.equalsIgnoreCase(part.type()) && StringUtils.isNotBlank(part.value()))
					return new QueryNode.Name(part.value());
		return null;
	}

	private static QueryNode sameBirthPlace(final IndividualIndex.Entry entry){
		for(final IndividualIndex.EventFact birth : entry.eventsOf(EventReader.ENUM_TYPE_BIRTH))
			if(StringUtils.isNotBlank(birth.place()))
				return new QueryNode.EventPlace(EventReader.ENUM_TYPE_BIRTH, birth.place());
		return null;
	}

	private static QueryNode sameBirthYear(final IndividualIndex.Entry entry){
		for(final IndividualIndex.EventFact birth : entry.eventsOf(EventReader.ENUM_TYPE_BIRTH)){
			final EventTimeline.DayRange range = birth.range();
			//(a date with an open end, "before 1800", tells no year)
			if(range == null || range.first() == Long.MIN_VALUE || range.last() == Long.MAX_VALUE)
				continue;

			try{
				final int from = EventTimeline.toDate(range.first())
					.getYear();
				final int to = EventTimeline.toDate(range.last())
					.getYear();
				return new QueryNode.EventDate(EventReader.ENUM_TYPE_BIRTH, from, to,
					(from == to? QueryNode.DateMatch.WITHIN: QueryNode.DateMatch.OVERLAPS));
			}
			catch(final DateTimeException ignored){
				//(a day out of the range of the dates)
			}
		}
		return null;
	}

	private static QueryNode sameSource(final IndividualIndex.Entry entry){
		final Set<String> sourceIds = new LinkedHashSet<>();
		collectSources(entry.record(), sourceIds);
		for(final IndividualIndex.EventFact event : entry.events())
			collectSources(event.event(), sourceIds);
		if(sourceIds.isEmpty())
			return null;

		final List<QueryNode> items = new ArrayList<>(sourceIds.size());
		for(final String sourceId : sourceIds)
			items.add(new QueryNode.Cites(sourceId));
		return (items.size() == 1? items.getFirst(): new QueryNode.Group(QueryNode.Operator.OR, items));
	}

	private static void collectSources(final FLEFRecord record, final Set<String> sourceIds){
		for(final FLEFRecord citation : FLEFRecordHelper.findChildren(record, SourceCitationReader.TAG_SOURCE)){
			final String sourceId = StringUtils.trimToNull(SourceCitationReader.extractSource(citation));
			if(sourceId != null)
				sourceIds.add(sourceId);
		}
	}

}

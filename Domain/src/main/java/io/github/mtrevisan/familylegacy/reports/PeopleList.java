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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.events.EventTimeline;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.Name;
import io.github.mtrevisan.familylegacy.io.model.readers.NameAnatomyService;
import io.github.mtrevisan.familylegacy.io.model.readers.NamePart;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.reports.index.RelationIndex;
import io.github.mtrevisan.familylegacy.search.SearchMatcher;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


/**
 * The people list: everybody in the file as a row of a table (name, birth, death, place of birth, number of citations, whether the parents
 * are known), to browse, to sort and to filter. The quick filters use the rules of the documentation coverage (an individual is documented
 * when it, or one of its events, attributes or relationships, carries a supporting citation). The privacy policy is respected: what is hidden
 * is not listed.
 * <p>
 * The list is read-only; it is built once for a model, and what is shown is a filter of it.
 *
 * @param rows	One row for each visible individual, in the order of the file.
 */
public record PeopleList(List<Row> rows){

	/**
	 * @param individual	The individual.
	 * @param name	The first name of the individual as text, empty if it has none.
	 * @param nameSegments	The parts of the name, in order, each with whether it is a nickname (to show it in italic).
	 * @param allNames	Every name of the individual, nicknames included, one after the other (what the filter looks in).
	 * @param birthDate	The date of the birth as shown, empty if unknown.
	 * @param birthKey	The day of the birth to sort by, {@link Long#MAX_VALUE} if unknown.
	 * @param birthPlace	The place of the birth, empty if unknown.
	 * @param deathDate	The date of the death as shown, empty if unknown.
	 * @param deathKey	The day of the death to sort by, {@link Long#MAX_VALUE} if unknown.
	 * @param citations	How many citations the individual, its events, attributes and relationships carry.
	 * @param hasParents	Whether at least one parent is known.
	 * @param documented	Whether a supporting citation backs the individual (see {@link DocumentationCoverage}).
	 * @param tags	The free tags of the individual (see {@link RecordTags}), sorted.
	 */
	public record Row(FLEFRecord individual, String name, List<NameSegment> nameSegments, String allNames, String birthDate, long birthKey, String birthPlace, String deathDate,
			long deathKey, int citations, boolean hasParents, boolean documented, List<String> tags){

		/** @return	Whether the row is the one of a quick filter. */
		public boolean matches(final QuickFilter filter){
			return switch(filter){
				case NO_BIRTH_DATE -> birthDate.isEmpty();
				case NO_PARENTS -> !hasParents;
				case NO_SOURCE -> !documented;
			};
		}

		/** @return	Whether the individual has the tag. */
		public boolean hasTag(final String tag){
			return tags.stream().anyMatch(tag::equalsIgnoreCase);
		}

		/**
		 * @param text	The words to look for.
		 * @param modes	How to match them (whole words, typos, all the words...), as in every search of the program.
		 * @return	Whether the text is found in any name of the individual (the nicknames too), the dates or the place.
		 */
		public boolean matches(final String text, final Set<SearchMode> modes){
			final String haystack = name + ' ' + allNames + ' ' + birthDate + ' ' + birthPlace + ' ' + deathDate;
			return SearchMatcher.score(text, haystack, modes).passes();
		}

	}

	/**
	 * A part of a name.
	 *
	 * @param text	The text of the part.
	 * @param nickname	Whether it is a nickname (of the given or of the family name), that the lists show in italic.
	 */
	public record NameSegment(String text, boolean nickname){}

	/** The quick filters: what an individual lacks. */
	public enum QuickFilter{NO_BIRTH_DATE, NO_PARENTS, NO_SOURCE}


	/** @return	The tags that at least one individual has, sorted. */
	public List<String> tags(){
		final Set<String> all = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		for(final Row row : rows)
			all.addAll(row.tags());
		return List.copyOf(all);
	}

	/**
	 * @param text	The text to look for, {@code null} or blank for everybody.
	 * @param filters	The quick filters that must all hold.
	 * @param tag	The tag the individuals must have, {@code null} for any.
	 * @return	The rows that match, in the order of the list.
	 */
	public List<Row> filter(final String text, final Set<QuickFilter> filters, final String tag){
		return filter(text, EnumSet.noneOf(SearchMode.class), filters, tag);
	}

	/**
	 * @param text	The words to look for, {@code null} or blank for everybody.
	 * @param modes	How the words are matched (see {@link SearchMode}).
	 * @param filters	The quick filters that must all hold.
	 * @param tag	The tag the individuals must have, {@code null} for any.
	 * @return	The rows that pass, in the order of the list.
	 */
	public List<Row> filter(final String text, final Set<SearchMode> modes, final Set<QuickFilter> filters, final String tag){
		final boolean noText = StringUtils.isBlank(text);
		final List<Row> result = new ArrayList<>(rows.size());
		for(final Row row : rows){
			if(!noText && !row.matches(text, modes))
				continue;
			if(tag != null && !row.hasTag(tag))
				continue;

			boolean keep = true;
			for(final QuickFilter filter : filters)
				if(!row.matches(filter)){
					keep = false;
					break;
				}
			if(keep)
				result.add(row);
		}
		return result;
	}


	/**
	 * Reads the model.
	 *
	 * @param model	The model.
	 * @return	The list of the visible individuals.
	 */
	public static PeopleList of(final FLEFModel model){
		final RelationIndex index = RelationIndex.build(model, record -> PrivacyService.isVisible(model, record));
		final List<FLEFRecord> individuals = PrivacyService.visible(model, model.getRecordsByType(IndividualReader.TYPE));
		final Set<String> documented = DocumentationCoverage.documentedIndividuals(individuals, index);
		final Map<String, List<EventHelper.Participation>> participations = EventHelper.participationsByEvent(model);

		final List<Row> rows = new ArrayList<>(individuals.size());
		for(final FLEFRecord person : individuals){
			final FLEFRecord birth = principalEvent(index, participations, person, EventReader.ENUM_TYPE_BIRTH);
			final FLEFRecord death = principalEvent(index, participations, person, EventReader.ENUM_TYPE_DEATH);
			final List<NameSegment> segments = nameSegments(person);
			rows.add(new Row(person, join(segments), segments, allNamesOf(person), StringUtils.defaultString(EventHelper.eventDateRaw(birth)), sortKey(birth),
				StringUtils.defaultString(EventSummary.placeName(birth, model)), StringUtils.defaultString(EventHelper.eventDateRaw(death)),
				sortKey(death), citations(person, index), !index.parentsOf(person).isEmpty(), documented.contains(person.getId()),
				tagsOf(model, person)));
		}
		return new PeopleList(List.copyOf(rows));
	}

	private static List<String> tagsOf(final FLEFModel model, final FLEFRecord person){
		return model.tags().get(person.getId());
	}

	private static long sortKey(final FLEFRecord event){
		final EventTimeline.DayRange range = (event != null? EventTimeline.dayRange(event): null);
		return (range != null? range.sortKey(): Long.MAX_VALUE);
	}

	private static int citations(final FLEFRecord person, final RelationIndex index){
		int count = count(person);
		for(final FLEFRecord event : index.eventsOf(person))
			count += count(event);
		for(final FLEFRecord attribute : index.attributesOf(person))
			count += count(attribute);
		for(final FLEFRecord relationship : index.relationshipsOfSubject(person))
			count += count(relationship);
		return count;
	}

	private static int count(final FLEFRecord record){
		return FLEFRecordHelper.findChildren(record, SourceCitationReader.TAG_SOURCE)
			.size();
	}

	/** @return	The first event of the type that the individual is the main one of (a witness of a birth is not born in it), {@code null} if none. */
	private static FLEFRecord principalEvent(final RelationIndex index, final Map<String, List<EventHelper.Participation>> participations,
			final FLEFRecord person, final String type){
		for(final FLEFRecord event : index.eventsOf(person)){
			if(!type.equalsIgnoreCase(EventHelper.eventType(event)))
				continue;

			for(final EventHelper.Participation participation : participations.getOrDefault(event.getId(), List.of()))
				if(person.getId().equals(participation.participantId())
						&& (StringUtils.isBlank(participation.role()) || EventParticipationReader.ENUM_ROLE_PRINCIPAL.equals(participation.role())))
					return event;
		}
		return null;
	}

	private static List<NameSegment> nameSegments(final FLEFRecord person){
		final List<Name> names = NameAnatomyService.extractForIndividual(person);
		if(names.isEmpty())
			return List.of();

		final Name name = names.getFirst();
		final boolean nicknameName = NameReader.ENUM_PERSONAL_TYPE_NICKNAME.equals(name.type());
		final List<NameSegment> segments = new ArrayList<>();
		for(final NamePart part : name.parts()){
			if(StringUtils.isBlank(part.value()))
				continue;

			final boolean nickname = (nicknameName || NameReader.ENUM_PART_TYPE_NICKNAME.equals(part.type())
				|| NameReader.ENUM_PART_TYPE_FAMILY_NICKNAME.equals(part.type()));
			segments.add(new NameSegment(part.value().strip(), nickname));
		}
		return List.copyOf(segments);
	}

	/** Every part of every name, the nicknames and the other names included. */
	private static String allNamesOf(final FLEFRecord person){
		final StringBuilder text = new StringBuilder();
		for(final Name name : NameAnatomyService.extractForIndividual(person)){
			for(final NamePart part : name.parts())
				if(StringUtils.isNotBlank(part.value()))
					text.append(part.value().strip()).append(' ');
			if(!name.hasParts() && StringUtils.isNotBlank(name.value()))
				text.append(name.value().strip()).append(' ');
			text.append('\n');
		}
		return text.toString();
	}

	private static String join(final List<NameSegment> segments){
		final StringBuilder text = new StringBuilder();
		for(final NameSegment segment : segments){
			if(!text.isEmpty())
				text.append(' ');
			text.append(segment.text());
		}
		return text.toString();
	}

}

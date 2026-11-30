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
package io.github.mtrevisan.familylegacy.ai.context;

import io.github.mtrevisan.familylegacy.ai.privacy.AiPrivacyGate;
import io.github.mtrevisan.familylegacy.ai.privacy.AiScope;
import io.github.mtrevisan.familylegacy.ai.privacy.Exposure;
import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.individual.IndividualIndex;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.JulianDay;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;


/**
 * What the builders of a context share: the file read once, the privacy gate that every name and every line goes through, and the way a
 * record is written in a line (the same everywhere, so that a model learns it once).
 * <p>
 * Nothing is written about a record without asking the gate: a name comes from {@link #who(String)}, an event from
 * {@link #eventLine(FLEFRecord, String)}, a free text from {@link #freeText(FLEFRecord, String)}.
 * </p>
 */
final class Facts{

	/** The longest a free text is given: a note of pages is not context. */
	static final int MAX_TEXT = 600;
	private static final String SEPARATOR = " · ";
	private static final String NO_DATE = "(no date)";

	final FLEFModel model;
	final ContextRequest request;
	final AiPrivacyGate gate;
	final IndividualIndex index;
	/** The historical dataset, {@code null} if none is installed. */
	final HistoricalKnowledge history;
	/** The jurisdictions that applied to the events written so far, each once, with the places it was seen for. */
	final Map<String, Setting> setting = new LinkedHashMap<>();
	/** How many free texts the gate kept back (said once in the context). */
	int withheldTexts;
	/** How many records the privacy left out of the lists. */
	int hiddenRecords;


	/** A jurisdiction of the dataset that applied to some place of the context, and the places. */
	record Setting(HistoricalFact fact, Set<String> places){}


	Facts(final ContextRequest request, final HistoricalKnowledge history){
		this.request = request;
		this.history = history;
		model = request.model();
		gate = new AiPrivacyGate(model, (request.external()? AiScope.EXTERNAL: AiScope.LOCAL_ONLY), request.allowFreeText(), request.today());
		index = new IndividualIndex(model);
	}


	/** @return	The address of an entry of the historical dataset, as written in a line: {@code (hist:J7)}. */
	static String historyAddr(final String id){
		return "(" + HistoricalKnowledge.PREFIX + id + ")";
	}

	/**
	 * Notes which jurisdictions the place was under in the year of the event, for the section that tells the setting, and says which state it
	 * was: {@code under Republic of Venice (hist:J1)}.
	 *
	 * @return	The note for the line of the event, {@code null} if there is no dataset, or it has nothing for this place and year.
	 */
	private String jurisdictionNote(final FLEFRecord event, final String place){
		final Integer year = yearOf(event);
		if(history == null || year == null || StringUtils.isBlank(place))
			return null;

		final List<String> states = new ArrayList<>();
		for(final HistoricalFact fact : history.jurisdictions(place, year)){
			setting.computeIfAbsent(fact.id(), k -> new Setting(fact, new TreeSet<>()))
				.places()
				.add(place);
			if(fact.kind().equals("state"))
				states.add(fact.title() + " " + historyAddr(fact.id()));
		}
		return (states.isEmpty()? null: "under " + String.join(" / ", states));
	}

	/** @return	The address of the record, as written in a line: {@code (flef:I12)}. */
	static String addr(final String id){
		return "(" + RecordAddress.of(id).uri() + ")";
	}

	/** @return	How an individual is named: {@code Giovanni Rossi (flef:I1)}, {@code Living (flef:I6)}; {@code null} if it may not be named. */
	String who(final String individualId){
		final String label = gate.label(individualId);
		if(label == null){
			hiddenRecords ++;
			return null;
		}
		return label + " " + addr(individualId);
	}

	/** @return	The text if the gate gives it, {@code null} (and counted as withheld) if not; long texts are cut. */
	String freeText(final FLEFRecord owner, final String text){
		if(StringUtils.isBlank(text))
			return null;

		final String given = gate.freeText(owner, text);
		if(given == null){
			withheldTexts ++;
			return null;
		}
		final String single = StringUtils.normalizeSpace(given);
		return (single.length() > MAX_TEXT
			? single.substring(0, MAX_TEXT) + "… [cut, " + single.length() + " characters in all]"
			: single);
	}

	/** @return	The years the individual lived, as far as its (visible) birth and death say: {@code 1780–1840}, {@code ?–1840}, empty if nothing. */
	String lifespan(final String individualId){
		final Integer birth = vitalYear(individualId, EventReader.ENUM_TYPE_BIRTH);
		final Integer death = vitalYear(individualId, EventReader.ENUM_TYPE_DEATH);
		if(birth == null && death == null)
			return StringUtils.EMPTY;
		return (birth != null? birth.toString(): "?") + "–" + (death != null? death.toString(): "");
	}

	private Integer vitalYear(final String individualId, final String type){
		for(final FLEFRecord event : index.principalEvents(individualId))
			if(type.equalsIgnoreCase(EventHelper.eventType(event)) && gate.exposure(event) == Exposure.VISIBLE){
				final Integer year = yearOf(event);
				if(year != null)
					return year;
			}
		return null;
	}

	/** @return	The year of the event (the representative one), {@code null} if the date is missing or invalid. */
	Integer yearOf(final FLEFRecord event){
		final TemporalSpan span = spanOf(event);
		return (span != null? JulianDay.toGregorian(span.representativeDate().jdn())[0]: null);
	}

	private static TemporalSpan spanOf(final FLEFRecord event){
		final FLEFRecord date = FLEFRecordHelper.findChild(event, EventReader.TAG_DATE);
		if(date == null)
			return null;

		try{
			return DateNormalizer.normalize(date);
		}
		catch(final IllegalArgumentException | DateTimeException ignored){
			return null;
		}
	}

	/** @return	The events in chronological order (the ones with no usable date last, in the order given). */
	List<FLEFRecord> chronological(final List<FLEFRecord> events){
		final List<FLEFRecord> sorted = new ArrayList<>(events);
		sorted.sort(Comparator.comparingLong(event -> {
			final TemporalSpan span = spanOf(event);
			return (span != null? span.minJdn() == Long.MIN_VALUE? span.representativeDate().jdn(): span.minJdn(): Long.MAX_VALUE);
		}));
		return sorted;
	}


	/** @return	The place of the event as written in a line, {@code null} if none or if it may not be given. */
	String placeOf(final FLEFRecord event){
		final String placeId = EventHelper.eventPlaceId(event);
		if(placeId != null && gate.exposure(model.getRecordById(placeId)) == Exposure.HIDDEN)
			return null;
		return EventSummary.placeName(event, model);
	}

	/**
	 * One line about an event: the date, the type, the place, the description, who else took part, and the sources cited.
	 *
	 * @param event	The event.
	 * @param subjectId	The individual the line is written for (it is left out of the people who took part), or {@code null}.
	 * @return	The line, {@code null} if the event may not be given.
	 */
	String eventLine(final FLEFRecord event, final String subjectId){
		if(gate.exposure(event) == Exposure.HIDDEN){
			hiddenRecords ++;
			return null;
		}

		final StringBuilder line = new StringBuilder();
		final String date = EventHelper.eventDateRaw(event);
		line.append(StringUtils.isNotBlank(date)? date: NO_DATE).append(SEPARATOR).append(EventHelper.eventType(event));
		final String place = placeOf(event);
		if(StringUtils.isNotBlank(place))
			line.append(SEPARATOR).append(place);
		final String under = jurisdictionNote(event, place);
		if(under != null)
			line.append(SEPARATOR).append(under);
		final String description = freeText(event, EventHelper.eventDescription(event));
		if(description != null)
			line.append(SEPARATOR).append(description);

		final List<String> others = new ArrayList<>();
		for(final EventHelper.Participation p : index.participations(event.getId()))
			if(IndividualReader.TYPE.equalsIgnoreCase(p.participantType()) && !p.participantId().equals(subjectId)){
				final String name = who(p.participantId());
				if(name != null)
					others.add(name + (StringUtils.isNotBlank(p.role())? " as " + p.role(): ""));
			}
		if(!others.isEmpty())
			line.append(SEPARATOR).append("with ").append(String.join(", ", others));

		final List<String> sources = citedSources(event);
		if(!sources.isEmpty())
			line.append(SEPARATOR).append("cited: ").append(String.join("; ", sources));
		else
			line.append(SEPARATOR).append("no source");
		return line.append(' ').append(addr(event.getId())).toString();
	}

	/** @return	The sources the record cites, one text each ({@code Title (flef:S1), locator, supports}); the ones that may not be given are left out. */
	List<String> citedSources(final FLEFRecord holder){
		final List<String> sources = new ArrayList<>();
		for(final FLEFRecord citation : FLEFRecordHelper.findChildren(holder, SourceCitationReader.TAG_SOURCE)){
			final String sourceId = FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_SOURCE);
			final FLEFRecord source = (sourceId != null? model.getRecordById(sourceId): null);
			if(source == null || gate.exposure(source) == Exposure.HIDDEN){
				hiddenRecords ++;
				continue;
			}

			final StringBuilder text = new StringBuilder(sourceTitle(source)).append(' ').append(addr(sourceId));
			final String locator = FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_LOCATOR);
			if(StringUtils.isNotBlank(locator))
				text.append(", ").append(StringUtils.normalizeSpace(locator));
			final String stance = FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_STANCE);
			if(StringUtils.isNotBlank(stance))
				text.append(", ").append(stance);
			sources.add(text.toString());
		}
		return sources;
	}

	/** @return	The title of the source (its identifier if it has none). */
	static String sourceTitle(final FLEFRecord source){
		final String title = FLEFRecordHelper.getChildValue(source, SourceReader.TAG_TITLE + "." + SourceReader.TAG_TITLE_VALUE);
		return (StringUtils.isNotBlank(title)? StringUtils.normalizeSpace(title): source.getId());
	}

	/** @return	A short name of what a record is, without naming anybody ({@code birth 1780}, {@code attribute occupation}). */
	String describe(final FLEFRecord record){
		if(EventReader.isOfType(record)){
			final Integer year = yearOf(record);
			return EventHelper.eventType(record) + (year != null? " " + year: "");
		}
		if(IndividualReader.isOfType(record))
			return "the individual";
		final String type = FLEFRecordHelper.getChildValue(record, "type");
		return Strings.CS.removeStart(record.getTag().toLowerCase(Locale.ROOT), "individual_") + (StringUtils.isNotBlank(type)? " " + type: "");
	}


	/* ======================================================================
	 *                          Findings
	 * ====================================================================== */

	/**
	 * @param ids	The records the context is about.
	 * @return	The findings about them that may be given, as lines. A finding is given only if every record it is about may be named in full
	 * 	(its text was written from the data of those records, and the gate cannot see inside a sentence).
	 */
	List<String> findingLines(final Set<String> ids){
		return findingLines(ids, finding -> true);
	}

	/** @return	The findings of the kinds that start with one of the prefixes, as {@link #findingLines(Set)} gives them. */
	List<String> findingLines(final Set<String> ids, final List<String> kindPrefixes){
		return findingLines(ids, finding -> finding.kind() != null && kindPrefixes.stream().anyMatch(finding.kind()::startsWith));
	}

	private List<String> findingLines(final Set<String> ids, final Predicate<ContextFinding> filter){
		final List<String> lines = new ArrayList<>();
		for(final ContextFinding finding : request.findings()){
			if(!filter.test(finding) || finding.recordIds().stream().noneMatch(ids::contains))
				continue;

			final boolean allowed = finding.recordIds().stream()
				.allMatch(id -> gate.exposure(id) == Exposure.VISIBLE);
			if(!allowed){
				hiddenRecords ++;
				continue;
			}

			final List<String> about = new ArrayList<>();
			for(final String id : finding.recordIds())
				about.add(addr(id));
			lines.add("[" + finding.severity() + "] " + finding.title() + (StringUtils.isNotBlank(finding.explanation())
				? ": " + StringUtils.normalizeSpace(finding.explanation()): "") + " " + String.join(" ", about));
		}
		return lines;
	}

	/** @return	The identifiers of a record and of the events and attributes of an individual: what a finding may be about. */
	Set<String> idsAbout(final String individualId){
		final Set<String> ids = new LinkedHashSet<>();
		ids.add(individualId);
		for(final FLEFRecord event : index.events(individualId))
			ids.add(event.getId());
		for(final FLEFRecord attribute : index.attributes(individualId))
			ids.add(attribute.getId());
		return ids;
	}

	/** @return	Whether the participation is one of an individual, in the role of principal. */
	static boolean isPrincipalIndividual(final EventHelper.Participation p){
		return (IndividualReader.TYPE.equalsIgnoreCase(p.participantType())
			&& EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(p.role()));
	}

}

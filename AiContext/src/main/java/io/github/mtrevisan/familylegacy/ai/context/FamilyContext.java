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

import io.github.mtrevisan.familylegacy.ai.privacy.Exposure;
import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.externalcontext.ContextOption;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.sources.EvidenceTrace;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


/**
 * The context of the family of an individual: the individual, their parents, their partners and their children. Who they are, what happened
 * to them in order, where, how well it is documented, what is missing and what conflicts.
 */
final class FamilyContext{

	private static final String SEPARATOR = " · ";
	private static final List<String> VITAL_TYPES = List.of(EventReader.ENUM_TYPE_BIRTH, EventReader.ENUM_TYPE_DEATH,
		EventReader.ENUM_TYPE_MARRIAGE);


	private FamilyContext(){}


	/** @return	The context, {@code null} if the individual does not exist or may not be named at all. */
	static ContextDocument build(final Facts facts, final String individualId, final String[] problem){
		final FLEFRecord individual = facts.index.individuals().get(individualId);
		if(individual == null){
			problem[0] = "There is no individual " + Facts.addr(individualId);
			return null;
		}
		if(facts.gate.exposure(individual) == Exposure.HIDDEN){
			problem[0] = "The individual " + Facts.addr(individualId) + " may not be given";
			return null;
		}

		//the members, with their role towards the individual
		final Map<String, String> roles = new LinkedHashMap<>();
		roles.put(individualId, "the individual");
		for(final String id : facts.index.parents(individualId))
			roles.putIfAbsent(id, "parent");
		for(final String id : facts.index.spouses(individualId))
			roles.putIfAbsent(id, "spouse");
		for(final String id : facts.index.children(individualId))
			roles.putIfAbsent(id, "child");
		if(facts.request.options().contains(ContextOption.SIBLINGS))
			for(final String parentId : facts.index.parents(individualId))
				for(final String id : facts.index.children(parentId))
					if(!id.equals(individualId))
						roles.putIfAbsent(id, "sibling");

		//what may be said of each: a masked one is a member whose life is not told
		final List<String> memberIds = new ArrayList<>();
		final List<String> memberLines = new ArrayList<>();
		for(final Map.Entry<String, String> member : roles.entrySet()){
			final String who = facts.who(member.getKey());
			if(who == null)
				continue;

			final boolean visible = (facts.gate.exposure(member.getKey()) == Exposure.VISIBLE);
			final String lifespan = (visible? facts.lifespan(member.getKey()): StringUtils.EMPTY);
			memberLines.add(member.getValue() + ": " + who + (lifespan.isEmpty()? "": SEPARATOR + lifespan));
			if(visible)
				memberIds.add(member.getKey());
		}

		final ContextDocument document = new ContextDocument("family", RecordAddress.of(individualId).uri(),
			"Family of " + facts.gate.label(individualId) + " " + Facts.addr(individualId));
		document.add("Members", 0, memberLines);
		document.add("Chronology", 1, chronology(facts, memberIds));
		document.add("Historical setting", 2, HistoryLines.setting(facts));
		document.add("Movements", 3, movements(facts, memberIds));
		document.add("Source coverage", 4, coverage(facts, memberIds));
		document.add("Missing evidence", 5, missing(facts, memberIds));
		document.add("Conflicts", 6, conflicts(facts, memberIds));
		if(facts.hiddenRecords > 0)
			document.omit(facts.hiddenRecords + " records or findings are not given because of their privacy");
		return document;
	}


	/** The births, the marriages, the deaths and the other events of the members, in order, each event once. */
	private static List<String> chronology(final Facts facts, final List<String> memberIds){
		final Set<FLEFRecord> events = new LinkedHashSet<>();
		for(final String id : memberIds)
			events.addAll(facts.index.principalEvents(id));

		final List<String> lines = new ArrayList<>();
		for(final FLEFRecord event : facts.chronological(new ArrayList<>(events))){
			final String line = facts.eventLine(event, null);
			if(line != null)
				lines.add(line);
		}
		return lines;
	}

	/** The places the members were in, in the order of the first year: how many events, in which years, who. */
	private static List<String> movements(final Facts facts, final List<String> memberIds){
		final class Stay{

			int first = Integer.MAX_VALUE;
			int last = Integer.MIN_VALUE;
			int events;
			final Set<String> who = new TreeSet<>();

		}
		final Map<String, Stay> stays = new LinkedHashMap<>();
		for(final String id : memberIds)
			for(final FLEFRecord event : facts.chronological(facts.index.principalEvents(id))){
				final String place = (facts.gate.exposure(event) != Exposure.HIDDEN? facts.placeOf(event): null);
				if(StringUtils.isBlank(place))
					continue;

				final Stay stay = stays.computeIfAbsent(place, k -> new Stay());
				stay.events ++;
				final Integer year = facts.yearOf(event);
				if(year != null){
					stay.first = Math.min(stay.first, year);
					stay.last = Math.max(stay.last, year);
				}
				stay.who.add(facts.gate.label(id) + " " + Facts.addr(id));
			}

		final List<Map.Entry<String, Stay>> ordered = new ArrayList<>(stays.entrySet());
		ordered.sort((a, b) -> Integer.compare(a.getValue().first, b.getValue().first));
		final List<String> lines = new ArrayList<>();
		for(final Map.Entry<String, Stay> entry : ordered){
			final Stay stay = entry.getValue();
			lines.add(entry.getKey() + SEPARATOR + (stay.first != Integer.MAX_VALUE
				? (stay.first == stay.last? Integer.toString(stay.first): stay.first + "–" + stay.last): "no usable date")
				+ SEPARATOR + stay.events + (stay.events == 1? " event": " events") + SEPARATOR + String.join(", ", stay.who));
		}
		return lines;
	}

	/** For each member, whether the birth, the death and the marriage cite a source. */
	private static List<String> coverage(final Facts facts, final List<String> memberIds){
		final List<String> lines = new ArrayList<>();
		int total = 0;
		int cited = 0;
		for(final String id : memberIds){
			final List<String> parts = new ArrayList<>();
			for(final String type : VITAL_TYPES)
				for(final FLEFRecord event : facts.index.principalEvents(id))
					if(type.equalsIgnoreCase(EventHelper.eventType(event)) && facts.gate.exposure(event) == Exposure.VISIBLE){
						final boolean hasSource = !FLEFRecordHelper.findChildren(event, SourceCitationReader.TAG_SOURCE).isEmpty();
						total ++;
						if(hasSource)
							cited ++;
						parts.add(type + (hasSource? " cited": " NOT cited"));
					}
			lines.add(facts.gate.label(id) + " " + Facts.addr(id) + ": " + (parts.isEmpty()? "no vital event recorded": String.join(", ", parts)));
		}
		if(total > 0)
			lines.add(0, "Vital events with a source: " + cited + " of " + total);
		return lines;
	}

	/** What the members lack: a birth, a source for a vital event, and what the assistant found missing. */
	private static List<String> missing(final Facts facts, final List<String> memberIds){
		final List<String> lines = new ArrayList<>();
		final Set<String> ids = new LinkedHashSet<>();
		for(final String id : memberIds){
			ids.addAll(facts.idsAbout(id));
			final boolean hasBirth = facts.index.principalEvents(id).stream()
				.anyMatch(event -> EventReader.ENUM_TYPE_BIRTH.equalsIgnoreCase(EventHelper.eventType(event)));
			if(!hasBirth)
				lines.add(facts.gate.label(id) + " " + Facts.addr(id) + ": no birth recorded");
		}
		lines.addAll(facts.findingLines(ids, List.of("gap.", "identity.", "relationship.")));
		return lines;
	}

	/** What conflicts: the assertions whose evidence is contested or contradicted, and the findings about conflicts and chronology. */
	private static List<String> conflicts(final Facts facts, final List<String> memberIds){
		final List<String> lines = new ArrayList<>();
		final Set<String> ids = new LinkedHashSet<>();
		for(final String id : memberIds){
			ids.addAll(facts.idsAbout(id));
			for(final EvidenceTrace trace : EvidenceTrace.ofIndividual(facts.model, id)){
				final EvidenceTrace.Verdict verdict = trace.verdict();
				final FLEFRecord record = trace.subject().record();
				if((verdict == EvidenceTrace.Verdict.OPEN || verdict == EvidenceTrace.Verdict.CONTRADICTED)
						&& facts.gate.exposure(record) != Exposure.HIDDEN && !IndividualReader.isOfType(record)){
					final String line = facts.describe(record) + " " + Facts.addr(record.getId()) + ": "
						+ (verdict == EvidenceTrace.Verdict.OPEN? "contested and still open": "contradicted by its sources");
					if(!lines.contains(line))
						lines.add(line);
				}
			}
		}
		lines.addAll(facts.findingLines(ids, List.of("conclusion.", "chronology.")));
		return lines;
	}

}

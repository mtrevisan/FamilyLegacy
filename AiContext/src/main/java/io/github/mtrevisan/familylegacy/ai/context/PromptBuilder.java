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
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.externalcontext.PromptInfo;
import io.github.mtrevisan.familylegacy.io.model.readers.HistoricEventReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.reports.ConflictDashboard;
import io.github.mtrevisan.familylegacy.reports.ConflictFinder;
import io.github.mtrevisan.familylegacy.reports.ReportConflict;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * Makes a genealogy prompt: the task and the rules of how to answer (see {@link GenealogyPrompts}), then the context the task needs (made
 * by the same code as every other context, so with the same privacy), then the data that only this task needs (the conflicts about the
 * person, the historic events of their time).
 */
final class PromptBuilder{

	/** The most lines an extra section has. */
	private static final int MAX_EXTRA = 20;
	private static final int CHARACTERS_PER_TOKEN = 4;


	private PromptBuilder(){}


	static ContextResult build(final AiContextProvider provider, final ContextRequest request, final String promptId, final String focus){
		final GenealogyPrompts.Definition definition = GenealogyPrompts.find(promptId).orElse(null);
		if(definition == null)
			return ContextResult.unavailable("There is no prompt '" + promptId + "': use one of " + GenealogyPrompts.all().stream()
				.map(PromptInfo::id)
				.toList());

		final PromptInfo info = definition.info();
		final boolean hasIndividual = (request.recordId() != null && !request.recordId().isBlank());
		if(info.needsIndividual() && !hasIndividual)
			return ContextResult.unavailable("The prompt " + info.id() + " is about an individual: give its address");

		final int budget = (request.tokenBudget() != ContextRequest.DEFAULT_TOKEN_BUDGET? request.tokenBudget(): info.tokenBudget());
		final ContextRequest contextRequest = new ContextRequest(request.model(), info.kind(), (hasIndividual? request.recordId(): null),
			request.external(), request.allowFreeText(), budget, request.findings(), request.today());
		final ContextResult context = provider.build(contextRequest);
		if(!context.isAvailable())
			return context;

		final StringBuilder text = new StringBuilder(definition.header(focus)).append("\n\n---\n\n## Context\n\n").append(context.markdown());
		final List<String> omitted = new ArrayList<>(context.omitted());
		if(hasIndividual){
			final Facts facts = new Facts(contextRequest, provider.history());
			if(facts.gate.exposure(request.recordId()) == Exposure.VISIBLE){
				if(definition.withConflicts())
					text.append("\n## Conflicts about this person\n\n").append(asList(conflicts(facts, request.recordId())));
				if(definition.withHistory()){
					text.append("\n## Historic events of the file\n\n").append(asList(history(facts, request.recordId())));
					final List<String> dataset = HistoryLines.events(facts, request.recordId());
					text.append("\n## Historic events of the dataset\n\n").append(asList(!dataset.isEmpty()
						? dataset: List.of("No historical dataset is installed: only the historic events of the file can be used")));
				}
				if(info.id().equals("missing_records")){
					final List<String> where = HistoryLines.whereToLook(facts, request.recordId());
					text.append("\n## Where to look\n\n").append(asList(!where.isEmpty()
						? where: List.of("No historical dataset is installed: say only the kind of archive, and do not name one")));
				}
			}
		}

		final String markdown = text.toString();
		final int tokens = (markdown.length() + CHARACTERS_PER_TOKEN - 1) / CHARACTERS_PER_TOKEN;
		final Map<String, Object> json = new LinkedHashMap<>();
		json.put("kind", "prompt");
		json.put("prompt", info.id());
		json.put("title", info.title());
		json.put("subject", (hasIndividual? RecordAddress.of(request.recordId()).uri(): null));
		json.put("estimatedTokens", tokens);
		json.put("markdown", markdown);
		return new ContextResult(markdown, MiniJson.write(json), tokens, omitted, null);
	}

	private static String asList(final List<String> lines){
		final StringBuilder text = new StringBuilder();
		for(final String line : lines)
			text.append("- ").append(line).append('\n');
		return text.toString();
	}


	/** The conflicts the application found about the person, each only if everything it is about may be named in full. */
	private static List<String> conflicts(final Facts facts, final String personId){
		final ConflictFinder finder = ConflictFinder.provided();
		if(finder == null)
			return List.of("The conflicts of the research cannot be listed here: use the section Evidence");

		final List<String> lines = new ArrayList<>();
		try{
			for(final ConflictDashboard.Entry entry : ConflictDashboard.analyze(facts.model, finder).entries()){
				final Set<String> involved = new LinkedHashSet<>(entry.personIds());
				for(final ReportConflict.Assertion assertion : entry.assertions())
					involved.add(assertion.recordId());
				if(!involved.contains(personId))
					continue;
				if(!involved.stream().allMatch(id -> facts.gate.exposure(id) == Exposure.VISIBLE))
					continue;

				final List<String> versions = new ArrayList<>();
				for(final ReportConflict.Assertion assertion : entry.assertions()){
					final FLEFRecord record = facts.model.getRecordById(assertion.recordId());
					versions.add((record != null? facts.describe(record): "a record") + " " + Facts.addr(assertion.recordId())
						+ (StringUtils.isNotBlank(assertion.confidence())? " (confidence " + assertion.confidence() + ")": ""));
				}
				lines.add("[" + entry.category().key() + "] " + (entry.conflict() != null
					? entry.conflict().kind().key() + ", " + entry.conflict().problem().name().toLowerCase(Locale.ROOT)
					: "a conclusion that decides nothing yet") + ": " + String.join(" versus ", versions)
					+ (entry.conclusionId() != null? "; conclusion " + Facts.addr(entry.conclusionId()) + (entry.resolved()? " settles it": ""): "; not settled"));
				if(lines.size() >= MAX_EXTRA)
					break;
			}
		}
		catch(final RuntimeException e){
			return List.of("The conflicts of the research could not be read: use the section Evidence");
		}
		return (lines.isEmpty()? List.of("The application found no conflict about this person"): lines);
	}

	/** The historic events of the file that fall in the years of the person's life. */
	private static List<String> history(final Facts facts, final String personId){
		Integer first = null;
		Integer last = null;
		for(final FLEFRecord event : facts.index.events(personId))
			if(facts.gate.exposure(event) == Exposure.VISIBLE){
				final Integer year = facts.yearOf(event);
				if(year != null){
					first = (first == null? year: Math.min(first, year));
					last = (last == null? year: Math.max(last, year));
				}
			}
		if(first == null)
			return List.of("This person has no dated event: their time is not known, so no historic event can be tied to it");

		final List<FLEFRecord> within = new ArrayList<>();
		for(final FLEFRecord historic : facts.model.getRecordsByType(HistoricEventReader.TYPE)){
			final Integer year = facts.yearOf(historic);
			if(year != null && year >= first && year <= last && facts.gate.exposure(historic) != Exposure.HIDDEN)
				within.add(historic);
		}

		final List<String> lines = new ArrayList<>();
		lines.add("The years of the life, as far as the events say: " + first + "–" + last);
		for(final FLEFRecord historic : facts.chronological(within)){
			final String date = EventHelper.dateText(historic, HistoricEventReader.TAG_DATE);
			final String place = EventSummary.placeName(historic, facts.model);
			lines.add(StringUtils.defaultString(date) + " · " + StringUtils.defaultString(HistoricEventReader.extractType(historic))
				+ (StringUtils.isNotBlank(place)? " · " + place: "") + " · "
				+ StringUtils.defaultString(HistoricEventReader.extractTitle(historic)) + " " + Facts.addr(historic.getId()));
			if(lines.size() > MAX_EXTRA)
				break;
		}
		if(within.isEmpty())
			lines.add("No historic event of the file falls in these years");
		return lines;
	}

}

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
import io.github.mtrevisan.familylegacy.externalcontext.ContextOption;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchQuestionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.research.GpsWorkflow;
import io.github.mtrevisan.familylegacy.research.OpenTasks;
import io.github.mtrevisan.familylegacy.research.ResearchHelper;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;


/**
 * The context of the research: the questions still open, the tasks still to do, the conflicting facts, the missing events, how far the proof
 * of each open question is, and the archives already used. Of an individual, or of the whole file.
 */
final class ResearchContext{

	private static final String SEPARATOR = " · ";
	private static final String UNDER_WAY = "open";


	private ResearchContext(){}


	/** @return	The context, {@code null} if the individual does not exist or may not be named at all. */
	static ContextDocument build(final Facts facts, final String individualId, final String[] problem){
		final boolean wholeFile = (individualId == null);
		final Set<String> ids = new LinkedHashSet<>();
		String title = "Research of the file";
		String subject = null;
		if(!wholeFile){
			final FLEFRecord individual = facts.index.individuals().get(individualId);
			if(individual == null){
				problem[0] = "There is no individual " + Facts.addr(individualId);
				return null;
			}
			if(facts.gate.exposure(individual) == Exposure.HIDDEN){
				problem[0] = "The individual " + Facts.addr(individualId) + " may not be given";
				return null;
			}

			ids.addAll(facts.idsAbout(individualId));
			title = "Research about " + facts.gate.label(individualId) + " " + Facts.addr(individualId);
			subject = RecordAddress.of(individualId).uri();
		}

		final ContextDocument document = new ContextDocument("research", subject, title);
		document.add("Scope", 0, List.of(wholeFile
			? "The whole file: " + facts.index.individuals().size() + " individuals"
			: "Everything that is open about this individual, their events and their attributes"));
		document.add("Open questions", 1, questions(facts, individualId));
		document.add("Open tasks", 2, tasks(facts, individualId));
		document.add("Conflicting facts", 3, wholeFile
			? facts.findingLines(everyone(facts), List.of("conclusion.", "chronology."))
			: facts.findingLines(ids, List.of("conclusion.", "chronology.")));
		document.add("Missing events and records", 4, wholeFile
			? facts.findingLines(everyone(facts), List.of("gap.", "identity.", "relationship."))
			: facts.findingLines(ids, List.of("gap.", "identity.", "relationship.")));
		document.add("Gaps of the proof", 5, proofGaps(facts, individualId));
		document.add("Archives already used", 6, archives(facts, individualId));
		if(!wholeFile && facts.request.options().contains(ContextOption.ARCHIVES))
			document.add("Where to look", 7, HistoryLines.whereToLook(facts, individualId));
		if(facts.withheldTexts > 0)
			document.omit(facts.withheldTexts + " free texts (titles and descriptions of questions and tasks) were not given: the user did not allow them");
		if(facts.hiddenRecords > 0)
			document.omit(facts.hiddenRecords + " records or findings are not given because of their privacy");
		return document;
	}

	/** Everything a finding may be about, when the context is of the whole file: no filter. */
	private static Set<String> everyone(final Facts facts){
		final Set<String> ids = new LinkedHashSet<>();
		for(final var finding : facts.request.findings())
			ids.addAll(finding.recordIds());
		return ids;
	}

	private static List<String> questions(final Facts facts, final String individualId){
		final List<FLEFRecord> questions = (individualId != null
			? OpenTasks.questionsAbout(facts.model, individualId)
			: ResearchHelper.listQuestions(facts.model).stream()
				.filter(question -> isUnderWay(ResearchHelper.status(question)))
				.toList());
		final List<String> lines = new ArrayList<>();
		for(final FLEFRecord question : questions)
			if(facts.gate.exposure(question) != Exposure.HIDDEN)
				lines.add(PersonContext.questionLine(facts, question));
		return lines;
	}

	private static boolean isUnderWay(final String status){
		return (StringUtils.isBlank(status) || ResearchQuestionReader.ENUM_STATUS_OPEN.equalsIgnoreCase(status.strip())
			|| ResearchQuestionReader.ENUM_STATUS_ON_HOLD.equalsIgnoreCase(status.strip()));
	}

	private static List<String> tasks(final Facts facts, final String individualId){
		final List<String> lines = new ArrayList<>();
		for(final OpenTasks.Task task : OpenTasks.list(facts.model)){
			if((individualId != null && !task.concerns(individualId)) || facts.gate.exposure(task.record()) == Exposure.HIDDEN)
				continue;

			final String description = facts.freeText(task.record(), task.description());
			final List<String> about = new ArrayList<>();
			for(final String target : new TreeSet<>(task.targetIds()))
				about.add(Facts.addr(target));
			lines.add(StringUtils.defaultString(task.status(), UNDER_WAY)
				+ (task.priority() != null? SEPARATOR + task.priority() + " priority": "")
				+ (task.due() != null? SEPARATOR + "due " + task.due(): "")
				+ SEPARATOR + (description != null? description: "(text withheld)")
				+ (about.isEmpty()? "": SEPARATOR + "about " + String.join(" ", about)) + " " + Facts.addr(task.record().getId()));
		}
		return lines;
	}

	/** How far the proof of each open question is, by the stages of the Genealogical Proof Standard. */
	private static List<String> proofGaps(final Facts facts, final String individualId){
		if(individualId == null)
			return List.of();

		final List<String> lines = new ArrayList<>();
		for(final FLEFRecord question : OpenTasks.questionsAbout(facts.model, individualId)){
			if(facts.gate.exposure(question) == Exposure.HIDDEN)
				continue;

			final GpsWorkflow.Assessment assessment = GpsWorkflow.assess(facts.model, question);
			final List<String> required = new ArrayList<>();
			for(final GpsWorkflow.Gap gap : assessment.required())
				required.add(gap.kind().name().toLowerCase(Locale.ROOT).replace('_', ' ')
					+ (gap.subjectId() != null? " " + Facts.addr(gap.subjectId()): "")
					+ (gap.more() > 0? " (and " + gap.more() + " more)": ""));
			lines.add("Question " + Facts.addr(question.getId()) + ": "
				+ assessment.readiness().name().toLowerCase(Locale.ROOT).replace('_', ' ')
				+ (required.isEmpty()? "": SEPARATOR + "required and missing: " + String.join(", ", required))
				+ SEPARATOR + assessment.gaps().size() + " gaps in all");
		}
		return lines;
	}

	/** The repositories of the sources the individual cites (or of all the sources of the file): where the research has been done already. */
	private static List<String> archives(final Facts facts, final String individualId){
		final Set<String> repositories = new TreeSet<>();
		final List<FLEFRecord> sources = new ArrayList<>();
		if(individualId == null)
			sources.addAll(facts.model.getRecordsByType(SourceReader.TYPE));
		else{
			final List<FLEFRecord> holders = new ArrayList<>();
			holders.add(facts.index.individuals().get(individualId));
			holders.addAll(facts.index.events(individualId));
			for(final FLEFRecord holder : holders)
				for(final FLEFRecord citation : FLEFRecordHelper.findChildren(holder, "source")){
					final FLEFRecord source = facts.model.getRecordById(FLEFRecordHelper.getChildValue(citation, "source"));
					if(source != null && !sources.contains(source))
						sources.add(source);
				}
		}

		for(final FLEFRecord source : sources){
			if(facts.gate.exposure(source) == Exposure.HIDDEN)
				continue;

			for(final String repositoryId : FLEFRecordHelper.findChildren(source, SourceReader.TAG_REPOSITORY).stream()
					.map(child -> FLEFRecordHelper.getChildValue(child, "repository"))
					.filter(StringUtils::isNotBlank)
					.toList()){
				final FLEFRecord repository = facts.model.getRecordById(repositoryId);
				if(repository != null && facts.gate.exposure(repository) != Exposure.HIDDEN){
					final String name = FLEFRecordHelper.getChildValue(repository, "name.value");
					repositories.add((StringUtils.isNotBlank(name)? StringUtils.normalizeSpace(name): repositoryId) + " "
						+ Facts.addr(repositoryId));
				}
			}
		}
		return new ArrayList<>(repositories);
	}

}

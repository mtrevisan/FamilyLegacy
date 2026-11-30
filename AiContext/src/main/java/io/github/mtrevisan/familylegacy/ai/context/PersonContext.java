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
import io.github.mtrevisan.familylegacy.dossier.StoryMentions;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchQuestionReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.research.OpenTasks;
import io.github.mtrevisan.familylegacy.research.ResearchHelper;
import io.github.mtrevisan.familylegacy.sources.EvidenceTrace;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * The context of one individual: who they are, their family, their life in order, the attributes, the sources, how the evidence of each
 * assertion stands, what the assistant found, what is still to research, the notes and the media.
 */
final class PersonContext{

	private static final String SEPARATOR = " · ";


	private PersonContext(){}


	/** @return	The context, {@code null} if the individual does not exist or may not be named at all (the reason is in {@code problem}). */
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

		final String name = facts.gate.label(individual);
		final ContextDocument document = new ContextDocument("person", RecordAddress.of(individualId).uri(),
			"Person: " + name + " " + Facts.addr(individualId));
		if(facts.gate.exposure(individual) == Exposure.MASKED){
			//somebody who may be living: nothing but that they are there
			document.add("Identity", 0, List.of("Name: " + name + " " + Facts.addr(individualId),
				"Details withheld: this individual may be living"));
			return document;
		}

		document.add("Identity", 0, identity(facts, individual));
		document.add("Family", 1, family(facts, individualId));
		document.add("Timeline", 2, timeline(facts, individualId));
		document.add("Attributes", 3, attributes(facts, individualId));
		document.add("Sources", 4, sources(facts, individual));
		document.add("Evidence", 5, evidence(facts, individualId));
		document.add("Assistant findings", 6, facts.findingLines(facts.idsAbout(individualId)));
		document.add("Research", 7, research(facts, individualId));
		document.add("Notes and stories", 8, notes(facts, individual));
		document.add("Media", 9, media(facts, individual));
		if(facts.withheldTexts > 0)
			document.omit(facts.withheldTexts + " free texts (notes, descriptions, transcriptions) were not given: the user did not allow them");
		if(facts.hiddenRecords > 0)
			document.omit(facts.hiddenRecords + " records or findings are not given because of their privacy");
		return document;
	}


	private static List<String> identity(final Facts facts, final FLEFRecord individual){
		final List<String> lines = new ArrayList<>();
		final String id = individual.getId();
		final List<String> names = IndividualReader.extractFullNames(individual);
		lines.add("Name: " + (names.isEmpty()? id: names.getFirst()) + " " + Facts.addr(id));
		if(names.size() > 1)
			lines.add("Other names: " + String.join("; ", names.subList(1, names.size())));
		lines.add("Sex: " + PreferredSex.of(individual, facts.model).getRawSex());
		final String lifespan = facts.lifespan(id);
		if(!lifespan.isEmpty())
			lines.add("Lived: " + lifespan);
		final List<String> tags = facts.model.tags().get(id);
		if(!tags.isEmpty())
			lines.add("Tags: " + String.join(", ", tags));
		return lines;
	}

	private static List<String> family(final Facts facts, final String id){
		final List<String> lines = new ArrayList<>();
		addRelatives(facts, lines, "Parent", facts.index.parents(id));
		addRelatives(facts, lines, "Spouse", facts.index.spouses(id));
		addRelatives(facts, lines, "Child", facts.index.children(id));
		return lines;
	}

	private static void addRelatives(final Facts facts, final List<String> lines, final String role, final Set<String> ids){
		for(final String relativeId : ids){
			final String who = facts.who(relativeId);
			if(who == null)
				continue;

			final String lifespan = (facts.gate.exposure(relativeId) == Exposure.VISIBLE? facts.lifespan(relativeId): StringUtils.EMPTY);
			lines.add(role + ": " + who + (lifespan.isEmpty()? "": SEPARATOR + lifespan));
		}
	}

	private static List<String> timeline(final Facts facts, final String id){
		final List<String> lines = new ArrayList<>();
		for(final FLEFRecord event : facts.chronological(facts.index.events(id))){
			final String line = facts.eventLine(event, id);
			if(line != null)
				lines.add(line);
		}
		return lines;
	}

	private static List<String> attributes(final Facts facts, final String id){
		final List<String> lines = new ArrayList<>();
		for(final FLEFRecord attribute : facts.index.attributes(id)){
			final String type = FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_TYPE);
			if(IndividualAttributeReader.ENUM_TYPE_SEX.equalsIgnoreCase(type))
				continue;
			if(facts.gate.exposure(attribute) == Exposure.HIDDEN){
				facts.hiddenRecords ++;
				continue;
			}

			final String value = FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_VALUE);
			lines.add(type + ": " + StringUtils.defaultString(value) + " " + Facts.addr(attribute.getId()));
		}
		return lines;
	}

	/** The sources cited by the individual or by its events, each once, with what cites it. */
	private static List<String> sources(final Facts facts, final FLEFRecord individual){
		final Map<String, List<String>> citedBy = new LinkedHashMap<>();
		final List<FLEFRecord> holders = new ArrayList<>();
		holders.add(individual);
		holders.addAll(facts.index.events(individual.getId()));
		for(final FLEFRecord holder : holders){
			if(facts.gate.exposure(holder) == Exposure.HIDDEN)
				continue;

			for(final String source : facts.citedSources(holder))
				citedBy.computeIfAbsent(source, k -> new ArrayList<>())
					.add(Facts.addr(holder.getId()));
		}

		final List<String> lines = new ArrayList<>();
		for(final Map.Entry<String, List<String>> entry : citedBy.entrySet())
			lines.add(entry.getKey() + SEPARATOR + "cited by " + String.join(" ", entry.getValue()));
		return lines;
	}

	/** How the evidence stands for each assertion (the verdict is computed by the application, never by the model). */
	private static List<String> evidence(final Facts facts, final String id){
		final List<String> lines = new ArrayList<>();
		for(final EvidenceTrace trace : EvidenceTrace.ofIndividual(facts.model, id)){
			final FLEFRecord record = trace.subject().record();
			if(facts.gate.exposure(record) == Exposure.HIDDEN)
				continue;

			final StringBuilder line = new StringBuilder(facts.describe(record)).append(": ").append(verdict(trace.verdict()))
				.append(SEPARATOR).append(trace.subject().supporting()).append(" supporting, ").append(trace.subject().contradicting())
				.append(" not supporting citations");
			final List<String> competitors = new ArrayList<>();
			for(final EvidenceTrace.Assertion alternative : trace.alternatives())
				if(facts.gate.exposure(alternative.record()) != Exposure.HIDDEN)
					competitors.add(facts.describe(alternative.record()) + " " + Facts.addr(alternative.record().getId()));
			if(!competitors.isEmpty())
				line.append(SEPARATOR).append("competes with ").append(String.join(", ", competitors));
			for(final EvidenceTrace.ConclusionLink conclusion : trace.conclusions())
				line.append(SEPARATOR).append("conclusion ").append(Facts.addr(conclusion.conclusion().getId())).append(": ")
					.append(StringUtils.defaultString(conclusion.proofStatus()));
			lines.add(line.append(' ').append(Facts.addr(record.getId())).toString());
		}
		return lines;
	}

	private static String verdict(final EvidenceTrace.Verdict verdict){
		return switch(verdict){
			case UNDOCUMENTED -> "undocumented (no source says where it comes from)";
			case CONTRADICTED -> "contradicted (cited, but no citation supports it)";
			case UNCONTESTED -> "supported and uncontested";
			case SETTLED -> "contested and settled by a conclusion of the researcher";
			case BEST_SUPPORTED -> "contested, better supported than the alternatives, no conclusion yet";
			case OPEN -> "contested and still open";
		};
	}

	private static List<String> research(final Facts facts, final String id){
		final List<String> lines = new ArrayList<>();
		for(final FLEFRecord question : OpenTasks.questionsAbout(facts.model, id))
			lines.add(questionLine(facts, question));
		for(final OpenTasks.Task task : OpenTasks.list(facts.model))
			if(task.concerns(id)){
				final String description = facts.freeText(task.record(), task.description());
				lines.add("Task" + SEPARATOR + StringUtils.defaultString(task.status(), "open")
					+ (task.priority() != null? SEPARATOR + task.priority() + " priority": "")
					+ (task.due() != null? SEPARATOR + "due " + task.due(): "")
					+ SEPARATOR + (description != null? description: "(text withheld)") + " " + Facts.addr(task.record().getId()));
			}
		return lines;
	}

	static String questionLine(final Facts facts, final FLEFRecord question){
		final String title = facts.freeText(question, ResearchHelper.questionTitle(question));
		final String status = StringUtils.defaultString(ResearchHelper.status(question), ResearchQuestionReader.ENUM_STATUS_OPEN);
		return "Question" + SEPARATOR + status + SEPARATOR + (title != null? title: "(text withheld)") + " "
			+ Facts.addr(question.getId());
	}

	private static List<String> notes(final Facts facts, final FLEFRecord individual){
		final List<String> lines = new ArrayList<>();
		for(final FLEFRecord note : FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NOTE)){
			final String kind = StringUtils.defaultString(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_KIND), NoteReader.ENUM_KIND_GENERAL);
			final String title = FLEFRecordHelper.getChildValue(note, NoteReader.TAG_TITLE);
			final String text = facts.freeText(individual, NoteReader.extractText(note));
			if(text != null)
				lines.add("[" + kind + "] " + (StringUtils.isNotBlank(title)? title.strip() + ": ": "") + text);
		}
		for(final StoryMentions.Mention mention : StoryMentions.of(facts.model, individual.getId())){
			if(facts.gate.exposure(mention.owner()) != Exposure.VISIBLE)
				continue;

			final String title = facts.freeText(mention.owner(), FLEFRecordHelper.getChildValue(mention.story(), NoteReader.TAG_TITLE));
			lines.add("[story that speaks of this individual] " + (title != null? title + " ": "") + "written in "
				+ mention.owner().getTag().toLowerCase(Locale.ROOT) + " " + Facts.addr(mention.owner().getId()));
		}
		return lines;
	}

	private static List<String> media(final Facts facts, final FLEFRecord individual){
		final List<String> lines = new ArrayList<>();
		for(final MediaCitationReader.MediaUse use : MediaCitationReader.extractAll(individual, facts.model)){
			if(use.media() == null || facts.gate.exposure(use.media()) == Exposure.HIDDEN){
				facts.hiddenRecords ++;
				continue;
			}

			final StringBuilder line = new StringBuilder(StringUtils.defaultString(
				FLEFRecordHelper.getChildValue(use.media(), MediaReader.TAG_KIND), "media"));
			final String caption = facts.freeText(use.media(), use.caption());
			if(caption != null)
				line.append(SEPARATOR).append(caption);
			final String description = facts.freeText(use.media(), FLEFRecordHelper.getChildValue(use.media(), MediaReader.TAG_DESCRIPTION));
			if(description != null)
				line.append(SEPARATOR).append(description);
			lines.add(line.append(' ').append(Facts.addr(use.mediaId())).toString());
		}
		return lines;
	}

}

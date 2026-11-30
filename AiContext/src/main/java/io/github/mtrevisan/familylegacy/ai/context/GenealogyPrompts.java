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

import io.github.mtrevisan.familylegacy.externalcontext.ContextKind;
import io.github.mtrevisan.familylegacy.externalcontext.PromptInfo;

import java.util.List;
import java.util.Optional;


/**
 * The genealogy prompts: tasks for an AI that start from what the application already computed (the context, the verdicts of the evidence,
 * the conflicts, the gaps) and ask the model to <em>explain, rank and word</em>, not to discover. Each one declares the context it needs and
 * its budget, and the text is the same wherever it is used (an MCP client, the window "Copy Context for AI").
 * <p>
 * The rules of how to answer are the same for all (see {@link #RULES}): ground every statement in a record, tell fact from inference from
 * hypothesis, never fill a gap, never change what the application computed, decide nothing.
 * </p>
 */
public final class GenealogyPrompts{

	/** The rules of every prompt: the grounding that makes an answer checkable ({@link GroundingCheck}). */
	static final String RULES = """
		## How to answer

		- Use only the data in this message. Do not use what you remember about these people, places or times, and do not invent records, dates, \
		names or sources.
		- Name every record you rely on by its address, as written in the data (for example flef:E5). A statement with no address is not \
		grounded: leave it out, or say that it is a guess.
		- Entries of the historical data (the states, the events, the archives) have addresses too (for example hist:pack.J7): cite them the same \
		way, and say what you know of history only from them.
		- Mark each statement: FACT (it is in a record: give the address), INFERENCE (you derived it: give the addresses it comes from and the \
		step) or HYPOTHESIS (a possibility that the data does not settle). Never present a hypothesis as a fact.
		- The verdicts, the confidence and the findings in the data were computed by the application: explain them, do not change them. Where \
		the data says that something is contested, say so.
		- If the data does not hold what the task needs, say what is missing. Do not fill the gap.
		- A person shown as "Living" is not identified: do not guess who they are.
		- You decide nothing: the researcher decides. You may suggest and, where the tools allow it, leave a proposal (propose_task, \
		propose_note, propose_conclusion) with the reason; never say that something was changed.
		- Before you finish, check your answer: every address you cite must be one that is in the data. If the tool check_answer is \
		available, call it with your answer and correct what it reports.""";


	private static final List<Definition> ALL = List.of(
		new Definition(new PromptInfo("missing_records", "Missing records",
			"Suggest the records that may exist for this person and have not been found yet", ContextKind.PERSON, true, 6000),
			"Suggest the records that may exist for this person and have not been found yet.", """
			Look at the life events, the places and the period in the data, and at the sources already held (they are listed: do not suggest what is \
			already there). For each event that has no source, say what kind of record would normally document it in that place and period (a church \
			register, a civil registration, a census, a notarial deed, a military record, a probate...), where such records are kept: use the \
			archives listed in the section Where to look (cite them by their address, hist:pack.A1) and, beyond them, say only the kind of archive (do not \
			invent the name of an archive or a call number), and the years to search (the window the \
			data supports, with the addresses it comes from).""", """
			A list ordered by how likely each item is to help. For each item: the kind of record; the event or person it would document (its \
			address); where to look (the kind of archive); the years and the place to search; why you expect it to exist (grounded in the data); and \
			what it could settle (a conflict, a missing parent, a missing date). Say clearly that these are suggestions of what MAY exist, not \
			records that exist.""", false, false),
		new Definition(new PromptInfo("conflict_analysis", "Conflict analysis",
			"Explain the conflicting facts about this person and which conclusion the evidence supports", ContextKind.PERSON, true, 6000),
			"Explain the conflicting facts about this person (dates, places, parents, names) and which conclusion the evidence supports.", """
			Use the section Evidence (the verdict of each assertion was computed by the application) and the section Conflicts about this person. \
			Do not look for conflicts the data does not show.""", """
			For each conflict: the competing versions, each with its address; the evidence for each (the citations, the sources, their stance); which \
			version the evidence supports best and why, or that the question is still open; and what would settle it (which record to find). Where a \
			conclusion of the researcher already settles it, say so and do not argue against it. Offer a draft of a conclusion with \
			propose_conclusion if the tool is available, and never decide the proof status.""", true, false),
		new Definition(new PromptInfo("migration_analysis", "Migration analysis",
			"Describe the movements of this family from the places and the dates of its events", ContextKind.FAMILY, true, 8000),
			"Identify the movements of this family from the places and the dates of its events.", """
			The places and the dates are the data: use the sections Chronology and Movements. You describe; you do not discover. Do not name routes, \
			reasons or causes that the data does not contain.""", """
			First an ordered list of the stays and moves: the place, the years, who (their addresses), and the events that show it. Then, only if the \
			data supports them, the patterns you see (one person moving first and the others following, a return, a move at marriage...), each marked as a \
			HYPOTHESIS with the evidence. Then the gaps: who has no place for which years. Do not fill the gaps.""", false, false),
		new Definition(new PromptInfo("evidence_review", "Evidence review",
			"Evaluate the quality of the evidence available for this person and what would raise it", ContextKind.PERSON, true, 6000),
			"Evaluate the quality of the evidence available for this person.", """
			Use the sections Evidence, Sources and Timeline. Judge against the elements of the Genealogical Proof Standard: a reasonably exhaustive \
			search, complete and accurate citations, the analysis and correlation of the evidence, the resolution of conflicts, and a soundly \
			written conclusion. Do not change the verdicts the application computed: explain them.""", """
			For each assertion (the births, the deaths, the marriages, the relationships, the attributes): its verdict as given, and in a sentence what \
			it means for this person. Then the strongest and the weakest evidence, and, ranked, what would raise the quality of the evidence most (the \
			record to find, with the assertion it would support). Say plainly where the evidence is thin.""", false, false),
		new Definition(new PromptInfo("research_planning", "Research planning",
			"Make a prioritised research plan from the open questions, tasks, findings and gaps", ContextKind.RESEARCH, false, 8000),
			"Make a prioritised research plan from what is open.", """
			Start from what the application found: the open questions, the open tasks, the conflicting facts, the missing events and the gaps of the \
			proof. Do not plan work that is already an open task: it is listed, so say that it is there. Do not invent questions.""", """
			An ordered plan. For each step: the action; the record or records it concerns (addresses); why now (the finding, the gap or the question it \
			comes from); the result you expect; the effort (low, medium, high); and what it depends on. Group the steps by research question when \
			there is one. Put each step in the inbox with propose_task if the tool is available (after checking list_proposals so as not to repeat \
			one), rather than leaving it only in the text.""", false, false),
		new Definition(new PromptInfo("historical_interpretation", "Historical interpretation",
			"Say what was happening where this person lived, while they lived, from the historic events of the file", ContextKind.PERSON, true, 6000),
			"Say what was happening where this person lived, while they lived.", """
			Use ONLY the historic events listed in the sections Historic events of the file and Historic events of the dataset, the states and \
			administrations of the section Historical setting, and the notes of the person. Cite each by its address (flef: for the file, hist: for \
			the dataset). The file and the dataset are the only historical data: do not use general knowledge of history, and do not complete the picture from memory. \
			If nothing that is listed covers their time and their places, say so, and say what would be needed.""", """
			For each period of the life (by the dates of the events): what the file records about the time and the place, with the addresses of the \
			historic events; how it could bear on this person, each such link marked as a HYPOTHESIS; and what the file does not cover. Quote the \
			address (flef: or hist:) of every historic event you mention.""", false, true));


	/** A prompt: what it is, its task, how the answer must look, and which extra data it needs. */
	record Definition(PromptInfo info, String task, String steps, String output, boolean withConflicts, boolean withHistory){

		/** @return	The text that opens the prompt. */
		String header(final String focus){
			final StringBuilder text = new StringBuilder("# Task: ").append(info.title()).append("\n\n").append(task).append("\n\n")
				.append(steps.strip()).append("\n\n## What to give back\n\n").append(output.strip());
			if(focus != null && !focus.isBlank())
				text.append("\n\n## What the researcher wants to know in particular\n\n").append(focus.strip());
			return text.append("\n\n").append(RULES).toString();
		}

	}


	private GenealogyPrompts(){}


	/** @return	The prompts, in the order they are listed. */
	public static List<PromptInfo> all(){
		return ALL.stream()
			.map(Definition::info)
			.toList();
	}

	/** @return	The prompt with the identifier, empty if there is none. */
	static Optional<Definition> find(final String id){
		return ALL.stream()
			.filter(definition -> definition.info().id().equals(id))
			.findFirst();
	}

}

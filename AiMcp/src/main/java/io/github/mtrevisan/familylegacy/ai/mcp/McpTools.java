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
package io.github.mtrevisan.familylegacy.ai.mcp;

import io.github.mtrevisan.familylegacy.ai.context.AiContextProvider;
import io.github.mtrevisan.familylegacy.ai.context.EvidenceWording;
import io.github.mtrevisan.familylegacy.ai.context.GroundingCheck;
import io.github.mtrevisan.familylegacy.ai.privacy.Exposure;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ContextKind;
import io.github.mtrevisan.familylegacy.externalcontext.ContextOption;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.externalcontext.HistorySource;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.proposals.Proposal;
import io.github.mtrevisan.familylegacy.proposals.ProposalDraft;
import io.github.mtrevisan.familylegacy.proposals.ProposalException;
import io.github.mtrevisan.familylegacy.proposals.ProposalKind;
import io.github.mtrevisan.familylegacy.reports.ConflictDashboard;
import io.github.mtrevisan.familylegacy.reports.ConflictFinder;
import io.github.mtrevisan.familylegacy.reports.ReportConflict;
import io.github.mtrevisan.familylegacy.research.OpenTasks;
import io.github.mtrevisan.familylegacy.research.ResearchHelper;
import io.github.mtrevisan.familylegacy.search.query.QueryCondition;
import io.github.mtrevisan.familylegacy.search.query.QueryEvaluator;
import io.github.mtrevisan.familylegacy.search.query.QueryJson;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import io.github.mtrevisan.familylegacy.sources.EvidenceTrace;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeMap;


/**
 * The tools of the server: each one reads the file and answers with structured data (never with internal classes), and none changes it.
 * Every record that is named goes through the privacy gate: the people who may be living are masked or left out, what is restricted or
 * confidential is left out, and the free text goes only if the user allowed it.
 * <p>
 * A tool that fails does not throw: it answers with an error that tells what is wrong and what to do ({@link McpError}).
 * </p>
 */
final class McpTools{

	/** The most a list returns at once: the client asks for the next page. */
	/** The key under which the server tells a tool who is asking (the arguments of the client cannot set it). */
	static final String ORIGIN = "_origin";
	static final int MAX_LIMIT = 100;
	static final int DEFAULT_LIMIT = 25;
	static final int DEFAULT_TOKENS = 6000;
	static final int MAX_TOKENS = 30_000;
	/** The most an answer may weigh, in characters. */
	static final int MAX_RESULT_CHARACTERS = 200_000;
	private static final int MAX_FIELDS = 300;
	/** The fields of a record that hold free text, which the user decides to give or not. */
	private static final Set<String> FREE_TEXT_FIELDS = Set.of("text", "description", "narrative", "caption", "comment", "question", "rationale",
		"outcome", "remark", "original_text", "conclusion");
	private static final Set<String> SKIPPED_FIELDS = Set.of("audit", "privacy");

	private static final String ID_HINT = "Use search to find the address of a record (it looks like flef:I12, or just I12)";
	private static final String QUERY_HELP = """
		The query is a JSON object. A condition has a "kind": name ({"kind":"name","text":"gallinaro"}; quotes make a phrase, * and ? are wildcards), \
		sex ({"kind":"sex","sex":"male"}), tags ({"kind":"tags","tags":["Brick Wall"]}), event ({"kind":"event","type":"birth","from":1700,"to":1799,\
		"place":"Treviso"}: any field may be left out), has ({"kind":"has","fact":"birth_source"}: birth, death, marriage, parents, spouse, children, \
		sources, birth_source, death_source, notes), attribute ({"kind":"attribute","type":"occupation","value":"soldier"}), related \
		({"kind":"related","relation":"parent","query":{...}}: parent, spouse or child that satisfies another query). A group joins queries: \
		{"kind":"group","operator":"and","not":false,"nodes":[...]} (operator "and" or "or"; "not":true reverses it). Use a group with "not":true \
		around a condition to ask for who does NOT have something.""";


	/** One tool. */
	record Tool(String name, String title, String description, Map<String, Object> inputSchema, Handler handler){}

	/** What a tool does. */
	@FunctionalInterface
	interface Handler{

		Object apply(McpSession session, Map<String, Object> arguments);

	}


	private McpTools(){}


	/** @return	The tools, in the order they are listed. */
	static List<Tool> all(){
		final List<Tool> tools = new ArrayList<>();
		tools.add(new Tool("describe_project", "Describe the project",
			"What the project holds (how many individuals, events, sources...), the years it covers, what the privacy rules hide, and what the tools can do. Start here.",
			schema(Map.of()), McpTools::describeProject));
		tools.add(new Tool("search", "Search individuals",
			"Finds individuals by a structured query (name, sex, tags, events with years and place, facts they have or lack, attributes, relatives). "
				+ "Returns the address, the name and the years of each. People who may be living are never found. " + QUERY_HELP,
			schema(properties(
				"query", object("The query, as described above. Use this or text."),
				"text", string("A shortcut for a query on the name: the words the name contains."),
				"limit", integer("How many results at most (default " + DEFAULT_LIMIT + ", at most " + MAX_LIMIT + ")."),
				"offset", integer("How many results to skip, to read the next page.")
			)), McpTools::search));
		tools.add(new Tool("get_record", "Read a record",
			"One record of the file by its address: its fields, and the records it refers to. Free text is given only if the user allowed it.",
			schema(properties("id", string("The address of the record, e.g. flef:I12.")), "id"), McpTools::getRecord));
		tools.add(new Tool("get_person_context", "Context of a person",
			"Curated context of one individual: who they are, relatives, life in order, attributes, sources, how well each assertion is supported, "
				+ "findings, research, notes and media. Every record is named by its address.",
			schema(properties("id", string("The address of the individual."),
				"max_tokens", integer("About how many tokens at most (default " + DEFAULT_TOKENS + ", at most " + MAX_TOKENS + ").")), "id"),
			(session, args) -> context(session, args, ContextKind.PERSON)));
		tools.add(new Tool("get_family_context", "Context of a family",
			"Curated context of the family of an individual (their parents, partners and children): chronology, places, how well the vital events are "
				+ "sourced, what is missing and what conflicts.",
			schema(properties("id", string("The address of the individual."),
				"siblings", properties("type", "boolean", "description", "Also the brothers and sisters of the individual (default false)."),
				"max_tokens", integer("About how many tokens at most (default " + DEFAULT_TOKENS + ", at most " + MAX_TOKENS + ").")), "id"),
			(session, args) -> context(session, args, ContextKind.FAMILY)));
		tools.add(new Tool("get_research_context", "Context of the research",
			"The research that is open: questions, tasks, conflicting facts, missing events, gaps of the proof, archives already used. About one "
				+ "individual, or about the whole file if no id is given.",
			schema(properties("id", string("The address of the individual; leave out for the whole file."),
				"archives", properties("type", "boolean", "description", "Also where to look for the records, from the historical data (default false; "
					+ "only for an individual)."),
				"max_tokens", integer("About how many tokens at most (default " + DEFAULT_TOKENS + ", at most " + MAX_TOKENS + ").")), new String[0]),
			(session, args) -> context(session, args, ContextKind.RESEARCH)));
		tools.add(new Tool("get_timeline", "Timeline",
			"The events of an individual in order (scope person), or the events and the places of their family (scope family). The jurisdiction in "
				+ "force at the time of each event is not included yet.",
			schema(properties("id", string("The address of the individual."),
				"scope", string("person (default) or family.")), "id"), McpTools::timeline));
		tools.add(new Tool("trace_evidence", "Trace the evidence",
			"Why an assertion is believed: its citations, the assertions that compete with it, the conclusions of the researcher, and the verdict "
				+ "(computed by the application). Give the address of an event, an attribute or a relationship, or of an individual for all of theirs.",
			schema(properties("id", string("The address of the assertion or of the individual.")), "id"), McpTools::traceEvidence));
		tools.add(new Tool("list_findings", "List the findings",
			"What the Research Assistant found (missing records, conflicts, suspicious dates, duplicates...), optionally about one record or of one "
				+ "kind. A finding about somebody who may be living is not given.",
			schema(properties(
				"record_id", string("Only the findings about this record."),
				"kind_prefix", string("Only the kinds that start with this (gap., chronology., conclusion., identity., relationship....)."),
				"limit", integer("How many at most (default " + DEFAULT_LIMIT + ", at most " + MAX_LIMIT + ")."),
				"offset", integer("How many to skip.")
			)), (session, args) -> findings(session, args, null)));
		tools.add(new Tool("list_conflicts", "List the conflicts",
			"The findings about conflicting evidence and impossible chronology, and, for an individual, the assertions whose evidence is contested.",
			schema(properties(
				"record_id", string("Only about this record (an individual: its assertions too)."),
				"limit", integer("How many at most (default " + DEFAULT_LIMIT + ", at most " + MAX_LIMIT + ")."),
				"offset", integer("How many to skip.")
			)), McpTools::conflicts));
		tools.add(new Tool("get_historical_context", "Historical context of a place and a time",
			"What the historical data says of a place in a year (or in a span of years): the states, administrations and dioceses it was under, "
				+ "how civil status was recorded, the events, and the archives that hold its records. Every entry has its address (hist:pack.J7) and its "
				+ "sources. Nothing is given for a place or a time that no installed data pack covers.",
			schema(properties("place", string("The place, as a file writes it: the name with its containers, for example 'Borgo, Treviso, Veneto'."),
				"year", integer("The year."),
				"to_year", integer("The last year, for events and archives over a span (default: the year).")), "place", "year"),
			McpTools::historicalContext));
		tools.add(new Tool("check_answer", "Check an answer against the file",
			"Checks that the answer you are about to give is grounded: every address you cite (flef:E5) must be a record of the file that you may rely "
				+ "on. It reports the addresses that are not (invented, or not given to you), and how many paragraphs say something and cite nothing. "
				+ "Call it with your answer before you finish, and correct what it reports.",
			schema(properties("text", string("Your answer, as you would give it.")), "text"), McpTools::checkAnswer));
		tools.add(new Tool("list_proposals", "List the proposals waiting",
			"The proposals that are waiting for the user to review (so that you do not propose the same twice): kind, title, records, who proposed "
				+ "it and when.",
			schema(Map.of()), McpTools::listProposals));
		tools.add(new Tool("propose_task", "Propose a research task",
			"Suggests a research task to the user. It goes to an inbox: nothing is created until the user accepts it and confirms the editor "
				+ "that opens with your text. Say what to do and why; name the records it is about.",
			schema(properties(
				"description", string("What is to be done, in a sentence or two."),
				"rationale", string("Why: what in the file makes this worth doing."),
				"record_ids", properties("type", "array", "items", properties("type", "string"),
					"description", "The addresses of the records the task is about (optional)."),
				"title", string("A short name (optional: the start of the description)."),
				"priority", string("low, normal or high (optional)."),
				"due_date", string("YYYY-MM-DD (optional).")
			), "description", "rationale"), (session, args) -> propose(session, args, ProposalKind.TASK)));
		tools.add(new Tool("propose_note", "Propose a note",
			"Suggests a note on one record (a general note, a research note or a story). It goes to an inbox: nothing is written until the user "
				+ "accepts it and confirms the editor that opens with your text.",
			schema(properties(
				"record_id", string("The address of the record the note is written in (an individual, a family, an event, a place or a source)."),
				"text", string("The text of the note."),
				"rationale", string("Why this note is worth having."),
				"title", string("A title (optional)."),
				"kind", string("general (default), research or story.")
			), "record_id", "text", "rationale"), (session, args) -> propose(session, args, ProposalKind.NOTE)));
		tools.add(new Tool("propose_conclusion", "Propose a conclusion",
			"Suggests the draft of a conclusion about competing records (for example two birth dates). It goes to an inbox: the user decides "
				+ "the proof status and which record is preferred; nothing is created until they confirm the editor that opens with your draft.",
			schema(properties(
				"issue", string("What the conclusion is about (for example birth_date)."),
				"narrative", string("The reasoning, with the evidence, as the start of the narrative."),
				"rationale", string("Why a conclusion is needed now."),
				"record_ids", properties("type", "array", "items", properties("type", "string"),
					"description", "The addresses of the competing records it would evaluate (at least one).")
			), "issue", "narrative", "rationale", "record_ids"), (session, args) -> propose(session, args, ProposalKind.CONCLUSION)));
		return tools;
	}


	/* ======================================================================
	 *                          describe_project
	 * ====================================================================== */

	private static Object describeProject(final McpSession session, final Map<String, Object> args){
		final FLEFModel model = session.model();
		final Map<String, Object> counts = new LinkedHashMap<>();
		counts.put("individuals", model.getRecordsByType(IndividualReader.TYPE).size());
		counts.put("families", model.getRecordsByType(GroupReader.TYPE).size());
		counts.put("events", model.getRecordsByType(EventReader.TYPE).size());
		counts.put("places", model.getRecordsByType(PlaceReader.TYPE).size());
		counts.put("sources", model.getRecordsByType(SourceReader.TYPE).size());
		counts.put("media", model.getRecordsByType(MediaReader.TYPE).size());
		counts.put("researchQuestions", ResearchHelper.listQuestions(model).size());
		counts.put("openTasks", OpenTasks.list(model).size());

		int masked = 0;
		for(final String id : session.index().individuals().keySet())
			if(session.gate().exposure(id) != Exposure.VISIBLE)
				masked ++;
		Integer first = null;
		Integer last = null;
		for(final FLEFRecord event : model.getRecordsByType(EventReader.TYPE)){
			if(session.gate().exposure(event) != Exposure.VISIBLE)
				continue;

			final Integer year = session.yearOf(event);
			if(year != null){
				first = (first == null? year: Math.min(first, year));
				last = (last == null? year: Math.max(last, year));
			}
		}

		final Map<String, Object> years = new LinkedHashMap<>();
		years.put("from", first);
		years.put("to", last);
		final Map<String, Object> privacy = new LinkedHashMap<>();
		privacy.put("scope", "external");
		privacy.put("individualsThatMayBeLiving", masked);
		privacy.put("livingPeople", "not found by a search, shown as \"Living\" where a relative's context names them, with nothing else");
		privacy.put("restrictedAndConfidential", "left out");
		privacy.put("freeText", session.allowFreeText()? "given": "not given (the user did not allow it)");

		final List<String> toolNames = new ArrayList<>();
		for(final Tool tool : all())
			toolNames.add(tool.name());
		final Map<String, Object> result = new LinkedHashMap<>();
		result.put("records", counts);
		result.put("yearsCovered", years);
		result.put("privacy", privacy);
		result.put("addressFormat", "flef:<Id>, for example flef:I12; every record in an answer is named so");
		result.put("historicalData", (session.history() != null? session.history().description()
			: "none installed: nothing is said of the history of the places"));
		result.put("tools", toolNames);
		result.put("readOnly", true);
		return result;
	}


	/* ======================================================================
	 *                          search
	 * ====================================================================== */

	private static Object search(final McpSession session, final Map<String, Object> args){
		final QueryNode query = queryOf(args);
		final int limit = integer(args, "limit", DEFAULT_LIMIT, 1, MAX_LIMIT);
		final int offset = integer(args, "offset", 0, 0, Integer.MAX_VALUE);

		//the search reads the copy without the people who may be living: no query can tell whether one of them has a name
		final List<String> ids = QueryEvaluator.evaluate(session.searchable(), query);
		final List<Object> results = new ArrayList<>();
		for(int i = offset; i < Math.min(ids.size(), offset + limit); i ++){
			final FLEFRecord individual = session.model().getRecordById(ids.get(i));
			if(individual == null || session.gate().exposure(individual) != Exposure.VISIBLE)
				continue;

			final Map<String, Object> entry = new LinkedHashMap<>();
			entry.put("id", RecordAddress.of(individual).uri());
			entry.put("name", session.gate().label(individual));
			final String lifespan = session.lifespan(individual.getId());
			if(!lifespan.isEmpty())
				entry.put("lived", lifespan);
			results.add(entry);
		}

		final Map<String, Object> page = new LinkedHashMap<>();
		page.put("total", ids.size());
		page.put("offset", offset);
		page.put("returned", results.size());
		page.put("hasMore", offset + results.size() < ids.size());
		page.put("results", results);
		return page;
	}

	private static QueryNode queryOf(final Map<String, Object> args){
		final Object query = args.get("query");
		final Object text = args.get("text");
		try{
			if(query instanceof Map<?, ?>){
				@SuppressWarnings("unchecked")
				final Map<String, Object> map = (Map<String, Object>)query;
				return QueryJson.fromMap(map);
			}
			if(query instanceof String json && !json.isBlank())
				return QueryJson.fromJson(json);
			if(text instanceof String words && !words.isBlank())
				return new QueryCondition.NameContains(words);
		}
		catch(final IllegalArgumentException e){
			throw new McpError("invalid_query", e.getMessage(), "See the description of the tool for the form of a query");
		}
		throw new McpError("missing_argument", "Give a query (or text)", "For example {\"text\":\"rossi\"}");
	}


	/* ======================================================================
	 *                          get_record
	 * ====================================================================== */

	private static Object getRecord(final McpSession session, final Map<String, Object> args){
		final FLEFRecord record = recordOf(session, args, "id");
		final Exposure exposure = session.gate().exposure(record);
		final Map<String, Object> result = new LinkedHashMap<>();
		result.put("id", RecordAddress.of(record).uri());
		result.put("type", record.getTag().toLowerCase(Locale.ROOT));
		if(exposure == Exposure.MASKED){
			result.put("label", session.gate().label(record));
			result.put("exposure", "masked");
			result.put("note", "This individual may be living: nothing else is given");
			return result;
		}

		result.put("label", session.summary(record));
		final List<Object> fields = new ArrayList<>();
		final Map<String, Map<String, Object>> references = new TreeMap<>();
		flatten(session, record, record, StringUtils.EMPTY, fields, references);
		result.put("fields", fields);
		result.put("references", new ArrayList<>(references.values()));
		if(fields.size() >= MAX_FIELDS)
			result.put("truncated", "The record has more fields than are listed here");
		return result;
	}

	private static void flatten(final McpSession session, final FLEFRecord owner, final FLEFRecord node, final String path,
			final List<Object> fields, final Map<String, Map<String, Object>> references){
		for(final FLEFRecord child : node.getChildren()){
			if(fields.size() >= MAX_FIELDS)
				return;

			final String tag = child.getTag();
			if(path.isEmpty() && SKIPPED_FIELDS.contains(tag))
				continue;

			final String childPath = (path.isEmpty()? tag: path + "." + tag);
			final String value = child.getValue();
			if(StringUtils.isNotBlank(value)){
				final Map<String, Object> field = new LinkedHashMap<>();
				field.put("path", childPath);
				field.put("value", fieldValue(session, owner, tag, value, references));
				fields.add(field);
			}
			flatten(session, owner, child, childPath, fields, references);
		}
	}

	private static Object fieldValue(final McpSession session, final FLEFRecord owner, final String tag, final String value,
			final Map<String, Map<String, Object>> references){
		if(FREE_TEXT_FIELDS.contains(tag)){
			final String text = session.gate().freeText(owner, value);
			return (text != null? text: "(withheld: the user did not allow free text)");
		}

		final FLEFRecord target = session.model().getRecordById(value);
		if(target == null || target == owner)
			return value;

		final Exposure exposure = session.gate().exposure(target);
		if(exposure == Exposure.HIDDEN)
			return "(not available)";

		final Map<String, Object> reference = new LinkedHashMap<>();
		reference.put("id", RecordAddress.of(target).uri());
		reference.put("type", target.getTag().toLowerCase(Locale.ROOT));
		reference.put("label", session.summary(target));
		references.putIfAbsent(target.getId(), reference);
		return RecordAddress.of(target).uri();
	}


	/* ======================================================================
	 *                          Contexts
	 * ====================================================================== */

	private static Object context(final McpSession session, final Map<String, Object> args, final ContextKind kind){
		final String id = (args.get("id") instanceof String text && !text.isBlank()? individualOf(session, text): null);
		if(id == null && kind != ContextKind.RESEARCH)
			throw new McpError("missing_argument", "Give the address of an individual", ID_HINT);

		final int tokens = integer(args, "max_tokens", DEFAULT_TOKENS, 500, MAX_TOKENS);
		final Set<ContextOption> options = EnumSet.noneOf(ContextOption.class);
		if(Boolean.TRUE.equals(args.get("siblings")) && kind == ContextKind.FAMILY)
			options.add(ContextOption.SIBLINGS);
		if(Boolean.TRUE.equals(args.get("archives")) && kind == ContextKind.RESEARCH)
			options.add(ContextOption.ARCHIVES);
		final ContextResult result = build(session, kind, id, tokens, options);
		if(!result.isAvailable())
			throw new McpError("not_available", result.problem(), ID_HINT);

		final Map<String, Object> answer = new LinkedHashMap<>();
		answer.put("markdown", result.markdown());
		answer.put("estimatedTokens", result.estimatedTokens());
		answer.put("omitted", result.omitted());
		return answer;
	}

	private static ContextResult build(final McpSession session, final ContextKind kind, final String id, final int tokens){
		return build(session, kind, id, tokens, Set.of());
	}

	private static ContextResult build(final McpSession session, final ContextKind kind, final String id, final int tokens,
			final Set<ContextOption> options){
		return new AiContextProvider(session.history()).build(new ContextRequest(session.model(), kind, id, true, session.allowFreeText(), tokens,
			session.findings(), LocalDate.now(), options));
	}

	/** @return	The identifier of the individual the text addresses (the record must exist and be an individual). */
	static String individualOf(final McpSession session, final String text){
		final RecordAddress address = RecordAddress.parse(text)
			.orElseThrow(() -> new McpError("invalid_address", "'" + text + "' is not the address of a record", ID_HINT));
		final FLEFRecord record = address.resolve(session.model());
		if(record == null || session.gate().exposure(record) == Exposure.HIDDEN)
			throw new McpError("not_found", "No record " + address.uri() + ", or it may not be given", ID_HINT);
		if(!IndividualReader.isOfType(record))
			throw new McpError("not_an_individual", address.uri() + " is not an individual (it is a " + record.getTag().toLowerCase(Locale.ROOT) + ")",
				"Give the address of an individual");
		return address.id();
	}

	private static Object timeline(final McpSession session, final Map<String, Object> args){
		final String id = individualOf(session, stringArgument(args, "id"));
		final boolean family = "family".equalsIgnoreCase(String.valueOf(args.getOrDefault("scope", "person")));
		final ContextResult result = build(session, (family? ContextKind.FAMILY: ContextKind.PERSON), id, MAX_TOKENS);
		if(!result.isAvailable())
			throw new McpError("not_available", result.problem(), ID_HINT);

		final List<String> wanted = (family? List.of("Chronology", "Movements"): List.of("Timeline"));
		final List<Object> sections = new ArrayList<>();
		for(final Object section : (List<?>)MiniJson.parseObject(result.json()).get("sections"))
			if(section instanceof Map<?, ?> map && wanted.contains(map.get("title")))
				sections.add(map);

		final Map<String, Object> answer = new LinkedHashMap<>();
		answer.put("subject", RecordAddress.of(id).uri());
		answer.put("scope", family? "family": "person");
		answer.put("sections", sections);
		answer.put("notes", List.of("The jurisdiction in force at the time of each event is not included yet"));
		return answer;
	}


	/* ======================================================================
	 *                          trace_evidence
	 * ====================================================================== */

	private static Object traceEvidence(final McpSession session, final Map<String, Object> args){
		final FLEFRecord record = recordOf(session, args, "id");
		if(session.gate().exposure(record) == Exposure.HIDDEN)
			throw new McpError("not_found", "No record " + RecordAddress.of(record).uri() + ", or it may not be given", ID_HINT);

		final List<EvidenceTrace> traces = new ArrayList<>();
		if(IndividualReader.isOfType(record)){
			if(session.gate().exposure(record) == Exposure.MASKED)
				throw new McpError("not_available", "This individual may be living: nothing is given", ID_HINT);

			traces.addAll(EvidenceTrace.ofIndividual(session.model(), record.getId()));
		}
		else{
			final EvidenceTrace trace = EvidenceTrace.of(session.model(), record.getId());
			if(trace == null)
				throw new McpError("no_trace", RecordAddress.of(record).uri() + " is not an assertion that has a trace",
					"Give an event, an attribute, a relationship or an individual");
			traces.add(trace);
		}

		final List<Object> list = new ArrayList<>();
		for(final EvidenceTrace trace : traces){
			final FLEFRecord subject = trace.subject().record();
			if(session.gate().exposure(subject) == Exposure.HIDDEN)
				continue;

			final Map<String, Object> entry = new LinkedHashMap<>();
			entry.put("assertion", RecordAddress.of(subject).uri());
			entry.put("what", describe(session, subject));
			entry.put("confidence", trace.subject().confidence());
			entry.put("verdict", trace.verdict().name().toLowerCase(Locale.ROOT));
			entry.put("meaning", EvidenceWording.verdict(trace.verdict()));
			entry.put("supportingCitations", trace.subject().supporting());
			entry.put("notSupportingCitations", trace.subject().contradicting());
			entry.put("citations", citations(session, trace.subject()));
			final List<Object> competing = new ArrayList<>();
			for(final EvidenceTrace.Assertion alternative : trace.alternatives())
				if(session.gate().exposure(alternative.record()) != Exposure.HIDDEN){
					final Map<String, Object> other = new LinkedHashMap<>();
					other.put("assertion", RecordAddress.of(alternative.record()).uri());
					other.put("what", describe(session, alternative.record()));
					other.put("supportingCitations", alternative.supporting());
					competing.add(other);
				}
			entry.put("competesWith", competing);
			final List<Object> conclusions = new ArrayList<>();
			for(final EvidenceTrace.ConclusionLink link : trace.conclusions()){
				final Map<String, Object> conclusion = new LinkedHashMap<>();
				conclusion.put("conclusion", RecordAddress.of(link.conclusion()).uri());
				conclusion.put("proofStatus", link.proofStatus());
				conclusions.add(conclusion);
			}
			entry.put("conclusions", conclusions);
			list.add(entry);
		}
		return properties("subject", RecordAddress.of(record).uri(), "traces", list);
	}

	private static String describe(final McpSession session, final FLEFRecord record){
		return (IndividualReader.isOfType(record)? "the individual": session.summary(record));
	}

	private static List<Object> citations(final McpSession session, final EvidenceTrace.Assertion assertion){
		final List<Object> list = new ArrayList<>();
		for(final EvidenceTrace.Link link : assertion.links()){
			if(link.source() == null || session.gate().exposure(link.source()) == Exposure.HIDDEN)
				continue;

			final Map<String, Object> citation = new LinkedHashMap<>();
			citation.put("source", RecordAddress.of(link.sourceId()).uri());
			citation.put("title", link.sourceTitle());
			if(StringUtils.isNotBlank(link.locator()))
				citation.put("locator", link.locator());
			citation.put("stance", link.stance());
			list.add(citation);
		}
		return list;
	}


	/* ======================================================================
	 *                          Findings
	 * ====================================================================== */

	private static Object findings(final McpSession session, final Map<String, Object> args, final List<String> fixedPrefixes){
		final int limit = integer(args, "limit", DEFAULT_LIMIT, 1, MAX_LIMIT);
		final int offset = integer(args, "offset", 0, 0, Integer.MAX_VALUE);
		final String prefix = (args.get("kind_prefix") instanceof String text && !text.isBlank()? text: null);
		String recordId = null;
		if(args.get("record_id") instanceof String text && !text.isBlank()){
			recordId = RecordAddress.parse(text)
				.orElseThrow(() -> new McpError("invalid_address", "'" + text + "' is not the address of a record", ID_HINT))
				.id();
			final FLEFRecord record = session.model().getRecordById(recordId);
			if(record == null || session.gate().exposure(record) == Exposure.HIDDEN)
				throw new McpError("not_found", "No record " + RecordAddress.of(recordId).uri() + ", or it may not be given", ID_HINT);
		}

		final List<Object> selected = new ArrayList<>();
		int withheld = 0;
		for(final ContextFinding finding : session.findings()){
			if(prefix != null && (finding.kind() == null || !finding.kind().startsWith(prefix)))
				continue;
			if(fixedPrefixes != null && (finding.kind() == null || fixedPrefixes.stream().noneMatch(finding.kind()::startsWith)))
				continue;
			if(recordId != null && !finding.recordIds().contains(recordId))
				continue;

			//the text of a finding was written from the data of the records it is about: it is given only if all of them may be named in full
			if(!finding.recordIds().stream().allMatch(id -> session.gate().exposure(id) == Exposure.VISIBLE)){
				withheld ++;
				continue;
			}

			final Map<String, Object> entry = new LinkedHashMap<>();
			entry.put("kind", finding.kind());
			entry.put("severity", finding.severity());
			entry.put("title", finding.title());
			entry.put("explanation", finding.explanation());
			final List<String> about = new ArrayList<>();
			for(final String id : finding.recordIds())
				about.add(RecordAddress.of(id).uri());
			entry.put("about", about);
			selected.add(entry);
		}

		final List<Object> page = new ArrayList<>(selected.subList(Math.min(offset, selected.size()), Math.min(selected.size(), offset + limit)));
		final Map<String, Object> answer = new LinkedHashMap<>();
		answer.put("total", selected.size());
		answer.put("offset", offset);
		answer.put("returned", page.size());
		answer.put("hasMore", offset + page.size() < selected.size());
		answer.put("withheldForPrivacy", withheld);
		answer.put("findings", page);
		if(fixedPrefixes != null && recordId != null && IndividualReader.isOfType(session.model().getRecordById(recordId))
				&& session.gate().exposure(recordId) == Exposure.VISIBLE)
			answer.put("contestedAssertions", contested(session, recordId));
		return answer;
	}

	/** The assertions of the individual whose evidence is contested or contradicted. */
	private static List<Object> contested(final McpSession session, final String individualId){
		final List<Object> list = new ArrayList<>();
		for(final EvidenceTrace trace : EvidenceTrace.ofIndividual(session.model(), individualId)){
			final EvidenceTrace.Verdict verdict = trace.verdict();
			final FLEFRecord subject = trace.subject().record();
			if((verdict != EvidenceTrace.Verdict.OPEN && verdict != EvidenceTrace.Verdict.CONTRADICTED)
					|| IndividualReader.isOfType(subject) || session.gate().exposure(subject) == Exposure.HIDDEN)
				continue;

			final Map<String, Object> entry = new LinkedHashMap<>();
			entry.put("assertion", RecordAddress.of(subject).uri());
			entry.put("what", describe(session, subject));
			entry.put("verdict", verdict.name().toLowerCase(Locale.ROOT));
			entry.put("meaning", EvidenceWording.verdict(verdict));
			list.add(entry);
		}
		return list;
	}


	/* ======================================================================
	 *                          Historical data
	 * ====================================================================== */

	private static Object historicalContext(final McpSession session, final Map<String, Object> args){
		final HistoricalKnowledge history = session.history();
		if(history == null)
			throw new McpError("no_data", "No historical data is installed", "Install a data pack of the area from Help > Optional Components");

		final String place = stringArgument(args, "place");
		final int year = integer(args, "year", Integer.MIN_VALUE, -5000, 3000);
		if(year == Integer.MIN_VALUE)
			throw new McpError("missing_argument", "'year' is missing", "For example 1806");
		final int last = integer(args, "to_year", year, year, 3000);

		final Map<String, Object> answer = new LinkedHashMap<>();
		answer.put("dataset", history.description());
		answer.put("place", place);
		answer.put("jurisdictions", facts(history.jurisdictions(place, year)));
		answer.put("events", facts(history.events(place, year, last)));
		answer.put("archives", facts(history.archives(place, year, last)));
		return answer;
	}

	private static List<Object> facts(final List<HistoricalFact> list){
		final List<Object> facts = new ArrayList<>();
		for(final HistoricalFact fact : list){
			final Map<String, Object> map = new LinkedHashMap<>();
			map.put("address", fact.address());
			map.put("kind", fact.kind());
			map.put("title", fact.title());
			map.put("years", fact.years());
			if(fact.when() != null)
				map.put("when", fact.when());
			map.put("detail", fact.detail());
			final List<Object> sources = new ArrayList<>();
			for(final HistorySource source : fact.sources()){
				final Map<String, Object> entry = new LinkedHashMap<>();
				entry.put("address", HistoricalKnowledge.PREFIX + source.id());
				entry.put("citation", source.citation());
				if(source.url() != null)
					entry.put("url", source.url());
				sources.add(entry);
			}
			map.put("sources", sources);
			facts.add(map);
		}
		return facts;
	}


	/* ======================================================================
	 *                          Grounding
	 * ====================================================================== */

	private static Object checkAnswer(final McpSession session, final Map<String, Object> args){
		final GroundingCheck.Result result = GroundingCheck.check(session.model(), session.gate(), stringArgument(args, "text"), session.history());
		final Map<String, Object> answer = new LinkedHashMap<>();
		answer.put("passed", result.passed());
		answer.put("addressesCited", result.addresses().size());
		answer.put("unresolved", result.unresolved());
		answer.put("paragraphsWithoutAddress", result.uncitedParagraphs());
		answer.put("examples", result.uncitedExamples());
		answer.put("advice", (!result.passed()
			? "Remove or correct the addresses that are not records you may rely on: do not invent addresses"
			: (result.uncitedParagraphs() > 0
				? "Every address is right, but some paragraphs cite nothing: cite the record that supports each, or say that it is a guess"
				: "Every address you cite is a record of the file")));
		return answer;
	}


	/* ======================================================================
	 *                          Conflicts
	 * ====================================================================== */

	/** The conflicts of the research as the Conflict Dashboard of the application lists them, and the findings about them. */
	private static Object conflicts(final McpSession session, final Map<String, Object> args){
		@SuppressWarnings("unchecked")
		final Map<String, Object> answer = (Map<String, Object>)findings(session, args, List.of("conclusion.", "chronology."));
		String recordId = null;
		if(args.get("record_id") instanceof String text && !text.isBlank())
			recordId = RecordAddress.parse(text).map(RecordAddress::id).orElse(null);
		answer.put("dashboard", dashboard(session, recordId));
		return answer;
	}

	private static Map<String, Object> dashboard(final McpSession session, final String recordId){
		final ConflictFinder finder = ConflictFinder.provided();
		final Map<String, Object> result = new LinkedHashMap<>();
		if(finder == null){
			result.put("available", false);
			return result;
		}

		final List<Object> entries = new ArrayList<>();
		int withheld = 0;
		int unresolved = 0;
		for(final ConflictDashboard.Entry entry : ConflictDashboard.analyze(session.model(), finder).entries()){
			final List<String> involved = new ArrayList<>(entry.personIds());
			for(final ReportConflict.Assertion assertion : entry.assertions())
				involved.add(assertion.recordId());
			if(recordId != null && !involved.contains(recordId))
				continue;

			//a conflict is given only if everything it is about may be named in full
			if(!involved.stream().allMatch(id -> session.gate().exposure(id) == Exposure.VISIBLE)){
				withheld ++;
				continue;
			}

			if(!entry.resolved())
				unresolved ++;
			final Map<String, Object> map = new LinkedHashMap<>();
			map.put("category", entry.category().key());
			if(entry.conflict() != null){
				map.put("about", entry.conflict().kind().key());
				map.put("problem", entry.conflict().problem().name().toLowerCase(Locale.ROOT));
			}
			map.put("resolved", entry.resolved());
			final List<String> persons = new ArrayList<>();
			for(final String id : entry.personIds())
				persons.add(RecordAddress.of(id).uri());
			map.put("individuals", persons);
			final List<Object> assertions = new ArrayList<>();
			for(final ReportConflict.Assertion assertion : entry.assertions()){
				final Map<String, Object> item = new LinkedHashMap<>();
				item.put("assertion", RecordAddress.of(assertion.recordId()).uri());
				item.put("confidence", assertion.confidence());
				assertions.add(item);
			}
			map.put("assertions", assertions);
			if(entry.conclusionId() != null)
				map.put("conclusion", RecordAddress.of(entry.conclusionId()).uri());
			entries.add(map);
		}
		result.put("available", true);
		result.put("total", entries.size());
		result.put("unresolved", unresolved);
		result.put("withheldForPrivacy", withheld);
		result.put("entries", entries.size() > MAX_LIMIT? new ArrayList<>(entries.subList(0, MAX_LIMIT)): entries);
		return result;
	}


	/* ======================================================================
	 *                          Proposals
	 * ====================================================================== */

	private static Object listProposals(final McpSession session, final Map<String, Object> args){
		final ProposalSink sink = sinkOf(session);
		final List<Object> list = new ArrayList<>();
		for(final Proposal proposal : sink.pending()){
			final Map<String, Object> entry = new LinkedHashMap<>();
			entry.put("id", proposal.id());
			entry.put("kind", proposal.kind().name().toLowerCase(Locale.ROOT));
			entry.put("title", proposal.title());
			final List<String> about = new ArrayList<>();
			for(final String id : proposal.recordIds())
				about.add(RecordAddress.of(id).uri());
			entry.put("about", about);
			entry.put("proposedBy", proposal.origin());
			entry.put("received", proposal.created().toString());
			list.add(entry);
		}
		return properties("total", list.size(), "proposals", list);
	}

	/** Puts a suggestion in the inbox of the user: it checks who and what it is about, and the inbox checks the rest. */
	private static Object propose(final McpSession session, final Map<String, Object> args, final ProposalKind kind){
		final ProposalSink sink = sinkOf(session);
		final List<String> ids = new ArrayList<>();
		if(args.get("record_ids") instanceof List<?> list)
			for(final Object item : list)
				ids.add(String.valueOf(item));
		else if(args.containsKey("record_ids"))
			throw new McpError("invalid_argument", "'record_ids' must be a list of addresses", "For example [\"flef:I12\"]");
		if(args.get("record_id") instanceof String single && !single.isBlank())
			ids.add(single);

		//a record that may not be given is not told apart from one that is not there
		for(final String text : ids){
			final RecordAddress address = RecordAddress.parse(text)
				.orElseThrow(() -> new McpError("invalid_address", "'" + text + "' is not the address of a record", ID_HINT));
			final FLEFRecord record = address.resolve(session.model());
			if(record == null || session.gate().exposure(record) == Exposure.HIDDEN)
				throw new McpError("not_found", "No record " + address.uri() + ", or it may not be given", ID_HINT);
		}

		final String title;
		final String text;
		switch(kind){
			case TASK -> {
				text = stringOrNull(args, "description");
				title = (stringOrNull(args, "title") != null? stringOrNull(args, "title"): StringUtils.abbreviate(text, 80));
			}
			case NOTE -> {
				text = stringOrNull(args, "text");
				title = (stringOrNull(args, "title") != null? stringOrNull(args, "title"): "Note on " + (ids.isEmpty()? "a record": ids.getFirst()));
			}
			default -> {
				text = stringOrNull(args, "narrative");
				title = stringOrNull(args, "issue");
			}
		}

		if(text == null)
			throw new McpError("missing_" + (kind == ProposalKind.TASK? "description": (kind == ProposalKind.NOTE? "text": "narrative")),
				"The text of the proposal is missing", "Say it in a few words");
		if(title == null)
			throw new McpError("missing_issue", "'issue' is missing", "Say what the conclusion is about");

		final ProposalDraft draft = new ProposalDraft(kind, title, text, stringOrNull(args, "rationale"), ids, String.valueOf(args.get(ORIGIN)),
			stringOrNull(args, "priority"), stringOrNull(args, "due_date"), stringOrNull(args, "kind"));
		try{
			final Proposal proposal = sink.submit(draft);
			return properties("proposal", proposal.id(), "status", "waiting for the review of the user", "expires", proposal.expires().toString(),
				"note", "Nothing was changed in the file: the user accepts the proposal (an editor opens with your text, to confirm) or discards it");
		}
		catch(final ProposalException e){
			throw new McpError(e.code(), e.getMessage(), e.hint());
		}
	}

	private static ProposalSink sinkOf(final McpSession session){
		if(session.proposals() == null)
			throw new McpError("no_inbox", "This application has no inbox for proposals", "Read the file; the user has to make the changes");
		return session.proposals();
	}

	private static String stringOrNull(final Map<String, Object> args, final String key){
		return (args.get(key) instanceof String text && !text.isBlank()? text: null);
	}


	/* ======================================================================
	 *                          Arguments and schemas
	 * ====================================================================== */

	private static FLEFRecord recordOf(final McpSession session, final Map<String, Object> args, final String key){
		final String text = stringArgument(args, key);
		final RecordAddress address = RecordAddress.parse(text)
			.orElseThrow(() -> new McpError("invalid_address", "'" + text + "' is not the address of a record", ID_HINT));
		final FLEFRecord record = address.resolve(session.model());
		//a record that may not be given is not told apart from one that is not there
		if(record == null || session.gate().exposure(record) == Exposure.HIDDEN)
			throw new McpError("not_found", "No record " + address.uri() + ", or it may not be given", ID_HINT);
		return record;
	}

	private static String stringArgument(final Map<String, Object> args, final String key){
		if(args.get(key) instanceof String text && !text.isBlank())
			return text;
		throw new McpError("missing_argument", "'" + key + "' is missing", ID_HINT);
	}

	private static int integer(final Map<String, Object> args, final String key, final int fallback, final int min, final int max){
		final Object value = args.get(key);
		if(value == null)
			return fallback;
		if(value instanceof Number number && number.doubleValue() == Math.rint(number.doubleValue()))
			return (int)Math.max(min, Math.min(max, number.longValue()));
		throw new McpError("invalid_argument", "'" + key + "' must be a whole number", "For example " + fallback);
	}

	private static Map<String, Object> schema(final Map<String, Object> properties, final String... required){
		final Map<String, Object> schema = new LinkedHashMap<>();
		schema.put("type", "object");
		schema.put("properties", properties);
		if(required.length > 0)
			schema.put("required", List.of(required));
		return schema;
	}

	private static Map<String, Object> properties(final Object... keyValues){
		final Map<String, Object> properties = new LinkedHashMap<>();
		for(int i = 0; i < keyValues.length; i += 2)
			properties.put((String)keyValues[i], keyValues[i + 1]);
		return properties;
	}

	private static Map<String, Object> string(final String description){
		return properties("type", "string", "description", description);
	}

	private static Map<String, Object> integer(final String description){
		return properties("type", "integer", "description", description);
	}

	private static Map<String, Object> object(final String description){
		return properties("type", "object", "description", description);
	}

}

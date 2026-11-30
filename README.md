FamilyLegacy

Open work only, by priority. What is done lives in the code and in the help pages (`Core/src/main/resources/help/en`). The backlog of the
views, of the import/export and of the reports is in `Core/src/main/java/.../ui/components/projections/README.md`, the one of the Research
Assistant in `Core/src/main/java/.../ui/assistant/README.md`, the proposed roadmap in `.../projections/NEWFEATURES.md`.

# FamilyLegacy "WOW Features" Roadmap

Only what is still to do. Done so far (FAN table, findings, graph, report and "why are these two connected?", historical timeline with lifespan comparison and SVG, place-aware context, Book Builder, stories as a kind of note, Ahnentafel and d'Aboville numbering, Evidence Trace, planning findings and task generation) lives in the code and in the help pages.

The emphasis is not on storing more data, but on helping genealogists reason about data.

---

# Phase 4 — Intelligent Publishing

## 1. Book Builder: remaining

- page numbers inside the indexes;
- true streaming (the document is fully in memory).

## 2. Story Integration: remaining

- images in the story Markdown;

---

# Phase 5 — AI-Powered Reasoning

Goal:
Use AI to assist research while keeping all reasoning transparent.

## 3. Historical Interpretation Assistant

User asks:

    What was happening here when this person lived?

Use:

- historic events;
- cultural norms;
- place history.

Generate contextual explanations linked to FLEF records.

---

# Ultimate Goal

FamilyLegacy should become a genealogy reasoning and research environment, not only a database or a report generator:

    "Show me the evidence."
    "Show me the conflicts."
    "Explain the conclusion."
    "Tell me what to research next."
    "Put this person into historical context."

Every major feature should reinforce those capabilities.


## TODO

### HIGH

### MEDIUM

1. **Advanced search and saved groups** (high value).

Extend the existing search infrastructure with:

- AND / OR conditions;
- nested condition groups;
- date ranges;
- event-based criteria;
- relationship-based criteria;
- spouse and parent filters;
- existence/missing-data filters;
- free tags (the *Find record* dialog already filters by them; a saved search must keep the tags it asks for);

Allow users to save a search definition and reuse it later.

Introduce application-level Saved Groups (dynamic groups):

- a saved group is defined by a search query;
- membership is computed dynamically;
- groups update automatically when data changes.

Examples:

- Individuals born before 1800.
- Open research questions.
- Military ancestors.
- Possible duplicate individuals.
- Individuals without birth sources.

Saved groups should be usable in:

- reports;
- views;
- exports;
- statistics;
- Research Assistant workflows.

Avoid protocol changes unless long-term interchange of saved groups becomes a demonstrated requirement.

### LOW

- **Translations (on request only).** For now only English is maintained. When asked, generate: the UI bundle
  `Domain/src/main/resources/i18n/ui/messages_<lang>.properties`; the missing keys of the report bundles
  `Domain/src/main/resources/i18n/report/report_messages_<lang>.properties` (it, de, es, fr, pt, en_GB, en_US, ru, ar, bn, fa, hi, id, ja,
  ko, sw, th, tr, ur, vi, zh_CN; a missing key falls back to English); the help pages (`help/<lang>`, only `en` exists).

- **Privacy refinements** (only if users ask): "do not state still alive / no longer living"; per-flag exclusion of private, confidential or
  living-person details. `LivingPrivacy.NAME_AND_ROLE` (with `PrivacyPolicy`) already covers the common "report as Living" case.

- **Report indexes:** restrict the index of places/dates to births, deaths and marriages; add indexes of occupations and causes of death
  (attribute lookups like the ones of the Surnames report).

- **Editor di testo ricco:** si scrive Markdown in un'area di testo semplice, senza barra degli strumenti né anteprima. Il README dice "rich text", e il testo viene reso correttamente nei report, ma la scrittura è a mano.
- **Markdown a blocchi:** le immagini dentro il testo non sono gestite (tabelle e citazioni sì).

- **Hand-editable charts** (idea from MyHeritage Family Tree Builder): in the chart view, drag the boxes and edit the card texts before
  exporting to PDF/JPEG/print. Build on the report themes, and keep the manual layout saved with the chart, not in the tree data.

- Adding a name by hand needs the name editor and then the part editor (Type, Value; 23 part types): the quick entry avoids it, but the manual way stays long. A name typed as text in the list (as the family window does) would remove two dialogs.

2. Evaluate later (niche or heavy): genogram and health history view (GenoPro, RootsMagic), DNA tests and Leeds Method report, cemeteries and
   headstones, user-scriptable reports, queue of proposed edits for collaboration, globe/migration view, gazetteer with Soundex for place
   standardisation.

From MyHeritage Family Tree Builder:

- **Report themes** (PDF/HTML/site): a small set of named themes instead of a colour picker or per-element fonts: Classic Genealogy,
  Academic, Family Book, Minimal, Modern. A theme controls fonts and sizes, heading styles, link colours, table and section styling,
  pedigree boxes tinted by sex, generation separators and page dividers, the cover. New themes must be addable without touching the
  report-generation logic.

- **Page layout panel, next options** (shown for every report, ignored by the formats without pages): cover image, watermark, fonts. Every new option follows the recipe: `ReportConfig` component + `ReportOption` constant + checkbox +
  `tooltip.report.<key>` + help page text; `ReportOptionStateTest` keeps hidden options from changing the output.


# FLEF AI Roadmap: Wow Factor Through MCP and Genealogy-Native Intelligence

## Vision

Do not build "an application with an AI button".

Build a genealogy platform that can be explored, queried and extended by any modern AI system, while the genealogist keeps the decisions.

The long-term goal is that a user can open Claude (or any MCP-compatible client, or a local model) and interact with a FLEF project as naturally as talking to a human genealogist.

Guiding principles (they decide every trade-off below):

1. **Deterministic first, AI on top.** The rule-based Research Assistant, Evidence Trace, Conflict Dashboard, GPS Workflow, FAN, historical timeline and jurisdiction timeline already find, rank and explain. The AI explains in prose, summarises, drafts and answers questions *over their output*; it never replaces them and never re-derives what code already knows.
2. **Grounded or silent.** Every statement of an AI answer carries the id of the FLEF record (or of the dataset entry) it comes from; ids that do not exist are rejected before showing the text. Confidence comes from the deterministic evidence (Evidence Trace verdicts), never from the model's own opinion of itself.
3. **Proposals, never writes.** An AI can only add *proposals* to a review inbox (task, conclusion draft, extraction draft). The user accepts, edits or discards; accepted changes go through the normal editors and the undo stack. This is the data-safety rule already stated in `ui/assistant/README.md`.
4. **Privacy by construction.** Living persons and private/confidential data are filtered by `PrivacyPolicy` / `LivingPrivacy` *before* anything leaves the process. The default scope is local-only.
5. **Optional and vendor-free.** All AI code lives in optional plugin modules (like the importers), Swing-free where possible; the base application and the `.flef` protocol know nothing about any vendor (see `NEWFEATURES.md`).

## Order of work

```text
Phase 0  Prerequisites (shared with the non-AI backlog)
Phase 1  Context builder + "Copy context for AI"        <- first visible result, zero integration
Phase 2  Read-only MCP server (optional plugin module)  <- the strategic feature
Phase 3  Proposals inbox (the only write path)
Phase 4  Genealogy-native prompts (MCP prompts + palette)
Phase 5  Historical knowledge datasets                  <- can run in parallel from Phase 1, useful without AI
Phase 6  Built-in assistant pane (optional, minimal provider layer) + conversational search
Phase 7  Data extraction proposals
Phase 8  Narratives with citation verifier
Phase 9  Reviewer (copilot)
Phase 10 Success criteria
```

---

# Phase 0 - Prerequisites

Mostly work that is useful without any AI:

- **Privacy gate.** One Swing-free component that, given a scope (`LOCAL_ONLY`, `EXTERNAL`), decides what may leave: living persons reported as "Living" (`LivingPrivacy.NAME_AND_ROLE`), private/confidential facts removed, media and extract text excluded unless the user opts in. Every later phase goes through it. Tested with a file that has living, private and confidential records.
- **Stable record addressing.** One id format for "a record" usable in context packages, tool arguments, answers and links back into the UI (the `flef:id` links of stories are the model). A "go to record" action for an id.
- **Query model.** Finish the advanced search / saved groups item (TODO MEDIUM 1): the structured search definition (AND/OR, groups, dates, events, relationships, existence filters, tags) is the *only* search surface the AI will use.
- **Test file and golden questions.** A fixed project (the `test.flef` or a smaller synthetic one) with known answers, used by the tool tests and, later, by the evaluation of prompts.
- **Module layout.** One Swing-free module for context and tools (`AiContext`, depends on Domain and Assistant, covered by `PackageDependenciesTest`); one optional module per integration (`AiMcp`, `AiProviders`), loaded as plugins.

---

# Phase 1 - Genealogy-Aware Context Generation

Create the context builder *before* any integration. The AI never receives raw database dumps, only curated packages. Reuses what exists: `AssistantContext`, the FAN table, the historical timeline, Evidence Trace, the place hierarchy across eras, the conflict dashboard, the source workspace.

### Person Context

- person data (names with their language, sex, attributes);
- parents, spouses, children, siblings only if asked;
- timeline, with dates already normalised (calendar, precision, margin) and the jurisdiction at the time;
- notes, stories (marked by kind), sources and citations (with the identifiers);
- media (name and description, not the file);
- research tasks and open questions;
- assistant findings about this person (kind, weight) and the Evidence Trace verdicts.

### Family Context

- members and roles, chronology, geographical movements;
- source coverage (documentation coverage rules) and missing evidence;
- conflicts of the family (Conflict Dashboard).

### Research Context

- unresolved questions, conflicting facts, missing events, suggested archives (External Search sites);
- GPS Workflow gaps.

Rules:

- every fact in a package carries its record id and the id of its citations;
- each package has a **token budget** and a documented order of cutting (what is dropped first); the package says what was left out;
- the privacy gate runs inside the builder, not around it;
- the output is Markdown with stable headings plus a JSON form; same input, same output (deterministic, testable);
- the objective is high-quality context rather than large context.

**First deliverable, no AI integration needed:** a "Copy context for AI" action on the person, family and research views, with a short prompt header. The user pastes it into whatever chat they use. It validates the package design on real files before the server exists.

---

# Phase 2 - FLEF MCP Server

This is the most strategic feature, and it sits on Phase 1.

An MCP server in an optional plugin module. **Read-only.**

Transports (see review point 10):

- loopback HTTP from the running application, off by default, switched on in Settings, bound to 127.0.0.1, with a generated token shown to the user and revocable;
- a small stdio launcher for clients that start the server themselves, which connects to the running application (or opens the file read-only when the application is not running).

Implementation: JSON-RPC by hand over `java.net.http`/`com.sun.net.httpserver` or the official Java SDK; decide by dependency weight (the application is jlink/jpackage packaged, see the packaging note) and not to pull a framework for a small protocol.

Initial tools (all return the structures of Phase 1, never internal classes):

```text
search                 (the query model of Phase 0; replaces find_person/find_family/find_event/...)
get_record             (any id; person, family, event, source, media, place, task, note)
get_person_context
get_family_context
get_research_context
get_timeline           (person or family, with jurisdictions)
trace_evidence         (why is this conclusion believed: Evidence Trace)
list_findings          (assistant diagnostics, filtered by record and kind)
list_conflicts
describe_project       (counts, languages, date range, what the tools can do)
```

Also exposed: MCP *resources* (the Markdown of a context package by id) and MCP *prompts* (Phase 4).

Security and behaviour:

- reads run on a consistent snapshot and never block the editing thread (autosave and undo keep working);
- the privacy gate applies to every answer, scope `EXTERNAL`; a setting says which kinds of data may be exposed;
- a visible indicator "MCP on, N calls", and a log of the calls (tool, arguments, record ids; not the content) in the application;
- results are paged and bounded; errors are structured and tell the client what to do;
- the data returned is structured and deterministic: an external AI can discover and navigate the project without any knowledge of the internals.

Clients: Claude Desktop and Claude Code are the target; any client that can talk to a local MCP server (IDE assistants, local-model front-ends) works the same way. Hosted web clients that need a public endpoint are out of scope.

---

# Phase 3 - Proposals Inbox (the only write path)

Without this phase an AI can read but cannot help to *do* anything, and the temptation is to add a write tool. One controlled path instead:

- a **Proposals** inbox in the application (palette entry, like the assistant): each proposal has a kind, the rationale, the record ids it is based on, and its origin (which client, which prompt);
- kinds at the start: *task* (the existing research task fields: related records, rationale, origin), *conclusion draft*, *note draft*, later *extraction draft* (Phase 7);
- MCP tools: `propose_task`, `propose_note`, `propose_conclusion` write **only** into the inbox;
- accepting a proposal opens the normal editor with the values filled (the same mechanism as the assistant drafts); nothing is stored before the user confirms; the change goes through the undo stack;
- proposals are not in the `.flef` file; they live next to it (`.flef.meta`, like tags and ignored findings) until accepted or discarded, with an expiry.

---

# Phase 4 - Genealogy-Native Prompts

Prompts that start from the deterministic output and ask the model to *explain, rank and word*, not to discover. Published as MCP prompts and as entries of the built-in pane (Phase 6), so there is one text per prompt.

- **Missing records:** "Suggest records that may exist for this person", given the place, the era, the jurisdiction at the time (Phase 5) and the sources already held. Output linked to External Search sites.
- **Conflict analysis:** "Explain the conflicting dates and which conclusion the evidence supports", given the Conflict Dashboard entry and the Evidence Trace.
- **Migration analysis:** from the person/family movements (places by date); the model describes, the places and dates are the data.
- **Evidence review:** the Evidence Trace and the documentation coverage in words, with what would raise the quality.
- **Research planning:** "Generate a prioritised plan" from the task generation, GPS gaps and the findings weights; result as proposals (Phase 3), not as free text.
- **Historical interpretation:** "What was happening here when this person lived?" (the item of the "WOW Features" Phase 5) answered only from Phase 5 datasets and from the project's own historic events and notes, with the entry ids quoted.

Rules: each prompt declares which context package it needs and its token budget; each has golden questions on the test file; the answer must pass the grounding check of principle 2. These work with any provider because the prompt is plain text plus a package.

---

# Phase 5 - Historical Knowledge Datasets

Not an AI feature: structured, citable data that the rule-based assistant and the AI both read. It can start in parallel with Phase 1.

Start from what exists (calendar reforms by land/province, jurisdiction timeline, norm estimates, place hierarchy across eras) and extend:

- historical jurisdictions and administrative changes (Treviso belonged to the Kingdom of Italy from ... to ...; this parish was in another diocese until ...);
- historical countries and rulers;
- calendar transitions (done, to complete by region);
- historical occupations (names, period, what they imply);
- migration routes and waves;
- historic events by region and period (also feeds the context assistant).

Rules:

- **every entry has a source, a validity period, a region and a dataset version**; an entry without a source is not shipped;
- datasets are plain files (CSV/JSON) in a catalog downloadable like the fonts and the face-detector model; they are not in the `.flef` file;
- a test per dataset against published reference dates (as for the calendars);
- the AI is told to quote the entry id; an answer about history without an entry id is flagged as unsupported (this is what makes the "increase in perceived intelligence" safe).

---

# Phase 6 - Built-in Assistant Pane (optional)

Only now the provider layer, and the minimum of it. For many users Claude Desktop with the MCP server (Phase 2) is enough; the pane serves those who want the answer inside FLEF, next to the record, with the proposals inbox.

Provider layer, minimal:

- an `AiProvider` abstraction with only the capabilities the application uses: `supportsToolCalling()`, `supportsVision()` (Phase 7), `supportsStreaming()`; `supportsChat()` is implied; `supportsEmbeddings()` is dropped until a feature needs it;
- first implementation: **one OpenAI-compatible endpoint** (covers OpenAI, Ollama, LM Studio and many local servers), then Anthropic. Gemini only on request;
- authentication: none / API key (OAuth2 only if a provider needs it); credentials never in `.flef`, `.flef.meta` or logs; stored with the same mechanism as the External Search credentials, in the OS secure store when available;
- the pane calls the *same tool registry* as the MCP server (one implementation of the tools, two front ends), so the answers are the same in both;
- the UI adapts to the capabilities; a clear "AI off" state; a per-session token/cost indicator; a visible list of what is sent for each request ("show what will leave") before the first use of each provider;
- local model as a first-class choice, with the privacy scope `LOCAL_ONLY` allowing living-person data that `EXTERNAL` would not.

### Conversational genealogy

The first major wow feature for the built-in pane:

- Who are the descendants of Giovanni Rossi?
- Which ancestors lived in Treviso before 1750?
- Which people lack source citations?
- Show all family branches connected to Venice.
- Which marriages occurred during the Napoleonic period?

The model turns the question into a **query-model structure** (Phase 0) and calls `search`; the result list comes from FLEF, not from the model, and is shown as a list with links. Where the question has no exact structure ("the Napoleonic period"), the model chooses the date range and says which one it chose, editable by the user. Ambiguous names return the candidates, never a guess.

---

# Phase 7 - Data Extraction Proposals

The AI receives transcriptions, archival notes, OCR text (the OCR feature exists), user notes, and, with a vision-capable provider, an image of the document.

It returns the **existing draft structures** (quick-entry persons, events, relationships, citations), linked to the extract record as their source, as proposals (Phase 3). No new JSON schema (review point 15). Requirements:

- the user reviews field by field; each field shows the passage of the text it comes from;
- a field the model is unsure of is left empty, not filled;
- dates are returned as written and read by the date parser (shorthand reader, season/month rules), never "normalised" by the model;
- matching with existing people goes through the existing duplicate/identity logic; the model never decides that two records are the same person;
- handwriting transcription is a separate, clearly labelled step: its output is a *proposal for the verbatim extract*, kept apart from the structured data.

No automatic database modifications.

---

# Phase 8 - Narratives with Citation Verifier

Generate text from structured data: Biography, Ancestor Story, Family Story, Descendant Story, Research Summary, Source Summary. The result is a story-kind note (proposal) or a Book Builder section, never inserted silently.

Requirements:

- sources always traceable: the text carries record ids / citation ids;
- **citation verifier**: every id is resolved against the file; an unresolved id, or a claim with no id, is marked in the text and blocks "accept" until the user resolves it;
- the model must mark each sentence as *fact* (from a record), *inference* (derived, with the records) or *hypothesis*; the report shows them differently (the evidence/interpretation distinction of the GPS);
- dates and places in the text are checked against the package; a number or date that is not in the package is flagged;
- living persons are handled by the privacy gate before generation, so the draft cannot reveal them.

---

# Phase 9 - Reviewer (Research Copilot)

A genealogy reviewer rather than a chatbot. The rule-based assistant already detects missing records, suspicious dates, duplicates, impossible timelines and unsupported conclusions, and watches continuously at no cost. So:

- **continuous watching stays rule-based** (no tokens spent in the background);
- the AI is called **on demand** on a selection (a branch, a place, a source, the findings of a kind) to: group related findings into one story, explain why an item matters, order the next actions, and draft the proposals;
- an optional "review this branch" report: findings + Evidence Trace + AI commentary, exportable;
- the statistics collection of the assistant (which findings the user acts on) is also the evaluation signal for the AI ranking.

---

# Phase 10 - Success Criteria

A user can ask:

"Why do you believe Giovanni Rossi was born before 1810?"

and receive:

- the conclusion (from the project, not invented),
- the reasoning (the Evidence Trace steps in words),
- the supporting sources (with citation links back into FLEF),
- alternative hypotheses (from the conflicts and the open questions),
- the confidence (computed from the evidence, explained in words).

Measurable:

- a golden set of questions on the test file with expected record ids: precision/recall of the retrieved records, and 0 unresolved ids in answers;
- no data of a living person in any `EXTERNAL` output (test over the whole tool surface);
- no tool can change the file except by an accepted proposal (test: the file is byte-identical after any sequence of tool calls);
- works with an MCP client and with a local model, with the AI switched off the application is unchanged.

At that point FLEF will feel fundamentally different from traditional genealogy software.

---

## Left out on purpose

- Training or fine-tuning a model on user data.
- Automatic merging, automatic conclusions, automatic edits of any kind.
- Cloud storage of projects, accounts, or a FLEF-run AI service.
- Embeddings and semantic search (until a feature needs them).
- A new, AI-specific data format in the `.flef` protocol (proposals and settings live in `.flef.meta` or in preferences).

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

Already done (Domain, package `search.query`, no UI): the search definition `QueryNode` (AND/OR groups with NOT; name, sex, tags, event with type, years and place, has/lacks a fact such as a birth source, attribute, parents / spouses / children that satisfy another node), its JSON form `QueryJson`, the evaluator `QueryEvaluator`, the saved searches `SavedSearchStore` (in `<file>.flef.meta/saved_searches.properties`) and the membership computed on demand (`SavedSearch.members`). Left: the dialog to build and save a search; the conditions that need the assistant ("possible duplicates", "open research questions"); sibling filters and a place by identifier; and the use of a saved group in the reports, the views, the exports, the statistics and the assistant.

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
4. **Privacy by construction.** Living persons and private/confidential data are filtered by the `AiPrivacyGate` (in `ai-context.jar`, done: `EXTERNAL` masks the living, hides what is restricted or confidential, and gives the free text only if the user allows it) *before* anything leaves the process. The default scope is local-only.
5. **Optional and vendor-free.** The whole AI layer is plugin jars downloaded from Help > Optional Components... like the importers (`ai-context.jar`, `ai-mcp.jar` and `ai-assistant.jar`, that holds the providers, exist): the application, the Domain and the `.flef` protocol know nothing of them or of any vendor (`PackageDependenciesTest` keeps it so), and without the jars the application is exactly what it is today. Where a piece is useful without AI (record addresses, the structured search, the saved groups) it lives in the Domain, not in the plugin.

## Order of work

```text
Phase 5  Historical knowledge datasets                  <- can run at any time, useful without AI
Phase 7  Data extraction proposals
Phase 8  Narratives with citation verifier
Phase 9  Reviewer (copilot)
Phase 10 Success criteria
```

---

# Phase 5 - Historical Knowledge Datasets

Not an AI feature: structured, citable data that the rule-based assistant and the AI both read. It can start at any time.

Start from what exists (calendar reforms by land/province, jurisdiction timeline, norm estimates, place hierarchy across eras) and extend:

- historical jurisdictions and administrative changes (Treviso belonged to the Kingdom of Italy from ... to ...; this parish was in another diocese until ...);
- historical countries and rulers;
- calendar transitions (done, to complete by region);
- historical occupations (names, period, what they imply);
- migration routes and waves;
- historic events by region and period (also feeds the context assistant).
- the **jurisdiction at the time** of each event of a person (Treviso belonged to the Kingdom of Italy at this date), to add to the timeline of the context, once the data have a source;
- the **suggested archives** (the External Search sites that fit a place and a period) for the research context, which today lists only the archives already used; and the siblings, to add to the family context if the use shows they are asked for.

**Ask the user before starting this phase**, for each of the three things the context builder could not do without these data (they are listed with the datasets they need, above): *the jurisdiction at the time* of each event in the timeline (which datasets first, and whether to show it in every context or only on request); *the suggested archives* in the research context (from the External Search sites by place and period, or from a list of archives kept in the datasets); *the siblings* in the family context (always, or only if asked). Also ask where the datasets live (catalog download like the fonts, or inside a plugin).

Rules:

- **every entry has a source, a validity period, a region and a dataset version**; an entry without a source is not shipped;
- datasets are plain files (CSV/JSON) in a catalog downloadable like the fonts and the face-detector model; they are not in the `.flef` file;
- a test per dataset against published reference dates (as for the calendars);
- the AI is told to quote the entry id; an answer about history without an entry id is flagged as unsupported (this is what makes the "increase in perceived intelligence" safe).

---

# Left over from the built-in assistant (Phase 6, done)

`ai-assistant.jar` (window *Ask AI*, providers OpenAI, Anthropic, Gemini, DeepSeek, GitHub Models, Ollama, LM Studio; one tool registry shared with the MCP server through `McpToolbox`; see the help page *Ask AI*) is done. What is left, to ask the user when it makes sense:

- the answer arrives all at once: `supportsStreaming()` is declared false for every provider, and the window does not show the text as it is written;
- the counter shows requests and tokens, not a cost (it needs a price per model that changes too often to ship);
- the pane is a window, not a panel docked beside the record, and there is no item in the popup menu of an individual (the palette and the question know the record you look at);
- the models proposed for each provider are a starting point to be kept up to date; Anthropic and Gemini could use their native forms (the first already does; Gemini uses its OpenAI-compatible address);
- images (`supportsVision()`) wait for Phase 7;
- the search of a conversation hides the people who may be living even for a model on this computer (the context does not), because the search runs on the filtered copy of the file;
- the macOS Keychain takes the key as a command argument for an instant (the system has no way to give it by input); a native binding would avoid it.

---

# Phase 7 - Data Extraction Proposals

The AI receives transcriptions, archival notes, OCR text (the OCR feature exists), user notes, and, with a vision-capable provider, an image of the document.

It returns the **existing draft structures** (quick-entry persons, events, relationships, citations), linked to the extract record as their source, as proposals (the inbox exists: a new kind of proposal, "extraction draft", is to be added). No new JSON schema (review point 15). Requirements:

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

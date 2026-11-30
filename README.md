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

Build a genealogy platform that can be explored, queried, and extended by any modern AI system.

The long-term goal is that a user can open Claude, ChatGPT, Copilot, Gemini, or a future local model and interact with a FLEF project as naturally as talking to a human genealogist.

---

# Phase 1 - AI Foundation Layer

Introduce a provider-agnostic AI architecture.

Requirements:

- Define an `AiProvider` abstraction.
- Support multiple authentication methods:
  - None
  - API Key
  - OAuth2
  - Custom
- Credentials must never be stored inside `.flef` files.
- Credentials should be stored in the operating system secure credential store.

Initial providers:

- OpenAI
- Anthropic Claude
- Google Gemini
- Ollama

Capability flags:

```java
supportsChat()
supportsVision()
supportsStreaming()
supportsToolCalling()
supportsEmbeddings()
```

The UI must adapt dynamically to provider capabilities.

---

# Phase 2 - FLEF MCP Server

This is the most strategic feature.

Implement an MCP server directly inside FLEF.

The MCP layer exposes the genealogy database as tools.

Initial tools:

```text
find_person
find_family
find_event
find_source
find_media
find_task
create_task
```

The data returned by tools must be structured and deterministic.

An external AI should be able to discover and navigate the entire project without accessing internal implementation details.

---

# Phase 3 - Genealogy-Aware Context Generation

Create a context builder.

The AI should never receive raw database dumps.

Instead, build curated context packages.

Examples:

### Person Context

Contains:

- person data
- parents
- spouses
- children
- timeline
- notes
- sources
- media
- research tasks

### Family Context

Contains:

- family members
- chronology
- geographical movements
- source coverage
- missing evidence

### Research Context

Contains:

- unresolved questions
- conflicting facts
- missing events
- suggested archives

The objective is to provide high-quality context rather than large context.

---

# Phase 4 - AI Research Assistant

Introduce genealogy-native prompts.

Examples:

## Missing Records

"Suggest records that may exist for this person."

## Conflict Analysis

"Analyze conflicting dates and explain the most probable conclusion."

## Migration Analysis

"Identify likely migration patterns."

## Evidence Review

"Evaluate the quality of available evidence."

## Research Planning

"Generate a prioritized research plan."

These features should work with any AI provider.

---

# Phase 5 - AI-Powered Narrative Generation

Generate narratives using structured genealogy data.

Narratives:

- Biography
- Ancestor Story
- Family Story
- Descendant Story
- Research Summary
- Source Summary

Requirements:

- Sources must always be traceable.
- Distinguish facts from hypotheses.
- Distinguish evidence from narrative interpretation.

Generated text must contain references to source citations.

---

# Phase 6 - AI Data Extraction

The AI receives:

- transcriptions
- archival notes
- OCR text
- user notes

The AI returns structured objects.

Examples:

```json
{
  "persons": [],
  "events": [],
  "relationships": [],
  "citations": []
}
```

The user must review suggestions before acceptance.

No automatic database modifications.

---

# Phase 7 - Conversational Genealogy

This is the first major wow feature.

Allow questions such as:

- Who are the descendants of Giovanni Rossi?
- Which ancestors lived in Treviso before 1750?
- Which people lack source citations?
- Show all family branches connected to Venice.
- Which marriages occurred during the Napoleonic period?

The AI should transform natural language into internal searches and return structured results.

---

# Phase 8 - Historical Intelligence Layer

Create datasets of historical knowledge.

Examples:

- Historical jurisdictions
- Administrative changes
- Historical countries
- Calendar transitions
- Historical occupations
- Migration routes

The AI can use these datasets when reasoning.

Example:

"Treviso belonged to the Kingdom of Italy at this date."

or

"This parish was formerly part of another diocese."

This creates a substantial increase in perceived intelligence.

---

# Phase 9 - Research Copilot

Introduce an autonomous research companion.

Capabilities:

- Detect missing records.
- Detect suspicious dates.
- Detect duplicate people.
- Detect impossible timelines.
- Detect unsupported conclusions.
- Propose next research actions.

The copilot should continuously observe project consistency.

Think of it as a genealogy reviewer rather than a chatbot.

---

# Phase 10 - Fully AI-Native FLEF

Final target.

A user can interact with FLEF through:

- Traditional UI
- Built-in AI
- Claude Desktop
- ChatGPT
- Copilot
- Future MCP-compatible systems

The genealogy database becomes an intelligent knowledge system rather than a static family tree editor.

Success metric:

A user should be able to ask:

"Why do you believe Giovanni Rossi was born before 1810?"

and receive:

- the conclusion,
- the reasoning,
- the supporting sources,
- alternative hypotheses,
- confidence assessment.

At that point FLEF will feel fundamentally different from traditional genealogy software.

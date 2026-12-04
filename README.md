FamilyLegacy

Open work only, by priority. What is done lives in the code and in the help pages (`Core/src/main/resources/help/en`). The backlog of the
views, of the import/export and of the reports is in `Core/src/main/java/.../ui/components/projections/README.md`, the one of the Research
Assistant in `Core/src/main/java/.../ui/assistant/README.md`, the proposed roadmap in `.../projections/NEWFEATURES.md`.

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

- una nota di un birth, death, o marriage che contiene una data e un'ora, o un'ora (anche "1774-02-24T00:10 (06:00 italiche)", o "ore 20:00+00:49"), fanno riferimento all'ora di birth/death/marriage
- se un attributo ha un source, la confidence si può dedurre automaticamente?
- quando aggiungo un partner questo non si vede nell'albero, come mai? è possibile risolverlo?
- event | historical timeline è lento
- advanced search, se saved searches non ha salvataggi, la combo deve essere disabilitata

### MEDIUM

- **More views** (besides family tree, Sugiyama graph, ego network, chronomap). Check first what already exists (e.g. a pedigree).
  1. **Ancestor/descendant fan chart:** radial half-circle view. Colour each wedge by status (documented, hypothesis, missing, conflict),
     reusing the Documentation Coverage and Conflict Dashboard data. Most expected view; do it first.

### LOW

- **More views, lower priority:**
  - **Relationship path between two people:** highlight the chain in the graph with the degree of kinship; include pedigree collapse
    (repeated ancestors). The FAN "why connected" is already a partial version.
  - **Sources <-> persons/events bipartite view:** which sources support which persons; "load-bearing" and isolated sources. Builds on
    the Source Workspace.
  - **Statistics and distributions:** surnames, occupations, age at marriage, lifespan by century, with simple charts.
  - **Sankey of migrations or occupations across generations:** spectacular but rarely useful.

- **Report indexes:** restrict the index of places/dates to births, deaths and marriages; add indexes of occupations and causes of death
  (attribute lookups like the ones of the Surnames report). A new report option follows the recipe: `ReportConfig` component +
  `ReportOption` constant (with its default, on and off values) + widget in `ReportOptionsPanel` (`addOption`/`addCombo` tie it to the
  option, and show and read it) + `tooltip.report.<key>` + help page text; `ReportDefinitionsTest` and `ReportOptionsPanelTest` fail if one
  of them is missing; `ReportOptionStateTest` keeps hidden options from changing the output.

### Only on request

- **Translations.** For now only English is maintained. When asked, generate: the UI bundle
  `Domain/src/main/resources/i18n/ui/messages_<lang>.properties`; the missing keys of the report bundles
  `Domain/src/main/resources/i18n/report/report_messages_<lang>.properties` (it, de, es, fr, pt, en_GB, en_US, ru, ar, bn, fa, hi, id, ja,
  ko, sw, th, tr, ur, vi, zh_CN; a missing key falls back to English); the help pages (`help/<lang>`, only `en` exists).

- **Privacy refinements:** "do not state still alive / no longer living"; per-flag exclusion of private, confidential or living-person
  details. `LivingPrivacy.NAME_AND_ROLE` (with `PrivacyPolicy`) already covers the common "report as Living" case.

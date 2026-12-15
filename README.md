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

- controlla se ci sono memory leak
- Large classes (to split, on request): Core `MergeRecordReviewDialog` (1934 lines), `ResearchAssistantPalette` (1584, mixes
  refresh timer, findings list, ignored-findings import/export), `RecordSelectionDialog` 1472, `MarkdownToHtml` 1260,
  `FamilyLegacyFrame` 1248, `BaseRecordDialog` 1211, `EntityListPanel` 1200, `MultiLifespanStripPanel` 1188,
  `HistoricalDateAssistantDialog` 1146, `PlaceHierarchyPanel` 1096, `Pseudo3DGlobePanel` 1049, `ChronomapPanel` 1044; Domain
  `SectionLabelProvider` 1570 (data: move to a resource bundle), `DuplicateFinderService` 1356, `TagSuggester` 1200,
  `EntityMatcher` 1175, `IndividualDossierService` 1059, `FamilyChartBuilder` 1045, `FLEFRecordHelper` 980, `FLEFGrammarParser` 964,
  `FLEFParser` 951, `ReportContext` 860.
- Accepted (decisions, not to be done): `FamilyChartBuilder.link` cannot draw a parent on the same row as the child (a person who is
  their own cousin-ancestor in the data); `PlaceChecker` compares at most 200 places of the same name, `RelationshipChecker` does not
  pair the participants of an event with more than 30.

### MEDIUM

- Vietnamese calendar: the North reckoning (UTC+7 from 1 January 1968, Decision 121/CP) is used for the whole country; South
  Vietnam (UTC+8 from 1960 to 12 June 1975) is not modelled.

- **More views** (besides family tree, Sugiyama graph, ego network, chronomap). Check first what already exists (e.g. a pedigree).
  1. **Ancestor/descendant fan chart:** radial half-circle view. Colour each wedge by status (documented, hypothesis, missing, conflict),
     reusing the Documentation Coverage and Conflict Dashboard data. Most expected view; do it first.
  2. **Descendants, hourglass and bow-tie.** Only ancestors are drawn, by the **Ancestors** spinner. A **Descendants** count next to it, with
     both in one view (hourglass: ancestors above, descendants below), is the usual way to see a family grow (Gramps, RootsMagic, Heredis and
     FTM all have it). The **Tools > Charts** menu already has placeholders for *Hourglass Chart* and *Bowtie Chart*. The **bow-tie** puts the
     paternal ancestors on one side of the root and the maternal ones on the other (4 to 6 generations, coloured by side with the branch
     colours below): the fan chart in a rectangle, easy to read and print, and the natural first use of the save-as-image below. Decide the
     descendants-on-screen question once for all of them, and let the fan chart reuse the same generation numbering.

- **UI ideas from other programs.** Family Tree Builder, Gramps, RootsMagic, Family Tree Maker, Heredis and RootsFinder were compared on
  2026-12-09 against the current screens (help pages, code of the tree panels and the dossier). What they do that is already here or better
  (context menu add/connect, quick entry, collapsible dossier, four views, history, bookmarks, advanced and saved searches, people list with
  filters, evidence/conflict/coverage tooling, tasks and GPS workflow, timelines, kinship, duplicates and merge, reports) is not listed.
  By theme, by value:
  1. **Colour: tags and branches.** Tags are free text with no colour. A colour per tag (a small palette, kept in `.flef.meta`) shown as a dot
     on the tree box, on the dossier rows and in the lists (the people list already filters by tag). On top of it, **branch colours** in the
     tree (by paternal/maternal line or by a chosen tag), with a small legend; the pedigree-collapse discs already take the same visual
     language. Do tags first: the branches and the bow-tie chart use them.
  2. **Places and media lists.** *Manage Places* has the hierarchy and a *Linked to* panel: add the count of events and people per place as
     a sortable column, and the filter *no coordinates*. A **Standardise places** tool (RootsMagic checks against a gazetteer) could propose
     the container chain and coordinates from an offline gazetteer (a bundled or downloaded GeoNames extract, as with the fonts) for places
     without them; it is worth it only for large imports, so keep it optional and never silent, in line with the checker that proposes
     merges. For the media, add a *Gallery* mode to *Manage Media* (lazy thumbnails, same filters: not linked to anybody, no face tagged, no
     source, by type) with the cleanup actions *Link to...* and *Tag faces...* on a selection; useful after the import of a folder of scans.

### LOW

- **More views, lower priority:**
  - **Statistics and distributions:** surnames, occupations, age at marriage, lifespan by century, with simple charts.

- **Report indexes:** restrict the index of places/dates to births, deaths and marriages; add indexes of occupations and causes of death
  (attribute lookups like the ones of the Surnames report). A new report option follows the recipe: `ReportConfig` component +
  `ReportOption` constant (with its default, on and off values) + widget in `ReportOptionsPanel` (`addOption`/`addCombo` tie it to the
  option, and show and read it) + `tooltip.report.<key>` + help page text; `ReportDefinitionsTest` and `ReportOptionsPanelTest` fail if one
  of them is missing; `ReportOptionStateTest` keeps hidden options from changing the output.

- **Hints as an inbox.** The External Search module (URL templates done, APIs pending) should present its results the way the Research
  Assistant presents its findings: one row each, *Open*, *Create draft* (a source citation with the URL and a note of the search) and
  *Dismiss* (kept in `.flef.meta` as the ignored findings are). Wait for the APIs; do not build a second inbox.

### Only on request

- **Translations.** For now only English is maintained. When asked, generate: the UI bundle
  `Domain/src/main/resources/i18n/ui/messages_<lang>.properties`; the missing keys of the report bundles
  `Domain/src/main/resources/i18n/report/report_messages_<lang>.properties` (it, de, es, fr, pt, en_GB, en_US, ru, ar, bn, fa, hi, id, ja,
  ko, sw, th, tr, ur, vi, zh_CN; a missing key falls back to English); the help pages (`help/<lang>`, only `en` exists).

- **Privacy refinements:** "do not state still alive / no longer living"; per-flag exclusion of private, confidential or living-person
  details. `LivingPrivacy.NAME_AND_ROLE` (with `PrivacyPolicy`) already covers the common "report as Living" case.

- `ImporterGramps`: the importer holds the whole DOM (over 1 GB at 50k people); longer term, StAX per section (a rewrite of
  `GrampsXMLToFLEFConverter`). The DOCTYPE stays allowed on purpose: Gramps files carry it, and the DTD and external entities are off.

- `ExporterGramps/GrampsExport.java`: verify with a real Gramps the place of `objref` (events: after `citationref`) and the
  whole-percentage `region`, both set from memory of the DTD. `<confidence>` is left out when the citation has no `evidence`, on purpose.

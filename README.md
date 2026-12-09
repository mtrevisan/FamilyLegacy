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

- i colori usati nell'applicazione, nei report, e nei salvataggi e dovunque venga generato un file sono adatti per la color deficiency? se no, bisogna creare dei temi in cui si scelgono i vari colori
- l'applicazione deve poter funzionare e rispettare le regole anche con le lingue che scrivono da destra a sinistra, controlla menu e tutto quanto che funzioni bene

### MEDIUM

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
  1. **Start page and small tools.** An empty window or a freshly opened file shows nothing but the tree. Show recent files (they exist in
     `RecentFilesManager`), counters of the file, the birthdays and anniversaries of the month, and shortcuts (*Add a person*, *Import*,
     *Validate*, *Reports*) for a beginner, with a switch in the preferences. Low cost, high first impression. From the Gramps gramplets, in
     the same spirit: *Records* (longest life, oldest and youngest parent at a birth, most children, youngest and oldest at marriage, each
     with a click that opens the person) and *Age on date* (the age of everybody on a given day, or at a historical event). A dashboard of
     movable gramplets is not worth it: the sidebar, the tasks panel and the assistant already play that role.
  2. **Colour: tags and branches.** Tags are free text with no colour. A colour per tag (a small palette, kept in `.flef.meta`) shown as a dot
     on the tree box, on the dossier rows and in the lists (the people list already filters by tag). On top of it, **branch colours** in the
     tree (by paternal/maternal line or by a chosen tag), with a small legend; the pedigree-collapse discs already take the same visual
     language. Do tags first: the branches and the bow-tie chart use them.
  3. **Add a file to the open one.** **File > Import** makes a *new* FLEF file (`import.md`), so the tree of a cousin, or a second GEDCOM of
     the same family, cannot be brought into the file you work on: the only way is to import it by itself and then merge by hand. Add
     **File > Import into this file...** (and the same for a FLEF file): read the other file into a temporary one, run the duplicate search
     *between the two*, open the three-column *Review and Merge* window for each probable match, and add what is new in one undoable step; the
     people that match nobody are added with a tag *Imported on <date>*, so they can be found and checked. The largest feature of this item:
     check the memory and the note of the importer plugins and of `FileExporter` first, because the ids of the second file must not collide
     with the ones of the open one.
     Do not stop at the matches: report **whether the two files join**. After the duplicate search, say "the new file attaches to the open
     tree through N people" and list the branches of the new file that stay separate (the *forest* of unconnected trees), so a cousin's
     file that shares nobody is not a surprise. For the open file alone, a view *Unconnected trees* would list the connected components
     (people, root, size), to find the islands left by an incomplete import; a link between two of them is almost always a duplicate pair
     that the assistant already proposes, so each island can offer *Look for duplicates in the other trees*.
  4. **Places and media lists.** *Manage Places* has the hierarchy and a *Linked to* panel: add the count of events and people per place as
     a sortable column, and the filter *no coordinates*. A **Standardise places** tool (RootsMagic checks against a gazetteer) could propose
     the container chain and coordinates from an offline gazetteer (a bundled or downloaded GeoNames extract, as with the fonts) for places
     without them; it is worth it only for large imports, so keep it optional and never silent, in line with the checker that proposes
     merges. For the media, add a *Gallery* mode to *Manage Media* (lazy thumbnails, same filters: not linked to anybody, no face tagged, no
     source, by type) with the cleanup actions *Link to...* and *Tag faces...* on a selection; useful after the import of a folder of scans.
  5. **Optional, lower value.**
      - **A draft of the story from the facts** (FTM's *Smart Stories*): a **Draft story** command on the individual writes a note of kind
        *story* from the sentences the reports already compose, every sentence linked to the event it comes from (`flef:` link), marked as a
        draft and saved only on OK. Off at the *Basic* level and never run by itself: the narrative stays the user's.
      - **Hints as an inbox.** The External Search module (URL templates done, APIs pending) should present its results the way the Research
        Assistant presents its findings: one row each, *Open*, *Create draft* (a source citation with the URL and a note of the search) and
        *Dismiss* (kept in `.flef.meta` as the ignored findings are). Wait for the APIs; do not build a second inbox.
      - **Oral history with the transcript.** Audio and video media parts exist. A click on a sentence of an extract or a story that has a
        time (`[00:12:30]`) could open the file at that time where the platform player allows it (through `Desktop`, no embedded codec). Low
        priority.

### LOW

- **More views, lower priority:**
  - **Statistics and distributions:** surnames, occupations, age at marriage, lifespan by century, with simple charts.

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

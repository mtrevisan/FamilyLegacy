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

- una nota di un birth, death, o marriage che contiene una data e un'ora, o un'ora (anche "1774-02-24T00:10 (06:00 italiche)", o "ore 20:00+00:49"), fanno riferimento al'ora di birth/death/marriage
- se un attributo ha un source, la confidence si può dedurre automaticamente? (high)

### MEDIUM

### LOW

- **Saved groups in the statistics** (only if the need shows up): `StatisticsCalculator(model)` works on the whole model; give it an optional set of individual ids that filters the individuals and, with them, events, participations and relationships, and check that the totals stay coherent for a family that is only partly in the group. Picker in `StatisticsDialog`. The saved groups are used in the search dialog and in the exports; reports, views and the Research Assistant were left out on purpose: the gain does not pay for the work.

- **Translations (on request only).** For now only English is maintained. When asked, generate: the UI bundle
  `Domain/src/main/resources/i18n/ui/messages_<lang>.properties`; the missing keys of the report bundles
  `Domain/src/main/resources/i18n/report/report_messages_<lang>.properties` (it, de, es, fr, pt, en_GB, en_US, ru, ar, bn, fa, hi, id, ja,
  ko, sw, th, tr, ur, vi, zh_CN; a missing key falls back to English); the help pages (`help/<lang>`, only `en` exists).

- **Privacy refinements** (only if users ask): "do not state still alive / no longer living"; per-flag exclusion of private, confidential or
  living-person details. `LivingPrivacy.NAME_AND_ROLE` (with `PrivacyPolicy`) already covers the common "report as Living" case.

- **Report indexes:** restrict the index of places/dates to births, deaths and marriages; add indexes of occupations and causes of death
  (attribute lookups like the ones of the Surnames report).

- **Live preview in the note editor** (idea, not decided; like Obsidian): the text shows already rendered (headings, bold, italic, code, links, quotes, lists, then
  tables and images) and the Markdown marks show again only on the line (or block) where the cursor is. In Swing it needs a `JTextPane` with an own
  `EditorKit` and `ViewFactory` (tables and images are block views that stand in for the source lines while the cursor is outside); the text does not
  change, so undo, selection and the formatting commands of `MarkdownFormatter` stay the same. HTML: only the inline tags (`<b>`, `<i>`, `<a>`, `<h1>`...),
  not lists and tables. The MIME type of the note would choose the tokenizer (`text/markdown`, `text/html`; plain for the others). The Preview tab stays.

- **Markdown: what is left.** The note editor, its Preview tab and the reports share one Markdown: headings (also underlined), paragraphs, bold and italic (asterisks or underscores), strikethrough,
  highlight, super and subscript, code (inline, fenced, indented), quotes, bulleted, numbered, nested and task lists (with paragraphs in an item), tables with alignment, rules, links (to an address, to a
  record, to a source, by reference), images (a media record or a file), footnotes (at the foot of the page in PDF and Word, listed at the end in the other formats), emoji codes, the HTML tags `<b>`, `<i>`, `<sup>`..., comments,
  a break of the line. What is left:
  - *In the editor*: the Markdown is not coloured while it is typed (a syntax highlighter such as RSyntaxTextArea was the candidate; see also the live preview above); only the text of the notes and of their translations has the toolbar,
    the shortcuts and the Preview tab: the narrative of a conclusion, the description of an event and the text of an extract are still plain text areas (wrap them in `MarkdownEditorPanel`); a toolbar command that changes the selected
    text is two steps of undo (the text is removed and inserted).
  - *In the reports*: the task box is a glyph in Word and PDF (the text `[ ]` in plain text); the PDF fonts do not all have every emoji.
  - *Bibliography and citations*: the sources are listed with the citation of the text as a number or as author and year. Still to do: other styles (the full forms of Chicago, a short title, `ibid.`),
    that need the data of the author as a structure (the author is a text: in the author and year citation it is written as the file has it, not cut to the surname).
  - *Not a gap*: the sources cited by the notes of a record that the report does not show are not in its bibliography (the bibliography is of what the report cites).

- **Hand-editable charts** (idea from MyHeritage Family Tree Builder): in the chart view, drag the boxes and edit the card texts before
  exporting to PDF/JPEG/print. Build on the report themes, and keep the manual layout saved with the chart, not in the tree data.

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

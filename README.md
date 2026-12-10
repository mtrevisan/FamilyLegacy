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

- **Code review findings (2026-12-10).** Per-module review by reading the code; none applied yet. Reviews were partial (the largest files
  were not all opened). All modules reviewed. Core items are removed as they are fixed.
  - **Core, `ui/components/projections`**
    - Ideas: shared dev loader for the `/tests/TGMZ.flef` demo in `AgoraPanel`/`ChronomapPanel`/`ChronomapWorkspace`; shared
      "listen for tile loaded, then repaint" helper (`Pseudo3DGlobePanel` ~335, `MapWarperTileOverlayPainter` ~354); one map instead of
      `LOCAL_TILES` + `LOCAL_TILES_CHECKED_AT`; a `long`/record cell key in `requestArea` instead of string concatenation.
  - **Core, `ui/components` (without projections)** (all low)
    6. `searches/service/RecordSelectionDialog:1009,1023`: `computeIfAbsent` on `displayTextCache` runs in the background while the EDT
       clears entries; safe (`ConcurrentHashMap`) but may show stale text after a model edit.
    - Ideas: a `CancellableTask` holder in `helpers` (the `if(worker != null) worker.cancel(true)` pattern is in five classes); move the
      dev-only `main()` of `DateStructurePanel:555` and `RecordSelectionDialog:1482` to the test tree.
  - **Core, rest of `ui` (dialogs, assistant, helpers, shell, handlers, bindings, preferences)** (low to medium)
    1. `BaseRecordDialog:774` tests `GUIHelper.EMPTY_TEXT.equals(name)` (the "--" placeholder is now one constant), so a record really named
       "--" still counts as empty: `nameOf` only sees the display string; telling them apart needs a structural empty check per handler.
    - Ideas: split `ResearchAssistantPalette` (1568 lines), `FamilyLegacyFrame` (1214), `BaseRecordDialog` (1191).
  - **Core, `ui/tools`** (paths relative to `ui/tools`; no hard crash, mostly convention breaks)
    1. *(medium)* `sources/CitationAnalysisDialog:384-394,410-420`: `doInBackground` reads the live model (`handler.getDisplayText`,
       `AttachedTextExtractor`) off the EDT while edits may run. Same in `ConflictDashboardDialog:209`, `DuplicateFinderDialog:341,520`,
       `StatisticsTool:70`. Needs a snapshot of the model (no cheap read-only copy exists outside the history's `prepareSave` view): a
       redesign of the four tools.
    - Ideas: a shared ProgressDialog + SwingWorker helper (eleven tools repeat it; the private `background()` of `ImportIntoOpenFileTool`
      is a model) would remove the divergence behind the cancellation bugs; log the `catch(Exception ignored)` in `done()` at debug
      (`CitationAnalysisDialog:393`, `MergeRecordReviewDialog:1445`); cache the candidate count in `DuplicateFinderDialog.canReuse`; extract
      `Section`/`FieldRow` from `MergeRecordReviewDialog` (1884 lines) and split `AutocompleteController`; comment or assert that
      `FanGraph.nodes().getFirst()` is the subject in `computePositions`.
  - **Domain, `reports`** (paths relative to `reports/`; no infinite recursion found, all walks use seen sets)
    5. `KinshipResolver:117-170` (`parentsBySex`) vs `PersonMarks:146-163` (`fatherAndMother`): different handling of unknown-sex and same-sex
       parents (`parentsBySex` never guesses an unknown-sex parent, `fatherAndMother` fills the free slot; they work on different indexes,
       `PedigreeIndex.ParentEdge` vs `RelationIndex.parentsOf`; `KinshipParentsTest` encodes the current behaviour) and only `parentsBySex`
       ranks biological before adoptive. One shared routine would change report output: a decision, not a fix.
    8. `PedigreeTreeSection:176-183`: `appendCollateral` runs a full BFS (`findPath`) plus `ctx.kinship().shortTerm` per collateral. One BFS
       from the root with a predecessor map could pick a different shortest path on ties and change the printed chains: check first.
    - New behaviour without a test: DFS numbering of d'Aboville/Henry, 1.1/1.3 after a skipped child, `(37)` Henry digit.
    - Ideas: one traversal helper for the "first-found" numbering (Ahnentafel, d'Aboville, `levels()`); one id-set helper instead of the
      many `List.contains`; one `ReportSection` text visitor (`textsOf`/`mapTexts` duplicated in `CitedBibliography`/`CitationRenderer`);
      in `PersonMarks.ahnentafel` replace the three parallel deques by one queue of a record.
  - **Domain, rest (without `io` and `reports`)** (partial read; no regex string ops, no `import static`, no infinite recursion found)
    3. `consanguinity/ConsanguinityLoops:158-164`: `walk` stops at `MAX_LOOPS*4` in DFS order before sorting, so the shortest/heaviest lines
       may still be missing (the class doc says "shortest first"; `truncated` is now reported correctly). Enumerate by increasing length.
    6. `privacy/PrivacyService:121-131`: cache key is (model identity, `recordCount`); an edit that keeps the count (privacy block, dates,
       undo/redo) returns a stale resolver unless the caller invalidates (only `BaseRecordDialog` 1031/1076, `FamilyLegacyFrame` 368/377,
       `GenealogyRepository` 538 do; importers, quick entry and inline dossier edits do not). Needs a modification counter in `FLEFModel`
       (hashing the content in `privacy/` would cost O(n) per `resolver()` call).
    11. `quickentry/AgeToBirth`: the first-year rule (an `eventDate` whose first 4-digit number is not the event year gives a wrong "abt N
        +/-1") is not documented; no help page covers the quick-entry box.
    - Not tested: a reference cycle in `PrivacyResolverTest` (the cache now skips results that depend on an in-progress record).
    - Ideas: an SCC check before `ConsanguinityCalculator.depth`/`kinship` (values computed inside a data cycle are cached;
      `ConsistencyService.circles` exists); one ancestor-BFS helper on `AncestryGraph` (three near copies: `KinshipCalculator`,
      `ConsanguinityCalculator`, `ConsanguinityLoops`); split `DuplicateFinderService` (~1500 lines: blocking, scoring, connectivity); a record key instead of
      `String.join("+", ...)` in `FamilyChartBuilder.key()`.
  - **ImporterGedcom, ImporterGramps, ExporterGedcom, ExporterGramps** (paths relative to `<module>/src/main/java/io/github/mtrevisan/familylegacy/`;
    `IndividualConverter`, `FamilyConverter`, `GEDCOMDateConverter`, `GrampsDates` and most of `GrampsXMLToFLEFConverter` not read).
    XXE is safe (`GrampsXML.parse`), zip-slip is checked (`GrampsPackageReader.extractMedia`).
    1. `exporter/gedcom/GedcomWriter:99-107` (5.5.1): CONC split on the already `@@`-escaped text at a fixed 230 chars; a cut between the two
       `@` of a pair comes back as `@@` instead of `@` (importer unescapes per line, `GEDCOMParser:104`), and a cut can land inside a UTF-16
       surrogate pair. Split the unescaped row, then escape each chunk; never cut after `@` or a high surrogate.
    2. `GedcomWriter:69` (v7): only the first character of the whole value is escaped; a CONT row starting with `@` is written raw
       (pointer-looking in 7.0; the importer, `GEDCOMParser:103`, eats one `@` of a row starting with `@@`). Apply `startsWith("@")` per row.
    3. `exporter/gedcom/GedcomExport:452-459`: an association whose target is a family is written as `ASSO @F<n>@`, but ASSO must point to an
       INDI (5.5.1 and 7.0). Write a NOTE, count it in `lost`, or point to an individual.
    4. `GedcomExport:1225-1228`: `written.add(xref + "|" + locator)` silently drops a second citation of the same source and page (extracts,
       evidence, quality lost, not counted in `lost`). Merge, or `lost.merge("citations", 1, ...)` with a warning.
    5. `importer/gedcom/GEDCOMHelper:98-103,54`: a file declaring `CHAR ASCII` but holding Latin-1/cp1252 bytes is read as US-ASCII (every high
       byte becomes U+FFFD, no notice); the override only applies when the detected charset starts with `UTF`. Use the detected charset or
       fall back to Cp1252.
    6. `GEDCOMHelper:131-134`: a declared `UTF-8` file with invalid bytes is decoded with silent replacement. `CharsetDecoder` with REPORT,
       or count U+FFFD and add an `ImportReport` warning.
    7. `importer/gramps/GrampsPackageReader:88`: `readAllBytes()` + gunzip + `copyOfRange` hold the whole `.gpkg` (media included) in memory
       several times. Stream the tar entry by entry, buffer only `data.gramps`, write media straight to disk.
    8. `GrampsPackageReader:199-200`: a media file already on disk with the same size is not rewritten; a stale file with different content
       is kept and linked. Compare a checksum or extract into a fresh directory.
    9. `GedcomExport:1122-1123,1137,1143`: importer-made notes (format, media type, published by) are found by their localized title
       `I18N.t("import.gedcom.title.*")`; if the UI language at export differs from the one at import the match fails (FORM falls back to the
       extension, notes exported as ordinary notes). Use a language-independent marker or the titles of all locales.
    10. `GedcomExport:1119`: `FILE` written raw (`C:\x`); v7 requires a URI reference, so use `file:///`.
    11. `importer/gedcom/GEDCOM7Normalizer:170`: a `@VOID@` pointer on any other tag is dropped (`default -> null`) with no `ImportReport`
        entry; report it when the node has children (NOTE, SOUR), per the "notes instead of loss" rule.
    12. *(convention)* literals `"CONC"`, `"CONT"`, `"GEDC"` in `GEDCOMParser:54-57,107,116,140`, many tag literals in
        `GEDCOMHelper:196,200,351`, `GedcomWriter:42-43` (own `TAG_CONT`/`TAG_CONC`), `GedcomExport`. `GEDCOMMapper.TAG_CONTINUATION`/
        `TAG_CONCATENATION` exist; `GedcomExport` needs a shared constants holder.
    13. English text put into user data, not localized: `GEDCOM7Normalizer:158,166` ("Call number in an unrecorded repository: ",
        "Associate: "), `GedcomExport:331` ("unknown"/"Unknown" submitter). Use `I18N.t(...)`.
    14. `importer/gramps/GrampsXMLToFLEFConverter:324` is `static synchronized` on the class while `GEDCOMToFLEFConverter` uses
        `CONVERSION_LOCK`; both mutate the shared `IDGenerator`/`Deduplicator` statics, so concurrent imports race. One shared lock or
        per-conversion state.
    15. `exporter/gramps/GrampsExport:389-392`: `esc` does not strip lone surrogates (they become `?`) and `attr` does not escape `\n`, `\t`,
        `\r` (attribute-value normalization turns them into spaces); use `&#10;`, `&#9;`, `&#13;`.
    - *Stale dependencies:* `ExporterGedcom/src/main/java/module-info.java:30` and `ExporterGramps/src/main/java/module-info.java:29` have
      `requires org.slf4j` but do not use it. The poms are clean.
    - Ideas: `GrampsExport` writes through ~10 `StringBuilder`s, a `String` and a byte array (three copies); write straight to the
      `GZIPOutputStream` through a `Writer`. `GedcomExport.writeNotes`: `trimToNull` strips leading indentation of Markdown notes, trim only
      the end. `GEDCOMParser` could report dropped malformed lines (`continue` at 66 and 74) as an `ImportReport` count.
      `GEDCOMHelper.buildBufferedReaderSkippingJunk` uses `mark(8192)` per char; more than 8192 junk chars before `0 HEAD` makes `reset()`
      throw. `GEDCOMHelper.extractFullText` and `GEDCOMBlobDecoder.decode(node)` loop over CONC/CONT children that the parser never leaves
      (dead code).
  - **Domain, `io`** (paths relative to `io/`; grammar parser, `EntityMatcher`, `TagSuggester`, most mergers not deep-read; conventions fine)
    3. `merger/RecordIdReplacer`: `replaceAll(model, Map)` (one pass) exists now, but the callers (the merge code) still call the single
       `replace()` per duplicate: switch them to the batch call.
    4. `FLEFModel.removeAllRecords(Set<String>)` (one pass) exists now, but nothing calls it yet: switch the callers that remove many records
       (merge cleanup, bulk delete) to it.
    9. `model/FLEFModel.derived`: a tiny race window remains (a value computed before `invalidateDerived()` can still be cached between the
       version check and the `put`); only a lock would close it.
    12. `FLEFWriter`/`FLEFParser`: text blocks now escape trailing whitespace as `\s`, `\t`, `\f` or backslash-u + 4 hex digits, a small grammar
        extension (a hand-written backslash-u + 4 hex digits in a text block is now decoded): document it in the format description.
    14. `EnumValuesMigration.dropUnresearched` still runs at every load; run it only when the protocol version of the header is older.
    15. `FLEFParser.readContent` holds the byte[] and the String at once for plain files (streaming decode needed).
    - Ideas: bulk `removeRecords`/`retainRecords` in `FLEFModel` plus one-pass id replacement in the merger; amortised growth or a builder
      for `FLEFRecord.addChild` (O(n^2) copies); `Modifications` pins up to 8192 records in a static ring (document or weak refs); expose
      a structured count/limit instead of an unbounded `List<String>` of parse warnings; one model-aware id allocator instead of the
      three variants (`generateNewId`, `IdAllocator`, `IdSequence`).
  - **Assistant, Updater, FaceDetector, ReportApi/Pdf/Docx/Epub/Site** (no zip-slip, path traversal or stream leak found; poms clean)
    - *ReportPdf*
      1. `PdfReportRenderer:290-309` (`allText`): no `NumberedList`/`Quote` case, so `PdfFonts` never sees CJK/Arabic/Thai text inside them and
         builds no fallback font chain (missing glyphs); `needsMonospaced` (326) misses backticks there. Add the two cases.
      2. `PdfReportRenderer:240`: opens `Files.newOutputStream(target)` on the final path at every pass; a layout failure truncates the
         user's previous good PDF. Write to a temp file and `ATOMIC_MOVE` (the Epub, Docx and Site renderers already avoid this).
      3. `PdfReportRenderer:236-249`: up to `MAX_PASSES+1` full layouts are written to disk and images are decoded again each pass
         (`load()`:1000). Run convergence passes into `OutputStream.nullOutputStream()`, write only the last, cache `Image` per path.
      4. `PdfReportRenderer:850`: `q.text().split("\n\n")` (regex); `StringUtils.splitByWholeSeparator`.
      5. `PdfFonts:311-314`: `BASES.computeIfAbsent` caches `Optional.empty()` for a family that failed to load, for the JVM lifetime, but the
         Fonts pack can be downloaded while the app runs. Cache only successes or clear `BASES` in `registerBundledFonts`.
      6. `PdfFonts:83`: stray Javadoc ("System property that sets the directory...") on `BASES`, left from the move to `FontsDirectory`.
      7. `PdfFonts:179-185` + `IndicShaper:143-200`: Devanagari/Bengali code points are removed from `required`, so with
         `NotoSansDevanagari-*.ttf` missing `chunk()` returns null and text is drawn with a font without the glyphs. Keep them in `required`
         when `IndicShaper.font(script, bold) == null`.
    - *ReportDocx* (`DocxReportRenderer`): `:793` regex `split("\n\n")`; `:973-977` `readAllBytes` + `ImageIO.read` per image with no dedupe (the same
      image is embedded twice), whole document built in a `ByteArrayOutputStream` (cache `PictureData` per path; write to a temp file).
      A POI footnote concern at `:337-341` (`footnote.createParagraph()`/`getRuns().getFirst()`) was not verified.
    - *ReportApi*: `ReportXhtml:119` regex `split("\n\n")`.
    - *ReportSite*: `SiteReportRenderer:228-245` (`publish`) deletes the previous files first, then moves the new ones; a failure leaves neither
      (the comment at :126 holds only up to `publish`). Move the new files first, then delete old manifest entries not in `generated`.
      `:404` the SVG check only looks for `<script` (`onload=`, `javascript:`, `<foreignObject>` pass); `EpubReportRenderer.Images.register:235`
      copies SVGs with no check. One shared sanitizer in `ReportApi`, or reject SVG.
    - *ReportEpub* (`EpubReportRenderer`): `:339` `dc:identifier` is a name-based UUID of title, subtitle and language, so two different books with
      the same title share it (add a content hash); `:200-262` every image held in memory until the zip is written (stream with
      `Files.copy(path, zip)`, `DigestInputStream`); `:160` `getParent()` null guard (harmless).
    - *Updater*
      1. `ComponentManager:284-285` (`unpack`): "all written or none" does not hold; the final `Files.move` loop is not atomic (locked jar on
         Windows, duplicate entry name -> the same staged path added twice, second move `NoSuchFileException`) and `remember()` is not
         reached. Reject duplicate names; on failure undo the files already placed.
      2. `InstallerDownloader:119` + `ComponentCatalog:200` + `ComponentManager:143`: a component with `url` and no `size` has `size = -1`, so the
         download has no upper bound. Hard cap (e.g. 512 MB) when `total < 0`.
      3. `StallGuardInputStream:44,89-98`: each `read()` schedules a 30 s task then `cancel(false)`; cancelled tasks stay queued 30 s (tens of
         thousands at 64 KB reads). `ScheduledThreadPoolExecutor` with `setRemoveOnCancelPolicy(true)`, or one watchdog per stream.
      4. `GitHubReleases:259-278,154-156`: the SHA-256 comes from the same release (`digest` or `.sha256` asset): protects against
         corruption, not a compromised release/account. Optional: check the Authenticode signature before `InstallerLauncher.launch`.
    - *FaceDetector*: `FaceDetector:48-50` three `import static`; qualify (`opencv_core.CV_8UC3`, `opencv_dnn.DNN_BACKEND_OPENCV`,
      `opencv_dnn.DNN_TARGET_CPU`).
    - *Assistant*: `FindingsExport:159-165` (`field`): CSV formula injection; a value starting with `=`, `+`, `-` or `@` (imported person names in
      titles/explanations) is executed by Excel. Prefix with `'` or a tab before quoting. The module is Swing-free.
    - *Poms*: `ReportDocx`, `ReportEpub`, `ReportSite` have no `src/test` and no surefire `--add-reads` argLine (the `ReportPdf` setup is needed
      if tests are added).
    - Ideas: one `ReportApi` helper for image registration in XHTML/EPUB/site (dedupe, extension whitelist, SVG sanitizing, streaming);
      `IndicShaper.chunk` makes a `PdfTemplate` and `Image` per word (cache by script, bold, size, text); `FaceDetector.detect` loads the ONNX
      model on every call (cache the detector per input size); store installed file names with the SHA-256 in the `Updater` registry
      (uninstall of zip components, precise update detection); `ComponentManager.stateOf` never reports OUTDATED without a registry entry
      (adopt such files by recording their hash).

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

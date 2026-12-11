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

- **Review of Ephemeris and Calendars (2026-12-11).** Done (tests: Ephemeris 95, Calendars 526). Still open:
  1. **Swedish Easters (Calendars).** The list after 1753 (1802, 1805, 1818) agrees with van Gent; the entries for 1700-1739 (Swedish
     calendar, one day ahead of the Julian) are not in `Computus.ASTRONOMICAL_EASTERS_SWEDEN`: check them on van Gent's page before adding.
- **Review of the Calendars parsers, group A (gregorian, dateparsing, text, yearstart, liturgical, regnal, spi; 2026-12-11).** Found by a
  review agent that ran scratch checks against the compiled classes (only 3 was argued from the code, it needs the Ephemeris plugin); not
  fixed yet. Gregorian, Julian and Reformed Julian arithmetic, the 70 reforms, the year-start styles, the liturgical offsets and the regnal
  years were checked and are correct. By value:
  1. **Negative years read as positive** (`DateTextCleaner.normalize` turns `-` into a space; Bahai, Berber, Vietnamese, Indian and Nepali
     call `TextNormalizer.rejectNegativeNumbers`, the Gregorian-style ones do not): `gregorian "5 March -44"` and `julian "-0044-03-05"` give
     AD 44. Call `rejectNegativeNumbers` at the start of `DateTextCleaner.clean` (or accept BC/astronomical years on purpose).
  2. **French dotted abbreviations rejected** (`MonthNames.resolvePolyglotMonth`/`parseMonthWithLocale`): the CLDR keys keep the dot
     (`janv.`, `févr.`, `juil.`, `déc.`) while the input is stripped of it, so `"5 janv. 1700"` throws (with `(fr)` too). Register the
     dot-less form in `MonthNames.putMonth`.
  3. **`SeasonalDates.onOrAfter`** compares `startJdn` with the approximate 21st of the season month but returns the exact solver date (20th
     to 23rd): start 21 Mar 2021 returns 20 Mar 2021 (before the start), start 22 Sep 2021 skips to 2022. Armenian and Egyptian use it. Compute
     the exact event of `year`, and take `year + 1` only if it is before `startJdn`.
  4. **`Ordinals.parseRoman("xc")` returns 10** (the regex allows `xc`, the switch has no `'c'`): `Indiction` reads `"ind. xc"` as 10. Add
     `case 'c' -> 100`. Also `Ordinals.parse("nonae"/"nonas")` returns 9 (the stem `non`): check that `RomanDateTool` handles the Nones first.
  5. **`CalendarReform.toJdn` does not validate the month** (`ROME.toJdn(1500, 13, 5)` equals `toJdn(1501, 1, 5)`; `JurisdictionDates.toJdn`
     is public): throw `IllegalArgumentException` for `month < 1 || month > 12`. The skipped-day message for year-end cuts (Friesland,
     Groningen, Protestant Switzerland) reads "from 32/12/1700": roll the month.
  6. **ReDoS (quadratic) in `DateLanguages.LANGUAGE_MARKER`** (`\s*\(([^()]+)\)\s*$` with `find()`): `"x"` + 20000 spaces + `")"` takes 2.5 s,
     40000 spaces 12 s. Find the last `(` with `lastIndexOf` instead of a leading `\s*` under `find()`.
  7. **`EasterStyleCalendarStrategy` throws `NullPointerException` on `null`** (`parseToJdn`, `getMetadata`, `getInterpretations`): the other
     strategies throw `IllegalArgumentException` or return an empty list.
  8. **Smaller:** `"2000-01"` parses but `"2000/01"` throws (`DUAL_DATE_PATTERN` takes it as a dual year); `MonthNames.FALLBACK_MONTHS` grows
     without bound with every unknown word (junk in a big import): bound it with `BoundedCache`; `MonthNames` tables are mutable `HashMap`s
     with package-visible `putMonth/putSeason/putMeaning` after class initialisation: wrap them in unmodifiable views;
     `LiturgicalCalendarStrategy.getMetadata` always says "complete" without parsing; `TextNormalizer.normalize` strips all `\p{M}` (vowel
     signs of Devanagari/Bengali/Malayalam: the era markers `वि`, `सं` collapse to single letters), consistent but lossy; `CalendarType.fromCode`
     falls back to Gregorian with only a log line (risky for importers); first parse costs ~0.8 s (`MonthNames` table build), 1 s with a
     language marker (`DateLanguages.LanguageNames`).
- **Review of the Calendars strategies, group B (islamic, hebrew, persian, bahai, indian, nepali, mayan, egyptian, coptic, ethiopian,
  armenian, byzantine, seleucid, rumi, berber, parsi; 2026-12-11).** Found by a review agent with scratch programs (with the Ephemeris
  plugin for the astronomical cases); not fixed yet. No wrong epoch or off-by-one: the epochs, the Hebrew year types and lengths, the Persian
  year lengths, the Umm al-Qura table (1300-1600 AH, continuous at both ends), the Bahai Naw-Ruz (all 172-221 BE against the official table)
  and the Hindu solar/Vikram Samvat anchors of 2024-2025 are correct. By value:
  1. **Islamic astronomical fallback disagrees with Umm al-Qura** (`IslamicCalendarAstronomicalEngine.computeMonthStartJdn`, used outside
     1300-1600 AH): on 1300-1500 AH 432 of 2412 month starts differ; on 1423-1500 AH, where the same two-phase rule should reproduce the
     table, 212 of 936 (23%) are off by one day, mostly -1 (1427/6 -1, 1446/6 +1, 1451/4, 1451/7, 1451/11, 1452/1 -1). Before 1300 and after
     1600 AH the date is uncertain by about a day (`isApproximate` exists). Not known which side is wrong: look at the phase criteria
     (they look too lenient) against the published Umm al-Qura rule, and test the 1423-1500 range as a regression.
  2. **Year 0** is accepted by Islamic (`IslamicCalendarParser:185`), Saka (`IndianCalendarParser:175`) and Parsi (`ParsiCalendarParser:215`)
     and rejected by Persian, Bahai and every `NamedMonthDateParser` calendar; for Saka and Parsi `getMetadata` reads year 0 as a missing
     year (`year=false`, `isComplete=false`). Make it uniform.
  3. **`NepaliCalendarStrategy.parse` (145, 166)**: `"Baisakh 2080 Magh"` takes the last month name without error (`IndianMonthNames`
     rejects two); `"2080/00/15"` accepts month 0 as month 1 (metadata says no month).
  4. **Vikram Samvat month without paksha or tithi is Krishna** (`VikramSamvatCalendarStrategy:149`): `"Chaitra 2081"` gives 2460750 (about 15 Mar
     2025) while `"2081"` gives 2460410 (9 Apr 2024), 340 days apart. It follows from the purnimanta rule but is surprising for "the first
     day of the month": use Shukla 1, or document it.
  5. **Persian seam at the end of the Borkowski table** (`PersianCalendarStrategy:83`): the 2820-year arithmetic starts at year 3178, the year
     starts agree at 3177-3178 but the leap years run 3173 then 3179 (a 6-year gap), and within the table range the arithmetic disagrees with
     the 33-year rule (1403 is 365 by arithmetic, 366 by Borkowski), so it is only safe outside -61..3177.
  6. **Smaller:** Hebrew accepts `"1 Adar I 5783"` in a non-leap year (it silently means Adar); `IndianCalendarParser:181` error "Day variable
     breaches standard monthly boundaries." has no calendar name or input; Mayan `getMetadata(null)` returns an empty metadata instead of
     throwing; `CopticCalendarParser:102` has a Thai-script junk month name ("บะชังส์") in the Coptic table; the "-season" pseudo-tokens
     of Seleucid, Byzantine and Rumi (`hyperberetaios-season`, `mart-season`) are unnatural. Not covered by the agent: the Hindu
     lunisolar astronomy beyond the 2024-2025 anchors, and the Umm al-Qura criteria beyond the table comparison.
- **Review of the Calendars strategies, group C (chinese, eastasian, buddhist, venetan, quaker, frenchrepublican, sovieteternal, swedish,
  assistant, astronomy, islamic engine; 2026-12-11).** Found by a review agent with scratch runs (with the Ephemeris plugin jar); not fixed
  yet. No calendar-arithmetic error: the Chinese leap months 1900-2050, Korean 1850-2100, the solar term in the calendar's time zone, the
  Japanese table and era boundaries, French Republican leap years, Swedish 1700-1712, the Venetan year start and the assistant tools are
  correct (the Vietnamese scan hit the time cap and was not completed). By value:
  1. **Parsing bugs.** (a) `VenetanCalendarParser:287`: the optional day group is greedy, so a month without day fails: `"marzo mv 1500"`
     and `"genèr mv 1500"` throw "Unknown Venetan month or seasonal descriptor: mv" (all ~60 `"xxx mv"` keys only match after a day). La data è sbagliata, in quanto "mv" va dopo l'anno.
     (b) `VietnameseCalendarStrategy:138`: a day without "ngày" is read only when exactly two bare numbers remain: `"15 tháng 8 năm 2023"`,
     `"15 tháng 8, 2023"`, `"tháng 8 15 năm 2023"` throw (expected 2023-09-29). (c) `ChineseCalendarParser.parseDay` (365-401): after
     十, 廿, 卅 everything past the second character is ignored (`"十五abc"` is 15, `"十十"` is 10); `"十五日"` and `"廿五日"` pass but
     `"二十五日"` and `"初五日"` fail; digit months and days (`"2024年 2月 15日"`, `"八月 15"`) are rejected.
  2. **Japanese eras not checked against the date** (`JapaneseCalendarStrategy:61-68`): before 1873 `era.toYear(year)` maps to the lunar
     year without checking the era's start and end (first years are mid-year), so `"元禄元年1月1日"` gives 1688-02-02 (Jōkyō 5; Genroku began
     30 Sep 1688), `"明治1年1月1日"` gives 1868-01-25 (Keiō 4), `"天保15年12月30日"` gives 1845-02-06 (Kōka): reject a date outside the era.
  3. **Explicit zero read as "unspecified"** (`EastAsianDateInput.dayOrFirst/monthOrFirst`, `VietnameseCalendarStrategy` `date.day() != 0`):
     `"ngày 0 tháng 1 năm 2023"`, `korean "2024 1 0"`, `japanese "令和5年0月0日"` give a valid date; reject the 0.
  4. **Venetan `otu` and `fre` are dead month entries** (`VenetanCalendarParser:129,203` and seasons at 214, 228): the season lookup runs first,
     so `"5 otu 1500"` and `"5 fre 1500"` fail with "A season cannot have a day" and `"fre 1500"` is the autumn equinox. The season lookup must run after.
  5. **Missing spellings:** traditional characters of Japanese eras (寬永, 寬文, 寬保, 寬延, 寬政, 元祿, 正德, 明曆, 寶曆, 承應; only 萬治, 萬延,
     寶永, 寶暦, 慶應 are registered; `JapaneseEra`); `民國前1年` (`EraOffsetCalendarStrategy:55`, only the alias 民前 exists: add 民国前 and
     民國前); Russian genitive months in `SovietEternalCalendarParser:34-43` (`"5 мая 1930"` fails); a leading 夏/春/秋/冬 is always a season, so
     `"夏历2025年 正月 初一"` (夏历 = the lunar calendar) fails, and a season after the year (`"2025年 立春"`) gives "Missing structural month
     designation".
  6. **Null input** throws `NullPointerException` in `ChineseCalendarParser:203` (`stripLunarPrefix`) and `BuddhistCalendarParser:186`
     (`TextNormalizer.asciiDigits`), `SunTool:135` (`hourSystem == null` with `hoursFromSunset`): `IllegalArgumentException` like the others.
  7. **Design question (unverified):** Quaker `"10th day 1st month 1700"` maps to 10 March 1701 (the year turns on 25 March, as the tests encode).

- controlla se ci sono errori o migliorie che si possono applicare nei moduli Ephemeris e Calendars, scrivili nel README sezione HIGH
- controlla se ci sono errori o migliorie che si possono applicare nel modulo Core, scrivili nel README sezione HIGH
- controlla se ci sono errori o migliorie che si possono applicare nel modulo Domain, scrivili nel README sezione HIGH
- controlla se ci sono errori o migliorie che si possono applicare nei moduli Assistant, Updater, FaceDetector, scrivili nel README sezione HIGH

#### Importers and exporters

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

- `ImporterGramps`: the importer holds the whole DOM (over 1 GB at 50k people); longer term, StAX per section (a rewrite of
  `GrampsXMLToFLEFConverter`). The DOCTYPE stays allowed on purpose: Gramps files carry it, and the DTD and external entities are off.

- `ExporterGramps/GrampsExport.java`: verify with a real Gramps the place of `objref` (events: after `citationref`) and the
  whole-percentage `region`, both set from memory of the DTD. `<confidence>` is left out when the citation has no `evidence`, on purpose.

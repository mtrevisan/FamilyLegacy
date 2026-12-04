# Importing from GEDCOM and Gramps

**File > Import** converts a file made by another program into a new FLEF file. This page explains what you see, what is kept, what is converted with a loss, and what is dropped.

## Before you start

- The import replaces the current document. After you confirm, the changes of the open document are written to its file first, as with New and Open.
- The original file is never modified. The import never merges into the open document.
- At the end of the import, if some important information could not be kept, an **Import Report** lists it (see below). Purely technical data (program identifiers, bookmarks and the like) is not listed. Some data that cannot be converted is kept as a **note** on the record instead (this page says where); what became a note is not in the report, so also look at the notes of the people, events and relationships.

## The steps

1. **File > Import...** opens a file chooser, the same for all the formats. By default it shows every file that can be imported (GEDCOM files `*.ged`; Gramps files `*.gramps` and `*.gpkg`); the type list narrows it to one format. The format is recognised from the file you pick; if you choose a format in the type list, that one is used. If the file fits more than one format you are asked which it is, and if it fits none you are told which formats are supported. Each format is an add-on: if its file `importer-<format>.jar` is not in the `plugins` folder of the application, that format is not in the list and cannot be imported (with no add-on at all, the entry is greyed out and its tooltip says that the plugin is not installed).
2. If a document with something in it is open, a confirmation says that the file will be converted into a new FLEF file, saved where you choose next, and that the file you have open is not changed (it stays on disk as it is). Answer **Yes**. With an empty document nothing is asked.
3. A progress window follows the stages: reading, parsing, registering identifiers, parsing records, resolving family links, building the model. `Esc` abandons the import before anything is saved.
4. If the GEDCOM 5.5 file embeds binary files (`BLOB`), a question asks where to save them: choose a folder and each file is written there (an existing file is never overwritten: a number is added to the name) and its media is linked to it. If you cancel the choice of the folder (or press **Esc** on the question), the media keep no file and are listed in the report.
5. A **Save** chooser asks where to put the new `.flef`. It starts in the folder of the imported file, with the same name and the `.flef` extension, and asks before overwriting an existing file. If you **cancel** here, the import is discarded and the current document is left as it was.
6. The file is written and the imported document is opened as it is: the file is not read again.
7. The **Import Report** opens and tells where the new file is, and what important was dropped, if anything (see [The import report](#the-import-report)). If nothing was dropped, a short notice only tells where the file is. The report is kept next to the new file (`import-report.properties` in its `.meta` folder), and **File > Last Import Report...** shows it again whenever that file is open. Then the **Jump** dialog opens (the same as `Ctrl+J`), because a new file has no person to start from: choose whom to show, or cancel to keep the first person of the file.

**Example: bring a tree from another program.** Export a GEDCOM from the old program (`old-tree.ged`). Here: **File > Import...**, choose `old-tree.ged`, answer **Yes** to the question about the open document, and in the **Save** chooser keep the proposed name `old-tree.flef` (it is a new file; `old-tree.ged` stays untouched). Read the **Import Report**: the lines under *name details* or *date details* tell what could not be kept as it was, and the notes of the people and events may hold the rest. In the **Jump** dialog type the name of a person to start from. Then run **Tools > Detect Duplicates...**, see [Finding duplicates and merging people](merging.md).

If the file cannot be read, an **Import Error** dialog says that the file is not a valid GEDCOM (or Gramps) document, with the reason.

## The import report

The report appears after the new file is opened. It starts with the place of the new file, and has the following parts only if the import discarded something that matters (otherwise a short notice tells where the file is):

- a **summary** with one line for each kind of loss (identifiers of records without notes, contact data of an address, place details, media details, name details, date details, source details, unknown data, other) and how many items there are;
- a **detail** table with the kind, the lost item and where it was found; click a column header to sort it. every item is listed (and saved by **Save as Text...**), however many they are; a long text is shown whole in the tooltip of its cell;
- **Copy to Clipboard** and **Save as Text...**, which give the whole list as plain text, one line per item.

The report ends with **Detect Duplicates...**, the natural next step after an import (the same people may come from more than one place): it opens the duplicate finder. Press **Esc** to dismiss the report; it is kept with the file, so you can open it again from **File > Last Import Report...** (it is not kept if nothing important was dropped).

## GEDCOM

### Versions and character sets

GEDCOM **5.5**, **5.5.1** and **7** are read; the version is taken from the header (a version starting with 7 is GEDCOM 7, anything else is read as 5.5.x).

The character set is detected in this order: GEDCOM 7 is always UTF-8; otherwise a byte-order mark decides, then an automatic detection on the beginning of the file, and only if that is inconclusive the `CHAR` line of the header (ANSI, IBM PC, Macintosh, Unicode, UTF-8, UTF-16 and a few Windows code pages are understood). **ANSEL**, the old GEDCOM character set, has its own decoder and is the fallback. If accented letters come out wrong, the detection guessed the character set wrongly; re-save the file in UTF-8 from the program that made it.

Lines that are empty or malformed are skipped, and `CONC` and `CONT` lines are joined.

### People

- **Names**: the given name, the family name, the prefix, the suffix and the nickname become parts of a personal name. The pieces written in the `GIVN`, `SURN`, `NPFX`, `NSFX`, `NICK` lines win over the text of the `NAME` line. A name with no parts is dropped. The name type is kept for *birth*, *maiden*, *married*, *immigrant* and *aka* (which becomes *alias*); a type longer than four words is kept as a note titled *Name type*. Phonetic and romanised forms become name variants, or a note.
- **Sex**: becomes an individual attribute of type *sex* (it keeps its own citations and notes): M is male, F is female, U and X are unknown; for X a note *Sex: X (neither male nor female)* is added.
- **Events** (birth, christening, death, burial, cremation, adoption, baptism, confirmation, naturalization, emigration, immigration, census, probate, will, graduation, retirement, ordination, and the LDS ordinances): each becomes **one event** with a participation of the person, with the role *principal*. The age becomes a note on the participation. Christening, baptism, bar and bat mitzvah, blessing, adult christening, confirmation, first communion and ordination become custom event types of their own. A generic `EVEN` takes its type from its `TYPE` line. The role a citation states for the person in the event it cites (`SOUR.EVEN.ROLE`) becomes the role of the participation when it is one the protocol has (witness, officiant, sponsor, midwife, informant, grantor, grantee, landlord, tenant...), also by its obvious synonyms in English and Italian (a *seller* or a *vendor* is a *grantor*, a *buyer* a *grantee*, a *priest* an *officiant*, a *godfather* a *sponsor*). A kinship (*spouse*, *father*...) is not reported as lost: it says how the person is related to another, which their relationship already records, as when the citation comes from the source of the other spouse. A role that is neither is listed in the report.
- **Attributes** (caste, description, education, ID number, nationality, number of children, number of marriages, occupation, property, religion, residence, social security number, title, fact): each becomes an attribute record. Both *ID number* and *social security number* become *national ID*, which the application treats as confidential (see [Privacy](privacy.md)). An attribute dated after the death of the person (typically the occupation of a father already dead, written in the death record of his child: the date is the one of the record, not the one the fact began) is dated *before the death* instead, and the date of the file is kept in a note *Date (original)*; this applies when the person has a single death with a precise date. The same is done for a Gramps file.
- **Aliases**: a pointer to another person creates an identity hypothesis; an alias written as text becomes a name of type *alias*.
- **Associations**: they become *associate* relationships, with the relation text as the role.

### Families

Each `FAM` becomes a **group of type family**, named after the surnames of the spouses, with a *group member* relationship for each spouse and each child (roles *husband*, *wife*, *child*). On top of that:

- When both spouses exist, a **spouse relationship** is created, even if there is no marriage event. It is *civil spouse* or *religious spouse* if the marriage type says so; otherwise it is the generic *spouse* **with a note** that asks you to decide if it is civil or religious ("TO BE REVISED"). The marriage date becomes its *Valid From*, and the divorce or annulment date its *Valid To*.
- Each child gets a parentage relationship to each parent. Its type comes from the `PEDI` value: *birth* (or missing or unknown) is *biological child*, *adopted* is *adoptive child*, *foster* is *foster child*, *sealing* is the generic *child*. A status of *challenged* or *disproven* sets the confidence to low, and *proven* to high.
- The family events become events with participations for the group and for each spouse. A census of the family leaves out a spouse whose death, burial or cremation is surely before it (a death in 1875 and a census of 1881); when the dates do not tell it for sure (a death in 1881, or about 1880, and a census of 1881), the spouse is kept. A census with a date and a place, of the family or of a person, also gives a *residence* (same date, place and sources, with a note that links to the census) to each person in it who has no residence at all.

A `FAM` with no identifier is skipped.

### Sources, repositories, notes and media

- **Sources**: the title, abbreviation, author and publisher are kept. The type that some programs write for a source (`_TYPE`, or `TYPE`) becomes its **kind**: a known type or a synonym (*Census Record*, *Parish Register*, *Obituary*...) becomes the kind of the list, any other short text is kept as a kind of your own (*my_type*), and a long text, which is a description, stays a note. The publication facts (`PUBL`) written as the catalogues do, *place : publisher, date* (*Treviso : Canova, 1992*), give the **place**, the **publisher** and the **date** of the source (also *place : date*, *place : publisher*, *publisher, date*); written otherwise, or when the source already has a date or a place, they are all the publisher. The events a source records are gathered in a note. A note of the source (also under `DATA`) that is only a date is the **date the source was created** (published); one written as *place : date* (*Treviso : 1992*) gives its place too, and one written as *place : publisher, date* (*Treviso : Canova, 1992*) its publisher as well. The date may be written as the catalogues do: *1992.*, *\[1992\]*, *c1992*, *cop. 1992*, *1992-93* (published over some years). The note is kept as a note when the source already has a date (or a place), or another publisher. The text of the source (`TEXT`) becomes an [extract](editors-sources.md#extract) of the source, of type *verbatim*, that its citations can reference; the quoted text of a citation becomes an extract too, and the same one when it is the same text. A source cited with free text creates a source whose title is that text; identical ones are merged.
- **Citations**: the page becomes the **locator**; the quoted text becomes an **extract** of the source, of type *verbatim*; every citation has the stance *supports*. The quality of the data (`QUAY`) is converted into the *evidence qualifiers*: 3 is *primary* and *direct*, 2 is *secondary*, and 0 and 1 are both *undetermined* (they are not told apart).
- **Repositories**: name, address, telephone, e-mail, fax and web address (as contacts). The call number (`CALN`) says where the source is found in the repository: it becomes an [identifier](editors-sources.md#identifier) of the repository citation (scheme *call number*), not its locator, which is the position inside the source.
- **Source identifiers**: the `REFN` of a source becomes an identifier of the source: its `TYPE` gives the scheme when it is one that is known (*ISBN*, *ISSN*, *DOI*, *URL*, *FHL film number*, *Call number*...); with no `TYPE`, a value that is surely an ISBN, an ISSN, a DOI or a URL gives it; anything else is kept as a scheme of your own (the `TYPE` as written, or *REFN*). A `REFN` that has more than its `TYPE` stays a note.
- **Notes**: they are kept; a shared note is copied wherever it is referenced. No note becomes a *story* (see the **Kind** of a [note](editors-sources.md#note)): nothing in the file says that a note is narrative, so they stay ordinary notes, and you mark the ones you want as stories.
- **Media**: only the **first file** of each object is kept, as its location, **written exactly as in the GEDCOM**. No file is copied or checked, so if the paths do not exist on your computer, the media will not open. The other files become notes. A media object that has no file but embeds its data (`BLOB`, GEDCOM 5.5) gets the file you save at step 4; without that it has no file. A media link on a person becomes a citation of a source made of that media, and the first marked as primary becomes the preferred image, with its crop.

### Places

A place written as `San Martino, Treviso, Veneto` becomes one place for each level, each contained in the next (*administrative part of*), and places with the same name but different containers stay separate. The level names declared in `PLAC.FORM` (of the place, or of the header for all the places) give each level its type (*City*, *County*, *State* as province, *Country*...; an unknown name leaves the level untyped). A name with fewer levels than the form and no commas for the missing ones still ends with the country; a name with more levels than the form (`Cavolano, Sacile, Sacile, Pordenone, Italia` for `City, County, State, Country`) is counted from the country, and the levels before the first one stay untyped. In a name shorter than the form, the levels between the first and the country are unknown: their type is only a guess, which a longer name of the same place replaces. In the same place, two jurisdictions with the same name and a different level are different places: the city of `Sacile, Pordenone, Italia` is not the district of `Sacile, Sacile, Pordenone, Italia`. When the same city is written with the jurisdictions of two periods, it becomes one place in both containers if the two names have the same coordinates; otherwise it becomes two places, one in each hierarchy, that the **Research Assistant** proposes as a possible duplicate: once merged, the place keeps both containers. The dates of each period can then be given to the two relationships. Coordinates become the coordinates of the most specific place; other coordinates found for the same place become a note *Other coordinates*, and a translation of a place with several levels is also kept as a note *Translation*.

### Dates

- Exact dates, months and years are read; `BC` is understood, and so are dual years like `1750/51`. A date not written as GEDCOM wants (a month in another language, *15 gennaio 1853*, *April 3, 1881*, a season) is read by the parser of its calendar and written as a normal date; a date of the Hebrew or French Republican calendar written otherwise is kept as written when its calendar can read it. Numeric dates like *12/03/1881* are not read (day and month cannot be told apart).
- `ABT`, `CAL` and `EST` become an **approximate** date (basis *stated*, *calculated* and *unspecified*). `BEF` and `AFT` become a bounded date, `BET ... AND ...` a bounded date with both limits, `FROM ... TO ...` a spanning date. `INT` keeps its phrase as the original text.
- The calendar escapes for Gregorian, Julian, Hebrew and French Republican are kept. Without one, a year before 1582 is taken as Julian and a later one as Gregorian. Roman and unknown calendars cannot be converted.
- A date that cannot be understood is **not lost**: it is kept as a **note titled "Date"** with the original text.

### Privacy and the change date

`RESN` becomes the **privacy level** of the record: *privacy* and *private* become *restricted*, *confidential* stays *confidential*; *locked* is dropped. The date of the last change becomes the audit date. There is no automatic marking of living people at import; see [Privacy](privacy.md).

### What is kept as a note

Data that has no field of its own is kept as a **note** of the closest record, so it is not lost and is not in the report:

- **Identifiers** (`REFN` with its type, but for the ones of a source, which are [identifiers](editors-sources.md#identifier) of the source, `UID`, `_UID`, `AFN`, `RFN`, `_FSFTID`, `EXID` with its authority): a note titled with the tag, whose text starts with `TAG: value`. An `EXID` of a place is a note of the place.
- **Contact data of an address** of an event or attribute (postal code, phone, e-mail, fax, web address): a note *Contact* of the place made from the address, or of the event if there is no address.
- A **second place** of the same event: a note *Other place* of the event.
- The **status date** of an LDS ordinance: a note *Status date*.
- **Any other tag the importer does not know** (also under names, events and families, and the private tags that start with an underscore): a note titled *GEDCOM* followed by the tag, with its value and its sub-lines.
- The **notes of the submitter** go into the remark of the submitter of the file header.

### What is dropped

These have no place in the result and are dropped (the ones that carry real information are listed in the [import report](#the-import-report); the purely technical ones are not): the submission record, `ANCI`, `DESI`, `RIN`, the identifiers and the unknown tags of a shared `NOTE` record, the media of a submitter, the default language of the file header, and the contact lines directly under a person. Of the header, only the program that made the file, its date, the copyright, the submitter and the note are kept.

GEDCOM 7 is first rewritten into the older syntax: its shared notes become ordinary notes, its calendar keywords become escapes, and a link to a record that does not exist (`@VOID@`) becomes the citation of an unrecorded source, or a note, or is dropped.

## Gramps XML

The file can be a `.gramps` file (compressed or not) or a `.gpkg` package. From a package, the data is taken and the media files inside it are **extracted next to the package**, in a folder named like the package with `_media` added (`family.gpkg` gives `family_media`); files already there with the same size are left alone.

- **People**: the first name is the primary one and the others are additional names (*Birth Name* is *birth*, *Also Known As* is *alias*, *Married Name* is *married*). Surname derivations (patronymic, matronymic, location, occupation, feudal) are kept as the type of the part. Addresses become *residence* attributes, and the URLs become notes. Associations become *associate* relationships.
- **Families**: a group of type family, with the members and the parentage relationships (*Birth* is *biological child*, *Adopted*, *Stepchild*, *Foster*; anything else is the generic *child* with a note). A spouse relationship is created when both parents exist: *Civil Union* is *civil spouse*, *Unmarried* is *cohabiting partner*, otherwise the generic *spouse*. Unlike GEDCOM, no "to be revised" note is added.
- **Events**: one event with a participation for every person and family that refers to it. The roles are converted (Primary, Family, Bride and Groom become *principal*; Clergy and Celebrant become *officiant*; Godparent becomes *sponsor*). A personal event that is really an attribute (occupation, residence, education, religion...) becomes an **attribute** instead.
- **Places**: all the names (with language and validity dates), the type, the coordinates, and the hierarchy with its date ranges.
- **Sources and citations**: title, author, publisher, repositories (the call number of the repository is an [identifier](editors-sources.md#identifier) of the repository citation); an attribute of the source that names an identifier (*ISBN*, *ISSN*, *DOI*, *URL*, *FHL film number*...) is an identifier of the source, any other attribute stays a note; the **kind** of a source is taken from an attribute *Type* (or *Kind*, *Source type*) of the source, else from a tag with the name of a kind (*Census*, *Newspaper*...), else from the medium of its repository when it says what the source is (a newspaper, a map, a photograph, a tombstone); nothing else is guessed; in citations, the page is the locator and the confidence (0 to 4) is converted like the GEDCOM quality: 3 and 4 *primary* and *direct*, 2 *secondary*, 0 and 1 *undetermined*.
- **Media**: relative paths are completed with the media path of the file (for a package, with the folder the media were extracted into); the files are **not copied** otherwise. The region of an image becomes a crop when the image can be read (always so for a package); when it cannot, the region is kept as a note, in percent, and listed in the import report.
- **Notes**: bold, italic and links become Markdown; other styles are lost. Notes that no record refers to are not imported. A note of type *Research* or *To Do* becomes a *research* note (see the **Kind** of a [note](editors-sources.md#note)), so that a report can leave it out; the other types (a transcript, a note about a person...) stay ordinary notes, and none becomes a *story*.
- **Tags**: the names of the tags become a note titled *Tags*; their colours and priorities are lost.
- **Dates**: *before*, *after*, *about*, ranges and spans are converted, and so are the Gregorian, Julian, Hebrew and French Republican calendars. The Islamic, Persian, Swedish and other calendars are not: such a date, and a date written as text, becomes a note titled *Date*.
- **Privacy**: the private flag of Gramps becomes the level *restricted* on people, families, events, places, repositories, sources, media, attributes, addresses and the other records that carry the flag. It is **not** read on citations and names.
- Not converted: bookmarks, the name formats, the colours of the tags, and anything not listed here.

## After the import

1. Save the file under the name you want (the save chooser already did it).
2. Run [Tools > Validate File](tools.md#validate-file) and open the [Research Assistant](assistant.md): they show records that need care.
3. Look at the notes titled *Date*, *TO BE REVISED* (GEDCOM spouses) and *Additional file*, and at the media paths, which are as in the original file.
4. Check the privacy of living people: it is decided when you look at the data, not at import (see [Privacy](privacy.md#living-people)).

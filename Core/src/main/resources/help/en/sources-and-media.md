# Sources and media

## Sources

A **source** is where information was found: a civil register, a census, a letter, a book. The **Source** menu has:

- **Manage Sources...** opens the list of sources, where you can search, create, edit and delete them (see [Manage dialogs](searching.md#manage-dialogs)). Deleting a source deletes its [extracts](editors-sources.md#extract) as well, and removes its citations from the records. Each line shows the author, the type and how many citations the source has: a source with no citation is one to look at. It is available when the file has sources.
- **New Source...** creates a source.
- **Record Entry Form...** is the form for copying a register: one record (a birth, a marriage, a death...) with the fields as the document prints them, written in one step. See [Entering a record of a register](#entering-a-record-of-a-register).
- **Source Workspace...** is the view centred on one source (it opens on the source selected, if any). On the left the sources are listed **by repository**, **by kind of repository** (archive, library, private collection...) or **by collection / record group**, that is by the shelf mark or call number written in the repository citation of the source (a source kept in two repositories is in both groups; one with no repository is under *(none)*). On the right, for the selected source, one tab for each thing that depends on it: the **citations** (the cited record, locator and stance, with the individuals each one is about), the **individuals**, **families** (partnerships) and **events** it backs, its **extracts** and the **media** it refers to. Selecting a citation lists below the individuals it is about, so you can walk *source -> citation -> person*; selecting an extract lists below what it **supports** and what it **contradicts** (the assertions whose citations reference it, with the individuals they are about), so you can walk *extract -> assertion -> person*, and *Explain This* on an extract opens its source; a double-click opens the record, and the lists are read again afterwards. It never changes the file by itself and is available when the file has sources.
- **Source Support Graph...** is the bipartite view between the sources and the **individuals and events** they document: which sources support which people. The **Sources** tab lists every source with how many individuals and events it documents, for how many of them it is the **only support** and how many it is cited against; a source is **load-bearing** when it is the only support of something (if it were doubted, that conclusion would have nothing left), **shared** when everything it documents has other sources, and **isolated** when it is cited for nobody. The **Individuals and events** tab lists the other side: how many sources support each one (a source that contradicts does not count), as **unsupported**, **one source only** or **corroborated**. Selecting a row lists below the other side of its edges (what a source documents, the sources of a person), both lists can be filtered by status, and a double-click opens the record; the graph is read again afterwards. The edges are read as the Source Workspace reads them (a citation on the individual, an attribute, a relationship, an event or a participation). It never changes the file by itself and is available when the file has sources.

## Entering a record of a register

**Source > Record Entry Form...** is made for who copies civil registers. Without it the same work is a new event, then each participant, then the citation, in four editors; here it is one form and one **OK**, and one step of Undo.

1. Choose the **kind of record**: *Birth*, *Marriage*, *Death*, *Burial* or *Census* (a household, see below). The kind decides the event that is written and the people that the form asks for, each with the role it has in the event (the child is the *principal*, the declarant *informant*, the registrar *officiant*...).
2. **Source**: the title of the register, or one source of the file (right-click and choose *Set...*); if the file has sources titled like the one typed you are asked which one to use. **Locator** says where in it (*Page: 45, Entry: 12*); **Repository** is used only when the source is new. Leave the source empty to enter the record without a citation.
3. **Date** (in the short form of the date editor, see [Entering dates](dates.md)) and **Place** of the record.
4. The **people** the document names, only the ones it names: the name as written, the sex, the **age** and the **occupation** if the document says them, and, for the principal people, the **father** and the **mother**. An age is written as the birth of the person, *about* that many years before the record (abt, plus or minus one year), never as a precise date; the year of the record is the first number of four digits in the date typed, so write the year of the record before any other four-digit number. The parents are written as *biological child* relationships, and the union of the two spouses of a marriage as a *spouse* relationship; the roles of the others are participations in the event. If the file already has someone with the name typed you are asked whether it is the same person: nothing is matched silently.
5. **Transcript**: the text of the record as the document writes it, kept as a *verbatim* [extract](editors-sources.md#extract) of the source. **Scan** (right-click, *Set...*) and **Page** say which image holds the record; the scan is added to the source if it does not have it yet.

What is written: the event, cited with the source, the locator and the extract; one participation for each person; the new individuals (with the sex, the birth that the age implies and the occupation); the parent and spouse relationships, each cited with the same source; and the source, its repository and the places if they are new. Everything can be refined later by editing the records.

**Series.** With *Keep the form open for the next record* the form stays after **OK** with the same source, the same scan and place, and the **locator one step on** (*Entry: 12* becomes *Entry: 13*: the last number changes, change a page by hand), the way a register is copied entry after entry. The date, the transcript and the people are emptied. The people that were entered are **remembered**: when the next record has the same name (the father of two children born one after the other, the head of a household met again) it is the same person, the row says so (*Same person as before*) and nobody asks again, whether you chose the person of the file or said that it was a new one. A different person with the same name: change the name, or press **Forget the people met** and the form asks again, as it does for any name already in the file.

**Census (a household).** The *Census* kind is one record with many people: the first line is the **head**, and for each person you type how it is **related to the head** as the document says it: *head*, *spouse* (*wife*, *husband*), *child* (*son*, *daughter*), *parent* (*father*, *mother*), or any other word (*servant*, *boarder*, *nephew*...). Press **Add another** for each person more. The event is a *census*, every person takes part in it, and the words of the document are kept in a note of the participation. The spouse, the children and the parents of the head are also linked to the head with a relationship (a child to the head only: the other parent is not said by the document, add it if you know it); the others are not linked. A relationship that the file has already (the same family in the census of ten years before) is not written twice. In a series the date stays the same, because the households of a census are of the same day, and the locator goes one step on.

**Your own kinds of record.** Create the file `record-forms.properties` in the folder of the preferences (`.familylegacy` in your home folder), as UTF-8, one kind for each `<id>` (lower case letters, digits and underscores); a kind with the id of a common one replaces it:

```
form.school.name=School
form.school.event=education
form.school.slots=child,teacher
form.school.slot.child.role=principal
form.school.slot.child.label=Child
form.school.slot.child.parents=true
form.school.slot.child.age=true
form.school.slot.teacher.role=officiant
form.school.slot.teacher.sex=male
```

`name` (shown in the list), `union` (the relationship of the first two principals, as *spouse* for a marriage), `event` (the type of the event, required) and `slots` (the people, in the order of the document, required) describe the kind; for each slot `role`, `label`, `sex` (*male*, *female*, *unknown*), `rows` (how many people are offered at first), `repeatable` (more can be added), `parents`, `age`, `occupation` and `relation` (the document says how the person is related to the head of a household) (*true* or *false*). A kind with no event or no slot is left out. The file is read when the form is opened.

## Repositories

A **repository** is the place that keeps a source: an archive, a library, a municipal office.

- **Manage Repositories...** lists them, in the same way (see [Manage dialogs](searching.md#manage-dialogs)), with the place and the number of sources each one keeps.
- **New Repository...** creates one.

- **What a register covers.** There is no field for the years or the volumes that a source covers: write it in the **note** of the source, of the repository, or in the **remark** of the repository citation, in plain words (*Births 1780-1820; volumes for 1794-1796 lost.*, *Entries 1-56 missing.*). Real archives have gaps, lost volumes, partial runs and unindexed registers, which a from-to range cannot say; a note can, and it is found by the search with *Search in notes and citations*.

## Media

A **media** record points to a file: a scan, a photograph, a document.

- **Manage Media...** lists the media with their location, description, the number of records that reference them and the number of **people tagged** in them (see [Regions of an image](editors-sources.md#regions-of-an-image)), and shows a preview of the selected image. **View...** opens the selected image at full size with its regions; **Media of...** shows only the media of one individual or group. You can search, create, edit and delete media. Only local files are previewed, to keep the dialog responsive.
- **SVG images** are shown, but for safety they never run scripts or load anything outside the file, and an SVG larger than 5 MB or declaring more than 4096 pixels per side is refused.
- **View...** in the media editor, or a double click on a thumbnail of the *Images* strip, opens the image at full size with its **regions** (who is in each part of a photograph): hover for the names, click to open the person. See [Regions of an image](editors-sources.md#regions-of-an-image).
- A media can have a **date**: when the photograph, recording, scan or document was created or captured. It matters when that date has historical relevance, and it is edited like any other date.
- The location can be a path on your disk, a `file:` address or a web address. How the location is *shown* is a preference: see [Preferences](preferences.md#media-paths).

## Citations

A **citation** ties a statement to its source and says where in the source it is found (the *locator*: volume, page, entry).

- **Source > Add Citation...** adds a citation to a record: you choose the record (an individual, group, event, place or relationship, shown by name), then the source, and fill in the locator and the stance (*supports* or *contradicts*). The citation is written in the record when you press *Continue*, with that locator and stance; you are then offered to open the record, to complete it with an extract or the evidence qualifiers.
- Citations can also be added from the **Sources** tab of any editor, where **Add Citation** takes an existing source or creates one, and where you can add an extract with the text of the source.
- The [Source Citation Assistant](assistant.md#the-source-citation-assistant) turns an archival reference such as *vol. 3, p. 45, n. 12* into a locator.
- How reliable the evidence is (original or derived source, primary or secondary information) is recorded with *evidence qualifiers*, see [Research](research.md#evidence-qualifiers).
- A source that is a transcription, an abstract, an index or a copy of another source says so in its **Derived from** list (**Sources** tab of the source), with where in the original the content comes from. See [Sources made from other sources](editors-sources.md#sources-made-from-other-sources).

## Checking how sources are used

**Source > Citation Analysis...** shows, in three tabs:

- **Unused sources**: sources that no record cites (a source that another source is *derived from* counts as cited);
- **Unused documents**: media that no source or extract references;
- **Uncited assertions**: the individuals, events, attributes, relationships and places that carry no citation. A big file can have tens of thousands of them, so the tab opens on a **summary by type** (how many are uncited, out of how many, and the share that is cited). Double-click a type, or *All types*, to list its records, by name; **Back** returns to the summary, and the search field filters the list by id, type or name.

**Export CSV...** writes the rows of the tab in view to a file (what the list shows, with its order and filter; from the summary of the uncited tab, every uncited record). The file is UTF-8 and opens in Excel with the accents right.

## Documentation coverage

**Source > Documentation Coverage...** is the dashboard of how well the file is backed by evidence. It never changes the file; double-click a record to open it and fix the gap, and the figures are read again afterwards. It has three tabs:

- **By record type**: for individuals, families, events, places and media, how many there are, how many have no citation and the share that is documented. Select a type to list its undocumented records (the first 2000 if there are more). An *individual* is documented when it, or one of its events, attributes or relationships, carries a supporting citation (the facts of a person are cited, rarely the person); a *family* is a partnership between two individuals, documented when the relationship itself, or the *marriage* event of the couple, carries a citation (the list says so under the type); a *medium* is documented when a source or an extract refers to it. A citation that *contradicts* what it is attached to documents nothing;
- **Hotspots**: the places where most events have no citation, and the same by kind of event (births, deaths, marriages...), the worst first;
- **Branches**: a branch is an individual with no known parent and all their descendants; the branches are listed from the least documented, with how many individuals each has and how many are documented. A branch with the same members as another (a founder and the partner who married into the family) is listed once.

What the privacy policy hides is neither counted nor listed. The report section *Coverage* gives the same kind of figures for the subject of a report.

The rows can be opened (double-click) to fix the problem on the spot; the lists are made again afterwards. The tables open in the order described above, and a column can be sorted by clicking its heading (click again to reverse the order, a third time to go back to the original one). The command is available whenever a file is open: in a file with no source at all, every assertion is uncited.

## Pedigree completeness

**Source > Pedigree Completeness...** (from the *Standard* level of features) is a map of the ancestry of one individual: how much of it is known and how well it is proven, to decide what to research next. It starts from the selected individual (else the root of the tree on view); to change it, right-click the *Individual* field and choose *Set...*. *Generations* says how many generations of ancestors are shown (from 1, the parents, to 8; 5 at first).

The matrix has a row for each generation (the individual at the top, then the parents, the grandparents...) and a cell for each position of the *Ahnentafel*, the same numbering as the ancestor reports: the individual is 1, the father of the person at position *n* is *2n*, the mother *2n + 1*. The father's side is on the left and the mother's on the right, and each cell is as wide as the positions of the last generation that stand under it, so the parents are always above their parents. The father and the mother are told apart by the sex of the parents, as in the reports. Each cell shows its position, the person and a sign, and has one of these levels (the colour and the sign say the same thing):

- **++ Well proven**: a citation that supports a fact of the person (the person itself, one of their events, attributes or relationships) has at least two of the three qualities of the evidence qualifiers: original source, primary information, direct evidence (a *weight* of at least 3, see [Why do we believe this?](#why-do-we-believe-this-evidence-trace));
- **+ Cited**: a source supports a fact of the person, but the evidence is not assessed, or has only one of those qualities;
- **? Not cited**: the person is in the file, but nothing cites a source for them;
- **! In conflict**: a fact of the person is contradicted by a citation, or competes with another one (two births, for example) and no conclusion settles which is right. This wins over the grade of the citations;
- **- Missing** (dashed): the person is not in the file, but their child is. This is what to look for. Where a person is missing, their own parents are not drawn: nothing can be expected beyond.

A person who is an ancestor in more than one way (pedigree collapse) fills every position they hold; the later cells are **hatched** and say which position the person was first found at (*= #4*). The left of each row says how many positions of the generation are known. Hover a cell for the person, the position, the level and the weight of the best citation.

Below the matrix is the list of **what to look for**: the missing parents, the people with no citation and the ones in conflict, the nearest generation first; a column can be sorted by clicking its heading. Clicking a cell selects its row, and the other way round. **Double-click** a cell or a row to open the person (for a missing parent, the child, to add the parent or to fix the link); the matrix and the list are read again afterwards. What the privacy policy hides is left out. Nothing here changes the file by itself.

## Where a fact comes from (provenance)

**Source > Provenance...** shows the chain from an assertion to its evidence, one row for each citation: the *source* (with the repository that holds it), the *locator*, the *stance* (a citation that **contradicts** the assertion is in red), the *extract*, and the *evidence* qualifiers written out (for example *original, primary, direct*). The evidence column is empty when the citation has not been assessed.

- It works on the selected record; if nothing is selected it asks for an individual, a group, an event or a source. It is also in the menu of an individual in the tree and in the ego network.
- For an **individual**, the check box *Include events, attributes and relationships* adds the citations of the events they took part in, of their attributes and of their relationships. Off, only the citations of the individual itself are listed.
- *Explain* opens the evidence trace (see below) of the assertion in the selected row.
- For a **source** it works the other way round: everything that cites it, to see what depends on it. The sources derived from it are in the list too (as records of type source), so a transcription can be followed back to its original and an original forward to its copies. On a source that is itself a copy, the rows are the sources it is *derived from*.
- The line above the table counts the citations, how many support and how many contradict, and in how many the evidence is assessed. A record with no citation says so: nothing says where it comes from.

A row can be opened (double-click) to fix the citation; *Open source* opens its source. The list is read again afterwards. Nothing here changes the file.

## Why do we believe this? (evidence trace)

**Source > Evidence Trace...**, or **Explain This...** in the *Analyze* submenu of the right-click menu of an individual (from the *Standard* level of features), answers the question for a fact: which citations back it, which contradict it, and what the researcher concluded. It is the chain *assertion -> citation -> extract -> source*, read for one record; for an individual it explains each fact about them (the individual itself, their events, attributes and relationships), listed on the left with how its evidence stands.

- The table lists the assertion and the assertions that **compete** with it (several births, burials or deaths of the same person, two values of a single-valued attribute such as sex, relationships of different types between the same two people): one row for each citation, with the source and locator, the *stance* (red if it contradicts), the extract, the evidence qualifiers, the *weight* of the citation and, in the assertion, its confidence and whether a conclusion *prefers* it. An assertion with no citation says so.
- The weight is a rule of thumb: one for a citation that supports, plus one for an original source, one for primary information and one for direct evidence; minus one for a citation that contradicts or is negative evidence.
- Below, the **reasoning path** lists, step by step, what the evidence says, the conclusions that evaluate the competing assertions (a conclusion *settles* the conflict when it resolves at least two of them and prefers one, or says that none prevails) and where it leads: *undocumented*, *contradicted*, *uncontested*, *settled*, *best supported* or *open*. It never decides: it only reads the evidence, the judgement stays in the conclusions.
- A row can be opened (double-click) to fix the record; *Open source* opens its source; the trace is read again afterwards. On a source, the command opens the Source Workspace instead. Nothing here changes the file.

## Stories that cite a record

**Source > Stories Citing This...** (from the *Standard* level of features) lists the [stories](editors.md), written in any record, that link to the selected record (a person, a group, an event, a place or a source; if nothing is selected, you choose the record). A story links to a record with a `flef:` link in its text. Each row says where the story is written and its title (or its first words); **Open story** (or a double click) opens the editor of that record on the story. Stories in records that the privacy policy hides are not listed, and neither are the ordinary notes with links (the importers generate many). The dossier of an individual or of a group has the same list in its *Mentioned in stories* section.

## Conflict dashboard

**Source > Conflict Dashboard...** (from the *Standard* level of features) is the one place where everything that is in conflict or still open is listed, so you can work through it instead of looking for it. It has the same knowledge as the Research Assistant and the *Conflicts* report, seen as a list to work on:

- **Dates** (births, deaths and burials of one person whose dates cannot all be right, or that are several and not compared yet), **places** (the events whose places cannot all be right), **relationships** (more than two biological parents, two of the same sex, someone who is their own ancestor, a child and a parent related in ways that exclude each other), **attributes and names** (several values of what can have only one), **identities** (hypotheses that no conclusion has judged) and **open conclusions** (a conclusion that evaluates records but prefers none and states no proof status that decides, so it settles nothing).
- The three filters at the top choose the **status** (all, only the unresolved, only the settled), the **confidence** (a conflict is listed when at least one of its assertions has it, or has none for *Not stated*) and the **record type** (events, relationships, attributes, names, identity hypotheses). They are the same filters of the *Conflicts* report. A conclusion is listed with the type of the records it evaluates.
- Selecting an entry shows below the competing assertions, each with its *confidence*, how many citations *support* it and how many *contradict* it (the stance of the citations), and which one a conclusion *prefers*.

The resolution tools are the buttons: **Open record** opens the selected assertion (or the individual, if no assertion is selected); **Explain** opens its [evidence trace](#why-do-we-believe-this-evidence-trace); **Create conclusion...** starts a new conclusion that already resolves the competing records, with the issue and a description of the conflict (it settles nothing until you choose the preferred assertion or the proof status), and becomes **Open conclusion** when a conclusion already deals with the entry. A double-click does the same as that button. Names have no conclusion (a conclusion cannot point to a name): fix, merge or retype them instead. The dashboard never changes the file by itself, and it is read again after you edit something. What the privacy policy hides is left out.

## Bibliography

**Reports > Bibliography...** produces the list of the sources of the file. See [Reports](reports.md).

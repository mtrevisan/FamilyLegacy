# Jump to, Find record and bookmarks

## The toolbar and the history

From the left, the toolbar has **◄** and **►** (back and forward in the history, `Ctrl+Left` and `Ctrl+Right`; they do nothing while the history is empty), **Jump To...** (`Ctrl+J`) and **Edit...** (`F2`, edits the selected person or group in whichever view is active). Then come the four view buttons and **Sidebar**. **View > Show Toolbar** hides the whole toolbar. There is no button for *Find record*: use **Navigate > Find record...** (`Ctrl+F`); the other searches are in the same menu (see *Advanced search* and *Go to record* below).

**Navigate > Clear History** forgets the roots you have visited (the entry is grey afterwards: there is no message). **Back** and **Forward** skip a record that has been deleted since you visited it.

## Jump to individual (`Ctrl+J`)

It searches **individuals** by name and **re-roots** the current view on the one you choose. In the **Ego Network** view it also finds groups, and the menu entry reads *Jump to individual/Group...*; a *Type* list then appears.

When you open it again, the box holds the **previous search** with its **filters** and record type (the text is selected, so typing replaces it) and the list is already filtered. This holds for every search dialog (Jump to individual, Find record, and the ones that choose a record): each kind remembers its own last search until the application is closed. The **Clear search and filters** button, below the filters, empties the text, the tags and all the filters at once.

In the **Chronomap** view nothing is re-rooted: the list holds every individual, and choosing one **moves the timeline** to a moment when that person is alive (it is left alone if they already are; otherwise it goes to their birth, or to their first event with a position), then selects them and centers the map on them. If the person has no event or attribute with a position, or no moment of their life can be determined (no birth date is known), a message explains why, the timeline and the map are left unchanged, and the **Show in the other views** button re-roots the view as usual.

## Find record (`Ctrl+F`)

It searches **any type of record**: individual, group, event, event participation, place, source, extract, repository, media, relationship, place relationship, conclusion, identity hypothesis, research question, research activity, research task, historic event and cultural norm. What happens when you choose one:

- an **individual**: the view is re-rooted on it;
- a **group**: the view is re-rooted if the Ego Network is active; in the other views the editor of the group opens;
- **any other record**: its editor opens (the views are rebuilt if you save).

## The search dialog

Both open the same dialog, *Select Record*:

- **Type**: only when more than one type is searchable. **Any** searches all the types at once (*Find record* starts with it): each result begins with its type in brackets, such as `[Group] Trevisan and Masutti family ...`, the results of the different types are mixed (the ones that match more words of the text first, then by relevance), and a text is required (all the records of all the types would be too many). With *Any* there are no filters and **New** is disabled, because a record cannot be created without knowing its type; **Edit**, **Unlink**, **Delete** and **Select** work on the type of the selected result.
- **Search text**.
- The **funnel button** at the end of the field: its options **Whole word**, **Fuzzy**, **Search in notes and citations** and **Search in stories**, all off. The stories (the notes of kind *story*, see [Editors](editors-sources.md#note)) are kept apart from the other notes: *Search in stories* alone searches only the stories, *Search in notes and citations* alone only the other notes (the research notes too), and both together all of them.
- A box of **filters** for the type. For individuals: *Sex* (the preferred sex of the person; a person whose sex is undetermined is not excluded), *Event Type*, *Date From* and *Date To* (each with its calendar), and *Place*. For groups: *Name* and *Type*. The filters on events, dates and places apply to the events of the individual.
- **Tags**: only for the records that can have [tags](editors.md#tags) (individuals, groups, places, sources, repositories, research questions, activities and tasks). A text with one or more tags, separated by commas, keeps only the records that have **all** of them (capitals do not matter); empty, it filters nothing. The tags of a record are also looked for by the search text, like its name.
- **Results**: the list, with a status line (*Found N record(s)*) and a progress bar while it searches.
- Buttons **Edit...**, **Unlink** and **Delete** (on the selected result), and **Select**. `Esc` closes the dialog.

The search starts by itself about 0.4 seconds after you stop typing or change a filter, and runs in the background. `Esc` stops a search in progress and, if none is running, closes the dialog. A double-click on a result is **Select** (in the *Manage* dialogs it is **Edit**: see [Manage dialogs](#manage-dialogs)). Records hidden by the [privacy](privacy.md) policy are not found.

**What the text is matched against.** The *display text* of the record. For an individual it is the **first name** and the identifier, such as `Bortolo Gallinaro [I12]`; **every other name** of the person is searched too, with all its parts, nicknames included (a person is found by any of their names), while dates and places are not (use the filters for them). The text is split into words; each word is looked for in the words of the record, in any order (`gall bor` finds `Bortolo Gallinaro`). A record qualifies if **at least one** word matches, and the records that match more words come first, then by relevance (BM25: a rare word counts more than a common one, a short text more than a long one, a typo less than an exact word), then alphabetically. Hover a result to see which words were found, in what (text, other names, containing places, members of a group, notes and citations, stories) and the relevance.

**Places** are also found by the places that contain them: the text (and the *Name* filter) of a *place* search is matched against the names of the place and against the names of every place it is part of, through any relationship (administrative, ecclesiastical, ...), so `Treviso Veneto` finds Treviso, which is part of Veneto, and `Veneto` finds every place in Veneto. The same holds for the other records that point to a place (events, historic events, sources, repositories, cultural norms): their text is also matched against the names of their place and of every place that contains it, through every relationship and so every jurisdiction chain, so `Veneto` finds a birth that took place in a village of Veneto. The explanation of a result calls these names *places*.

**Groups** are also found by their members: the text of a *group* search is matched against the name of the group and against **every name of every member** (a person can have many), so `Mario Rossi Anna Bianchi` finds the family of the two spouses even if the group is named differently. A group of type *family* or *household* is also found by the names of the **parents and children of its members** ("child of" relationships of any kind, since they link individuals and never a group), so `Mario Rossi Anna Bianchi` finds the family whose members are their children. Members and relatives hidden by the [privacy](privacy.md) policy are not used. The tooltip of a group in the results lists its **members with their role**.

- By default a word matches a **part of a word**, ignoring capitals.
- **Whole word**: a word must match a complete word.
- **Fuzzy**: a part of a word, or a small spelling difference (up to one letter for every three letters of the word).
- Both together: a fuzzy match, on whole words only.
- **Nothing found with Fuzzy off**: the search is repeated by itself with the spelling differences tolerated, and the status line says that the results are similar, not exact (*No exact match: showing N similar records*). The **Fuzzy** option is not changed. The dialogs are titled after the command that opened them (*Jump to Individual*, *Find Record*).
- An empty text lists everything that passes the filters.
- **Exact phrase**: text between double quotes, such as `"Bortolo Gallinaro"`, must be found exactly as written (ignoring capitals), spaces and punctuation included; it is not fuzzy, and with *Whole word* it must start and end on a word boundary.
- **Wildcards**: `*` stands for any run of letters (even none) and `?` for exactly one, and the pattern must match a whole word: `gall*` finds Gallinaro, `b?rtolo` finds Bortolo.
- **All terms**: by default a record that matches at least one word is found, and the ones that match more words come first; with this option a record must match every word (AND).
- **Exclude**: a minus in front of a word, a phrase or a wildcard leaves out the records where it is found, with or without *All terms*: `Rossi -Anna` finds the Rossi that are not Anna, `Rossi -"Anna Maria"` leaves out only that phrase, and `-Anna` alone lists everything except Anna. A minus inside a word (`Rossi-Bianchi`) or alone is an ordinary character, and `\-` makes a leading minus literal. There are no parentheses nor OR/AND words: the two options above cover the common cases.
- **Escape**: a backslash makes the next character literal: `\"`, `\*`, `\?`, `\-` and `\\`, so `"\"Zuanne\""` finds a name written between quotation marks. A quote that is never closed ends with the text.

**Extracts.** The type *Extract* lists the transcriptions, translations and summaries of the sources. The text is matched against the whole text of the extract (not only the start shown in the list), its remarks and the titles of its source, and the filters are the source, the type (verbatim, summarized, ...) and the locale. The list shows each extract with its source, and a double-click opens it.

**Where the text was found.** Hover a result: the tooltip tells, for each word, where it was found (the text of the record, another name, the places, the tags, the notes and citations, the stories) and, for a long text such as a note, a few words around the match in italics. For the notes and citations it also says which one it is: the title of the note, or the extract or the cited source (`in X12`) when the text belongs to another record. In that case right-click the result and choose **Open X12, where the text was found** to open that record in its editor; a double-click still does what it always did on the record found.

The result list shows, for individuals, the sex (`[M]`, `[F]`, `[U]`), the name, the identifier, and the birth and death date and place.

**Events and participations.** The text of an event is its type, its date, its complete place and the people who took part, so the text finds an event by any of them (a participant is found by any of their names, not only the one shown; the same for a participation and for the two people of a *relationship*) (see [Events and dates](events-and-dates.md#events)). The text of a participation is the participant, the role and the event (type, date and place).

## Manage dialogs

**Manage Events...**, **Manage Participants...**, **Manage Sources...**, **Manage Repositories...** and **Manage Places...** use the same dialog as *Find record*, with the filters of the type, but they manage records and do not pick one:

- there is no **Select** button and no **Cancel** one (`Esc` closes the dialog, or stops a search in progress);
- a double-click on a record **edits** it;
- **New...** creates a record, and the dialog stays open with the new record in the list;
- **Edit...**, **Unlink** and **Delete** work on the selected record. **Unlink** lists the records that refer to it and removes the ones you choose. **Delete** deletes the record itself: if other records use it, the question names them (up to eight, the rest is counted) and says that the references go with it, and the records that cannot exist without it (the extracts of a source, for example) are deleted too; **Where Used...** opens the list of the records that use it, to look at them or edit them first, and the question is asked again with what is left; **Delete anyway** goes on. A record nobody uses is asked as a plain question. In the lists of an editor, removing an item only removes it from the list: if it is a record of the file, it stays in the file.
- in **Manage Places...** the details of the selected place (on the right of the hierarchy) end with **Linked to**: the events, attributes, repositories... that use the place, so you can see what depends on it before you unlink or delete it.

### Search fields in the lists and boards

The search field of **Manage Media**, **Event Types**, **Research Log**, **Research Board**, **Context Board**, **Find Duplicates** and **Citation Analysis** works as the one of *Find record*: the text is matched word by word, a row with more of the words ranks higher. The field shows a grey hint (*Search…*) while it is empty, and a tooltip explains how it works. The small **funnel button** at its right end (or `Alt+Down` in the field) opens a menu of options that narrow the search to **Whole word** or widen it to typos (**Fuzzy**); the menu stays open while you switch several options, and the funnel shows a dot while one is on (its tooltip lists them). In the list of uncited assertions of **Citation Analysis**, **Search in notes and citations** looks in the notes too, and the best matches come first.

## Advanced search (`Ctrl+Shift+F`)

**Navigate > Advanced search...** finds **individuals** with conditions that can be combined, and keeps the searches you want to use again. It only finds: it never changes the data.

The conditions are a tree. The first line says **All of these hold** (every condition under it must be true) or **At least one of these holds**; **AND/OR** turns the selected group the other way. **Add condition...** adds a condition to the selected group (or to the group of the selected condition), **Add group** adds a group inside it, **Edit...** (also a double click, or `Enter`) changes the selected condition, and **Remove** (also `Del`) takes it away. **NOT** puts "not" on the selected condition or group, which then finds the individuals that do *not* hold it, and takes it off again. A group with nothing in it asks nothing, so everybody matches.

The kinds of condition:

- **Name**: every word is in one of the names of the person (every name, with its nicknames); capitals and accents do not matter (*perez* finds *Pérez*).
- **Sex**.
- **Tag**: a free tag of the person (see [Editors](editors.md)); a saved search keeps the tags it asks for.
- **Date of an event**: the type of the event (or any), and the first and last year (either can be left empty). *The date is entirely within the years* finds the people whose date cannot fall outside them: "born before 1800" finds the ones that cannot have been born in 1800 or later. *The date may fall in the years* also finds the ones whose date is known only as *between 1795 and 1805*. An event without a usable date matches neither.
- **Place of an event**: the type of the event (or any) and words of the name of the place (the place itself, not the larger places it is part of).
- **Has something**: a name, a birth or a death (with its date, its place or a source), a source (of the person or of one of the events), a note, a father, a mother, a parent, a spouse or partner, a child, an occupation. To find what is *missing*, put **NOT** on it: "without a source for the birth".
- **Attribute**: the type (occupation, military rank...) and, if you want, words of its value.
- **Relatives**: the parents, the father, the mother, the spouses and partners or the children. Add under it the conditions that the relative must hold ("a spouse who was born after 1780"); the person is found if at least one relative holds all of them.

How it counts: an event is the event of a person only when the person is its main participant (a witness did not marry); when the file holds several births for a person, the person is found if any of them holds the condition. The people that the [privacy policy](privacy.md) hides are never found, and are not counted as relatives.

**Search** (`Enter`) lists the individuals found, in the order of the file. A double click opens the editor of the person; **Show** shows the selected person in the views and closes the dialog.

**Saved searches.** **Save...** asks a name (a name that differs only by capitals is the same search; a search with other conditions is replaced after a confirmation), and choosing a name in the list loads the search and runs it; **Delete** removes it. A saved search is a **dynamic group**: the people are not stored, they are found again every time, so the group follows the data. Examples: people born before 1800, people with no source for the birth, military ancestors (an *Attribute* condition on the military rank). The searches are kept next to the file (in `<file>.flef.meta`, see [One folder for each project](files.md#one-folder-for-each-project)), so they travel with the folder and are in the backups; a file that was never saved keeps them until the application is closed. A saved search can also be the scope of an **export** (see [Exporting to GEDCOM and Gramps](files.md#exporting-to-gedcom-and-gramps)); reports, views and statistics do not take it yet.

### Examples

**Find the people born before 1800 whose birth has no source** (a research to-do list):

1. Open **Navigate > Advanced search...** (`Ctrl+Shift+F`). The first line says *All of these hold*: keep it.
2. **Add condition...**, kind **Date of an event**, event *birth*, last year *1799*, *The date is entirely within the years*. **OK**.
3. **Add condition...**, kind **Has something**, choose *a source for the birth*. **OK**. Select this condition and press **NOT**: it now reads "does not have".
4. **Search** (`Enter`). Double-click a person to open the editor, or **Show** to see them in the views.
5. **Save...** and type *Early, no birth source*: it is in the list from now on, and finds again the people that fit, as the data changes.

**Find the people with a spouse born after 1780:** add a **Relatives** condition, choose *the spouses and partners*, then select it and add under it a **Date of an event** condition (event *birth*, first year *1781*).

**Find the surname Pérez, whoever the given name:** a **Name** condition with `perez` (capitals and accents do not matter).

**Find the people that are either sailors or fishermen:** put the dropdown of the first line on *At least one of these holds*, and add two **Attribute** conditions (*occupation*, value `sailor` and value `fisherman`).

### Quick views

The **Related** submenu of the right-click menu of a person (in the tree and in the Ego Network) answers "who else...?" in one click. It opens the advanced search with the condition already filled in and run, so you can refine it, save it or double-click a result:

- **Same Surname**: a *Name* condition with the family name of the person.
- **Born in the Same Place**: a *Place of an event* condition (birth) with the place of the birth.
- **Born in the Same Year**: a *Date of an event* condition (birth) on the year of the birth; if the date is only known as a range, the years it spans.
- **Cited in the Same Source**: the person, or one of their events, cites one of the sources that the person (or one of their events) cites. The condition reads *Cites the source S1*.

An entry is grey when the person has nothing to ask it with (no family name, no birth place, no birth date with a year, no source). The person is in the answer too. The events that took place on the same day are not a quick view: use a *Date of an event* condition.

## Go to record (`Ctrl+G`)

Every record has an **address**: `flef:` and its identifier, such as `flef:I12`. It is the one that the links of the notes use (`[Giovanni](flef:I12)`, see [Editors](editors-sources.md#note)). **Navigate > Go to record...** asks for an address and goes to the record: a person is shown in the views (and a group in the ego network), any other record is opened in its editor, as *Find record* does. You can type the identifier alone (`I12`, in any case), the address, or paste a whole link copied from a note. If the file has no such record the dialog says so.

## People list (`Ctrl+Shift+L`)

**Navigate > People list...** opens a window with everybody in the file, one person to a row: *Name*, *Birth* (date), *Birth place*, *Death* (date), *Citations* (how many citations the person, their events, attributes and relationships carry) and *Parents* (*Yes* if at least one parent is known) and *Tags* (the free tags of the person, separated by commas). Click a header to sort (a second click reverses, a third restores the order of the file); the dates are sorted by the day they are, and the people with no date come last.

- **Filter** keeps the rows where every word you type is in **any name of the person** (also the other names and the nicknames, even if the column shows only the first), a date or the birth place (capitals do not matter). It works as you type, and the **funnel** at the end of the field has the options of every search box of the lists: **Whole word**, **Fuzzy** and **All terms** (see *Search fields in the lists and boards* above).
- **No birth date**, **No parents** and **No source** keep the people that lack it; they combine with each other and with the text. *No source* uses the rules of the [Documentation coverage](sources-and-media.md#documentation-coverage) dashboard: a person is documented when they, or one of their events, attributes or relationships, has a supporting citation (a contradicting one does not count).
- **Selecting a row** shows the person in the active view and in the sidebar (a moment after you stop, so that the arrow keys can run down the list). The window stays open beside the views; `Esc` closes it.
- **Marked only** keeps the people ticked in the first column (see *Marked people* below); it combines with the others.
- **Tag** shows only the people with that tag (the dropdown lists the tags that people have; the first entry is everybody). It combines with the others.
- The list is read again every time the window is activated; the filters, the sorting and the selected person are kept.

### Marked people

The first column is a **tick box**: it **marks** the person. The marks are a set of people that lives for the session (they are not written to the file, and are forgotten when another file is opened), that you build in the list and that some commands then take as their input. The buttons at the foot of the window:

- **Mark Shown** marks everybody the filters show, and **Invert** marks the ones shown that are not marked and unmarks the ones that are (so *Mark Shown* with a filter, then *Invert*, marks the rest). **Clear** takes every mark off. The status line says how many are marked, also the ones the filters hide.
- **Mark Branch** marks, around the selected person: the **ancestors**, the **descendants**, or the **family** (the person, the partners and the children).
- **Tag Marked...** gives one or more tags (separated by commas) to every marked person. A tag stays in the file's `.meta` folder, so the commands that take a tag take them: **Tagged records** in the reports and the export of the records with a tag.
- In the export wizard, **Only the marked people** exports them and what they are linked to (offered only if somebody is marked; see [Files](files.md)).

The list shows and marks; except for *Tag Marked...* it never changes the data. People hidden by the privacy policy are not listed.

## Bookmarks

**Navigate > Bookmarks** saves a view so that you can return to it.

- **Bookmark current view...** (`Ctrl+D`) asks for a name; a name of spaces is not accepted. If nothing is loaded it says there is no view to bookmark; in a document that has no file yet it asks you to choose a file first, because a bookmark belongs to a file. If the file already has a bookmark with that name you are asked whether to replace it: two bookmarks with one name could not be told apart.
- The menu lists the bookmarks of **the open file**, oldest first; the tooltip of each gives its view and the **name** of the root.
- **Manage bookmarks...** lists them with the name and the view and root (by name). You can **Rename...** (to a name not used by another bookmark of the file) and **Delete** (with confirmation). There is no reordering, no export and no *go to* button: apply a bookmark from the menu.

**What is stored**: the name, the **type of view** (tree, Sugiyama, ego network, chronomap), the **identifier of the root record** and the creation time. For the Sugiyama graph, the *show partner* setting is stored too. **Also stored**: the file the bookmark was made in. **Not stored**: the zoom and scroll position, the selected box, the date of the chronomap, filters, the layout and the state of the sidebar.

The bookmarks of a file are kept **next to it**, in the folder named after it (`family.flef.meta/bookmarks.properties`, written through a temporary file, so that a crash does not damage it), so they travel with the file: *Save As* and *Backup* copy the folder, and when you copy, move or archive the file you take the `.meta` folder with it. Each one **belongs to the file it was made in**, because it refers to the identifier of a record and the same identifier is another person in another file: in a different file it is not listed. The bookmarks that older versions kept in `~/.familylegacy/bookmarks.properties` are brought next to their file the first time it is opened; one that is tied to no file belongs to none and is not listed (it stays in that old file). A bookmark whose root has been deleted is not applied: a message says so. Bookmarks whose root is hidden by the current privacy policy are not listed.

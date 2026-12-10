# Tools

The **Tools** menu holds the commands that look after the quality of the file as a whole.

**Entries that have nothing to work on are greyed out.** In a new file, with no record, you can create the first records (**Add Individual**, **New Place**, **Quick Entry**, **Record Entry Form**...) and open the managers of the research, but the reports, statistics, validation, backup, export and the other analyses are greyed until the file has something for them: an individual, a source, a research question, and so on, as each entry needs. The entries that act on the selected person or group are greyed until one is selected.

## Duplicates and merging

**Detect Duplicates...** finds individuals that may be the same person, and **Merge Individuals...** merges two of them (the list of candidates has its own **Merge...** button, that opens it with the pair already set). Both are explained, with the scoring and the rules of the merge, in [Finding duplicates and merging people](merging.md).

## Unconnected Trees

**Tools > Unconnected Trees...** lists the **trees** of the open file: groups of people connected to each other by a relationship, and to nobody else. A file that is one family has one tree; the others are islands, left for instance by an incomplete import or by a branch that was never linked. Each tree is told by its oldest person (the one with no known parents in it), with the number of people; the biggest is first. **Show** goes to that person. **Look for duplicates in the other trees** searches, for the selected tree, the people that may be the same as people of another tree (a link between two trees is almost always a duplicate pair), and **Compare...** opens the three-column [Review and Merge](merging.md#reviewing-the-whole-record) window for the selected pair (the person of the tree into the one of the other tree). `Esc` closes the window. The same grouping tells, after [adding a file to the open one](import.md#adding-a-file-to-the-open-one), whether the new file joins your tree.

## Validate File

**Validate File...** runs the full validation of the document and shows a report: the rules of the FLEF grammar, and the checks on the structure of the records that the grammar cannot express:

- **Circular parentage** (error): individuals who are their own ancestors through the biological child links. Each circle is reported once, naming the individuals in it (the first six), not once for each of them.
- **More than two biological parents** (error): an individual has at most two, whatever their sex; the same parent written twice counts once.
- **A sibling that is also a parent** (error): two individuals who share a biological parent are siblings, so one cannot be the biological parent of the other.
- **Two biological mothers or two biological fathers** (error): the two parents of an individual are both recorded with the same sex. The message says that either the sex of one of them or the parentage is wrong: the file cannot tell which. If the sex of a parent is missing (or *unknown*) nothing is checked.
- **A conclusion that contradicts itself**: the preferred record is not among the ones it resolves (error: the protocol says it must be). A conclusion that *disproves* and resolves fewer than two records, or has a preferred one, is a warning (the protocol says it normally should not).
- **A relationship that cannot link what it links** (error): the type is not valid between the two kinds of record (a spouse that is a group, a membership between two individuals).
- **A circular hierarchy** (error): groups that are part of each other, or places that are part of each other (administrative, geographic, ecclesiastical, judicial or cadastral). Places that succeed each other in a circle are a warning, because the dates may explain it. Each circle is reported once.
- **A circular derivation of sources** (error): sources that are derived from each other (a transcription of a copy of that transcription), and a source that is derived from itself.
- **A relationship written twice** (warning): the same type and the same role between the same two records; a couple written from both sides counts as one. Two associates with different roles (a guardian and a ward, a witness of the birth and the one born) are two relationships, not one written twice.
- **A relationship that ends before it begins** (error), between individuals or between places: every day of its end is before every day of its beginning, whatever the calendar and the precision of the dates.
- **An event nobody took part in** (warning), and a birth, baptism, death, burial, cremation or any other event of the standard types whose participants all have a role and none is the *principal*, the one the event is about (warning). If a participant has no role nothing is said: the role is optional.
- **An unusual number of principals** (warning): a marriage with only one principal, or a birth with two, as the standard event types expect (a marriage two, most other events one). It is advisory, the data may be incomplete, and a participant without a role is given the benefit of the doubt.
- **A media whose file is not there** (warning): the location is looked for on the disk. A web address is not looked for, and a relative path is looked for under the base directory (the one chosen in Settings > Appearance > Media paths, or the folder of the open file); with no base directory a relative path is not judged. It can take time on a network drive, which is why the validation runs in the background (the time it took is written in the log, at *info* level when it is 2 seconds or more).
- **A media whose file is not of the kind the record says** (warning): a file that is there is read for its first bytes, and an image that is really a PDF (or a PDF that is really an image, whatever its extension) is reported. The kind is the one of the record, or, if the record says none, the one of the extension of its location. Only the formats that the first bytes tell with certainty (PNG, JPEG, GIF, TIFF, WebP, PDF, WAVE, FLAC, MP3 with a tag, AVI, Matroska/WebM, QuickTime) are judged: anything else, an empty file or one that cannot be read is left alone.
- **Dates that cannot be right** (error), whatever the day the dates may stand for: a death before the birth; an event after the death, or before the birth, of one who took part in it (the burial, the death itself, the probate and the like may follow the death, and so may an anecdote or a commemoration); a child born before a parent (an adoptive, foster, guarded or step child may be older), or after the death of the mother, or more than 300 days after the death of the father; a union that begins before a partner was born or after they died; a membership of a group, or an attribute of an individual (a residence, an occupation), that begins before the individual was born or after they died, or ends before they were born. A date is rarely exact, so each is judged by **all the days it may stand for**: a year is a year, a decade ten years, a century a hundred, an approximate date has its margin (two years if it states none), a bounded one lies between its two days, an open one has an end missing. A problem is reported only if every day of one date is before every day of the other: a death in the 1850s is not before a birth in 1855, and a death in the 18th century is not before a birth in the 18th century. With several births (or deaths) of the same person all the days they cover are used. A date that cannot be read is not judged here. The ages (a mother of twelve, a life of over 120 years) are conventions, and are findings of the [Chronology Assistant](assistant.md), not errors of the file.
- **Source older than its event** (warning): an event of birth, baptism, christening, death, burial or cremation that cites a source dated before it. It is usually a typo in a year (in the event or in the source), but it can be right if the source was completed afterwards (a note in the margin of a register, a later annotation), so it is to verify, not an error.
- **Dates that cannot be read** (warning): a date that is not valid in its calendar (*31 February*), and a date whose calendar needs the Ephemeris plugin, which is not installed (the Chinese or the Armenian one): the second is **not checked**, and the file is not wrong; the two are in different groups of the report. They are the dates of the events, of the relationships and of the attributes.
- **A relationship with itself** (error): the subject and the target of a relationship, or of a place relationship, are the same record.
- **An identifier that does not look right** (warning): the check digit of an ISBN or of an ISSN does not match, or a URL is not well formed (RFC 3986), in a source or in one of its repository citations. A printed number can be wrong, and an old edition can predate the check, so it is never an error. See [Identifier](editors-sources.md#identifier).
- **An individual without a name** (warning).
- **A reference to a record of the wrong kind** (error): a reference that points to an existing record, but of another kind than the field expects (a spouse that is a place, a source that is an individual). Where the field accepts several kinds (an *individual*, a *group*...) any of them is right; the case of the kind is not relevant.
- **Record ids** (error): two ids that differ only in case (`abc` and `ABC`) are not allowed, and an id must match `[A-Za-z][A-Za-z0-9_-]*` (a letter, then letters, digits, underscores or hyphens).
- **A value that is not of its type** (error): a date and time (the creation date of a record, the expiry of a privacy) must be ISO 8601 with the offset from UTC (`2026-08-09T10:20:30Z` or `+02:00`; a date alone is not enough: add the time and the offset, e.g. `2026-01-01T00:00:00Z`), a version must be a semantic version (`0.2.0`), a duration ISO 8601 (`P2Y`, `PT15M32S`), a language code BCP 47 (`pt-BR`), coordinates ISO 6709 (`+45.4386+012.3352/`; the forms with the hemisphere letters are accepted too), a media location a URI (RFC 3986; a path of the file system, such as `C:\photos\a b.jpg`, is only a warning, see below), and a number an integer. A page is at least 1, and a decade is identified by its starting year, a multiple of ten. The name of the protocol in the header must be `Family LEgacy Format`.
- **A custom value that is not well formed** (error): where a field is an enumeration that allows custom text (the type of an event, of a place...), a value that is not one of the members must match `([a-z][a-z0-9_]*:)?[a-z][a-z0-9_]*` (lowercase letters, digits and underscores, with an optional prefix such as `myapp:`), so that it can later become a member of the enumeration. A custom value that is **near a member** (it differs from it by the case, the underscores or one character: `birt` for `birth`) is a **warning**: it may be a mistake. A value with a prefix is taken as deliberate.
- **A circular chain of research activities** (error): activities that are the parent activity of each other, or an activity that is its own parent.
- **Identity hypotheses on the same pair** (warning): more than one hypothesis on the same two records, whatever the order of the two; there should be only one.
- **A succession asserted twice** (error): two places linked by *merged from* or *split from* (which imply succession) and also by *successor of*.
- **A bounded or spanning date whose bounds are in the wrong order** (error): *not before* later than *not after*, or *from* later than *to*, compared as days whatever the calendar and the precision of each (an error only if every day of the second is before every day of the first). If a bound needs a calendar plugin that is not installed, the order is **not checked** (warning).
- **A cultural norm on an approximate date** (error): the cultural norm is required when the basis of the approximation is *conventional*, and not allowed otherwise.
- **A media location that is a path, not a URI** (warning): the location of a media is a path of the file system (a Windows drive, backslashes or spaces) instead of a URI (RFC 3986). The path is used as it is, but the protocol wants a URI, e.g. `file:///C:/photos/a%20b.jpg`.
- **A public privacy with a reason** (warning): the reason should be omitted when the level is public.
- **An unusual context impact** (warning): the protocol says that historic events commonly *explain*, *influence*, *motivate* or *cause*, and cultural norms commonly *explain*, *influence* or *constrain*. So a cultural norm that *motivates* or *causes*, and a historic event that *constrains*, are reported as unusual; it may be right, check that it is what the sources say. A custom impact type, or none, is never reported.

The report is **grouped by the kind of problem** ("Circular parentage (2)", "Media files not found (300)"), because a file is corrected one kind at a time and a kind with hundreds of rows must not bury the others. The groups are **closed** when the report opens, so that you first see which kinds there are and how many problems each has; click the line of a group to open or close it (what you opened stays open when the report is refreshed). The groups with errors come first, then the ones with warnings only, and in each the smaller groups before the larger. What the grammar finds is grouped by the type of the record it is about. **Show** filters the errors only, or the warnings only. Each row has its severity (an error in red, a warning in orange). A file with warnings only is valid. The structural checks always run, even when the grammar finds problems, because they do not depend on it. Each problem names the record it concerns, and the record can be opened from the report. The report **opens at once**, empty, with a progress bar and its percentage, and the problems appear when the validation is done: you see where it is and know that something is happening. The validation runs in the background, so even a large file does not freeze the window; closing the report stops it. The report is validated again, with the same bar, when you save a record you opened from it, or when you open **Tools > Validate File...** again. If the grammar file cannot be found, the tool says so and does not validate.

## Statistics

**Statistics...** is available whenever a file is open. It is computed in the background, with a progress window, and the result has three tabs. Records hidden by the [privacy](privacy.md) policy are not counted. A line at the bottom reports the number of selected rows, the sum of their occurrences and its percentage over the relevant total.

**Completeness.** A header counts the individuals, events and sources. The table counts how many individuals are missing something:

| Category | What it counts |
|---|---|
| **Without birth date** | Individuals that have no birth event (it does not check that the event has a date). |
| **Without death date** | Individuals that have no death event, the same way. |
| **Without parents** | Individuals that are not the child of anybody; any child link counts, adoptive and step ones included. |
| **Without source citation** | Individuals whose own record has no citation (citations on their events or relationships do not count). |
| **Without recorded sex** | Individuals whose sex is undetermined: no sex assertion, only unknown ones, or competing ones that nothing settles (see [the sex and the preferred assertion](editors-people.md#individual-attribute)). |

Double-click a category to list those records. A double-click opens the editor.

**Distribution.** The count of males, females and unknown, and two tables, **Top 20 surnames** and **Top 20 given names**, with the columns *Canonical*, *Variants* and *Total*. All the names of an individual count, not only the first. Names written in a similar way are **grouped**: the most frequent spelling becomes the canonical form, and a spelling that is very similar to it (an exact match, or a very high similarity of letters) is counted as one of its variants. The *Total* of a group is the sum of its variants.

**Source coverage.** *Coverage by record type* says, for every type of record in the file, how many there are, how many have at least one citation, and the percentage. *Most cited sources* lists the ten most cited; a double-click opens the source.

## Consanguinity Report

It lists the couples whose partners are related and the people who are the child of such couples. See [Kinship and consanguinity](kinship.md#consanguinity-report).

## Date tools

**Historical Date Assistant...** (which converts a date between the calendars and does the date calculations: intervals, ages, weekdays and indictions) is described in [Events and dates](events-and-dates.md#date-tools-in-the-tools-menu).

## Research Assistant

**Research Assistant...** (`Ctrl+Shift+A`) is described in [The Research Assistant](assistant.md).

## Related tools in other menus

- **Individual > Kinship Calculator...**: [Kinship and consanguinity](kinship.md).
- **Individual > Relatives...**: [Kinship and consanguinity](kinship.md#relatives).
- **Individual > Draft Story...** (next to **Edit Individual...**, from the *Standard* level of features): [A draft of the story from the facts](editors.md#a-draft-of-the-story-from-the-facts).
- **Group > Group Timeline...**, **Group > Group Network...** and **Individual > Memberships Over Time...**: [Group timeline, group network and memberships over time](group-views.md).
- **Place > Jurisdiction Timeline...**: how a place changed jurisdiction in time, in the same page.
- **Place > Place History...**: a place seen from the place itself: chronology, residents and the jurisdictions that contained it in each era.
- **Event > Historical Timeline...**: [Historical timeline and lifespan comparison](historical-timeline.md).
- **Event > FAN Network (Friends, Associates, Neighbors)...**: the people around an individual as a graph, and why two individuals are connected: [FAN network](events-and-dates.md#fan-network).
- **File > Backup...** and **Restore from Backup...**: see [Files](files.md#backup-and-restore).

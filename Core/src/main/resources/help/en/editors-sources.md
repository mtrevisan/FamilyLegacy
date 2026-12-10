# Sources, media and citations

For what all the editors share (tabs, confidence, privacy, audit) see [The record editors](editors.md). For the commands of the Source menu see [Sources and media](sources-and-media.md).

## Source

Open it with **Source > New Source...** or **Source > Manage Sources...**, or from a *Sources* tab (*Create New...* or *Add Existing...*). **Tabs:** Properties, Research, Sources, Notes, Privacy, Audit (from the standard level the Notes tab has a list of the stories above the other notes). On OK it is checked that no *Derived from* entry is this source or derives from it, and that no media is taken away from the *Media* list while an extract of the source has a media part on it (the message names the extracts: put the media back, or change their media parts first).

| Field | Meaning |
|---|---|
| **Title** | Required. A text box when the source has one plain title (the usual case: no type, no language, no variants); the **Several titles...** button next to it shows the list of the titles, each one a [name](editors-people.md#name), for a source with more than one title or a title with a type, a language or variants (a source that has them is opened with the list). |
| **Author** | The person, agency or entity that created the record (author, compiler, transcriber, abstractor, editor, or an institution, an agency, a private organization). Each entry is an [agent](#agent). |
| **Publisher** | Text. |
| **Date** | A [date field](dates.md). |
| **Place** | Where the source was made. |
| **Kind** | Editable. What the source **is**: civil registration, church register, census, deed, will / probate, court record, military record, school record, immigration, tax roll, directory, newspaper, periodical, book, cemetery record, correspondence, diary, oral, website, map, photograph, artwork, audio, video, manuscript, patent, identification, compilation (an index, transcription, abstract or compiled genealogy made from other sources), artifact. Hover over a value for its meaning; any other text is accepted. It is the *genre* of the source, not its physical form (that is the *Media Type*). The [Research Assistant](assistant.md) uses it to say what to look for in the source. |
| **Media Type** | Editable. The physical form of the source: audio, book, card, electronic, fiche, film, magazine, manuscript, map, newspaper, photo, tombstone, video. |
| **Citation** | Read only. How the citations of the source are written in the reports by the template of its kind (see [Citation forms](#citation-forms)): the footnote, the short footnote and the bibliography entry, with a locator "p. 12" as an example. It follows what you type (title, publisher, kind, media type; the author, the date, the place and the repository are the saved ones). A kind with no template says so. |
| **Identifiers** | How the source itself is identified: an ISBN, an ISSN, a DOI, a URL, a microfilm number... A source may have several. Each entry is an [identifier](#identifier). |
| **Repositories with Citations** | Where the source is kept: each entry is a repository with the [identifiers](#identifier) that say where the source is found in it (shelf mark, call number, classification number), a locator and remarks. See [Repository citation](#repository-citation). |
| **Media** | The media records (scans, photographs) of the source. |
| **Extracts** | In the **Sources** tab. The extracts of this source (the passages transcribed, summarized or translated from it), whoever cites them: *Create New...* opens the [extract](#extract) editor with the source already set. |
| **Derived from (Sources with Citations)** | In the **Sources** tab. The sources this one was made from, when it is not an original: a transcription, an abstract, an index, a copy, a compilation, or a database taken from a register or a book. See [below](#sources-made-from-other-sources). |

### Sources made from other sources

An **original** source (the register itself, a deed, a tombstone) has nothing in *Derived from*. A source that is a transcription, an abstract, an index, a copy or a compilation of something else lists what it comes from there, so that the chain from the copy back to the original is written down.

- In the **Sources** tab, **Derived from** is a list of citations, like the **Sources** tab of any other record: *Create New...* takes an existing source or creates one, and for each entry you fill in the same fields as in any [source citation](#source-citation).
- The **Locator** says where in the original the content comes from (*page 45, entry 12*) and the **Extract** the passage; both are optional.
- The **Stance** is *supports* in the usual case. Choose *contradicts* when this source disagrees with its original (a mistaken transcription, an index that gives the wrong year): the disagreement is then recorded and shows in red in Provenance.
- Below the list, a **Derivations** tree shows the whole chain at a glance: the sources this one is made from, up to the originals, and the sources made from it. It appears only when at least **3** other sources are in the chain, above or below (with fewer, the list is enough), and it shows the state saved in the file, not the changes you are making. Each line gives the title, the identifier, the locator, and *(contradicts)* in red when the derived source disagrees with its original; *(circular derivation)* marks a chain that comes back on itself (Validate File reports it). Double-click a source to open it.
- A source can derive from more than one source (a compilation of several registers), and several sources can derive from the same one.
- It is about **where the content comes from**. A book that lists other works in a bibliography, or a note that mentions another source, does not derive from them: leave *Derived from* empty and write it in the notes.
- A source cannot derive from itself, directly or through other sources (a transcription of a copy of that transcription). The editor refuses it on OK, and [Validate File](tools.md#validate-file) reports it as an error if it is found in a file.
- Several sources derived from the same original are **not independent evidence** of what it says: two indexes of one register are one witness, not two. This is why it is worth writing the original down.
- *Derived from* is separate from the **Source Type** of a citation (*original* or *derived*, see [Source citation](#source-citation)): that one is your assessment of how the evidence was used in a record; this one links the source to the one it comes from. The two can be used together.
- The imports from GEDCOM and Gramps do not fill it in, as neither format has this link.

## Repository

An archive, a library, a municipal office. Open it with **Source > New Repository...** or **Manage Repositories...**. **Tabs:** Properties, Sources (the sources kept here), Notes, Privacy, Audit.

| Field | Meaning |
|---|---|
| **Name** | The names of the repository; at least one is required. |
| **Type** | What kind of repository it is: archive, library, church, cemetery, website, collection, private collection, bookstore, government, museum, university, institution, historical society, genealogy society, funeral home, national library, national archives or prison library. Editable: you can also type your own word (lowercase letters, digits and underscores). |
| **Custodian** | Who looks after it, as an [agent](#agent). |
| **Place** | Where it is. |
| **Contacts** | The [contacts](#contact). |

## Repository citation

Every entry of the *Repositories with Citations* list of a source says where the source is kept, and how to find it there. **Tabs:** Properties, Notes.

| Field | Meaning |
|---|---|
| **Repository** | The repository that holds the source (required). The field shows its name; **right-click** it and choose **Set...** to pick another one (or to create it), **Edit...** to open it, **Clear** to empty it. |
| **Identifiers** | Where the source is found **in this repository**: a shelf mark, a call number, a Dewey or Library of Congress number. See [Identifier](#identifier). |
| **Locator** | The position **inside the source**: the page, the entry, the folio, the frame (*Page: 27*, *Entry: 45*, *Folio: 8r*, *Frame: 213*). It is not an identifier. |
| **Remarks** | Short free-text remarks. |

The list shows the repository followed, between brackets, by its identifiers.

## Identifier

How an item is identified. Four things are kept apart, and mixing them makes a source impossible to find or to tell from another one:

| What | Where it goes | Examples |
|---|---|---|
| **The kind of the source** (its genre) | *Kind* of the source | civil registration, census, book |
| **The form of the carrier** | *Media Type* of the source | book, film, fiche |
| **How the source itself is identified**: the same wherever the item is kept | *Identifiers* of the **source** | ISBN, ISSN, DOI, URL, FHL film number |
| **Where the source is found in one repository**: valid only there | *Identifiers* of the **repository citation** | shelf mark, call number, Dewey number, LCC |
| **Where the information is inside the source** | *Locator* (of the repository citation, or of a [source citation](#source-citation)) | Page 12, Entry 45, Folio 8r, Frame 213 |

An identifier has a **Scheme** and a **Value**, both required. The scheme is editable: choose one of the list, or type your own word, which is kept as written. The list offers first the schemes that suit what you are editing (the ones of a source itself, or the ones of a repository), and hovering over a value tells what it is.

| Scheme | What it is |
|---|---|
| **ISBN** | International Standard Book Number (ISBN-10 or ISBN-13). |
| **ISSN** | International Standard Serial Number, of a periodical. |
| **DOI** | Digital Object Identifier. |
| **URL** | Web address (RFC 3986). |
| **call number** | Shelf mark, archival reference or generic call number. |
| **Dewey**, **LCC**, **UDC**, **Colon**, **Garside** | The number of a library classification. |
| **FHL film**, **FHL digital folder**, **FHL Ancestral File** | The numbers of FamilySearch (the Family History Library). |
| **index card** | An index card or an entry of a card catalog. |

The editor tries to help: when you leave the *Value* with no scheme, a value that is surely one is recognized (an ISBN with a right check digit, an ISSN, a DOI, a URL). A value that fails the check of its scheme (the check digit of an ISBN or an ISSN, the syntax of a URL) is shown with a warning under the field, and it does not stop you from saving: a printed number can be wrong, and an old edition can predate the check. [Validate File](tools.md#validate-file) reports them as warnings, and the [Research Assistant](assistant.md) says which one to check. The other schemes, and the ones you type, are not checked.

Two sources with the same identifier (an ISBN written with or without hyphens, as ISBN-10 or ISBN-13; a DOI with or without its `https://doi.org/`) are probably the same source: the merge of two files takes it into account.

## Media

A record that points to a file. Open it with **Source > Manage Media...** (*New...* or *Edit...*), or from the *Media* list of a source. **Tabs:** Properties, Research, Sources (the sources that contain this media), Notes, Privacy, Audit.

| Field | Meaning |
|---|---|
| **URI** | The location of the file: right-click offers *Set* (to choose a file) and *Clear*. |
| **Kind** | image, document, audio or video. |
| **Mapping** | Editable. planar, spherical-equirectangular, spherical-UV, cubemap, cylindrical-equirectangular horizontal, cylindrical-equirectangular vertical. Only the images of 360 degrees need it, so the row is behind **More...** (it is shown at once for a media that already has a mapping other than planar). |
| **Description** | Free text. |

**Where Used...** lists every record that uses the media (as a media of a source, in a media part of an extract, as a preferred image or in the *Media* list of an individual, group, place, event or repository, and so on); double-click a line to open that record's editor. It is disabled while the media is new. **View in Folder** opens the folder that holds the file, with the file selected. Deleting a media removes it from all those places (a media part of an extract that cited it is removed too; if the extract is left with neither a media part nor a text, which an extract needs, it is kept and a message names it, so that you give it a text or delete it), and merging two media makes them all point to the one that is kept.

URI and kind are required. The mapping is only for an image, a document or a video: it cannot be given for an audio. The field always shows the location whole; how it is *shown* in the lists is a preference, see [Preferences](preferences.md#media-paths).

**View...** opens the image at full size (disabled while the media is new, and for a file that is not an image). It is also opened by double-clicking a thumbnail in the *Images* strip of the editors that have one. See [Regions of an image](#regions-of-an-image).

### Regions of an image

A **region** is a part of an image that says who is in it: a face in a group photograph, the couple in a wedding picture. A region is not a record of its own and nothing is cut out of the file: it is the **crop** that an individual has on the media, either in a *Media* citation of the individual (*Edit Crop...* on its *Media* list) or in its preferred image. Individuals with the same crop share a region (the two people of a couple photograph), and regions that overlap (a face inside the group it belongs to) are told apart by their size. A citation with a crop is a region of its individual whatever its caption says; a citation without a crop (the whole image) is not. The crop dialogs of an individual (*Edit Crop...* on its *Media* list and on its preferred image) say it under the image. Crops are in pixels of the image, like all crops. Because the regions are the crops of the individuals, deleting or merging individuals takes care of them with no further step.

In the viewer:

- All the regions are drawn over the image. The check box **Show regions** hides them (useful on a crowded photograph) and shows them again; it is disabled when the media has none.
- The mouse over a region lights it and shows who is in it. Where regions overlap the list has all of them, the smallest first.
- A region that is the **portrait** of one of its people, that is, the preferred image of that individual is this media cropped to this region, has a small bust in a blue circle at its top right corner, and its line is thicker if the region is too small for the circle. The list says whose portrait it is ("Anna Rossi (portrait)").
- **Click** a region to open the editor of the person. If more than one person is under the point, a small menu asks which one.
- **Ctrl + wheel** zooms, **Ctrl + drag** moves the image, **right click** fits it again. A document with pages (a PDF, a multi-page TIFF) is browsed page by page with the **Page** spinner or **Page Up** / **Page Down**, each page with its own regions (the page of a crop is the one chosen in its *Edit Crop...* dialog; a PDF is shown as there, at 150 dpi); the pages are drawn in the background, so the viewer does not freeze on a big file.
- **Esc** closes the viewer; the editor of a person opened from it closes first, with its own Esc.

To go from a person to its images, and the other way round:

- The dossier of a group has a **Media** section too (the media the group cites and its preferred image); the crop of a group tags nobody, so it only says whether a media is the group's portrait. The dossier of an individual has a **Media** section: the media that the individual cites and its preferred image, each with how many regions the individual is tagged in and whether it is its portrait. The number in the header is how many media the individual has.
- In the *Media* list of an individual (on the *Sources* tab), right-click an item and choose **View...** to open its image at full size. The same item is in the *Media Parts* list of an extract.
- In **Source > Manage Media...** **Media of...** shows only the media of one individual or group (the ones it cites and its preferred image; it works together with the search field, and **Show all media** goes back to the whole list). The column **People tagged** counts the individuals tagged in each media, and **View...** opens the selected one. The count is how many people have a crop on the media, whoever else cites it.

## Cite a new source

The short way, from the menu (right-click) of the **Sources** list of any record, or by pressing **Insert** on the list: **Cite a New Source...** asks only for

- the **Title*** of the source;
- the **Locator**, where in it (*Page: 143, Entry: 17*); it may be left empty;
- the **Repository**, where it is kept (optional): a name, or **Choose** one of the file. If the file already has repositories with that name you are asked which one to use, or whether to create a new one; a name is never matched silently.

On **OK** the source is created (with its title, and the repository if it is new) and cited by the record, with the stance *supports*. Nothing is written if you cancel, and if the editor of the record is cancelled afterwards the new source and repository go away with it. The source is an ordinary one: open it later (**Edit Record...**) to add the author, the date, the kind, the media, other titles. Use **Create New...** instead when you need those at once, or the *evidence*, the *extracts* or another stance.

## Cite on several records

The same register often proves the birth, the baptism and the parents of a person: cite it once on all of them.

- In the **dossier** (the sidebar) tick the rows with **Ctrl+click** (a ticked row is blue; Ctrl+click again to clear it; only events, attributes and relationships can be ticked), then right-click one of them and choose **Cite on Several Records...**. With no row ticked the menu on a row starts with that row.
- The dialog asks for the **Source** (right-click to pick one of the file; a title that is typed is looked for among the sources and you are asked which one is meant, or a new source with only that title is made) and the **Locator**, and lists the events, attributes and relationships of the person with the ticked ones checked (**All** and **None** help). On **OK** one citation is put on each checked record, with the same source and locator and the stance *supports*; it is **one undoable step**, and the status line says how many records got it. A record that already cites the same source with the same locator is left as it is. The copies are independent: edit each one afterwards (extracts, evidence, stance) like any other citation.
- In the menu of the **Sources** list of a record, **Copy Citation** keeps the selected citation (with its extracts and evidence qualifiers) and **Paste Citation** adds a copy of it to the list of another record, to be saved with that record's editor.

## Citation forms

The reports write a citation of a source of a known kind from its fields, by a template with three forms: the **footnote** (the citation where the fact is told), the **short footnote** and the **bibliography entry**. The common templates are for the families *book* (book, compilation), *register* (church register, civil registration, cemetery record), *census*, *certificate* (deed, will / probate, court record, military record, school record, immigration, identification), *website* and *manuscript* (manuscript, diary, correspondence); a source with no kind takes the family its media type says (book, electronic, manuscript). A source of any other kind is written as the reports always did (its title and the locator).

The **Citation** line of the source editor shows the three forms for the source. To change a template, or to add one for another kind, write the file `citation-forms.properties` in the folder of the preferences (next to `preferences.properties`; it is read again when it changes):

```
cite.book.footnote=[{author}, ]*{title}*[ ({place}: {publisher}, {year})][, {locator}].
cite.book.short=[{author}, ]*{title}*[, {locator}].
cite.book.bibliography=[{author}. ]*{title}*.[ {publisher}.][ {year}.]
cite.oral.footnote=Told to the family: {title}[, {date}].
```

The key is `cite.<kind or family>.<form>`, the form is `footnote`, `short` or `bibliography`; a form you do not give is the common one of the family. In a template `{author}`, `{title}`, `{publisher}`, `{date}`, `{year}`, `{place}`, `{repository}` (the first repository of the source) and `{locator}` (only in the two footnotes) are replaced by the fields of the source; `*text*` is italic; **a part between square brackets is written only if the fields in it are known** (a part inside another counts apart), so a source with no publisher has no empty parentheses. In the *Author and year* style the bibliography entry has the year with its letter (`1850a`). There is no editor for the file yet.

## Source citation


Every entry of a *Sources with Citations* list is a citation: it ties an assertion to a source. **Tabs:** Properties, Privacy.

| Field | Meaning |
|---|---|
| **Source** | The source cited. |
| **Locator** | Where in the source: volume, page, entry. The [Source Citation Assistant](assistant.md#the-source-citation-assistant) can build it. |
| **Extracts** | The parts of the source that you quote or point to: see [Extract](#extract). |
| **Stance** | *supports* or *contradicts*: how the citation relates to the assertion. A citation that has none starts as *supports*, which is almost always the case. |
| **Evidence** | The [evidence qualifiers](#evidence-qualifiers). |

The source and the stance are required. To cite a source that is not in the file yet, in one step, use **Cite a New Source...** in the menu of a *Sources* tab: see [the quick citation](#cite-a-new-source). Every extract in the list must belong to the source cited: if you change the source, the editor refuses OK until you remove the extracts of the other source.

The **Extracts** list (right-click, or `Ins` and `Del`):

- **Create New...** opens the [extract](#extract) editor for a new extract of the source cited (choose the source first: the extract belongs to it, and its *Source* cannot be changed there).
- **Add Existing...** lists the extracts of the source cited that the citation does not reference yet, so that one transcription can be cited by several records.
- **Edit...** opens the extract. An extract is a record of its own: a change is seen by every citation that references it.
- **Remove** removes only the reference: the extract stays with its source.

The extracts created from a citation that you then cancel are discarded.

## Extract

What a source says, kept once and cited as many times as needed: a transcription, a translation, a summary or an excerpt, and the parts of the media where it is (a page, a region of an image, a segment of a recording). An extract is not evidence by itself: the citations that reference it are. Open it from the *Extracts* list of a [source citation](#source-citation). **Tabs:** Properties, Privacy, Audit.

| Field | Meaning |
|---|---|
| **Source** | Required: the source the extract belongs to. It is fixed when the extract is created from a citation, and it cannot be changed once a citation references the extract. |
| **Media Parts** | The media of the source where the passage is: an image with an optional crop, a page of a document (with an optional crop), or a segment of an audio or video recording. |
| **Text** | The text of the passage. For a *summarized*, *translated* or *normalized* extract it is written in **Markdown**, with the same toolbar, keys and **Preview** tab as a note (the reports show its bold, italic and links; a citation writes it in one line). For a *verbatim* extract, or one with no type, it is **plain text**, with no toolbar: the marks of Markdown (`*`, `_`, `[`, `#`, the line breaks) would change a transcription, so every character stays as it is in the source. The editor changes as soon as you change the **Type**. |
| **Type** | How the text relates to the source: *verbatim* (exactly as written) (plain text), *summarized*, *translated* or *normalized* (same language, regularized spelling, expanded abbreviations). |
| **Locale** | The language of the text. |
| **Remarks** | Short free-text remarks about the extract. |

At least one of media part and text is needed. A media part must be a media of the source: if it is not, on OK you are asked whether to add it to the *Media* of the source (answering no goes back to the editor).

Deleting a source (from **Manage Sources...**) deletes its extracts too, and removes the citations of the source and the references to its extracts. Files written before the extracts became records are converted when they are opened: each extract of a citation becomes an extract of the source cited (identical extracts of the same source become one).

## Evidence qualifiers

A citation (and a cultural norm) can say how good the evidence is, with three optional combos:

| Qualifier | Values |
|---|---|
| **Source Type** | *original*: the first recording of the information (the register itself). *derived*: a copy, a transcription, an abstract, an index of an original. |
| **Info Type** | *primary*: the informant had first-hand knowledge (a father giving the birth date of his child). *secondary*: second-hand knowledge (someone reporting a birth he did not witness). *undetermined*: the informant, or how they knew, is not known. It depends on the informant, not on whether the source is original. |
| **Evidence Type** | *direct*: the information states the assertion outright. *indirect*: it implies it (an age at death implying a birth year). *negative*: the assertion is inferred from an absence (no entry where one would be expected). |

**Research > Evidence Qualifiers...** reports how they are distributed in the file, see [Research](research.md#evidence-qualifiers).

## Place citation

The **Place** field of many records is a place citation: the **Place** itself (required), an **Original Text** (the place as the source writes it) and a **Confidence**, plus a **Sources** tab. The place is shown by its name in the Properties tab; **right-click** the field and choose **Set...** to pick another place (or to create one), **Edit...** to open it.

## Note

Open it from a **Notes** tab. **Tabs:** Properties, Sources, Privacy, Audit.

A note is mostly a paragraph, so the editor opens with the **Text** alone. Everything else (title, kind, MIME type, locale, translations, and the Sources, Privacy and Audit tabs) is behind the **More…** button. A note that already has any of them opens with them in sight. A *story* shows its **Title** next to the text (its kind is the one of the list it was created from), and keeps the rest behind **More…**.

| Field | Meaning |
|---|---|
| **Title** | Optional. |
| **Kind** | What the note is for. Blank or *general*: an ordinary note. *research*: working material of the research (reasoning, findings, comments). *story*: narrative prose meant to be read and published (a biography, a family tradition, a migration, a military service, an oral history), which is not evidence. The kind lets the views and the reports tell the narrative notes from the technical ones. |
| **Text** | The note (required). Markdown is supported, with two special links, shown below. |
| **MIME Type** | The media type of the text and of its translations: *text/plain* (the default: a note with none is plain text), *text/markdown* (preferred for stories and rich notes) or *text/html* (for imported content, or written in a WYSIWYG editor); no other value. A new note is *text/markdown* (the editor writes Markdown, and a story is formatted in the reports only if it says so). It only tells the reports how to read the text: a *text/html* note has its tags removed, anything else is taken as it is. The editor and its Preview always work in Markdown, whatever the type. When you press **OK**, the editor asks first if the text looks like HTML and the type is *text/markdown*, or the text looks like Markdown and the type is *text/html* (a text that has both is left alone); answer *No* to go back and change the type. |
| **Locale** | The language of the note. |
| **Translations** | Translations of the note, each with its text and an optional locale. |

**Writing the text.** The text (and the text of a translation) has a toolbar above it and two tabs below it, **Edit** and **Preview**. The toolbar buttons write the Markdown for you: **H…** (a menu with the headings 1 to 6; they have no key, `#` to `######` are written as any other text), **B** (bold), **I** (italic), **S** (strikethrough), `</>` (code), **•** (bulleted list), **[x]** (task list), **1.** (numbered list), **“** (quote), **—** (horizontal rule: a `---` line after the current one, with the cursor below it), the grid button (a table: a grid of cells opens under the button, move the mouse (or the arrows) over it to mark the rows and columns, the first row being the headers, and click or press `Enter` to write the table after the current line, with the first header selected; `Esc` closes the grid), the picture button (an image: a menu opens under the button. *A media record of the tree*: the search of the media records opens, and `![description](flef:M12)` is written, with the description of the record (or the selected text, if any); it is a link to the record, so it follows the record when the files are merged, and the reports put the picture of its file in a story. *A file of this computer*: the file chooser opens, and `![name](path)` is written with the path of the file, that is seen only on this computer, and in a story only if the file is there; with no media record in the file the file chooser opens at once), **[^]** (a footnote: the reference `[^1]` is written after the selection or at the cursor, and its note `[^1]: ` at the end of the text, with the cursor after it to write the note; the number is the next one free; in the Preview the references are small numbers that go to the notes, listed at the end, and the notes have a sign that goes back; in the reports the references are small numbers that link to the notes, listed in a *Footnotes* section at the end of the report, and the numbers of the notes link back), **[@]** (the citation of a source: the search of the sources opens, and a link to the record of the chosen source is written, `[title](flef:S12)`, with the title of the source, or with the selected text if any, and the cursor after it; it is the link to a record, so it follows the source when the files are merged; in the reports the citation is followed by its number, `[1]`, and the sources the notes link to are listed, with their numbers, in a *Bibliography* at their end), `[ ]( )` (a link; select an address first and it becomes the address of the link) and, when the note can link records, `[ ](flef:)` (a link to a record: it opens the menu described below). With text selected a button works on it (a command on lines works on every line the selection touches); with nothing selected it works at the cursor. The same button a second time takes the formatting away: bold on a bold text makes it plain, and a heading of the level it already has becomes a normal line. Every command has a key, shown in the tooltip of its button (see [Keyboard shortcuts](shortcuts.md#the-text-of-a-note)). In a list, `Enter` starts the next item (the next number in a numbered list) and, on an empty item, ends the list; `Tab` and `Shift+Tab` indent and outdent an item. The **Preview** tab shows the text as a report will show it (headings from `#` to `######`, also underlined with `===` or `---`; **bold** and *italic* with asterisks or underscores, `~~strikethrough~~`, `==highlight==`, `^superscript^`, `~subscript~`, code (inline, fenced with backticks or `~~~`, or indented by four spaces), quotes, lists (bulleted, numbered with `.` or `)` and starting from the number of the first item, task lists with a check box, a paragraph in an item after a blank line), definition lists (`Term` and `: definition`), tables with the alignment of the columns, rules (`---`, `* * *`), links (`[text](address)`, `<address>`, an address alone, and `[text][id]` with `[id]: address` apart), images, footnotes, math between dollars (`$$ ... $$`, LaTeX; shown as code here, typeset in the reports), emoji codes (`:smile:`), a break of the line (two spaces or a backslash at the end of a line), the HTML tags `<b>`, `<i>`, `<u>`, `<s>`, `<sub>`, `<sup>`, `<br>`, `<mark>` and a few more; the comments, `<!-- -->` and `%% %%`, are not shown); it cannot be edited (the toolbar is part of the **Edit** tab). Each command is one step of Undo for the typing it does (`Ctrl+Z`; a command that changes selected text may take two).

**A transcript of a recording (oral history).** A time written between square brackets before a sentence, `[00:12:30]` (hours, minutes, seconds), `[12:30]` or `[12:30.5]`, ties the sentence to that time of an audio or video recording. `Ctrl+click` (`Cmd+click` on a Mac) on the sentence, in the text, or a click on the time in the **Preview**, opens the recording at that time. The recording is the first audio or video file among the media parts of the extract and, after them, the media records linked in the text (`[the interview](flef:M12)`), so a story needs such a link. The program has no player of its own: the recording is opened at the time with **VLC** or **mpv** if the computer has one (in its usual folder or on the `PATH`); with none of them the default player of the computer opens the file from the start and a message tells you the time to go to. It works in the text of a note and of an extract (also a *verbatim* one, which has no Preview: use `Ctrl+click`).

The two special links of the note text:

```
[text](flef:<ID>)           a reference to a record
[text](flef:confidential)   data to be treated as confidential
```

When you type `flef:` after the text of a link in the text of a note (or of a translation), that is after `[text](`, a small menu appears under the cursor (not for a `flef:` written elsewhere): **Choose a record...** opens the search of records and writes the identifier of the one you pick after the colon, and *confidential* writes the confidential marker; in both cases the closing parenthesis is added if the link has none. The `Up` and `Down` arrows move between the two entries, `Enter` takes the one selected (the first at the start) and `Esc` closes the menu; if you go on typing, the menu goes away.

The second one is dropped, text included, from the FLEF export and from the reports when a privacy policy hides confidential data (with *Show all* the export is unchanged and the reports write only its text), but not on screen: do not rely on it alone to keep something private. See [Privacy](privacy.md#the-confidential-marker-in-notes).

## Agent

Used for the author of a source and the custodian of a repository. The **Type** is *agent* (then you choose an individual or a group) or *text* (then you write the name as free text). The chosen kind must be filled in.

## Contact

A contact of a repository. **Tabs:** Properties, Privacy, Audit.

| Field | Meaning |
|---|---|
| **Value** | The address, number or link (required). |
| **Type** | blank, email, phone, mobile, fax, website, blog, social, postal, messaging. |
| **Name** | Names for the contact, each with variants. |
| **Note** | A remark. |

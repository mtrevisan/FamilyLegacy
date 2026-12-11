# Files

The **File** menu holds everything that concerns the whole document.

## Creating, opening and saving

**There is nothing to save by hand.** Every change you make is written to the file of the document by itself, a fraction of a second after you make it (and the same for an undo and a redo): the file is always what you see, so there is no *Save* command and no question about unsaved changes. If the file cannot be written (the disk is full, the file is locked) a message says so once, and the application tries again at the next change.

The **title of the window** names the open file (`tree.flef - Family Legacy`), and at the right end of the toolbar a small label tells whether what is in memory is on the file: **Saved**, **Saving...** (the latest changes are being written) or, in red, **Not saved** (the file could not be written, or no file was chosen for the document). **The first time in a session that the application overwrites a file it did not write itself, it keeps the previous version** next to it, as `tree.flef.bak` (the copy of an older session is replaced): opening a file and editing it never loses what was there. A file you create, save as or import is not copied.

- **New file...** (`Ctrl+N`) asks where to create the file of the new document, writes it and opens it. The file has no record yet, but it has the **header** that the FLEF format requires in every file (the name and version of the format, the application that wrote it and the date); **File > File Properties...** and the header editor show it. If you cancel, nothing changes.
- **Open file...** (`Ctrl+O`) opens a `.flef` file or a compressed `.flefz` one (the chooser lists both, or either type alone; the form is recognised by the content, so nothing else changes). Record kinds, field names and the values of the fixed lists (such as a name type) are read in capitals or lowercase alike, and are written in lowercase. While the file is read, a progress window is shown (`Esc` abandons the opening and leaves the open document as it is); if the file cannot be read, or is not a valid FLEF file, an error says so. A file that can be read but does not follow the format exactly opens with **one window that lists the problems** (the first ten): a header that is missing, repeated or not the first block, a field with an empty value (ignored), text after a closing brace or after the opening `"""`. A file with **no header** gets the header of a new file, and a lower **protocol version** is raised to the current one (a higher one is never lowered). A creation or update **date and time** written as a plain date (`2026-01-01`) or without the offset from UTC is completed (`2026-01-01T00:00:00Z`; a missing offset is taken as UTC), and the window tells how many were changed. A line that has text after a closing brace is refused with the number of the line: move the text to a new line. A file written by a **newer version** of the format is opened too: the window says so, and the fields this program does not know are kept unchanged when the file is saved. If **an id is used by more than one record** (or by ids that differ only in capitals) the window asks whether to **open anyway** or **cancel**, and Cancel is the default: the earlier record of a repeated id would be lost as soon as the file is written back, so fix the file first (in a text editor) if you can.
- **Open Recent** lists the files opened lately (the last ten, the most recent first). A file is in the list once, however its path is written; two different files with the same name are shown with their folder. **Clear list** empties it. A file that is not there any more (moved, renamed or deleted) is not opened: a message says so and asks whether to **remove it from the list**.
- **Save as...** (`Ctrl+Shift+S`) writes the document to another file, which **becomes the file of the document**: the changes are saved to it from now on, and the previous file stays as it was last written. Use it to make a branch of your work (for a copy that does not change the document, use **Backup...**). The `.flef` extension is added if you do not type it; the file chooser has two types, **FLEF files (*.flef)** and **Compressed FLEF files (*.flefz)** (the compressed form is a gzip of the same text): the one you choose decides the extension added, and a name you type ending in `.flefz` is compressed too. Save then keeps writing the file in the form it has. You are asked before an existing file is overwritten. See [One folder for each project](files.md#one-folder-for-each-project) for the *Create a folder for this project* box of the file chooser.
- **File Properties...** shows the file (when saved), its size, its last modification date, whether it can be read and written, its encoding and the statistics of what it contains (the number of records, and the number for each type). The text is in the language of the application and can be copied to the clipboard.
- **Exit** (`Ctrl+Q`) closes the application. The close button of the window does the same. Before closing, anything still waiting to be written is written, without asking.

Before an operation that replaces the document or closes the application (New, Open, Open Recent, Exit or the close button of the window, Import, Restore) what is still waiting is written, so nothing is lost. If that write fails you are told, and asked whether to go on anyway (the changes would be lost); answering *No* stops the operation.

**The one document with no file** is the empty one the application starts with. At your first change you are asked where to write it, with the option of a folder of its own, and from then on it is saved like any other (nothing is asked when the application starts, so the start page comes first). If you cancel that choice, a message tells you that the changes are only in memory (it is shown once; *Save as...* chooses a file at any time), and the document stays in memory only; when you close it, or open another file, you are asked whether to choose a file (*Save*), lose the changes (*Discard*) or give up (close the question with `Esc`).

A file can be plain text or compressed (the application recognises it), and is always read as UTF-8. **Saving is safe against interruptions**: the data is written to a temporary file in the same folder, forced to the disk, and only then moved over the real file, so a full disk, a crash or a locked file leave the previous version intact (the temporary file is removed). **Saving, exporting, backing up and restoring from an archive can be abandoned**: `Esc` (or the close button) in the progress window stops the operation at its next step and removes what it had written, so no half-written file is left; a file that was being replaced is untouched. Because every change is written over the file, backups are the way to keep older versions: see [When something goes wrong](troubleshooting.md#before-anything-else).

**File > Save Tree as...** draws a family chart on a page of its own, as a **PDF** or an **SVG** image: the file chooser has both types, changing the type changes the extension of the name, and an extension typed by hand decides. What is on the screen does not matter: the chart is built from the file. A window asks:

- **which people**, the same choices as the export of a part of the file: the **family around** the selected person, **only the people with a tag**, **only the marked people** (see the People list) or **only the people of a saved search**. A tag, a mark or a search draws exactly those people, one row for each generation among them (a parent above a child, even if the people between them are not in the set), with the partners if asked; the generations and the collaterals below are for the family around a person;
- the **generations of ancestors** and of **descendants** (each has an **All** box), for the family around a person;
- the **collaterals**: none (only the direct line), the brothers and sisters of the person and of each ancestor (aunts, uncles, great-aunts...), or those with their descendants (cousins, nieces and nephews...);
- whether to include the **partners** of the people drawn and, one step further, the **parents of the partners** (the in-laws);
- for a PDF, the **paper**: one page as large as the chart, or A4, A3, A2 or Letter. A chart larger than the paper is cut in tiles at its true size, each repeating a strip of the previous one, with corner marks and the position of the tile (*r1-c2*: row 1, column 2) at the bottom.
- the **boxes**: name and dates, or the name only (compact); the identifier after the name, and the Ahnentafel number of the ancestors (1 the person, 2 the father, 3 the mother, 4 and 5 the father's parents...);
- for a PDF, the **font**: *Automatic* (Noto Sans, or Arial, taking the letters they lack from the other fonts of the `fonts` folder) or one of the system. It is the same font that the reports remember; if the extra fonts are not installed a note and a **Download Fonts...** button are there.

The generations are rows, and inside each row the boxes (and which partner of a couple is on the left) are ordered so that the lines between a row and the next cross as little as possible (a very large chart may keep a few crossings: the search stops after a fixed amount of work). the ancestors above the person, the descendants below, each couple side by side. A person who is an ancestor by two lines is drawn once, with two lines. The names are text in both formats; the letters that join or reorder (Arabic, Hindi, Bengali) come out in their isolated form in the PDF. The file is written while a progress bar shows how far it is.


## One folder for each project

Keep each family tree in **a folder of its own**, for example `Rossi family/rossi.flef`. Next to the file the application keeps a folder named after it (`rossi.flef.meta`; the same folder serves `rossi.flefz`) with what belongs to that file but is not genealogy: the tags, the bookmarks, the findings you ignored in the Research Assistant and the person and view you left the file on (the next time, the file opens there). The images of the media fit in the same folder; the backups are better kept in another one (see [Backup and restore](files.md#backup-and-restore)). Then **copying, archiving or sending the folder takes everything together**; a `.flef` file sent alone arrives without its tags, bookmarks and ignored findings.

The file chooser of *Save as...*, *New* and of the import has a box, **Create a folder for this project**: with it the file is saved as `name/name.flef` inside the folder you chose (the choice is remembered). If you do not use it and the folder already holds other `.flef` files, the application tells you once and offers to save the file in a new folder. Nothing obliges you to: files kept together in one folder work, each with its own `.meta` folder.

## Importing from other programs

**File > Import...** converts data from another format into a new FLEF file; there is one entry for all the formats, and the program recognises the format from the file you choose:

- **GEDCOM** (versions 5.5, 5.5.1 and 7; the version is read from the file itself).
- **Gramps XML**.

This import never merges into the open document (to add another file to the open one, see **File > Import into This File...** below). After the conversion you choose where to save the new FLEF file; it is written and then opened as the current document. If you cancel that choice, the import is discarded and nothing changes.

**The import replaces the open document**, whose changes are written first, as with New and Open. What is kept, converted and dropped for each structure is in [Importing from GEDCOM and Gramps](import.md).

## Importing into This File

**File > Import into This File...** adds another file (FLEF, GEDCOM or Gramps) to the open document: what the two have in common is united, what is new is added, and a window tells before anything is written whether the people of the other file join your tree or stay in branches of their own. The new people are tagged *Imported on <date>*, and the whole addition is one step of the history (**Undo** takes it back). See [Adding a file to the open one](import.md#adding-a-file-to-the-open-one).

## Exporting to GEDCOM and Gramps

**File > Export** has one entry for **FLEF** and one for each other format: **GEDCOM 5.5.1**, **GEDCOM 7.0** and **Gramps XML**. **FLEF is the only lossless format**: it is what the program works with, and everything is kept. GEDCOM and Gramps are **best-effort**: they have no place for part of what FLEF holds, so the export is a copy for another program, never a replacement of the file. Keep the FLEF file as your master copy.

Each of the other formats is an add-on, like the importers. If one is not installed its entry is greyed out, and the tooltip of the entry tells that the plugin for that format is missing.

The export opens a window that asks:

- **What to export**: the **whole tree**; **only the records with a tag** (choose the tag; people, families and everything they refer to come along); **only the individuals of a saved search** (a search saved in [Advanced search](searching.md): its members are computed when you export, so the export follows the data, and what they are linked to comes along; offered only if there is a saved search; the same for the tags and for the selected person); **only the marked people** (ticked in the [People list](searching.md#marked-people); offered only if somebody is marked); or **the selected person and the relatives** (the ancestors, the siblings, the descendants, and the partners of the person and of the descendants, with the events, places, sources and media they use).
- **Privacy of the living people**: the policy that hides restricted and confidential data (the current policy of the views is proposed). The records and data it hides are not written.
- **Include the media**: whether the media records (with the address of the file, never the file itself) are written.
- **Sources**: *not exported*, *sources and citations*, or *sources, citations and extracts* (the transcribed text of the extracts is written in the citations).

Then you choose the file; the `.ged` or `.gramps` extension is added if missing, and you are asked before an existing file is overwritten. A progress window is shown while the file is written; `Esc` abandons the export and leaves no file. The open document is never changed.

**Example: send the Rossi branch to a cousin who uses another program, without the living people.**

1. In [Advanced search](searching.md#advanced-search-ctrlshiftf) make a search *Name* `rossi`, and **Save...** it as *Rossi*.
2. **File > Export > GEDCOM 5.5.1**. In **What to export** choose **Only the individuals of the saved search** and pick *Rossi* in the list.
3. Set **Privacy of the living people** to *Hide Restricted and Confidential* (the possibly living people are not written), leave **Include the media** off if the cousin does not need the pictures, and **Sources** on *sources and citations*.
4. Choose the file (`rossi.ged`). A summary says what was written and what the format could not hold.

If the tree grows and more Rossi are added, export again: the group is computed at the moment of the export.

**At the end a summary shows what was kept**, one line for each kind of record, for example *Individuals: 100%*, *Sources: 95%*, *Research Questions: unsupported (12 not written)*, and the categories that you chose not to export (*not exported (as chosen)*). Below it come the warnings that explain the loss: what the privacy policy left out, contradicting citations (the formats have no way to say that a source disagrees), variants and cultural norms of names, crops and captions of the media (a crop is written to Gramps only when the image file can be read, because Gramps keeps it in percent), identity hypotheses (Gramps cannot say them), dates in a calendar the format does not have (written as a phrase or in a note), step relationships, relationships that are not family ones, and groups that are not families. **Nothing is dropped silently**: what has no equivalent is either listed there or written in a note.

How the main structures are converted:

- **Families.** FLEF stores relationships between pairs of people; the export builds the families from them (parents of a child, couples, marriage events). A child's birth, adoptive or foster relationship is written as the pedigree of the child in the family.
- **Events and attributes.** The events with an equivalent are written with their own tag, the others as a custom event. Attributes with an equivalent (occupation, residence, education...) are written as such; in Gramps the ones that Gramps keeps as events become events with a description. Other attributes are written as facts or attributes with their type.
- **Dates.** Exact, approximate, calculated, estimated, before, after, between and from-to dates are all kept, with the Gregorian, Julian, Hebrew and French Republican calendars (in Gramps also the Islamic, Persian and Swedish ones) and the dual year. A date of a calendar the format does not have is written as a phrase.
- **Places.** The hierarchy is written as a comma-separated name in GEDCOM and as places with their parents in Gramps, with the coordinates.
- **Sources, citations, repositories, media.** Titles, authors, publishers, repositories with their call numbers, the locator of a citation (the page) and the notes are kept. The confidence of a citation is written in Gramps (primary and direct evidence is *high*), and has no equivalent in GEDCOM.
- **Research** (questions, activities, tasks, conclusions, hypotheses) and the **historical and cultural context** are not exported: they are listed as *unsupported*.

## Finding the file on the disk

**File > Show in Folder** opens the folder that holds the file of the open document, with the file selected where the system allows it. Next to it you find the `.meta` folder (tags, bookmarks, ignored findings), the backups you saved there and, if you keep them there, the media. It is disabled for a new document that has not been written to a file yet.

## Backup and restore

- **Backup...** saves a copy of the document, with a progress window, as Save does (`Esc` abandons it and removes the partial file). The name is pre-filled with the file name and the date and time, so successive backups do not overwrite each other. A backup does not change the open document, and it is written as it is, without validation: if the document has errors they are kept, which makes a backup useful to recover from a bad edit. Two formats:
  - **Project backup (`.zip`)**, the default: one file with the FLEF file and the `.meta` folder next to it (tags, bookmarks, ignored findings); nothing to forget when you copy or send it. The box **Include the media files** puts the **local** media files in the archive too (it can be large, so it is off by default and your choice is remembered); media whose file cannot be found and media that are remote addresses are not included, and the message at the end says how many.
  - **FLEF file (`.flef`)**: only the file; the `.meta` data is written beside it.

  The FLEF file is written from what is in memory, not copied from the disk, so it is complete even if an automatic save is pending. If you choose the folder of the project itself you are told that a copy next to the original does not protect you from the loss of the disk, and asked whether to choose another folder.
- **Restore from Backup...** takes a `.zip` or a `.flef` file.
  - A **`.zip`** is extracted (`Esc` in the progress window abandons it and removes the files already extracted) into a **new folder** named after it, inside the folder you choose (it must not already hold anything), and opened: *your open document is not replaced*, so nothing is lost and nothing is overwritten. The tags, bookmarks and ignored findings come with it. If the archive has the media, they are extracted into the `media` folder of the new project and the media records are linked to them; without them the records keep their original location.
  - A **`.flef`** file (plain or compressed, as with Open; a progress window is shown while it is read, and `Esc` abandons the restore) *replaces the open document with it*. For this one, you are asked to confirm, and the confirmation says that the content of **the file of the open document** is replaced too, because the restored data is saved like every change: make a backup of the current content first if you may need it. This cannot be undone, and the undo history is cleared. A document that has no file is asked where to be written.

## Text blocks in the file

A value that has line breaks, or that would be read wrongly on one line (it is empty, starts or ends with a blank, starts or ends with a brace), is written between triple quotes (`"""`). Inside them the common indentation and the blanks at the end of each line are removed, and these escape sequences are translated back: `\\` (a backslash), `\"` (a quote), `\n`, `\r`, `\t` (tab), `\s` (a space), `\f` (form feed), `\b`, `\u` followed by four hexadecimal digits (the character with that code), and a backslash at the end of a line (the line break is removed). The program writes `\s`, `\t`, `\f` or `\u` + four digits for the blanks at the end of a line, so that they are not lost; a `\u` + four digits written by hand in a text block is decoded in the same way. An unknown escape is left as it is.

## Checking a file

**Tools > Validate File...** runs the full FLEF validation on the document and lists the problems, each one linked to the record it concerns. See [Tools](tools.md#validate-file).

## Privacy

Records can carry a privacy setting, and **View > Privacy** decides what the views show. See [Navigating the tree](navigating.md#privacy).

# Privacy

Privacy answers one question: *which records must not be shown to somebody else?* It is meant for living people, for sensitive data and for material that is under copyright or under the licence of an archive. It works in two places: what the **views** show, and what a **report** or an **export** writes.

**Privacy is not security.** The file on disk is always complete and in plain text, and the editors always show everything. Only the views, the reports and the FLEF export filter.

## The privacy of a record

Every record can have a **Privacy** tab (see [The record editors](editors.md#privacy)) with:

- **Level**: *public*, *restricted* or *confidential*. Any other value counts as public.
- **Reason**: *living person*, *privacy law*, *copyright*, *repository license* or *sensitive information*. It is editable, so you can write your own. The reason is informative only: it never changes what is hidden.
- **Expires**: the date from which the restriction no longer applies. Pick the day with the calendar button (the Gregorian calendar): the field then holds a date and time with the offset from UTC, as the file format requires, for example `2030-05-31T23:59:59+02:00` (the end of that day, in the time zone of your computer). You can edit the time and the offset by hand; a text that is not a date and time with the offset is refused on OK. The restriction holds up to and including the day written. Files written before keep working: a date alone (`2030-05-31`), a month (`2030-05`) or a year (`2030`) still counts, as its last day.

## The privacy that a record really has

The *effective* level of a record is the most restrictive of these:

1. **Its own block**, if it has one and it has not expired. An explicit *public* block counts: it overrides the living-person rule for that individual.
2. **A default**: a possibly living individual is *restricted*, and an individual attribute of type *national ID* (which includes social security numbers imported from GEDCOM) is *confidential*.
3. **What it refers to**: a record inherits the level of the individuals and groups that appear in it. An event takes the level of its participants, so an event of a hidden person is hidden too; a participation, a relationship, an attribute or a media record takes the level of the people it concerns.

Individuals and groups do **not** inherit from each other: a group is not hidden because one of its members is, and a child is not hidden because a parent is. A source, a place or a repository has a level only if it has its own block, or if it refers to people.

### Living people

An individual is **not** considered living only if one of these is true:

- they are the *principal* of a death event (even with no date);
- they are the *principal* of a birth event dated more than **110 years** ago (the latest day the date allows is used).

Everyone else is **possibly living** and therefore restricted: a person with no events, with a birth date that cannot be read, or born less than 110 years ago. Other events (burial, marriage, census) are not looked at. No other age rule exists. To open up an individual who is certainly dead, add a death event, or give them an explicit *public* privacy block.

## The privacy policy of the views

**View > Privacy** chooses what the views show. The choice is saved and applied at once.

| Policy | Hides |
|---|---|
| **Show All** (the default) | Nothing. |
| **Hide Confidential** | The records with an effective level of *confidential*. Restricted ones, including possibly living individuals, stay visible. |
| **Hide Restricted and Confidential** | Both, so the possibly living individuals are hidden. |

The policy applies to the tree and the other views, the sidebar, the searches and *Jump to*, the bookmarks, the statistics, the timelines, the chronomap, the kinship and consanguinity tools, the assistants, the boards and the lists of the management tools. It does **not** apply to the editors, which always show everything: to manage a hidden record, switch to *Show All*.

A hidden individual is not removed from the picture: a box is shown, masked (the sex is unknown, the name is a question mark, there is no date and no image). Small padlocks mark the restricted (amber) and confidential (red, with a keyhole) records, filled when the level was declared and empty when it was inherited or presumed. The tooltip of the box gives the reason; for a possibly living person it also says how to open it (a death event, even with no date, or a *public* privacy block).

**Relationships of hidden people.** A relationship with a hidden individual is ignored by the views. A hidden parent is not linked to the children, and the children stay visible if they are not hidden themselves, but they show no link to that parent. A hidden relative does not count when the application decides whether a person has parents, children or partners.

## Reports

A report has its **own** privacy choice in the report dialog, independent of **View > Privacy**. It starts at *Hide Confidential* (not at the view's policy), and offers the same three policies as the **View > Privacy** menu. Hidden records, citations and notes are left out, and so are the citations to hidden sources. The option **Show privacy details** prints the level, the reason and the expiry of the records that remain. See [Reports](reports.md). Under it there is the **Living persons** choice, which says what the report writes of the persons who may be living (see above): *Hide everything*, *Name and role only* (it starts here) or *Show everything*. It applies to every report, and does nothing when the policy is *Show All*.

## Exporting to FLEF

The export to a FLEF file asks first which privacy policy to apply (the default is the current one of the views), and then where to save. The file written is a filtered copy: the open document does not change.

- A record hidden by the policy is left out, and so is every item that refers to it: relationships, participations and attributes of a hidden person disappear.
- Nested items that carry their own hidden level, such as a citation, are removed.
- When something is left out, a dialog says how many records and nested items were omitted.
- In the text of notes, a link written `[text](flef:confidential)` is removed whole (the text too) when any hiding policy is chosen; a link `[text](flef:ID)` to an omitted record becomes `[omitted]`.
- The contacts of the submitter are removed unless they are explicitly public.
- With *Show All* the model is written unchanged, **the contacts of the submitter included**: it is the choice for a private copy (a backup, a file for yourself). The format asks to leave the contacts out of what is distributed, so for a file you give to others choose another policy.

The export is in the menu **File > Export > FLEF File…**.

The exports to **GEDCOM** and **Gramps XML** ask for the privacy policy in their own window, together with the other options, and apply it in the same way; see [Exporting to GEDCOM and Gramps](files.md#exporting-to-gedcom-and-gramps).

## The confidential marker in notes

In the text of a note, `[text](flef:confidential)` marks text to hide when confidential data is suppressed. Write it exactly like this, with the `flef:` prefix: no other form is recognised. The marker acts in the FLEF export and in the reports: with a hiding policy the marked text is removed, and a link to a hidden record becomes `[omitted]`. It has no effect on screen. Do not rely on it to keep anything private.

## What is not filtered

- The editors, always.
- **File > Save as...**, **Backup...** and the `.flef` file itself: they contain everything.
- Import does not touch privacy; it only converts the restriction flags of the source (see [Importing from GEDCOM and Gramps](import.md)).

## Examples

**Show the tree on a screen at a family gathering without exposing the living.** **View > Privacy > Hide Restricted and Confidential**. Everybody who may be living becomes a masked box. Go back to *Show All* when you resume the work.

**Open up your grandfather, who died in 1987 but has no events in the file.** Add a death event (even without a date): he is no longer *possibly living*. Or, in his **Privacy** tab, set the level to *public*.

**Keep one document private even when everybody else is open.** In the **Privacy** tab of its record choose *confidential*, a reason (*repository license*, for example) and, if the restriction ends, **Expires** `2035`. Until the end of 2035 the document is hidden by *Hide Confidential*.

**Hide a sentence in a note only in what you share.** In the note write `The inheritance dispute [the lawsuit of 1952](flef:confidential) split the family.` The sentence is removed from the reports and the FLEF export with a hiding policy, and stays on screen.

## Practical advice

- To share a file with relatives, produce a **report** with *Hide Restricted and Confidential*, or a filtered FLEF export, rather than sending the `.flef` (the report also hides the details of the living persons: see *Living persons* in the report dialog).
- Give a death event to the people who are certainly dead, so that they are not treated as possibly living.
- Use *Show All* only when you work on the data, and the stricter policies when you show the screen to someone.

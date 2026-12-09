# Events and dates

## Events

An event is something that happened: a birth, a marriage, a burial, a move. It has a **type**, a **date**, a **place**, a description and a confidence. The people who took part are linked to it through *participations*.

An event is one record, shared by everybody who took part. In the **dossier** (the sidebar) each person has a row for it, and the line under the row says, in one line, **what the person was** and **who else was there**: *as sponsor, with Bruno, Anna (witness)*. The role is left out when it is the main one (*principal*), the others are named with their role in brackets unless it is the main one, up to four names (then *+2*), and the people the [privacy](privacy.md) policy hides are not named. The same line is what makes the FAN table in the dossier readable.

The **Event** menu groups the commands:

- **New Event...** creates an event.
- **Manage Events...** lists the events, one per line: type, date, the complete place, the people who took part and the description, as in `birth (2 MAR 1850) – Borgo, Treviso, Veneto – Mario Rossi, Anna Bianchi +2 – Born at home [E12]`. The place is written with the places that contain it (*Borgo, Treviso, Veneto*), the principal participants come first, at most three are named and the others are counted (*+2*). You can search, create, edit and delete events; it is the same dialog as the other *Manage* commands, see [Manage dialogs](searching.md#manage-dialogs). It is available also in a file without events, so the first one can be created from it.
  - The text you type is matched against the whole line, so an event is found by its type, its date, its place or the name of a participant. The filters are *Event type*, *Description*, *Date* (with the calendar), *Place* and *Cause reason*.
  - The *Place* filter, like the text, also matches the places that contain the place of the event: *Veneto* finds an event held in Borgo, if Borgo is part of Treviso and Treviso of Veneto. An event with no place is not found when you filter by place.
- **Manage Participants...** lists every participation, one per line: the participant, the role and the event (type, date and place), such as `Mario Rossi (as principal) in birth (2 MAR 1850) – Borgo, Treviso, Veneto [E12] [EP3]`. You can search, create, edit and delete participations. The filters are *Role*, *Event type* and *Participant* (individual, group or place); the text finds the name of the participant and the data of the event. It is the companion of the event editor: there you say what happened, here you say who took part and in which role. It is available when the file has events.
- **Manage Event Types...** lists the event types, both the ones declared by the format and the custom ones, with the number of events using each and whether the type is declared or custom. *Birth* and *birth* are the same type: they are counted together. The list is read-only: it is useful to audit which types are really in use. Select a type and press **Show events** (or double-click it) to see its events, with the date and the complete place; double-click an event, or press **Open record**, to edit it.

## Dates

Historical dates are rarely a clean `2020-01-31`. A date field is meant for what the records actually say: partial dates (only a year, or a month and a year), approximate ones, and dates in other calendars. How to fill it, what you can type and what the messages mean are in [Entering dates](dates.md).

The **Historical Date Assistant** helps to interpret, convert and normalise a date. It suggests and never changes anything by itself; it is explained in [The Research Assistant](assistant.md#the-historical-date-assistant).

## Date tools in the Tools menu

The tools that work on dates, and not on events, are in the **Tools** menu, under the Research Assistant group. They need no file to be open.

- **Historical Date Assistant...** opens the assistant on its own, to read and copy its suggestions. Opened from here it has no **Apply to Date** button, because there is no date to apply to: to put a suggestion in a date, open the assistant from the date field of an editor (see [The Research Assistant](assistant.md#the-historical-date-assistant)).

## Views of the events in the Event menu

- **Timeline View...** lists the events in chronological order, one per line: date, type, complete place, the people who took part and the description. If an individual is selected in the view when you open it, the list is the one of that individual (the **Participant** box shows the name; **Clear** lists everyone, **right-click** it and choose **Set...**, or double-click it, to pick another one). The other filters are **From** and **To** and the **Type** of event.
  - **From** and **To** take a year (`1850`), a month (`1850-03`) or a day (`1850-03-02`; the calendar button at the right of each field picks a day): the start of the period for *From*, its end for *To*. A text that is not a date is shown in red and does not limit the list.
  - An event is placed by the first day its date can be, so an event of "1850" comes at the start of 1850 and not at the end of the list, and an interval (*between 1900 and 1910*) is placed at its beginning. An event is listed if some day of its date is in the interval you asked for.
  - Events with no date, or with a date that cannot be read, come last. When you ask for a date interval they cannot be placed and are not listed: the status line says how many they are.
  - Click a heading to sort by that column (the date column is sorted by the day, not as text). Double-click an event to edit it; **Copy all** puts the list in the clipboard.
- **Historical Timeline...** puts the life of an individual (or of several) against the historic events and norms of their time and places: see [Historical timeline and lifespan comparison](historical-timeline.md).
- **FAN Network (Friends, Associates, Neighbors)...** draws the people who appear with an individual in the same events (witnesses, godparents, midwives, neighbours, associates). See [FAN network](#fan-network) below.
- **Context Board** is now in the **Research** menu: see [Research](research.md#the-context-board).

## FAN network

**Event > FAN Network (Friends, Associates, Neighbors)...** shows the people around an individual, the FAN method of E. S. Mills to get around a brick wall: everybody who appears with the individual in the same events, with any role. It starts from the selected individual; **Individual** picks another one (right button of the mouse, or double-click on the field).

- **The graph.** The individual is in the middle, the strongest people of its FAN table around it: the stronger the link, the bigger the circle and the closer to the middle (the first ten on the inner ring, the others on the outer one). Relatives (spouses, parents, children, siblings) are grey. A grey line joins the individual to each person, thicker when more events are shared; a light line joins two people that take part together in an event of the individual (two witnesses of the same record, for example, even if they are not related). **People shown** is how many are drawn (the strongest first). The tooltip of a person tells the shared events and the strength of the link.
- **Why are these two connected?** Click a person of the graph: the box below tells what the records say that the individual in the middle and that person have in common. You can also pick the **First** and the **Second** side among all the individuals of the file, with the right button of the mouse, even if they do not appear in the graph. The answer lists, only for what exists: the *kinship by blood* (through the most recent common ancestor) and the *direct relationships* (spouse, parent and child, associate, ...); the *events in common*, with the role of each; the *groups* both belong to; the *places* where both have an event, even at different times; and the *sources* cited by the records of both (the individual and the events they take part in). If nothing joins them it says so. **Copy all** puts the answer in the clipboard.
- A double-click on a person centres the graph on that person.

Nothing is created or changed: the dialog only reads the file, and the records that the privacy policy hides are not read.

**Reports > FAN Network Report (Friends, Associates, Neighbors)...** (an individual selected) writes the same people as a table: name, kinship, roles (the individual's, then the other person's), shared events, period, place and strength of the link; the strongest first and the relatives after the others. It is also one of the reports a book can contain: see [Reports](reports.md).

## Calendars

Dates can be written in the calendar of the document. Among the calendars the application knows are the Julian and Gregorian ones (with the reform date that applies to the country), the Venetan, Florentine and Pisan year starts, the Swedish calendar, the French Republican, Hebrew, Islamic, Persian, Coptic, Byzantine and Chinese calendars, and regnal years. In every calendar a day cannot be given with a season, a day must exist in its month (the real length of that month and year), and a dual year (`1704/5`) is accepted only from 1 January to 24 March; the details are in [Entering dates](dates.md#calendars). The reform date offered by the assistant is Rome, France, Great Britain or the Julian calendar. The [Historical Date Assistant](assistant.md#the-historical-date-assistant) converts between them.

## Tips

- Prefer entering a date as it is written in the source, in the calendar of the source, and let the application convert it, rather than converting by hand.
- A date you are not sure of is better entered as approximate or as a range than as a precise date you invented.
- The [Research Assistant](assistant.md) reports dates that cannot all be right: a death before a birth, a child born before its parent, an event after a death.

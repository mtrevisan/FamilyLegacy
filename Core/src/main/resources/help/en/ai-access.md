# AI access

This page is about letting an AI program on your computer (Claude Desktop, Claude Code, or any program that speaks the Model Context Protocol) **read** your file, and leave proposals for you to review. It is an optional component: the menu item *Settings > AI Access...* exists only if the component *AI MCP server* (with *AI context*, that it needs) is installed from *Help > Optional Components...*. Without it the application has no such feature at all.

## What a program can do

Read, and propose. It cannot change, add or delete anything in your file, and it cannot reach any other file of your computer. The one thing it can do besides reading is to put a **proposal** in an inbox (below): nothing is in your file until you accept it and confirm. It asks the application, that answers with its own rules:

- the people who may be living are never found by a search; where the context of a relative names one, it is *Living* and nothing else;
- what you marked *restricted* or *confidential* is left out, and so is a national identification number;
- the notes and the other free text (that may name living people) are given only if you tick the box in the window;
- what is given is a curated summary (the same as *Copy Context for AI...*), not the records as they are stored, and every record is named by its address (`flef:I12`).

The tools it finds are: *describe_project*, *search* (a structured search: name, sex, tags, events with years and place, facts a person has or lacks, attributes, relatives), *get_record*, *get_person_context*, *get_family_context*, *get_research_context*, *get_timeline*, *trace_evidence* (why an assertion is believed), *list_findings*, *list_conflicts* and, if a data pack is installed, *get_historical_context* (the [historical data](historical-data.md) of a place and a year). The context of a person, of a family and of the research are also offered as resources.

## Switching it on

Open *Settings > AI Access...* and tick **Allow AI programs on this computer to read this file**. It is **off** until you do, and the window remembers your choice: if you left it on, it starts again with the application. While it is on, *AI access on, N calls* appears at the right end of the toolbar (a click opens the window), so you always see that a program may read your file. Untick the box to switch it off at once.

The server listens on your computer only (the address `127.0.0.1`): no other computer can reach it. Every request must carry the **token** shown in the window, and a request that does not look like one from a program on your computer (another host name, or a page of a browser from another site) is refused even with the token. **Copy Token** copies it; **New Token** makes another and ends the access of every program that had the old one.

The **port** is `47831` the first time and the same afterwards, so that what you copied into a program keeps working. If another program has it, the window says so and you choose another.

## Connecting a program

The window shows what to type or paste, and the buttons copy it:

- **Claude Code**: *Copy Claude Code Command*, then paste it in a terminal. It adds the server with the token.
- **Claude Desktop** (and the programs that read the same form of file): *Copy Claude Desktop Configuration*, and add it to its file `claude_desktop_config.json`, then restart it. Claude Desktop starts a small launcher that is in the component and that forwards to the running application; the application must be open, with the access on, for the answers to come. The launcher has no data and no logic of its own.

The token is a secret of your computer: keep it out of files you share. A program that does not know it gets nothing.

## Prompts

A program that speaks the protocol also finds six *prompts*, the same tasks as in *Copy Context for AI...*: *missing_records*, *conflict_analysis*, *evidence_review* and *historical_interpretation* (about a person: they take its address), *migration_analysis* (about a family) and *research_planning* (about the research of a person, or of the whole file). A prompt gives the program the task, the rules of how to answer (name every record by its address, tell facts from inferences from hypotheses, never fill a gap, change nothing the application computed, decide nothing) and the context the task needs, already passed through the same privacy rules as everything else. In Claude Desktop they appear in the list of prompts of the server. The answer a program gives is its own: it is asked to check the addresses it cites with *check_answer* before it finishes, and to leave what it suggests as proposals (below) rather than only in the text.

## Proposals

A program can suggest a *research task*, a *note* on a record, or the draft of a *conclusion* about competing records, always with the reason why. The suggestion goes to an inbox, not to your file: a proposal says who made it, what it is about, and why, and it waits there (it is kept next to the file, so it follows it) until you look at it, for up to 30 days.

*N proposals to review* appears at the right end of the toolbar while the inbox is not empty (and **Review Proposals...** is in the palette, under *Research*). In the list, **Accept...** opens the usual editor with the values of the proposal: a new task with its description, priority, due date, reason and related records; a new note with its kind, title and text on the record it is about; a new conclusion with the competing records and the reasoning as the start of its narrative (the proof status is left to you). Nothing is stored until you confirm the editor, and closing it with Esc creates nothing and leaves the proposal in the list. Once created it is a normal record, and undo works as for anything else. **Discard** forgets a proposal.

The inbox checks what arrives: every record named must exist and may not be one you keep private; the same proposal twice is refused; at most 100 can wait, so a program that fills the inbox is told to stop. A program can ask which proposals are waiting, so that it does not repeat itself.

## The log

Every call is listed with the time, what was asked, the records it was about, whether it was answered and how long it took. The answers are not kept. A request refused for a wrong token, or for coming from a browser page, is in the log too, as *(refused)*. **Clear Log** empties the list (the count in the toolbar starts again when the access is switched on).

## What it does not do

It does not change the file (what you accept from the inbox is created by you, in the usual editor), it does not send anything anywhere by itself (a program on your computer asks, and what it does with the answers is the business of that program: if it is an AI in the cloud, the answers go there), and it does not give a program in the cloud a way in from outside: only programs on your computer can reach it. If you do not trust a program, do not give it the token.

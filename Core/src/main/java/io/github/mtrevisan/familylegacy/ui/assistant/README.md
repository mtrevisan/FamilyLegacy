# Research Assistant (`ui/assistant`, module `Assistant`): open TODO

Only what is still to do, by priority. How the assistant works (palette, indicator, ignoring, statistics, settings, each assistant's
checks and keys) is in the help page `Core/src/main/resources/help/en/assistant.md` and in the code. Items decided against are in git
history (this file before the cleanup of 2026-11-23), to avoid proposing them again.

Two modules: the knowledge (`*Checker`, `*Data`/`*DataLoader`, `*Finding`, `*Draft`, `Diagnostic`, `AssistantTuning`...) is in the Maven
module `Assistant`, Swing-free (`PackageDependenciesTest` keeps it so); Core keeps the palette, the dialogs and the actions that open
editors. A checker never builds an action that opens a dialog: the contributor in Core adds it with `Diagnostic.withAction`. Every
action respects the data-safety rule: the assistant analyses, explains, suggests and drafts, but never merges, creates conclusions,
modifies assertions or resolves conflicts by itself.

## MEDIUM

- **Calibrate the numbers.** The statistics collection is done (Settings > Research Assistant... > Statistics...). Collect real counts
  from users, read them by kind (a kind listed often and never acted on has too high a weight, or is noise; a kind acted on at once from
  far down the list deserves more; a kind ignored by kind or by record is not wanted; group the kinds before judging), then change the
  defaults of `AssistantTuning` and write what was learned.

## LOW

- **Source Citation:** whole repository citations (repository + locator) from the reference, only as a proposal, never applied by itself
  (first check how many real references have a regular form).
- **Context:** date and place of the historic-event draft (derive them from the individual only if users end up copying them by hand).
- **Conventions to keep visible, not to change:** ages 110/90 for a missing death (relatives refine it; no data at all means no
  finding), aggregation thresholds 25 and 200, usefulness weights not calibrated (see MEDIUM).

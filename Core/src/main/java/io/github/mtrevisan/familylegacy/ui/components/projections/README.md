# Views, import/export, reports: open TODO

Only what is still to do, by priority. Done work is in the code and in the help pages (`Core/src/main/resources/help`). Decided-not-to-do
items are in git history (this file before the cleanup of 2026-12-04), to avoid proposing them again. The backlog of the Research Assistant
is in `../../assistant/README.md`.

## MEDIUM

- **Ego network:** filter by relationship type and toggles for the groups. `SocialFilters` (Domain `social`) already exists and nothing in
  Core uses it: wire it to `EgoNetworkPanel` (or start from commit `eead2244cf42359aba65a1df47cf060f54e3570b`). The help page of the view
  is updated in the same work.

## LOW

- **Dossier and lifespans strip:** ages at events with "~X years" for imprecise dates (also in the strip tooltips).

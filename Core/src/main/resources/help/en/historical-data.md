# Historical data

This page is about the **historical data packs**: what was happening where your ancestors lived, with a source for every statement. It is optional: it needs the component *AI context* (the engine, that is installed with the pack) and at least one data pack of your area (for example *Historical data: Veneto 1450-1900*), installed from *Help > Optional Components...*. Without them the application says nothing of the history of a place, and everything else works as before.

## What a pack contains

- **Jurisdictions**: the state, administration or diocese a place belonged to, with the years (Treviso under the Republic of Venice, then the Kingdom of Italy, then Austria...).
- **Events**: what happened in a region and a period (annexations, plagues, wars, changes of the civil registration).
- **Archives**: the kind of archive, or the named archive, that holds the records of a place in a period. Only names that are in the pack are ever given; where the pack has none, the text speaks of the *kind* of archive.
- **Sources**: every entry cites at least one source, with its link when there is one. An entry without a source is not accepted, so a pack that has one does not load.

Every entry has an address, `hist:` followed by the pack and the entry (`hist:veneto.J7`), that works like the address of a record: an answer that cites it can be checked.

## Where it appears

- **The timeline of a person** in *Copy Context for AI...* (and in the context an AI program asks for through [AI access](ai-access.md)): each event of the person says *under X* with the jurisdiction at that date, and a section *Historical setting* lists the states, events and the sources they rely on.
- **Siblings** and **Where to look**: two boxes of *Copy Context for AI...*. *Include the brothers and sisters* adds them to the context of a family; *Include where to look* adds the archives that hold the records of the places and years of the research of an individual. They are left out unless you ask, so that the text stays short. The second is enabled only if a data pack is installed.
- **Tasks**: *Missing records* adds *Where to look*, and *Historical interpretation* the historic events of the pack, instead of what an AI remembers of history; the AI is told not to use its general knowledge of history.
- **AI programs**: the tool *get_historical_context* answers, for a place and a year (or a span), the states, events and archives with their addresses and sources; *describe_project* says which data are installed. *check_answer* accepts the `hist:` addresses and rejects the ones that do not exist.

## Place names

A place is found when its name, as a whole word and without regard to case or accents, is in the complete place name of the file (`Borgo, Treviso, Veneto` matches *Treviso*). A place the pack does not know, or a year it does not cover, gets nothing: the data are never guessed.

## Adding a pack of your area

A pack is a folder of five JSON files: `dataset.json` (id, version, description), `sources.json`, `jurisdictions.json`, `events.json` and `archives.json`; each entry names its places, its years and the ids of its sources. Put the folder `history/<id>/` next to the `plugins` folder and restart; or ship it in a jar with the list `history/packs.txt`. If two packs have the same id the first one found wins. The packs of the catalog are a good model to start from.

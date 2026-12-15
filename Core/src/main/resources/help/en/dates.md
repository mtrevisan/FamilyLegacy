# Entering dates

A date in Family Legacy is not a single line of text. You open the date editor from the date field of a record (for example the **Date** of an event) and describe the date with a few controls. This page explains the controls, what you can type in the *Full Date* box, and what the application tells you when it cannot understand a date.

## The date editor

The editor has three tabs, which say *what kind of statement* the date is:

| Tab | Use it when | Fields |
|---|---|---|
| **Point** | The fact happened on one date (a birth, a marriage). | One date. |
| **Bounded** | You do not know the date, but you know it fell within an interval. | **Not Before** and **Not After** (at least one is required). |
| **Spanning** | The fact itself lasts for a while (a residence, a marriage that lasted from...to). | **From** and **To** (at least one is required). |

Switching tab does not erase what you entered in the other tabs, so you can try a different kind of statement and come back. Only the tab that is selected when you press **Ok** is saved. A tab that holds some data is marked with a red dot (●) in its title, as soon as you enter something in it. If you press **Ok** while a tab that is not selected has a dot, the editor asks you to confirm before discarding its data.

The **Approximate** box shows the details of the approximation (**Basis**, **Cultural Norms** and **Margin**) only when it is ticked; the editor grows to make room for them and shrinks again when you untick it. A date that is already approximate opens with the details shown.

Each date (the *Point* date, or each of *Not Before*, *Not After*, *From*, *To*) is described by the same controls:

- **Type**: *Full Date*, *Decade* or *Century*.
  - *Full Date* is a text box where you type the date (see below). It can be a full date, a month and a year, or only a year.
  - *Decade* takes the first year of the decade: `1490` for the 1490s.
  - *Century* takes the ordinal: `15` for the 15th century. The optional **Part** narrows it: early, mid, late, first half, second half, or the first to the fourth quarter.
- **Calendar**: the calendar the date is written in. It is required, and it decides how the Full Date text is read. The default is Gregorian. See [Calendars](#calendars).
- **Approximate**: tick it when the date is not exact. Then **Basis** (*stated*, *calculated*, *conventional* or *unspecified*) and **Margin** (an ISO 8601 duration, for example `P2Y` for plus or minus two years) are both optional. The **cultural norms** appear only with the basis *conventional*, and then at least one is required: it is the convention the date comes from.

Below the tabs:

- **Original Text** is a free field for the date as the source writes it. It is filled in for you only by the [quick entry](#quick-entry), when you type more than a plain date, and only if it is empty.
- **Sources with Citations** lists the citations that support the date.
- **Confidence** is the confidence you place in the date.

These three belong to a date, so they cannot be saved alone: if you fill in the original text, the sources or the confidence and leave the selected tab without a date, **Ok** refuses with a message and the editor stays open. Enter a date or clear them.

Typing words such as *about*, *before* or *between* in the Full Date box does not work: those ideas are expressed with the tabs (*Bounded*, *Spanning*) and with **Approximate**. You do not have to click through the tabs for them: type the date in short form in the **Quick Entry** box above the tabs, and the tabs are filled in for you.

## Quick entry

The **Quick Entry** box, at the top of the date editor, reads a date written the way genealogists write it, and sets the right tab, the dates, **Approximate**, **Basis** and **Margin** for you. Type the date and press **Enter**: what was understood is shown under the box while you type (for example *Bounded: not before 1850, not after 1860*), and the box is emptied once the tabs are filled in. If you click **OK** without pressing Enter, the box is applied first. The calendar stays the one of the date you were editing.

| You type | You get |
|---|---|
| `1850`, `12 March 1850` | **Point**, a plain date. |
| `abt 1850`, `about 1850`, `c. 1850`, `ca 1850`, `~1850` | **Point**, **Approximate** with basis *stated*. |
| `calc 1850`, `cal 1850`, `calculated 1850` | **Point**, **Approximate** with basis *calculated*. |
| `1850 ±2`, `1850 +/- 2`, `abt 1850 ±6m` | **Approximate** with a **Margin**: a number and an optional unit (`y` years, the default; `m` months; `w` weeks; `d` days), or an ISO 8601 duration (`±P1Y6M`). A margin alone makes the date approximate, basis *stated*. |
| `1850s`, `1850's` | **Decade**: 1850. The year must be a multiple of ten. |
| `19th century`, `19th c.`, `19c`, `XIX century`, `sec. XIX` | **Century**: 19. |
| `early 19th century`, `mid XIX c.`, `late 19th c.`, `first half of the 19th century`, `2nd half 19th c.`, `third quarter 19th c.` | **Century** with its **Part**. |
| `bef 1850`, `before 1850`, `<1850` | **Bounded**, **Not After** 1850. |
| `aft 1850`, `after 1850`, `>1850` | **Bounded**, **Not Before** 1850. |
| `bet 1850 and 1860`, `between 1850 and 1860` | **Bounded**, **Not Before** 1850 and **Not After** 1860. |
| `from 1850 to 1860` | **Spanning**, **From** 1850 and **To** 1860. |
| `from 1850`, `until 1860`, `to 1860` | **Spanning**, open on one side. |

The words are written in any case, with or without the final dot, and are understood in English, Italian (`circa`, `prima del`, `dopo il`, `tra ... e ...`, `dal ... al ...`, `fino al`), French (`vers`, `avant`, `après`, `entre ... et ...`), German (`um`, `vor`, `nach`, `zwischen ... und ...`, `von ... bis ...`) and Spanish (`hacia`, `antes de`, `después de`, `entre ... y ...`, `de ... a ...`).

Things worth knowing:

- Every date of the expression can have its own qualifier, a decade or a century, and its own margin: `bet abt 1850 ±2 and 1860`, `bef calc 12 March 1850`, `bet 1850s and early 20th century`. This goes beyond what GEDCOM can say, where only the whole date is approximate.
- *Basis* is *stated* (the source says "about") unless you write `calc`; change it in the tabs if it is another one. The basis *conventional* is not available here, because it needs a cultural norm: tick it in the tabs.
- The full dates are not checked by the quick entry: the calendar does it when you click **OK**, with the usual messages. A `(language)` at the end of the expression (`bet 12 marzo 1850 and 1860 (it)`) is kept at the end of each full date.
- When the text cannot be read, the message says why: a keyword without a date, `between` without `and`, a margin that is not a number with a unit, a decade that is not a multiple of ten, or words before the century that are not a part of it.
- The **Original Text** box is filled with what you typed, unless it already has text or the expression is a plain date.

## What to type in the Full Date box

The text is read by the parser of the calendar you chose. For the Gregorian and Julian calendars (and the year-start styles below) these forms are accepted:

| You type | Meaning |
|---|---|
| `1953` | The year only (the date is taken as 1 January, and shown as a year). |
| `August 1953`, `Aug 1953`, `08 1953` | A month and a year. |
| `15 January 1953`, `15 Jan 1953`, `15 Sept. 1953` | A full date. |
| `15/01/1953`, `15.01.1953`, `15-01-1953`, `15 01 1953` | A full date, numeric. |
| `1953-01-15`, `1953-08` | Year first (ISO style). |
| `January 15, 1953` | The month name first, only when the month is written in letters. |

Rules worth knowing:

- **Numbers are always day, month, year.** There is no month-first reading: `05/03/1953` is 5 March, and `03/15/1953` is rejected because there is no month 15. A number first of four digits means year, month, day.
- **Month names** are accepted in almost any language (full and abbreviated, any case), and also in Latin (`Ianuarii`, `Martii`...) and in the old numeral forms (`7bris`, `8bre`, `9ber`, `10bris`, `Xbris`). Examples that work: `1 Gennaio 2000`, `15 août 1953`, `15 января 1953`, `15 Ianuarii 1953`, `15 7bris 1650`.
- **Days are checked.** `32 January 1953`, `0 January 1953`, `31 February 2023` and `29 February 2023` are rejected; `29 February` is accepted only in a leap year.
- **Before Christ.** Add `BC`, `B.C.`, `BCE` or `B.C.E.` after the year (or `a.C.` in Italian): `15 March 44 BC`. The marker is read in any case and with the usual spacings (`bc`, `B. C.`, `a. C.`). There is no year 0.
- **Filler words** found in old documents are ignored: *die*, *mensis*, *anno*, *domini*, *nativitatis*, *incarnationis*, *adi*, *the*, *of*, *de*, *del*, *di*, and the ordinal marks of the day (`1st`, `2nd`, `1°`). So `die 5 mensis martii anno Domini 1450` is read as 5 March 1450.
- **Indiction.** A phrase such as `indictione tertia decima` or `indictione XIV` is checked against the year and then ignored. If it does not match the year, the date is rejected.
- **Dual dating** (the English habit before 1752 of writing two years for January to March): `12 Feb 1704/5` is 12 February 1705, and `6 January 1705/6` is read in the same way. It is valid only from 1 January to 24 March (a month alone is accepted), and the second year must be the first plus one (`1704/5`, `1704/05` and `1704/1705` are right, `1704/7` is rejected); otherwise the date is rejected with a message.
- **Seasons** can replace the month, when there is no day: `spr 2024`, `sum 2024`, `estate 2024`. The date is taken as the equinox or solstice of that year. **This needs the Ephemeris plugin**; without it, the date is accepted but cannot be placed on the timeline. A day together with a season (`15 spring 2024`, `5 winter 1500`) is rejected, in every calendar.
- **Numbers written as words.** The day can be an ordinal word (`primo`, `tertio`, `third`). Words that are only a number in some languages are not read as one: `sei`, `un`, and the bare Latin stems `non` and `quart` (they need an ending, as in `nono`, `quarto`).
- **Weekday names** are not read.

## When a word can be read in several ways

Some words are a month in one language and a season, or another month, in another language: `est` can be the Cornish August or the Italian *summer*, and `pri` is the Italian *spring* or the Albanian April. The application applies automatic rules (for example, a month wins over a season, and the Western languages win over the others), and when the text still has more than one reading it **asks you** when you press OK:

- The dialog **Ambiguous Date** lists the readings, one per line, each with its meaning; the first is the one the parser would have chosen.
- **Use Selected** replaces the text in the field with the chosen reading, which ends with the language in parentheses, for example `est 1850 (Cornish)`.
- `Esc` (or closing the window) goes back to the field to edit the date, without saving.

You can avoid the question by writing the language yourself at the end of the date, in parentheses: `1 pay 2006 (asturiano)`. The language can be given by its name in any language or by its code (`Asturian`, `asturiano`, `ast`). A word that is a different season in different languages (such as `yaz`) is rejected unless you give the language. When a month word belongs to several languages and none of the rules above settles it, the choice is always the same for the same text (it does not depend on the order of the languages inside the application). In `1850 (ca)` the `(ca)` after a bare year is not read as a language (Catalan): it is *circa*, and the date is not rejected for it. The language in parentheses is understood by the Gregorian-family parsers; for the other calendars, check the result in the display text after saving.

## Calendars

The **Calendar** box lists the calendars the application knows (it is editable, but a name that is not in the list is stored as text and not checked). Among them:

- **Gregorian** and **Julian** are the calendars of the whole proleptic range: type the date as written in the source and choose the calendar of the source. Both are proleptic and continuous: the Gregorian calendar is also used before its reform, so 5 to 14 October 1582 are accepted as Gregorian days (they are the days the Julian calendar skipped), and the Julian calendar goes on after 1582. The two calendars differ by the days of the reform (4 October 1582 Julian is followed by 15 October 1582 Gregorian), so choose the one the source used.
- **Year-start styles** (the year number changes on a day that is not 1 January): you choose the style and type an ordinary date whose year is *numbered in that style*, and the application converts it.
  - *Florentine*: the year begins on 25 March, after 1 January. `10 gennaio 1600` is 10 January 1601 in the modern count.
  - *Pisan*: the year begins on 25 March, before 1 January. `26 marzo 1601` is 26 March 1600.
  - *Nativity*: the year begins on 25 December. `25 dicembre 1500` is 25 December 1499.
  - *Byzantine style*: the year begins on 1 September.
  - *Venetan* (*more veneto*): the year begins on 1 March, and the Venetan month names are understood (`15 febraro 1499`, with an optional `mv`). It reads the same forms as the other styles: `BC`, `AD`, ordinal days (`5th`, `1°`, `primo`), a language in parentheses at the end, and a dual year (valid only in January and February).
  - *Easter style*: the year begins at Easter. A day that occurs twice in the year needs `avant Pâques` or `après Pâques` (also: *before/after Easter*, *prima/dopo Pasqua*, *ante/post Pascha*, *vor/nach Ostern*). `5 avril 1402 après Pâques` is 5 April 1402.
  - *Easter style* accepts a dual year but rejects the seasons (`spring 1402` is an error: the year would start in the middle of them).
  - A dual year (`1499/1500`) is already counted from 1 January and is not shifted.
- **Swedish**: the Swedish calendar of 1700 to 1712, which accepts `30 February 1712`.
- **Quaker**: numbered days and months, for example `4th day 11th month 1702/3`, `4 da 11 mo 1702`, `the fourth of the eleventh month 1702`.
- **English regnal years** and **pontifical years**: the year of a ruler, for example `5 March 3 George II` or `the third year of the reign of George II`; for popes, `anno III del pontificato di Pio V` or `pontificatus domini Pii papae quinti anno tertio, die 5 martii`. When the ruler or the day is ambiguous, add the year of the Incarnation (`15 June 1753, 26 George II`).
- **Liturgical** calendars: dates relative to a feast, followed by the year: `Pasqua 1500`, `Easter 2024`, `Michaelmas 1700`, `terza domenica dopo Pentecoste 1700`, `3 days after Easter 1400`. A feast that is not known, or a missing year, is rejected.
- **Reformed Julian**: the Julian calendar with the reformed leap-year rule, written like the Gregorian one (`1 March 2800`).
- The other calendars are in the table below.

### The other calendars

Choose the calendar and type the date as in the second column; the third column is the Gregorian date the application gets from it (the examples were checked against the application). Month names are written in Latin letters unless the example shows another script; accents are optional where the examples show none.

| Calendar | You type | Gregorian date |
|---|---|---|
| Hebrew | `15 Nisan 5785` | 13 April 2025 |
| Islamic | `1 ramadan 1445` | 11 March 2024 |
| Persian | `1 Farvardin 1403` | 20 March 2024 |
| French Republican | `18 Brumaire 8` | 9 November 1799 |
| Coptic | `1 Thout 1741` | 11 September 2024 |
| Ethiopian | `1 Meskerem 2017` | 11 September 2024 |
| Armenian | `1 Navasard 1` | 13 July 552 |
| Egyptian (Nabonassar) | `1 Thoth 425` | 7 November 323 BC |
| Seleucid | `1 Nisan 1000`, `1 Tishrin Qdim 1000` | 4 April 689, 4 October 688 |
| Byzantine (years from the creation of the world; September year) | `29 May 6961`, `1 Σεπτέμβριος 6961` | 7 June 1453, 10 September 1452 |
| Rumi (Ottoman) | `1 mart 1333`, `15 subat 1332` | 1 March 1917, 28 February 1917 |
| Bahá'í | `1 Bahá 171`, `1 Ayyám-i-Há 182` | 21 March 2014, 25 February 2026 |
| Berber | `1 Yennayer 2976` | 14 January 2026 |
| Parsi (Zoroastrian) | `1 Fravardin 1370 Bastani`, `1 Aspandarmad 1394 Fasli`, `1 Fravardin 1 Kadmi` | 21 March 2000, 14 February 2025, 19 June 632 |
| Buddhist (Thai month names) | `1 มกราคม 2567` | 1 January 2024 |
| Indian national (Saka) | `1 Chaitra 1946`, `1 Pausa 1946` | 21 March 2024, 22 December 2024 |
| Bengali (West Bengal) | `1 Boishakh 1430` | 15 April 2023 |
| Bengali (Bangladesh, fixed calendar) | `1 Boishakh 1431`, `29 Falgun 1431` | 14 April 2024, 14 March 2025 |
| Tamil | `1 Chithirai 1946` | 14 April 2024 |
| Malayalam | `1 Chingam 1200` | 17 August 2024 |
| Nepali (Bikram Sambat) | `1 Baisakh 2080` | 14 April 2023 |
| Vikram Samvat (by tithi) | `VS 2081 Kartika Shukla 1`, `VS 2080 Adhika Shravana Shukla 1` | 2 November 2024, 18 July 2023 |
| Japanese (era years) | `Heisei 1 1 8`, `H1.1.8`, `平成元年1月8日`, `Ansei 7 3 3` | 8 January 1989 (the first three), 24 March 1860 |
| Minguo (Republic of China) | `民國50年3月1日`, `50.3.1`, `民前1年` | 1 March 1961 (the first two), 1 January 1911 |
| Dangi (Korean) | `Dangi 4294`, `단기 4290년 3월 1일` | 1 January 1961, 1 March 1957 |
| Juche | `Juche 113 2 15`, `주체112(2023)년 4월 15일` | 15 February 2024, 15 April 2023 |
| Chinese lunisolar | `2023年 癸卯年 五月 初五` | 22 June 2023 |
| Korean lunisolar | `음력 2024년 1월 1일`, `lunar 2023 1 1` | 10 February 2024, 22 January 2023 |
| Vietnamese lunisolar | `ngày 1 tháng Giêng năm 2024`, `mùng 1 tháng Giêng năm 1985`, `15/8/2023` | 10 February 2024, 21 January 1985, 29 September 2023 |
| Mayan (Long Count) | `13.0.0.0.0` | 21 December 2012 |
| Mayan (solar station of a year) | `Likin 2024`, `Xaman 2024`, `Chikin 2024`, `Nohol 2024` | 20 March 2024, 20 June 2024, 22 September 2024, 21 December 2024 |
| Soviet eternal calendar | `7 ноябрь 1929` | 7 November 1929 |

Notes on the table:

- **Japanese**: from 1 January 1873 (Meiji 6) the months and days are Gregorian; before, they are the lunisolar ones, leap months included (`天保十四年閏九月十日`). An era year beyond the end of the era (`Meiji 46`) is rejected. The first year of an era can be written `元年` or `gannen`.
- **Minguo, Dangi, Juche** count the year from an era; the months and days are Gregorian.
- **Chinese, Korean and Vietnamese** lunisolar dates are computed astronomically, each at the time of its own country, so the new year can fall on different days (Korean 1997: 8 February, Chinese: 7 February). The leap month is marked `閏`/`闰`, `윤` or `nhuận`. For the Korean and Vietnamese ones the year is the Gregorian year in which it mostly falls.
- **Nepali** works only for the years 1970 to 2100. **Vikram Samvat** counts the days of a fortnight from 1 to 15 (`Shukla` the bright half, `Krishna` the dark one), and a leap month is marked `Adhika` before the month name, only in a year that has one (`Adhika Shravana` in 2080, `Adhika Jyeshtha` in 2083; elsewhere the date is rejected).
- **Parsi**: after the year you can name the reckoning (*Kadmi*, *Fasli*, *Bastani*); without it the Shahenshahi one is used.
- **Mayan**: the Long Count has five numbers separated by dots, and can be followed by its Calendar Round (`13.0.0.0.0 4 Ahau 3 Kankin`, checked against the Long Count). The correlation with our calendar is the Goodman-Martinez-Thompson one (`584283`); write another one in parentheses after the date: `(GMT+2)` (`584285`), `(Spinden)` (`489384`) or its number, e.g. `9.12.2.0.16 (Spinden)`. A station is the equinox or solstice of a Gregorian year: *Likin* (also `Lik'in`, `Lakin`) the March equinox, *Xaman* (also `Shaman`) the June solstice, *Chikin* (also `Chik'in`) the September equinox, *Nohol* (also `Noohol`) the December solstice. Like the seasons of the Gregorian calendar, the stations need the **Ephemeris plugin**. The station of a year is the one that falls in that Gregorian year, so `Nohol 2024` is the December solstice of 2024, as the *winter 2024* of the Gregorian calendar.
- **Bangladesh** has its own fixed Bengali calendar (the year starts on 14 April, and the year number is the Gregorian one minus 593); the Bengali digits and month names (`১ বৈশাখ ১৪৩১`) are read.
- **Soviet eternal calendar** was in force from 1929 to 1940, with the days and leap years of the Gregorian calendar, so the date is the Gregorian one written with Russian month names. The month is written in the nominative (`январь`, not `января`: the second is rejected), a season (`лето 1930`) needs the Ephemeris plugin, and a year outside 1929-1940 is not rejected.
- **Buddhist** accepts the Thai month names, not the English ones.
- A day that does not exist in the month of that calendar (`30 Falgun 1431` in the Bangladesh variant, which has 29 days) is rejected with a message that says so. The length is the real one of that month and year in the Hebrew, Coptic, Ethiopian, French Republican, Byzantine, Seleucid, Rumi, Soviet, Persian, Indian, Islamic and Buddhist calendars: for example the sixth complementary day of the French Republican calendar exists only in a leap year.
- **Hebrew**: the bare `Adar` is Adar II in a leap year (the Adar of Purim, birthdays and yahrzeits) and the only Adar in a common year; `Adar II` in a common year is rejected, and `Ve'adar` is accepted for Adar II.
- **Islamic**: the Umm al-Qura calendar of Saudi Arabia. From 1300 to 1600 AH (1882 to 2174) the month starts are those of the official table, so they are exact; before 1300 AH and after 1600 AH they are computed astronomically and can be one day off.
- **French Republican**: the complementary days can be written by name (the days of the Virtue to the Rewards are days 1 to 5, the day of the Revolution is day 6 and exists only in sextile years); the collective name `Franciade` does not identify a day and is rejected.
- **Soviet eternal calendar**: the revolutionary holidays can be written by name and are mapped to their fixed date: `Lenin Day` (22 January), the Labor Days (1 and 2 May), the Industry Days (7 and 8 November) and the leap day. A name that does not point to one day (the collective name of the holidays) is rejected.
- **Chinese**: a sexagenary year alone (`癸卯年`) is rejected: write it with an era (`康熙三十五年`) or with the numeric year (`2023年 癸卯年`). The stem and the branch must agree in parity. Days such as `初十` and one-character days are read. A season followed by a month or a day is rejected.
- **Indian national (Saka)**: only the standard month names are read; the regional ones (`Chithirai`, `Vaigasi`, `Choitro`, `Boishak`, `Shrabon`) belong to the Tamil, Bengali and other regional calendars, which you choose from the Calendar box. The Ritu seasons start at 60-degree steps of the sun.

For the calendars other than the Gregorian family, the examples above and in the table are the forms known to work. If you are not sure how to write a date, the [Historical Date Assistant](assistant.md#the-historical-date-assistant) converts between calendars and shows what it understood.

## What the application tells you

While you type a *Full Date*, the line under the box warns you in red when the calendar does not recognize the date (for example *"31 JA 1633" is not a date of the gregorian calendar.*), and tells you in grey when the date can be read in several ways, or when an Islamic year is outside the official Umm al-Qura table (1300 to 1600 AH), where the months are computed and can be a day or two off. The warning follows the calendar too: change the calendar and it is checked again. The same line appears under every date field of the application: the date editor (also *Not Before*, *Not After*, *From* and *To*), the quick entry of individuals and unions, and the date boxes of the search filters. It does not stop you: the checks that can stop the saving happen when you press **OK**:

- A required value is missing: *Full Date is required*, *Calendar is required*, *At least one of Not Before or Not After is required*, *Basis is required*. The limits of a *Bounded* or *Spanning* date must be in order (*Not Before* not later than *Not After*, *From* not later than *To*): otherwise *... must not be later than ...* (dates that cannot be converted to days, such as decades and centuries, are not compared).
- The date can be read in several ways: the **Ambiguous Date** dialog above.
- The calendar's parser does not understand the date: the dialog **Unrecognized Date** shows the parser's message (for example *Month must be between 1 and 12: 13*, or *There is no year 0 before Christ*) and asks **Save it anyway?** If you answer yes, the text is stored as typed, but the date cannot be used by the timelines and by the Research Assistant.

After saving, the field shows the date as: the text you typed followed by the calendar, for example `15 Jan 1953 (gregorian)`. A decade is shown as `1490s`, a century as `15th century`, an approximate date ends with `[approx.]` (with the basis and the margin when given), a bounded date reads *between ... and ...*, *after ...* or *before ...*, and a spanning date reads *from ... to ...*, *from ...* or *until ...*.

## How the date is stored and used

The text you typed is stored **as you typed it**, together with the calendar. Nothing is reformatted.

When the application needs to compare or sort dates (the timelines, the chronomap, the [Research Assistant](assistant.md)), it converts each date into a day number that is the same for every calendar, with the precision that the text allows: day, month, year, decade or century. A partial date points to the start of its period: `1953` is 1 January 1953, and a century is the first day of its first year. A date that cannot be read in its calendar is left out of those views.

### Years and ages in other calendars

A year is shown **in the calendar of the date**: a date written in the Julian calendar on 25 December 1599 is the year `1599 (julian)`, not the Gregorian year of the same day (1600), and a Persian date of the year 1378 stays `1378 (persian)`. A year in the Gregorian calendar is shown without the calendar name. A range of years is shown as one only if both limits are in the same calendar.

An **age** is counted by the anniversaries of the birth **in the calendar of the birth date**, not by subtracting the years or by dividing the days by a mean year. It is shown as one number; a `~` before it means that the dates do not tell it exactly (a birth or a death with only the year, an approximate date, a date between two limits). Periods are the real days of their calendar: a year is the days of that year, a decade or a century ends the day before the next one starts.

The axes of the timelines and of the chronomap are in the proleptic Gregorian calendar, so that dates of different calendars can be compared on a single line.

## Tips

- Write the date as the source writes it, choose the calendar of the source, and let the application convert it.
- Put the date as written in **Original Text** when you transcribe from a document, so that the source's wording is never lost.
- Prefer *Bounded* or **Approximate** to a precise date you had to invent.
- If a date is rejected, read the message: it names the problem (a day beyond the end of the month, a month that is not one, a word it does not know).

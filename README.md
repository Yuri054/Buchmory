# Buchmory

An Android app for tracking your reading progress and history, built with
Kotlin, Jetpack Compose and **Material 3** (Material You dynamic colour on Android 12+).

## Features

The bottom bar has four tabs: **Home**, **Library**, **Notes** and **Insights**.

- **Home**
  - Swipe between the books you're reading. Each card shows the day of reading, page and progress,
    how many notes you have, and the days left until your target date.
  - **Log** opens *Save reading session*. **Note** saves a thought or a quote.
  - Your reading streak, pages and time this week, your yearly goal, and books to read later.
- **Add a book** (the + button)
  - **Search online**: Google Books and Open Library are searched at the same time and the results are merged.
    No API key is needed. You can filter by language. Picking a result fills in the details and downloads the cover.
  - **Scan barcode** uses Google's code scanner, so no camera permission is needed.
  - **Enter manually**.
- **Library**: every book with a status (Reading, Want to read, Finished, Paused, Dropped). Filter, search,
  sort (status, recently added, title, author, rating, date finished), and list or grid view.
- **Finish estimate**: after each log, and on Home and the book page, how many days are left at
  your pace so far (pages per day since you started).
- **Notes**: all memos and quotes from every book, with search and filters. A memo or quote
  can include a photo of the page (camera or gallery); tap it to zoom in.
- **Words**: keep interesting words you meet while reading (Notes → Words, a book's page,
  or the word button on a Home card). Type the word and its pronunciation, part of speech,
  meaning, example and origin fill in from Free Dictionary and Wiktionary; pick another
  meaning or edit anything. Pronunciations are respelled Word Nerd-style ("sib-uh-RIT-ik").
- **Word Nerd**: if the [Word Nerd](https://github.com/Yuri054/Word-Nerd) dictionary app is
  installed, "Save and add to Word Nerd" sends the word there, under its My Words theme.
- **Insights**: yearly statistics (books, pages, time, streaks, monthly charts) and a reading calendar
  that shows the cover of what you read each day.
- **Save reading session**: set the date and time, pick the page you reached on a scroll wheel (with %) or
  type it in, tap "I've read it all", and optionally add how long you read.
- **Book details**: format, progress unit (pages or %), progress, rating, status, dates (started, finished,
  target), description, review and notes. A **reading history timeline** is grouped by Day N, and each
  session can be edited or deleted.
- **Tags** (genres) on every book. They're shown on the book page, editable, searchable, and filterable in
  the Library. Online search suggests them from Google Books categories and Open Library subjects.
- **Widget**: the book you're reading, how far in you are, and your reading streak. Tap it to open Buchmory.
- **Settings** (gear icon on Home): yearly goal, search language, theme, dynamic colour,
  **backup and restore** to a `.zip` file you can keep on Google Drive or elsewhere, and
  **Import from Bookmory**.

### Importing from Bookmory

In Bookmory, make a backup file (`.bookmory`). Then in Buchmory open *Settings → Import from Bookmory* and
pick that file. Books are **added** to your library, and books already in it (same title and author,
or same ISBN) are skipped. The import brings over:

- title, authors, publisher, ISBN, description and tags; covers are downloaded
- status, format (paperback / e-book / audiobook) and pages-or-percent tracking
- start and finish dates, star rating (rounded to whole stars) and review
- the page log of each read, which becomes reading sessions on the day they were recorded (in the time zone you were in)
- notes, if the backup contains any

All data is stored on the device in a Room (SQLite) database. The app only goes online to search for books and download covers.

## Tech stack

| Area | Library |
| --- | --- |
| UI | Jetpack Compose, Material 3, Material Icons Extended |
| Navigation | Navigation Compose |
| Persistence | Room (KSP) |
| Images | Coil |
| Architecture | MVVM, ViewModel + StateFlow, a simple repository |

`minSdk` 26, `targetSdk`/`compileSdk` 35.

## Building

Open the project in Android Studio (Ladybug or newer) and run the `app` configuration, or from the command line:

```bash
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # unit tests for statistics and search parsing
```

## Project layout

```
app/src/main/java/com/buchmory/app/
├── data/            Entities, DAOs, Room database, repository, statistics, online search
└── ui/
    ├── library/     Library screen
    ├── book/        Book details, log-reading sheet, memo dialog
    ├── search/      Online book search
    ├── edit/        Add / edit book
    ├── calendar/    Reading calendar
    ├── stats/       Statistics
    ├── components/  Cover, rating bar, date picker, formatting helpers
    └── theme/       Material 3 theme
```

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
- **Notes**: all memos and quotes from every book, with search and filters.
- **Insights**: yearly statistics (books, pages, time, streaks, monthly charts) and a reading calendar
  that shows the cover of what you read each day.
- **Save reading session**: set the date and time, pick the page you reached on a scroll wheel (with %) or
  type it in, tap "I've read it all", and optionally add how long you read.
- **Book details**: format, progress unit (pages or %), progress, rating, status, dates (started, finished,
  target), description, review and notes. A **reading history timeline** is grouped by Day N, and each
  session can be edited or deleted.
- **Settings** (gear icon on Home): yearly goal, search language, theme, dynamic colour, and
  **backup and restore** to a `.zip` file you can keep on Google Drive or elsewhere.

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

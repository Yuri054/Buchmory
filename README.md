# Buchmory

An Android app for tracking your reading progress and history, built with
Kotlin, Jetpack Compose and **Material 3** (Material You dynamic colour on Android 12+).

## Features

- **Library**: all your books with a reading status (Reading, Want to read,
  Finished, Paused, Dropped), filter chips, search by title or author, and a list or grid view.
- **Online book search**: tap "Add book" and search by title, author or ISBN.
  [Google Books](https://developers.google.com/books) and [Open Library](https://openlibrary.org/developers/api)
  are searched at the same time and the results merged (no API key needed). Picking a result fills in the
  title, author, publisher, page count, ISBN and description, and downloads the cover.
  You can still add a book manually.
- **Book details**
  - Progress (% and pages), tap to change the status, and a 1–5 star rating.
  - **Log reading** sheet with a built-in stopwatch, the page reached and the date.
    Logging moves the book to *Reading*. Reaching the last page marks it *Finished*.
  - Reading speed (pages per hour) and an estimate of the time left.
  - **Memos & quotes** with optional page numbers.
  - Full reading history. Deleting the latest session rolls the page back.
- **Add / edit book**: title, author, publisher, page counts, status, start and finish dates
  (Material date picker), rating, review, and a cover photo from the system photo picker.
- **Reading calendar**: a month grid that shows the cover of the book you read each day.
  Tap a day to see its sessions.
- **Statistics** for any year: books finished, pages read, reading time, days read,
  current and longest streak, monthly bar charts, finished books, and library breakdown.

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

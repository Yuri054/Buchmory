# Buchmory

An Android app for tracking your reading progress and history, built with
Kotlin, Jetpack Compose and **Material 3** (Material You dynamic colour on Android 12+).

## Features

- **Library**: all your books with a reading status (Reading, Want to read,
  Finished, Paused, Dropped), filter chips, search by title or author, and a list or grid view.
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

All data is stored on the device in a Room (SQLite) database.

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
./gradlew testDebugUnitTest    # unit tests for the statistics logic
```

## Project layout

```
app/src/main/java/com/buchmory/app/
├── data/            Entities, DAOs, Room database, repository, statistics
└── ui/
    ├── library/     Library screen
    ├── book/        Book details, log-reading sheet, memo dialog
    ├── edit/        Add / edit book
    ├── calendar/    Reading calendar
    ├── stats/       Statistics
    ├── components/  Cover, rating bar, date picker, formatting helpers
    └── theme/       Material 3 theme
```

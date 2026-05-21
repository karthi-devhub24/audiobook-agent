# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Build debug APK
./gradlew assembleDebug

# Install on connected device/emulator
./gradlew installDebug

# Install APK via adb (device must have USB Debugging enabled)
adb install app/build/outputs/apk/debug/app-debug.apk

# Build release APK
./gradlew assembleRelease

# Run lint
./gradlew lint

# Type-check without building (KSP annotation processing + compile)
./gradlew compileDebugKotlin

# Clean build
./gradlew clean
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Architecture

### Data flow

```
Room (AppDatabase)
  ↓  Flow / DAO
BookRepository  ←→  BookViewModel  ←→  TTSEngine
                         ↓
                   Compose UI (BookScreen / LibraryScreen)
                         ↓
                   SettingsRepository (DataStore)
```

### Dependency injection

Hilt is wired through `AudiobookApplication` (`@HiltAndroidApp`). `AppModule` (singleton scope) provides `AppDatabase`, `BookDao`, `ChapterDao`. `SettingsRepository` and `NovelScraper` are `@Singleton @Inject constructor` — Hilt injects them automatically. ViewModels use `@HiltViewModel`.

### Persistence

- **Room** (`AppDatabase`, `BookDao`, `ChapterDao`) — `books` and `chapters` tables. `Book.lastReadChapterId` + `lastReadPosition` track resume state.
- **DataStore Preferences** (`SettingsRepository`) — persists `AppSettings` (voice, rate, pitch, volume, autoPlayNext, highlightSentences, chunkMode). Key: `"app_settings"`.
- **DB versioning**: `AppDatabase` is at version 2. Always add a `Migration` object when changing schema — never use `fallbackToDestructiveMigration()`. Current history: v1→v2 adds `coverImageUrl TEXT` to `books`.
- **`BookRepository.deleteBook`** manually deletes chapters first (`chapterDao.deleteByBookId`), then the book — Room cascade delete is not configured.

### Resume position & rewind

`Book.lastReadPosition` stores the sentence index to resume from. The saved value is always pre-rewound by 2 sentences so the next session replays slightly earlier context. Save points:

- **Pause** (`togglePlay` PLAYING→PAUSED): saves `max(0, currentIndex - 2)` to DB immediately.
- **Sleep timer fires** (`sleepTimerFired()`): saves rewound index, updates `currentSentenceIndex` in UI state to the same rewound value, stops TTS.
- **ViewModel destroyed** (`onCleared`): if playerState is not IDLE, commits the rewound position via `runBlocking(Dispatchers.IO)` before the scope is cancelled.

On first load, `loadData()` detects `current.isLoading == true` and restores `currentSentenceIndex` from `book.lastReadPosition` (clamped to sentence count). Subsequent flow emissions (settings changes, etc.) leave the live index untouched.

### Sleep timer

`BookViewModel.setSleepTimer(minutes)` starts a `viewModelScope` coroutine that delays then calls `sleepTimerFired()` — **not** `stop()`. `sleepTimerFired()` rewinds the position, saves to DB, and sets the UI state without resetting `currentSentenceIndex` to 0. `stop()` (user-triggered stop button) still resets to 0.

### TTS pipeline

`TTSEngine` wraps Android `TextToSpeech`. Critical invariant: **`onSentenceStart` is invoked before `tts?.speak()`** inside `speakCurrent()`, not inside `UtteranceProgressListener.onStart()`. `onStart` fires after audio has already begun, causing visible highlight lag at speeds above 1x — the same issue as Chromium's `onstart`.

`BookViewModel` manages the pipeline:
1. `selectChapter()` / `loadData()`: sentences = `TextSplitter.splitText(TextSplitter.stripDoubleQuotes(chapter.body), chunkMode)`
2. `togglePlay()`: passes `sentences.map { TextSplitter.sanitizeForTTS(it) }` to `ttsEngine.play()`
3. `uiState.sentences` holds raw (display-clean, no sanitization) sentences — the same split used by the sentence highlighter.

`VoiceUi.optionsForVoices()` converts raw engine IDs (e.g. `en-us-x-sfg-network`) to human-readable `"English (United States) (online)"` labels for the voice picker. It disambiguates duplicate locale labels using the engine ID tail.

### Text processing (`utils/TextSplitter.kt`)

Three-step pipeline — order matters:

1. **`stripDoubleQuotes(text)`** — removes `"` `"` `"` `„` `‟`. Applied at DB write time (`NovelScraper`) AND before splitting in `BookViewModel` (covers pre-existing chapters).
2. **`splitText(strippedText, mode)`** — sentence or paragraph split. No sanitization inside `splitIntoSentences` — this is the invariant that keeps display indices == TTS indices.
3. **`sanitizeForTTS(sentence)`** — applied per-sentence, only at speak time. Converts smart apostrophes → `'`, dashes → `,`, ellipsis → `.`.

`splitTextByParagraphs(text, mode)` returns `List<List<String>>` (outer = paragraphs, inner = sentences). Its `.flatten()` is guaranteed to match `splitText()` element-for-element when both receive the same input.

### Scraping (`scraper/NovelScraper.kt`)

Direct OkHttp + Jsoup — no CORS proxy needed (native HTTP). Strips ads (`[id^=pf-]`, `[data-format]`), nav elements (`.chr-nav`, `#chr-nav-top/bottom`), and chapter headings. Double quotes stripped from each paragraph at import time so stored body is clean.

`extractChapterNumber(url)` — regex `chapter[-_]?(\d+)` — used to auto-populate the "From" field and to initialize the `position` counter in the import loop.

### Import loop (`LibraryViewModel.createBook`)

`LibraryViewModel` exposes `importState: StateFlow<ImportState>` — a sealed class with states: `Idle | Previewing | Preview | Importing(fetched, currentTitle) | Done | Error`. The UI observes this to show progress and errors.

Same rules as web `CreateBookModal`: `position` starts at `extractChapterNumber(url)`. `fromChapter` / `toChapter` are nullable — null **To** means no cap (`Int.MAX_VALUE`); null **From** means `startAt = urlStart`. If From is set, `startAt = max(urlStart, fromChapter)`. Chapters before `startAt` are still fetched (to follow next links) but not saved. Loop runs while `currentUrl != null && position <= endAt`, then `delay(600)` between pages. Stops when `nextUrl == null`. `NovelScraper` must not treat trailing `/` on `#next_chap` as a dead link (matches web `isDeadLink`).

### Navigation

`NavGraph.kt` uses Navigation Compose with `HashRouter`-equivalent approach. Routes: `"library"` → `LibraryScreen`, `"book/{bookId}"` → `BookScreen`.

### Highlight display

`BookScreen` uses `splitTextByParagraphs` to render one paragraph-block per paragraph, each sentence in its own `Text` or `Box` span. The active sentence index from `uiState.currentSentenceIndex` maps to the flat index across all paragraphs — same logic as the web app's `WordHighlighter`.

### Reader bar visibility

Top and bottom bars toggle on screen tap (`barsVisible = !barsVisible`). There is no scroll-based hide logic — the `LaunchedEffect` watching `readerListState.isScrollInProgress` was removed. `ReaderPanel`'s `onTap` callback drives the toggle; autoscroll from TTS does not affect bar visibility.

### Book deletion (undo)

Deletion is optimistic: `LibraryViewModel.deleteBook(bookId)` filters the book out of the `books` StateFlow immediately via `_pendingDeleteId`, then starts a 10-second `deleteJob` coroutine before touching the DB. `undoDelete()` cancels the job and clears the filter — the book reappears with no DB write. `onCleared()` commits any still-pending delete via `runBlocking(Dispatchers.IO)` so the book doesn't ghost-resurrect on the next launch. The UI shows a `Snackbar` with an "Undo" action (`SnackbarDuration.Long`); the confirmation `AlertDialog` has been removed.

## Key SDK versions

- `compileSdk` 34, `minSdk` 26
- Compose BOM 2024.06.00
- Room 2.6.1 + KSP
- Hilt 2.51.1
- OkHttp 4.12.0
- Jsoup 1.17.2
- DataStore 1.1.1
- Navigation Compose 2.7.7
- Coil 2.6.0 (cover image loading)

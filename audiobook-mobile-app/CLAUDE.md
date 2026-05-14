# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
# Build debug APK
./gradlew assembleDebug

# Install on connected device/emulator
./gradlew installDebug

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

### TTS pipeline

`TTSEngine` wraps Android `TextToSpeech`. Critical invariant: **`onSentenceStart` is invoked before `tts?.speak()`** inside `speakCurrent()`, not inside `UtteranceProgressListener.onStart()`. `onStart` fires after audio has already begun, causing visible highlight lag at speeds above 1x — the same issue as Chromium's `onstart`.

`BookViewModel` manages the pipeline:
1. `selectChapter()` / `loadData()`: sentences = `TextSplitter.splitText(TextSplitter.stripDoubleQuotes(chapter.body), chunkMode)`
2. `togglePlay()`: passes `sentences.map { TextSplitter.sanitizeForTTS(it) }` to `ttsEngine.play()`
3. `uiState.sentences` holds raw (display-clean, no sanitization) sentences — the same split used by the sentence highlighter.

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

`position` starts at `extractChapterNumber(url)` (the chapter number from the pasted URL), not at 1. Chapters outside `fromChapter..toChapter` are fetched (to follow next-chapter links) but not saved. Loop ends when `position >= toChapter` or `nextUrl == null`.

### Navigation

`NavGraph.kt` uses Navigation Compose with `HashRouter`-equivalent approach. Routes: `"library"` → `LibraryScreen`, `"book/{bookId}"` → `BookScreen`.

### Highlight display

`BookScreen` uses `splitTextByParagraphs` to render one paragraph-block per paragraph, each sentence in its own `Text` or `Box` span. The active sentence index from `uiState.currentSentenceIndex` maps to the flat index across all paragraphs — same logic as the web app's `WordHighlighter`.

## Key SDK versions

- `compileSdk` 34, `minSdk` 26
- Compose BOM 2024.06.00
- Room 2.6.1 + KSP
- Hilt 2.51.1
- OkHttp 4.12.0
- Jsoup 1.17.2
- DataStore 1.1.1
- Navigation Compose 2.7.7

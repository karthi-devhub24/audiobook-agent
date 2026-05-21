# Audiobook Agent — Mobile App Context

Android app that turns web-hosted novels into audiobooks. The user pastes a chapter URL, the app scrapes all chapters from the site, stores them locally, and reads them aloud with sentence-level highlight sync.

---

## User-facing flows

### 1. Import a book

1. User taps the **+** FAB on the Library screen.
2. Pastes a chapter URL (e.g. `https://site.com/b/novel-name/chapter-1`).
3. Optionally taps **Auto-fill from URL** — the app fetches the book's landing page (`/b/{slug}`) and returns a suggested title and cover image URL.
4. User sets title, chapter range (From / To), and cover colour.
5. Taps **Start Import** — the app walks the "Next chapter" link chain, scraping and saving chapters one by one with a 600 ms courtesy delay between requests.
6. Progress is shown live (chapters saved, current title). User can tap **Stop** at any time; already-saved chapters are kept.
7. On completion the book appears in the grid.

### 2. Read / listen to a book

1. User taps a book card → navigates to the reader screen.
2. The last-read chapter and sentence position are restored automatically (with a 2-sentence rewind so context is not lost).
3. Tapping the screen toggles the top/bottom bars (title bar + playback bar). Bars start visible.
4. Bottom bar controls: ⏮ prev chapter, ⏪ prev sentence, ▶/⏸ play/pause, ⏩ next sentence, ⏭ next chapter, speed chips (0.75× – 2×).
5. While playing, the current sentence is highlighted in amber. The reader auto-scrolls to keep it visible.
6. User can open the chapter list (drawer) or settings panel from the top bar.

### 3. Playback settings

Accessible via the ⚙ icon. Settings persist across sessions (DataStore):

| Setting | Default | Notes |
|---|---|---|
| Voice | System default | Filtered to English voices; groups on-device vs online |
| Speed | 1× | Range 0.5×–3.0× |
| Pitch | 1.0 | Range 0.5–2.0 |
| Volume | 100% | Range 0–100% |
| Auto-play next | On | Moves to the next chapter when current ends |
| Highlight sentences | On | Amber highlight tracks the spoken sentence |
| Reading mode | Sentence | Sentence or Paragraph chunking |
| Font size | 16 | 16–40 pt |
| Font family | Default (Roboto) | 8 device font options |
| Sleep timer | Off | 15 / 30 / 60 min; stops playback and saves position |
| Dark mode | On | Toggle via sun/moon icon in top bar |

### 4. Delete a book

User taps the delete icon on a book card. The book disappears from the list immediately and a **Snackbar** appears with an **Undo** button (10-second window). If Undo is not tapped, the DB deletion commits after the window expires. No confirmation dialog.

### 5. Resume import

Books imported with a chapter cap show a download icon. Tapping it opens the Resume Import dialog pre-filled with the next URL and chapter number so the user can extend the book.

---

## Data fetching — how the scraper works

### Network layer

`NovelScraper` (singleton, OkHttp + Jsoup) makes direct HTTP requests — no CORS proxy needed since this is native Android.

```
OkHttpClient
  connectTimeout: 15s
  readTimeout:    30s
  followRedirects: true
  User-Agent: Desktop Chrome (avoids mobile layouts where #next_chap href is JS-populated)
  Referer: https://www.google.com/
```

Requests are retried up to 3 times on `IOException` with exponential back-off (2 s, 4 s).

### Chapter scraping (`scrapeChapter`)

For each page:

1. **Fetch HTML** via OkHttp, using the final redirect URL as the Jsoup base (so relative hrefs resolve correctly).
2. **Extract next-chapter link** (before any DOM cleanup):
   - Selectors tried in order: `#next_chap`, `a.next_chap`, `a[rel=next]`, `a[data-chapter-nav=next]`
   - Link is discarded if `disabled`, blank, `"null"`, `"#"`, `javascript:…`, or ends with `/null` → chain stops.
3. **Clean the DOM**: removes ads (`[id^=pf-]`, `[data-format]`), nav bars (`.chr-nav`, `.chapter-nav`, `#chr-nav-top`, `#chr-nav-bottom`), scripts, styles.
4. **Extract title** (priority order):
   - `h2.chr-title` / `.chr-title` / `.chapter-title`
   - Heading tags inside `#chr-content`
   - `<title>` tag split on `|` and ` - `
5. **Extract body** from content container (`#chr-content`, `.chr-c`, `#chapter-content`, `.chapter-content`, `#content`, `.text-left`, `.reading-content`):
   - Chapter heading tags (`<h1>`–`<h6>` starting with "chapter") are removed.
   - All `<p>` tags are extracted, trimmed, and joined with `\n\n`.
   - Double-quote characters (`" " " „ ‟`) are stripped at this stage so stored text is clean.
   - Falls back to all `<p>` tags in the document if no content container is found.
6. Returns `ScrapedChapter(title, body, nextUrl?)`.

### Book meta scraping (`scrapeBookMeta`)

Called during Auto-fill preview:

1. Derives the book landing page URL by matching `(https?://[^/]+/b/[^/]+)` in the chapter URL.
2. Fetches the landing page and extracts:
   - **Title**: from URL slug (hyphens → spaces, title-cased) or `h3.title[itemprop=name]` / `<title>`.
   - **Cover image**: `meta[itemprop=image]` (schema.org) → `div.book img` → `div.books img`.
3. Returns `BookMeta(suggestedTitle, coverImageUrl?)`.

### Chapter number extraction

`extractChapterNumber(url)` — regex `chapter[-_]?(\d+)` (case-insensitive). Used to:
- Auto-populate the "From" field in the import dialog.
- Initialise the `position` counter in the import loop.
- Default 1 if no match.

### Import loop (`LibraryViewModel.createBook`)

```
position = extractChapterNumber(url)
startAt  = max(position, fromChapter)   // fromChapter may be null → startAt = position
endAt    = toChapter ?: Int.MAX_VALUE

while (currentUrl != null && position <= endAt):
    scrape currentUrl
    if position >= startAt:
        save chapter to Room
        fetched++
    nextUrl = scraped.nextUrl
    if nextUrl == null: break
    position++
    currentUrl = nextUrl
    delay(600ms)
```

Chapters before `startAt` are fetched (to follow the next-link chain) but not saved — matches the web app behaviour. On cancellation (`CancellationException`), whatever was fetched is persisted via `withContext(NonCancellable)` before returning.

---

## Architecture

### Layer diagram

```
┌─────────────────────────────────────────────────┐
│                   Compose UI                     │
│   LibraryScreen          BookScreen              │
│   (grid, search,         (reader, playback bar,  │
│    import dialog)         settings sheet)        │
└────────────┬────────────────────┬───────────────┘
             │ StateFlow           │ StateFlow
             ▼                    ▼
   LibraryViewModel         BookViewModel
        │                        │  │
        │                        │  └── TTSEngine
        ▼                        ▼
   BookRepository          SettingsRepository
        │                  (DataStore Preferences)
        ▼
   Room (AppDatabase)
   ┌─────────┐  ┌──────────┐
   │  books  │  │ chapters │
   └─────────┘  └──────────┘
        ▲
   NovelScraper
   (OkHttp + Jsoup)
```

### Dependency injection

Hilt (`@HiltAndroidApp` on `AudiobookApplication`). `AppModule` provides `AppDatabase`, `BookDao`, `ChapterDao` as singletons. `SettingsRepository` and `NovelScraper` are `@Singleton @Inject constructor`. ViewModels use `@HiltViewModel`.

### Navigation

Navigation Compose with two destinations:

| Route | Screen | ViewModel scope |
|---|---|---|
| `"library"` | `LibraryScreen` | `LibraryViewModel` scoped to Library backstack entry |
| `"book/{bookId}"` | `BookScreen` | `BookViewModel` (per entry) + `LibraryViewModel` shared from Library entry |

`LibraryViewModel` is shared into `BookScreen` so resume-import state is preserved across the navigation boundary without re-fetching.

---

## Data models

### `Book` (Room `books` table)

| Column | Type | Purpose |
|---|---|---|
| `id` | String (UUID) | Primary key |
| `title` | String | Display name |
| `coverColor` | Int (ARGB) | Colour tile fallback if no cover image |
| `coverImageUrl` | String? | Remote image URL (added in DB v2) |
| `createdAt` | Long | Epoch ms; library is sorted descending |
| `lastReadChapterId` | String? | Resume chapter |
| `lastReadPosition` | Int | Resume sentence index (pre-rewound by 2) |
| `startChapterNumber` | Int? | First imported chapter number |
| `endChapterNumber` | Int? | Last imported chapter number |
| `nextImportUrl` | String? | URL to continue from on resume import |

### `Chapter` (Room `chapters` table)

| Column | Type | Purpose |
|---|---|---|
| `id` | String (UUID) | Primary key |
| `bookId` | String | Foreign key (manual cascade — Room cascade not configured) |
| `order` | Int | Display/playback order |
| `title` | String | Chapter heading |
| `body` | String | Clean text (double-quotes already stripped) |
| `wordCount` | Int | Shown in reader footer |
| `completedAt` | Long? | Unused; reserved |

### DB versioning

Current version: **2**. Always add a `Migration` object — never `fallbackToDestructiveMigration()`. v1→v2 added `coverImageUrl TEXT` to `books`.

---

## Text processing pipeline

Order matters — do not reorder steps.

```
Raw body (from DB)
    │
    ▼
stripDoubleQuotes()          — removes " " " „ ‟
    │                          (also applied at scrape time; this covers pre-existing chapters)
    ▼
splitText(mode) / splitTextByParagraphs(mode)
    │
    ├─ SENTENCE mode: protects abbreviations (Mr. Mrs. Dr. etc.) → splits on [.!?] → restores
    └─ PARAGRAPH mode: splits on blank lines
    │
    ▼
  Display sentences (uiState.sentences / paragraphSentences)
    │                        [indices here == TTS indices — never sanitize between these two]
    ▼
sanitizeForTTS() per sentence — only at speak time
    │  ' ' → '  (smart quotes)
    │  – — → ,  (dashes → pause)
    │  … → .    (ellipsis → period)
    │    → space
    ▼
  TTS input
```

`splitTextByParagraphs()` returns `List<List<String>>`. Its `.flatten()` is guaranteed identical to `splitText()` — this invariant keeps the highlight sentence index aligned with the paragraph/sentence indices in the reader.

---

## TTS pipeline

`TTSEngine` wraps Android `TextToSpeech`. All sentences for a chapter are held in a flat list; the engine plays them sequentially via `speakCurrent()`.

### Highlight timing invariant

`onSentenceStart` is called **before** `tts.speak()` inside `speakCurrent()` — not inside `UtteranceProgressListener.onStart()`. `onStart` fires after audio has already begun, causing visible highlight lag at speeds above 1×. Pre-firing the callback keeps the highlight in sync.

### Session ID

Every `play()`, `stop()`, or `seekTo()` increments `playSessionId`. Each utterance is tagged `"s_{sessionId}_{index}"`. `onDone` rejects any callback whose session ID doesn't match the current one — prevents stale callbacks from a previous play session triggering spurious navigation or highlight updates.

### State machine

```
IDLE ──play()──▶ PLAYING ──pause()──▶ PAUSED
                    │                    │
                    │                  resume()
                    │                    │
                    └◀───────────────────┘
                    │
                  stop() / onEnd / onError
                    │
                    ▼
                  IDLE
```

`BookViewModel` owns the state (`PlayerState` enum). `TTSEngine` is stateful but dumb — it calls callbacks; the ViewModel decides what to do next.

### Audio focus

`BookViewModel` requests `AUDIOFOCUS_GAIN` before playing and abandons it on stop/idle. Any focus loss (phone call, navigation, other apps) triggers an immediate pause with no auto-resume.

### MediaSession

A `MediaSession` is maintained so Android routes headphone button events (play/pause) to `BookViewModel.togglePlay()` even when the screen is off.

---

## Resume position

`Book.lastReadPosition` stores the sentence index to resume from. The saved value is always **pre-rewound by 2 sentences** so the next session replays a little earlier for context.

| Event | Saves position? | Index saved |
|---|---|---|
| User pauses | Yes | `max(0, current - 2)` |
| Sleep timer fires | Yes | `max(0, current - 2)` |
| ViewModel destroyed (back button, etc.) | Yes | `max(0, current - 2)` via `runBlocking(Dispatchers.IO)` |
| User taps stop button | No | Resets to 0 |
| User selects a new chapter | No | Saves 0 for the new chapter |

On first load, `loadData()` detects `current.isLoading == true` and sets `currentSentenceIndex` from `book.lastReadPosition`. Subsequent Flow emissions (settings changes, chapter DB updates) leave the live index untouched.

---

## Persistence

### Room (`AppDatabase`)

- `BookDao`: CRUD + `updateLastRead(bookId, chapterId, position)`, ordered query by `createdAt DESC`.
- `ChapterDao`: CRUD + `getByBookId` (Flow), `getByBookIdOnce` (suspend), `deleteByBookId`.
- Manual cascade: `BookRepository.deleteBook` calls `chapterDao.deleteByBookId` then `bookDao.deleteById`.

### DataStore Preferences (`SettingsRepository`)

Single preference file `"app_settings"`. All `AppSettings` fields are read as a `Flow<AppSettings>` and updated atomically via `dataStore.edit { }`. Settings changes propagate to `BookViewModel.loadData()`'s `combine` collector which applies them to `TTSEngine` immediately.

---

## Book deletion — undo pattern

Deletion is optimistic. `LibraryViewModel` holds a `_pendingDeleteId: MutableStateFlow<String?>`. The `books` StateFlow filters out the pending ID so the card disappears immediately. A 10-second `deleteJob` coroutine then commits the actual DB delete. `undoDelete()` cancels the job and clears the filter — the book reappears with no DB write. `onCleared()` commits any still-pending delete via `runBlocking(Dispatchers.IO)` to prevent ghost-resurrection on next launch.

---

## Key dependencies

| Library | Version | Role |
|---|---|---|
| Compose BOM | 2024.06.00 | All Compose UI |
| Room + KSP | 2.6.1 | Local database |
| Hilt | 2.51.1 | Dependency injection |
| Navigation Compose | 2.7.7 | Screen routing |
| DataStore Preferences | 1.1.1 | Settings persistence |
| OkHttp | 4.12.0 | HTTP client for scraping |
| Jsoup | 1.17.2 | HTML parsing |
| Coil | 2.6.0 | Cover image loading |
| `compileSdk` 34, `minSdk` 26 | — | Android target |

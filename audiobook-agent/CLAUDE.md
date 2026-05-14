# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
npm run dev        # start dev server at http://localhost:5173 (or next free port)
npm run build      # tsc -b && vite build  (type-check + production bundle → dist/)
npm run lint       # eslint across all source files
npm run preview    # serve the production build locally
npx tsc --noEmit   # type-check only, no build
```

No test runner is configured.

## Architecture

### Data flow overview

```
IndexedDB (Dexie)
  ↓  useLiveQuery
pages/Book.tsx  ←→  Zustand stores  ←→  useTTS hook  →  WebSpeechEngine
                                                              ↓
                                                     window.speechSynthesis
```

### Persistence layers

- **IndexedDB via Dexie** (`src/db/dexie.ts`) — `books` and `chapters` tables. All book/chapter data lives here.
- **Zustand stores** (all in `src/store/`) — three stores, none of which persist chapters:
  - `playerStore` — runtime playback state (status, chapterId, sentenceIndex, sentences array). Not persisted.
  - `settingsStore` — TTS settings (voice, rate, pitch, volume, chunkMode, etc.). Persisted to `localStorage` under key `audiobook-settings`.
  - `uiStore` — theme + drawer state. Only `theme` is persisted (`audiobook-ui`).

### TTS pipeline

`useTTS` (`src/hooks/useTTS.ts`) is the single entry point for all playback. It:
1. Calls `stripDoubleQuotes(text)` on the raw chapter body, then `splitText(cleanText, chunkMode)`, then `.map(sanitizeForTTS)` — yielding the sentences array passed to both the store and the engine. **The split must happen on the stripped-but-not-sanitized text** so that display indices and TTS indices stay in sync (sanitization changes quote characters that the sentence-split regex matches on).
2. Lazily creates a singleton `WebSpeechEngine` instance (held in `engineRef`).
3. Reads settings imperatively from `useSettingsStore.getState()` inside `play()` to avoid stale closures.

`WebSpeechEngine` (`src/tts/WebSpeechEngine.ts`) wraps `window.speechSynthesis`:
- Calls `onSentenceStart(index)` **before** `speak()`, not inside `utt.onstart`. Chromium fires `onstart` after audio has already begun; calling it before keeps the highlight in sync.
- Uses `cancel()` instead of `pause()` for Chromium/Brave compatibility. A **double-cancel pattern** is required: `play()`, `pause()`, and `resume()` all call `cancel()` before `speakCurrent()` calls its own `cancel()`. A single cancel on an idle queue freezes Chromium's synthesis API.
- A watchdog timer advances to the next sentence if `onend` never fires (some browsers skip it for very short utterances).

### Text processing (`src/utils/textSplitter.ts`)

- `stripDoubleQuotes(text)` — removes `"` `"` `"` `„` `‟`. Applied at display time and before TTS splitting so both layers are in sync for existing DB chapters.
- `sanitizeForTTS(sentence)` — applied **per sentence after splitting** (not on the whole text before splitting). Converts smart apostrophes, em/en dashes, ellipsis.
- `splitTextByParagraphs(text, mode)` — returns `string[][]` (outer = paragraphs, inner = sentences). The `flat()` of this result is guaranteed to match `splitText()` sentence-for-sentence, so `player.sentenceIndex` can index into either.

### URL scraping (`src/services/novelScraper.ts`)

- Browser can't fetch novel sites directly (CORS); two proxies are tried in sequence: `corsproxy.io` then `allorigins.win`.
- `scrapeChapter` strips Pubfuture ads (`[id^="pf-"]`, `[data-format]`) and nav elements before extracting body paragraphs. Double quotes are stripped from paragraph text at import time.
- `scrapeBookMeta` only parses the URL slug (no fetch required).
- `extractChapterNumber(url)` — regex `chapter[-_]?(\d+)` — used to auto-fill the "From" field and to initialise the `position` counter in the import loop so it matches the URL's actual chapter number.

### Import loop (`src/components/library/CreateBookModal.tsx`)

- `position` starts at `urlChapterStart` (chapter number from pasted URL), not at 1. This avoids trying to follow N-1 "next" links for mid-series imports.
- Chapters before `startAt` are fetched (to follow next-chapter links) but not saved to DB.
- 600 ms delay between requests (`DELAY_MS`).

### Display (`src/components/reader/`)

- `ReaderPanel` applies `stripDoubleQuotes(chapter.body)` before rendering — handles chapters imported before the scraper-level fix.
- While playing, switches from a `whitespace-pre-wrap` paragraph to `WordHighlighter`. `WordHighlighter` renders one `<p>` per paragraph so the original paragraph structure is preserved. Each sentence inside is a `<span>`; the active one gets an amber highlight.

### Routing

`HashRouter` is used (required for Brave Side Panel extension compatibility). Routes: `/` → Library, `/book/:id` → Book.

### TypeScript config note

`verbatimModuleSyntax: true` is set. All type-only imports must use `import type { X }` syntax.

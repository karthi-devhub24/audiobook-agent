# Audiobook Agent — Detailed Plan

## Overview

A fully offline audiobook application where users can:
- Maintain a **multi-book library** and create/select novels from it
- Add novel text **chapter by chapter**
- Play chapters with configurable **TTS voice-over**
- Use on **mobile phone** (PWA, installable via Brave/Chrome "Add to Home Screen")
- Use as a **Brave Browser Side Panel extension** on desktop

---

## Confirmed Decisions

| Question | Decision |
|---|---|
| Single or multi-book? | **Multi-book library** |
| Kokoro bundled or optional? | **Optional download** (user triggers it in settings) |
| Target browser | **Brave (Chromium)** — primary; any modern browser via PWA |
| Export audio? | **No** (Phase 4 consideration only) |
| EPUB/PDF import? | **No** — plain text (.txt) import only |
| Mobile support | **Yes** — PWA, mobile-first responsive layout |
| Brave extension | **Yes** — Side Panel extension (same codebase, dual build) |

---

## Deployment Strategy

### Two outputs from one codebase

```
Build target 1: PWA Web App
  → Works in any browser
  → Installable on Android/iOS via "Add to Home Screen" in Brave
  → Hosted locally (npm run dev) or as a static build

Build target 2: Brave/Chrome Extension (Side Panel)
  → Loads as a persistent side panel alongside any webpage
  → Uses chrome.storage for settings, IndexedDB for chapter data
  → Loaded as unpacked extension in Brave (dev) or published to Chrome Web Store
  → Works on Brave desktop (Windows/Mac/Linux)
```

Both targets share 100% of the React app source. The only differences:
- Extension needs `manifest.json` + `background.ts` service worker
- Extension build uses `vite-extension.config.ts` (no content hash on filenames)
- PWA build uses `vite.config.ts` with `vite-plugin-pwa`

---

## Tech Stack

### Frontend
| Layer | Choice | Reason |
|---|---|---|
| Framework | **React 18 + Vite** | Fast dev server, great ecosystem, component-based |
| Language | **TypeScript** | Type safety for complex state (chapters, settings) |
| Styling | **Tailwind CSS v3** | Utility-first, works great for responsive/mobile |
| State | **Zustand** | Lightweight, persists to localStorage / chrome.storage |
| Storage | **IndexedDB via Dexie.js** | Stores large chapter text; works in both PWA and extension |
| UI Components | **shadcn/ui + Radix UI** | Accessible, mobile-friendly primitives |
| Routing | **React Router v6** | Hash-based routing (works in extension context) |

### TTS Engine (Offline + Free)
| Option | Library | Offline | Quality | Setup |
|---|---|---|---|---|
| **Primary** | **Web Speech API** | Always | OS-dependent | Zero |
| **Optional upgrade** | **Kokoro-js (WASM)** | After 1 download (~82MB) | Neural / high | User-triggered |

**Web Speech API notes:**
- Available in Brave, Chrome, Edge, Safari, Firefox
- Voices come from the OS — macOS has excellent built-in voices (Siri voices)
- Works on Android Brave (uses Google TTS voices)
- Split text into sentences to avoid the browser's ~32KB utterance limit

**Kokoro-js notes:**
- Runs entirely in a Web Worker via WebAssembly — no UI blocking
- ~82MB model downloaded once, cached in browser OPFS (Origin Private File System)
- Provides American/British English neural voices (male + female)
- Not available on iOS/Android (WebAssembly SIMD requirement)

---

## Feature List

### Library (Home screen)
- [ ] Grid/list of all books with cover color, title, author
- [ ] "Create new book" button → modal with title, author, accent color
- [ ] Delete book (with confirmation)
- [ ] Last-read indicator per book (chapter name + progress %)
- [ ] Search/filter books by title

### Chapter Management
- [ ] Chapter list sidebar (desktop) / bottom sheet (mobile)
- [ ] Add chapter: title + body text (auto-resizing textarea)
- [ ] Edit/delete chapters
- [ ] Drag-to-reorder chapters (desktop); long-press reorder (mobile)
- [ ] Import chapter from .txt file
- [ ] Word count per chapter
- [ ] Completion badge per chapter

### Playback
- [ ] Play / Pause / Stop controls
- [ ] Next chapter / Previous chapter buttons
- [ ] Auto-play next chapter toggle
- [ ] Sentence-level word highlight during reading
- [ ] Progress bar (% through current chapter)
- [ ] Resume from last sentence on reload

### TTS Settings
- [ ] **Voice selector** — dropdown of all available voices (grouped: OS voices / Kokoro voices)
- [ ] **Speed slider** — 0.5x to 3x, snap points at 0.5, 0.75, 1, 1.25, 1.5, 1.75, 2, 2.5, 3
- [ ] **Pitch slider** — 0.5 to 2.0
- [ ] **Volume slider** — 0% to 100%
- [ ] **Auto-play next chapter** — toggle
- [ ] **Highlight words** — toggle
- [ ] **Chunk mode** — sentence / paragraph
- [ ] **TTS Engine** — Web Speech / Kokoro (with download button + progress)
- [ ] Settings saved globally, overridable per book

### UI/UX
- [ ] Dark mode / Light mode toggle (system preference default)
- [ ] Mobile-first responsive layout (bottom nav bar on mobile)
- [ ] Touch-friendly controls (min 44px tap targets)
- [ ] Swipe left/right for next/prev chapter on mobile
- [ ] Keyboard shortcuts: Space = play/pause, → = next, ← = prev, Esc = stop
- [ ] Reading position memory per chapter (persisted to IndexedDB)
- [ ] Mini player bar at bottom when navigating away from reader

---

## Mobile Layout

```
Mobile (< 768px):
┌─────────────────────────┐
│ Header: Book title  [≡] │  ← hamburger opens chapter drawer
├─────────────────────────┤
│                         │
│   Reader / text panel   │
│   (highlighted text)    │
│                         │
├─────────────────────────┤
│ ◀  ⏸  ▶  ─────── 1.5x │  ← mini playback bar always visible
├─────────────────────────┤
│ 📚  📖  ⚙️             │  ← bottom nav: Library / Reader / Settings
└─────────────────────────┘

Desktop (≥ 768px):
┌────────────┬────────────────────────────┐
│ Chapter    │ Reader panel               │
│ list       │ (word-highlighted text)    │
│ sidebar    │                            │
│            ├────────────────────────────┤
│            │ ◀  ⏸  ▶  ── speed  vol  ⚙ │
└────────────┴────────────────────────────┘
```

---

## Brave Extension (Side Panel)

### How it works
- User clicks the extension icon in Brave toolbar
- The audiobook app opens in a **persistent side panel** (right side of browser)
- Panel stays open while the user browses other tabs
- TTS continues playing while user navigates

### Extension-specific files
```
extension/
├── manifest.json          # MV3 manifest with side_panel permission
├── background.ts          # Service worker: opens side panel on icon click
└── icons/                 # 16, 48, 128px PNG icons
```

### manifest.json structure
```json
{
  "manifest_version": 3,
  "name": "Audiobook Agent",
  "version": "1.0.0",
  "description": "Offline audiobook reader with TTS",
  "permissions": ["storage", "sidePanel"],
  "side_panel": {
    "default_path": "index.html"
  },
  "background": {
    "service_worker": "background.js"
  },
  "action": {
    "default_title": "Open Audiobook"
  },
  "icons": { "128": "icons/icon128.png" }
}
```

### Storage adapter
A thin adapter wraps both `localStorage`/IndexedDB (PWA) and `chrome.storage.local` + IndexedDB (extension) behind the same interface, so app code is identical.

---

## Application Routes (Hash-based for extension compatibility)

```
/#/                        → Library
/#/book/:id                → Reader + chapter sidebar
/#/book/:id/chapters       → Chapter list / editor (mobile full screen)
/#/book/:id/chapter/:cid   → Single chapter editor
/#/settings                → Global TTS settings
```

---

## Data Model

```ts
interface Book {
  id: string
  title: string
  author: string
  coverColor: string        // hex accent color
  createdAt: number
  lastReadChapterId: string | null
  lastReadPosition: number  // sentence index
}

interface Chapter {
  id: string
  bookId: string
  order: number
  title: string
  body: string              // full text
  wordCount: number
  completedAt: number | null
}

interface TTSSettings {
  bookId: string | 'global'
  voiceURI: string
  rate: number              // 0.5 – 3.0
  pitch: number             // 0.5 – 2.0
  volume: number            // 0.0 – 1.0
  autoPlayNext: boolean
  highlightWords: boolean
  chunkMode: 'sentence' | 'paragraph'
  engineMode: 'webspeech' | 'kokoro'
}
```

---

## Project Structure

```
audiobook-agent/
├── extension/
│   ├── manifest.json
│   ├── background.ts
│   └── icons/
├── public/
│   └── icons/
├── src/
│   ├── components/
│   │   ├── layout/
│   │   │   ├── AppShell.tsx        # Switches between mobile/desktop layout
│   │   │   ├── BottomNav.tsx       # Mobile bottom navigation
│   │   │   ├── Sidebar.tsx         # Desktop chapter sidebar
│   │   │   └── MiniPlayer.tsx      # Persistent bottom player bar
│   │   ├── reader/
│   │   │   ├── ReaderPanel.tsx
│   │   │   └── WordHighlighter.tsx
│   │   ├── controls/
│   │   │   ├── PlaybackControls.tsx
│   │   │   ├── SpeedSlider.tsx
│   │   │   └── VoiceSelector.tsx
│   │   ├── chapters/
│   │   │   ├── ChapterList.tsx
│   │   │   ├── ChapterEditor.tsx
│   │   │   └── ChapterCard.tsx
│   │   ├── library/
│   │   │   ├── BookGrid.tsx
│   │   │   ├── BookCard.tsx
│   │   │   └── CreateBookModal.tsx
│   │   └── settings/
│   │       ├── SettingsDrawer.tsx
│   │       └── KokoroDownloader.tsx
│   ├── store/
│   │   ├── playerStore.ts          # Playback state (playing, current sentence, etc.)
│   │   ├── settingsStore.ts        # TTS settings (persisted)
│   │   └── uiStore.ts              # Theme, drawer open state
│   ├── db/
│   │   ├── dexie.ts                # Dexie schema (books + chapters)
│   │   └── storageAdapter.ts       # Unified adapter: localStorage vs chrome.storage
│   ├── tts/
│   │   ├── TTSEngine.ts            # Abstract interface
│   │   ├── WebSpeechEngine.ts      # Web Speech API implementation
│   │   └── KokoroEngine.ts         # Kokoro WASM implementation (lazy loaded)
│   ├── hooks/
│   │   ├── useTTS.ts               # Unified playback hook
│   │   ├── useChapterNav.ts        # Next/prev chapter logic
│   │   ├── useSwipe.ts             # Touch swipe detection
│   │   └── useKeyboardShortcuts.ts
│   ├── pages/
│   │   ├── Library.tsx
│   │   ├── Book.tsx
│   │   ├── ChapterEditorPage.tsx
│   │   └── SettingsPage.tsx
│   ├── utils/
│   │   └── textSplitter.ts         # Split text into sentences/paragraphs
│   ├── App.tsx
│   └── main.tsx
├── vite.config.ts                  # PWA build
├── vite.extension.config.ts        # Extension build (no hash filenames)
├── tailwind.config.ts
├── tsconfig.json
└── package.json
```

---

## Implementation Phases

### Phase 1 — Core MVP
- [ ] Vite + React + TypeScript + Tailwind setup
- [ ] Dexie.js IndexedDB schema (books + chapters)
- [ ] Library page: create/list/delete books
- [ ] Chapter editor: add/edit/delete chapters
- [ ] Web Speech API TTS: play, pause, stop, next/prev chapter
- [ ] Basic mobile-responsive layout (bottom nav + bottom player)
- [ ] Settings: voice selector, speed slider, volume slider

### Phase 2 — Mobile Polish + Settings
- [ ] Word/sentence highlighting while reading
- [ ] Resume from last sentence on reload
- [ ] All TTS sliders (pitch, chunk mode, auto-play toggle)
- [ ] Dark mode toggle
- [ ] Swipe gestures (next/prev chapter on mobile)
- [ ] Keyboard shortcuts
- [ ] Per-book settings override

### Phase 3 — Brave Extension
- [ ] `extension/manifest.json` and `background.ts`
- [ ] `vite.extension.config.ts` build target
- [ ] Storage adapter (chrome.storage for settings, IndexedDB for chapters)
- [ ] Test as unpacked extension in Brave
- [ ] Side panel sizing / scrolling polish

### Phase 4 — Kokoro Neural TTS
- [ ] Kokoro Web Worker integration
- [ ] OPFS model cache + download progress UI
- [ ] Engine toggle in settings (Web Speech / Kokoro)
- [ ] Fallback to Web Speech if Kokoro not downloaded

### Phase 5 — UX Enhancements
- [ ] Drag-and-drop chapter reorder
- [ ] .txt file import per chapter
- [ ] Chapter completion tracking + reading statistics
- [ ] Book search/filter in library
- [ ] Mini player persists across route changes

---

## Dependencies

```json
{
  "dependencies": {
    "react": "^18.3.1",
    "react-dom": "^18.3.1",
    "react-router-dom": "^6.x",
    "zustand": "^4.x",
    "dexie": "^3.x",
    "dexie-react-hooks": "^1.x",
    "clsx": "^2.x",
    "tailwind-merge": "^2.x",
    "@radix-ui/react-slider": "^1.x",
    "@radix-ui/react-switch": "^1.x",
    "@radix-ui/react-select": "^2.x",
    "@radix-ui/react-dialog": "^1.x",
    "@radix-ui/react-scroll-area": "^1.x",
    "@radix-ui/react-dropdown-menu": "^2.x",
    "lucide-react": "^0.x",
    "@dnd-kit/core": "^6.x",
    "@dnd-kit/sortable": "^8.x"
  },
  "devDependencies": {
    "vite": "^5.x",
    "@vitejs/plugin-react": "^4.x",
    "typescript": "^5.x",
    "tailwindcss": "^3.x",
    "autoprefixer": "^10.x",
    "vite-plugin-pwa": "^0.x",
    "@types/chrome": "^0.x"
  }
}
```

---

## Offline & Storage Strategy

| Data | PWA Storage | Extension Storage |
|---|---|---|
| Books + chapters | IndexedDB (Dexie) | IndexedDB (Dexie) |
| TTS settings | localStorage | chrome.storage.local |
| Kokoro model | OPFS (Cache API) | OPFS (Cache API) |
| App shell / assets | Service Worker (PWA plugin) | Extension static files |
| Reading position | IndexedDB | IndexedDB |

---

## Getting Started Commands

```bash
# 1. Scaffold project
npm create vite@latest audiobook-agent -- --template react-ts
cd audiobook-agent

# 2. Install dependencies
npm install zustand dexie dexie-react-hooks react-router-dom lucide-react clsx tailwind-merge
npm install @radix-ui/react-slider @radix-ui/react-switch @radix-ui/react-select
npm install @radix-ui/react-dialog @radix-ui/react-dropdown-menu @radix-ui/react-scroll-area
npm install @dnd-kit/core @dnd-kit/sortable

# 3. Install dev dependencies
npm install -D tailwindcss autoprefixer vite-plugin-pwa @types/chrome
npx tailwindcss init -p

# 4. Start dev server
npm run dev

# 5. Build PWA
npm run build

# 6. Build extension (Phase 3)
npm run build:extension
# Then load the dist-extension/ folder as unpacked extension in Brave
# brave://extensions → Developer mode → Load unpacked
```

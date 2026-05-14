# Audiobook Agent

A fully offline audiobook reader with Text-to-Speech playback. Manage a library of novels, import chapters from web novel sites automatically, and listen with configurable voice, speed, and pitch controls.

---

## Features

- **Multi-book library** — create and manage multiple novels
- **URL import** — paste a chapter link (e.g. novelbin.com) and the agent follows "Next Chapter" links to scrape all chapters automatically
- **TTS playback** — powered by the browser's built-in Web Speech API (zero install, works offline)
- **Sentence highlighting** — active sentence is highlighted as it is read aloud
- **Configurable settings** — voice, speed (0.5x – 3x), pitch, volume, auto-play next chapter
- **Chapter management** — add, edit, delete, and drag-to-reorder chapters
- **Mobile-friendly** — bottom navigation, swipe left/right to change chapters, touch-optimised controls
- **Dark / Light mode** toggle
- **Keyboard shortcuts** — `Space` play/pause, `→` next chapter, `←` prev chapter, `Esc` stop
- **Fully offline** — all data stored in IndexedDB (no server required after first load)

---

## Tech Stack

| Layer | Library |
|---|---|
| Framework | React 19 + Vite 8 |
| Language | TypeScript |
| Styling | Tailwind CSS v3 |
| State | Zustand (persisted to localStorage) |
| Database | Dexie.js (IndexedDB) |
| UI Primitives | Radix UI |
| Drag & Drop | dnd-kit |
| Icons | Lucide React |
| Routing | React Router v7 (HashRouter) |

---

## Prerequisites

- **Node.js** v18 or higher
- **npm** v9 or higher

---

## Getting Started

### 1. Clone / open the project

```bash
cd "audiobook agent/audiobook-agent"
```

### 2. Install dependencies

```bash
npm install
```

### 3. Start the development server

```bash
npm run dev
```

Open **http://localhost:5173** in your browser (Brave recommended).

---

## All Commands

| Command | Description |
|---|---|
| `npm run dev` | Start local dev server at http://localhost:5173 |
| `npm run build` | Type-check and build for production (output → `dist/`) |
| `npm run preview` | Serve the production build locally for testing |
| `npm run lint` | Run ESLint across all source files |

---

## Usage

### Creating a book manually

1. Click **+ New Book**
2. Select the **Manual** tab
3. Enter title, author, and pick a cover color
4. Click **Create Book**
5. Use **+ Add** in the chapter sidebar to add chapters one by one

### Importing from a web novel URL

1. Click **+ New Book**
2. Select the **Import from URL** tab
3. Paste the **first chapter URL** — for example:
   ```
   https://novelbin.com/b/pocket-hunting-dimension/chapter-1
   ```
4. Click **Preview** — the book title is auto-detected from the URL slug
5. Optionally set a **max chapters** limit (leave blank to import everything)
6. Click **Start Import**

The agent follows each "Next Chapter" link automatically and saves chapters to the database as they arrive. Click **Stop & Save** at any time to keep what has been fetched so far.

> **Note:** URL import requires an internet connection to fetch novel pages. A CORS proxy (`corsproxy.io`) is used because browsers block direct cross-origin requests.

### Playback

- Select a chapter from the sidebar (desktop) or the hamburger menu (mobile)
- Press the **Play** button or hit `Space`
- Use the **speed slider** at the bottom to adjust reading pace
- Open **Settings** (gear icon, top-right) to change voice, pitch, volume, and other options

---

## Keyboard Shortcuts

| Key | Action |
|---|---|
| `Space` | Play / Pause |
| `→` | Next chapter |
| `←` | Previous chapter |
| `Esc` | Stop |

---

## Project Structure

```
audiobook-agent/
├── src/
│   ├── components/
│   │   ├── chapters/       # ChapterList, ChapterCard (add/edit/delete/reorder)
│   │   ├── controls/       # PlaybackControls, SpeedSlider, VoiceSelector
│   │   ├── layout/         # BottomNav, MiniPlayer
│   │   ├── library/        # BookCard, CreateBookModal (manual + URL import)
│   │   ├── reader/         # ReaderPanel, WordHighlighter
│   │   └── settings/       # SettingsDrawer (voice, speed, pitch, volume)
│   ├── db/
│   │   └── dexie.ts        # IndexedDB schema — books and chapters
│   ├── hooks/
│   │   ├── useKeyboardShortcuts.ts
│   │   ├── useSwipe.ts
│   │   └── useTTS.ts       # Unified TTS playback hook
│   ├── pages/
│   │   ├── Book.tsx        # Reader page with sidebar and player bar
│   │   └── Library.tsx     # Home page — book grid
│   ├── services/
│   │   └── novelScraper.ts # URL scraper (CORS proxy + HTML parser)
│   ├── store/
│   │   ├── playerStore.ts  # Playback state (playing, sentence index)
│   │   ├── settingsStore.ts # TTS settings, persisted to localStorage
│   │   └── uiStore.ts      # Theme and drawer open/close state
│   ├── tts/
│   │   └── WebSpeechEngine.ts # Web Speech API wrapper with watchdog timer
│   └── utils/
│       └── textSplitter.ts # Splits chapter text into sentences or paragraphs
├── index.html
├── package.json
├── tailwind.config.js
├── tsconfig.app.json
└── vite.config.ts
```

---

## Offline Support

All book and chapter data is stored in the browser's **IndexedDB** — nothing is sent to a server. TTS voices come from the operating system and work without internet. The only feature that requires an internet connection is **URL import**, which fetches novel pages from external sites.

---

## Roadmap

- [ ] Brave browser Side Panel extension packaging
- [ ] Kokoro-js neural TTS (higher quality offline voices, optional ~82 MB download)
- [ ] Import chapters from `.txt` file
- [ ] Reading statistics (words read, time spent per chapter)
- [ ] Export book as audio file

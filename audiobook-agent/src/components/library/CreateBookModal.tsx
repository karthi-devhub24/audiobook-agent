import { useState, useRef } from 'react';
import * as Dialog from '@radix-ui/react-dialog';
import { X, Link, CheckCircle, AlertCircle, Loader2 } from 'lucide-react';
import { clsx } from 'clsx';
import type { Book, Chapter } from '@/db/dexie';
import { COVER_COLORS, generateId, db, countWords } from '@/db/dexie';
import { scrapeChapter, scrapeBookMeta } from '@/services/novelScraper';

interface Props {
  open: boolean;
  onClose: () => void;
  onCreated: (book: Book) => void;
}

type ImportPhase =
  | { t: 'idle' }
  | { t: 'previewing' }
  | { t: 'ready' }
  | { t: 'importing'; fetched: number; currentTitle: string }
  | { t: 'done'; count: number }
  | { t: 'error'; message: string };

const DELAY_MS = 600;

function extractChapterNumber(url: string): number {
  const match = url.match(/chapter[-_]?(\d+)/i);
  return match ? parseInt(match[1], 10) : 1;
}

export function CreateBookModal({ open, onClose, onCreated }: Props) {
  const [importUrl, setImportUrl] = useState('');
  const [importTitle, setImportTitle] = useState('');
  const [importColor, setImportColor] = useState(COVER_COLORS[3]);
  const [fromChapter, setFromChapter] = useState<number | ''>('');
  const [toChapter, setToChapter] = useState<number | ''>('');
  const [urlChapterStart, setUrlChapterStart] = useState<number>(1);
  const [phase, setPhase] = useState<ImportPhase>({ t: 'idle' });

  const abortRef = useRef<AbortController | null>(null);

  const reset = () => {
    setImportUrl(''); setImportTitle('');
    setImportColor(COVER_COLORS[3]); setFromChapter(''); setToChapter(''); setUrlChapterStart(1);
    setPhase({ t: 'idle' });
    abortRef.current?.abort();
  };

  const close = () => { reset(); onClose(); };

  const previewUrl = async () => {
    if (!importUrl.trim()) return;
    setPhase({ t: 'previewing' });
    try {
      const meta = await scrapeBookMeta(importUrl.trim());
      setImportTitle(meta.suggestedTitle);
      const chNum = extractChapterNumber(importUrl.trim());
      setUrlChapterStart(chNum);
      setFromChapter(chNum);
      setPhase({ t: 'ready' });
    } catch (e) {
      setPhase({ t: 'error', message: String(e) });
    }
  };

  const startImport = async () => {
    const url = importUrl.trim();
    const bookTitle = importTitle.trim() || 'Untitled Novel';
    if (!url) return;

    abortRef.current = new AbortController();
    const signal = abortRef.current.signal;

    const book: Book = {
      id: generateId(), title: bookTitle,
      author: '', coverColor: importColor,
      createdAt: Date.now(), lastReadChapterId: null, lastReadPosition: 0,
    };
    await db.books.add(book);

    // position starts at the chapter number of the pasted URL
    const urlStart = urlChapterStart;
    const startAt = fromChapter === '' ? urlStart : Math.max(urlStart, Number(fromChapter));
    const endAt = toChapter === '' ? Infinity : Number(toChapter);

    let currentUrl: string | null = url;
    // position tracks the absolute chapter number, starting from the URL's chapter
    let position = urlStart;
    // count of chapters actually saved
    let savedCount = 0;

    setPhase({ t: 'importing', fetched: 0, currentTitle: 'Starting…' });

    while (currentUrl && position <= endAt && !signal.aborted) {
      try {
        const label = position < startAt
          ? `Skipping to chapter ${startAt}… (at ${position})`
          : `Fetching chapter ${position}…`;
        setPhase({ t: 'importing', fetched: savedCount, currentTitle: label });

        const scraped = await scrapeChapter(currentUrl, signal);
        if (signal.aborted) break;

        if (position >= startAt) {
          const chapter: Chapter = {
            id: generateId(), bookId: book.id, order: savedCount,
            title: scraped.title || `Chapter ${position}`,
            body: scraped.body,
            wordCount: countWords(scraped.body),
            completedAt: null,
          };
          await db.chapters.add(chapter);

          if (savedCount === 0) {
            await db.books.update(book.id, { lastReadChapterId: chapter.id });
          }

          savedCount++;
          setPhase({ t: 'importing', fetched: savedCount, currentTitle: scraped.title });
        }

        position++;
        currentUrl = scraped.nextUrl;

        if (currentUrl && position <= endAt && !signal.aborted) {
          await new Promise<void>((res) => {
            const t = setTimeout(res, DELAY_MS);
            signal.addEventListener('abort', () => { clearTimeout(t); res(); }, { once: true });
          });
        }
      } catch (e) {
        if ((e as Error)?.name === 'AbortError') break;
        console.warn('Scrape error:', e);
        break;
      }
    }

    setPhase({ t: 'done', count: savedCount });
    onCreated(book);
  };

  const isImporting = phase.t === 'importing';
  const isDone = phase.t === 'done';
  const isPreviewing = phase.t === 'previewing';
  const isError = phase.t === 'error';
  const showFields = phase.t === 'ready' || phase.t === 'error' || importTitle !== '';

  return (
    <Dialog.Root open={open} onOpenChange={(v) => { if (!v) close(); }}>
      <Dialog.Portal>
        <Dialog.Overlay className="fixed inset-0 bg-black/70 z-40 backdrop-blur-sm" />
        <Dialog.Content
          aria-describedby={undefined}
          className={clsx(
            'fixed z-50 w-full max-w-lg',
            'top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2',
            'bg-gray-900 border border-white/10 rounded-2xl shadow-2xl',
            'max-h-[90svh] overflow-y-auto focus:outline-none'
          )}
        >
          {/* Header */}
          <div className="flex items-center justify-between px-6 py-4 sticky top-0 bg-gray-900 z-10 border-b border-white/10">
            <Dialog.Title className="text-lg font-semibold">New Book</Dialog.Title>
            <Dialog.Close className="btn-icon w-8 h-8 hover:bg-white/10 rounded-lg">
              <X size={16} />
            </Dialog.Close>
          </div>

          <div className="px-6 py-6 space-y-5">

            {/* ── Importing progress ── */}
            {isImporting && (
              <div className="space-y-5">
                <div className="text-center py-2">
                  <Loader2 size={36} className="animate-spin text-amber-400 mx-auto mb-3" />
                  <p className="font-semibold text-lg">Importing chapters…</p>
                  <p className="text-sm opacity-50 mt-1">"{importTitle}"</p>
                </div>

                <div className="bg-white/5 rounded-xl p-4 space-y-3">
                  <div className="flex justify-between text-sm">
                    <span className="opacity-60">Chapters saved</span>
                    <span className="font-mono font-semibold text-amber-400">
                      {phase.fetched}{toChapter !== '' ? ` / ${Number(toChapter) - (fromChapter === '' ? urlChapterStart : Number(fromChapter)) + 1}` : ''}
                    </span>
                  </div>
                  <div className="flex justify-between text-sm">
                    <span className="opacity-60">Status</span>
                    <span className="text-xs opacity-70 max-w-[220px] truncate text-right">{phase.currentTitle}</span>
                  </div>
                  {phase.fetched > 0 && (
                    <div className="w-full bg-white/10 rounded-full h-1.5">
                      <div className="bg-amber-500 h-1.5 rounded-full animate-pulse" style={{ width: `${(phase.fetched % 20) * 5 + 5}%` }} />
                    </div>
                  )}
                </div>

                <p className="text-xs opacity-40 text-center">Chapters are saved as they arrive — stop any time.</p>

                <button
                  onClick={() => abortRef.current?.abort()}
                  className="w-full py-2.5 rounded-xl text-sm bg-white/10 hover:bg-white/15 transition-colors font-medium"
                >
                  Stop & Save What's Fetched
                </button>
              </div>
            )}

            {/* ── Done ── */}
            {isDone && (
              <div className="py-4 space-y-4 text-center">
                <CheckCircle size={40} className="text-green-400 mx-auto" />
                <div>
                  <p className="font-semibold text-lg">Import complete!</p>
                  <p className="text-sm opacity-60 mt-1">
                    {(phase as { t: 'done'; count: number }).count} chapter{(phase as { t: 'done'; count: number }).count !== 1 ? 's' : ''} imported.
                  </p>
                </div>
                <button
                  onClick={close}
                  className="w-full py-2.5 rounded-xl text-sm bg-amber-500 hover:bg-amber-400 text-black font-semibold transition-colors"
                >
                  Open Book
                </button>
              </div>
            )}

            {/* ── Input form ── */}
            {!isImporting && !isDone && (
              <>
                {/* URL row */}
                <div>
                  <label className="text-xs font-semibold uppercase tracking-wider opacity-50 block mb-2">
                    First Chapter URL
                  </label>
                  <div className="flex gap-2">
                    <input
                      className="flex-1 bg-white/5 border border-white/10 rounded-xl px-4 py-2.5 text-sm focus:outline-none focus:border-amber-500/50 transition-colors min-w-0"
                      value={importUrl}
                      onChange={(e) => setImportUrl(e.target.value)}
                      placeholder="https://novelbin.com/b/novel-name/chapter-1"
                      autoFocus
                      onKeyDown={(e) => e.key === 'Enter' && !isPreviewing && previewUrl()}
                    />
                    <button
                      onClick={previewUrl}
                      disabled={!importUrl.trim() || isPreviewing}
                      className="shrink-0 px-3 py-2.5 rounded-xl text-sm bg-white/10 hover:bg-white/15 transition-colors disabled:opacity-40 flex items-center gap-1.5"
                    >
                      {isPreviewing
                        ? <Loader2 size={14} className="animate-spin" />
                        : <Link size={14} />}
                      {isPreviewing ? 'Fetching…' : 'Preview'}
                    </button>
                  </div>
                  <p className="text-xs opacity-40 mt-1.5">
                    The agent follows "Next Chapter" links and imports all chapters automatically.
                  </p>
                </div>

                {/* Error */}
                {isError && (
                  <div className="flex items-start gap-2 p-3 rounded-xl bg-red-500/10 border border-red-500/20 text-red-400">
                    <AlertCircle size={16} className="shrink-0 mt-0.5" />
                    <p className="text-xs">{phase.message}</p>
                  </div>
                )}

                {/* Fields revealed after preview */}
                {showFields && (
                  <>
                    <div>
                      <label className="text-xs font-semibold uppercase tracking-wider opacity-50 block mb-2">
                        Book Title
                      </label>
                      <input
                        className="w-full bg-white/5 border border-white/10 rounded-xl px-4 py-2.5 text-sm focus:outline-none focus:border-amber-500/50 transition-colors"
                        value={importTitle}
                        onChange={(e) => setImportTitle(e.target.value)}
                        placeholder="Detected from URL"
                      />
                    </div>

                    <div>
                      <label className="text-xs font-semibold uppercase tracking-wider opacity-50 block mb-2">
                        Chapter Range
                      </label>
                      <div className="flex items-end gap-3">
                        <div className="flex-1">
                          <span className="text-xs opacity-50 block mb-1.5">From</span>
                          <input
                            type="number" min={1}
                            className="w-full bg-white/5 border border-white/10 rounded-xl px-3 py-2.5 text-sm focus:outline-none focus:border-amber-500/50 transition-colors"
                            value={fromChapter}
                            onChange={(e) => setFromChapter(e.target.value === '' ? '' : Number(e.target.value))}
                            placeholder="1"
                          />
                        </div>
                        <span className="text-sm opacity-40 pb-2.5">—</span>
                        <div className="flex-1">
                          <span className="text-xs opacity-50 block mb-1.5">To</span>
                          <input
                            type="number" min={1}
                            className="w-full bg-white/5 border border-white/10 rounded-xl px-3 py-2.5 text-sm focus:outline-none focus:border-amber-500/50 transition-colors"
                            value={toChapter}
                            onChange={(e) => setToChapter(e.target.value === '' ? '' : Number(e.target.value))}
                            placeholder="All"
                          />
                        </div>
                      </div>
                      <p className="text-xs opacity-40 mt-1.5">Leave empty to import all chapters</p>
                    </div>

                    <div>
                      <label className="text-xs font-semibold uppercase tracking-wider opacity-50 block mb-2">
                        Cover Color
                      </label>
                      <div className="flex gap-2 flex-wrap">
                        {COVER_COLORS.map((c) => (
                          <button
                            key={c}
                            onClick={() => setImportColor(c)}
                            className={clsx(
                              'w-8 h-8 rounded-lg transition-transform',
                              importColor === c
                                ? 'ring-2 ring-white ring-offset-2 ring-offset-gray-900 scale-110'
                                : 'hover:scale-105'
                            )}
                            style={{ backgroundColor: c }}
                          />
                        ))}
                      </div>
                    </div>

                    {/* Cover preview */}
                    <div
                      className="rounded-xl p-4 flex items-end"
                      style={{ backgroundColor: importColor, minHeight: 72 }}
                    >
                      <p className="text-white font-bold text-base leading-tight drop-shadow">
                        {importTitle || 'Book Title'}
                      </p>
                    </div>

                    <div className="flex gap-3 pt-1">
                      <button onClick={close} className="flex-1 py-2.5 rounded-xl text-sm bg-white/5 hover:bg-white/10 transition-colors">
                        Cancel
                      </button>
                      <button
                        onClick={startImport}
                        disabled={!importUrl.trim()}
                        className="flex-1 py-2.5 rounded-xl text-sm bg-amber-500 hover:bg-amber-400 text-black font-semibold transition-colors disabled:opacity-40"
                      >
                        Start Import
                      </button>
                    </div>
                  </>
                )}

                {/* Cancel only (before preview) */}
                {!showFields && (
                  <button onClick={close} className="w-full py-2.5 rounded-xl text-sm bg-white/5 hover:bg-white/10 transition-colors">
                    Cancel
                  </button>
                )}
              </>
            )}
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}


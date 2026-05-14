import { useEffect, useState, useCallback } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { ArrowLeft, Settings, PanelLeft, Moon, Sun } from 'lucide-react';
import { useLiveQuery } from 'dexie-react-hooks';
import { clsx } from 'clsx';
import type { Chapter } from '@/db/dexie';
import { db } from '@/db/dexie';
import { usePlayerStore } from '@/store/playerStore';
import { useSettingsStore } from '@/store/settingsStore';
import { useUIStore } from '@/store/uiStore';
import { useTTS } from '@/hooks/useTTS';
import { useKeyboardShortcuts } from '@/hooks/useKeyboardShortcuts';
import { ChapterList } from '@/components/chapters/ChapterList';
import { ReaderPanel } from '@/components/reader/ReaderPanel';
import { PlaybackControls } from '@/components/controls/PlaybackControls';
import { SpeedSlider } from '@/components/controls/SpeedSlider';
import { SettingsDrawer } from '@/components/settings/SettingsDrawer';

export function Book() {
  const { id: bookId } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { setSettingsOpen, setSidebarOpen, sidebarOpen, theme, toggleTheme } = useUIStore();
  const player = usePlayerStore();
  const settings = useSettingsStore();
  const tts = useTTS();

  const book = useLiveQuery(() => (bookId ? db.books.get(bookId) : undefined), [bookId]);
  const chapters = useLiveQuery(
    () => bookId ? db.chapters.where('bookId').equals(bookId).sortBy('order') : [],
    [bookId]
  );

  const [activeChapter, setActiveChapter] = useState<Chapter | null>(null);

  // Restore last-read chapter on mount
  useEffect(() => {
    if (!book || !chapters || activeChapter) return;
    if (book.lastReadChapterId) {
      const ch = chapters.find((c) => c.id === book.lastReadChapterId);
      if (ch) { setActiveChapter(ch); return; }
    }
    if (chapters.length > 0) setActiveChapter(chapters[0]);
  }, [book, chapters]);

  // Save last-read chapter
  useEffect(() => {
    if (bookId && activeChapter) {
      db.books.update(bookId, { lastReadChapterId: activeChapter.id });
    }
  }, [activeChapter?.id]);

  // Listen for chapter-end auto-play event
  useEffect(() => {
    const handler = () => {
      if (!chapters) return;
      const idx = chapters.findIndex((c) => c.id === player.chapterId);
      if (idx >= 0 && idx < chapters.length - 1) {
        const next = chapters[idx + 1];
        setActiveChapter(next);
        tts.play(next.body, next.id, 0);
      }
    };
    window.addEventListener('audiobook:chapterEnd', handler);
    return () => window.removeEventListener('audiobook:chapterEnd', handler);
  }, [chapters, player.chapterId]);

  const selectChapter = useCallback((chapter: Chapter) => {
    tts.stop();
    setActiveChapter(chapter);
  }, []);

  const handlePlayPause = useCallback(() => {
    if (!activeChapter) return;
    tts.togglePlay(activeChapter.body, activeChapter.id);
  }, [activeChapter, tts.togglePlay]);

  const handlePrevChapter = useCallback(() => {
    if (!chapters) return;
    const idx = chapters.findIndex((c) => c.id === activeChapter?.id);
    if (idx > 0) {
      const prev = chapters[idx - 1];
      setActiveChapter(prev);
      if (player.status === 'playing') tts.play(prev.body, prev.id, 0);
    }
  }, [chapters, activeChapter, player.status]);

  const handleNextChapter = useCallback(() => {
    if (!chapters) return;
    const idx = chapters.findIndex((c) => c.id === activeChapter?.id);
    if (idx < chapters.length - 1) {
      const next = chapters[idx + 1];
      setActiveChapter(next);
      if (player.status === 'playing') tts.play(next.body, next.id, 0);
    }
  }, [chapters, activeChapter, player.status]);

  const handlePrevSentence = useCallback(() => {
    const idx = Math.max(0, player.sentenceIndex - 1);
    tts.seekTo(idx);
    if (player.status !== 'playing' && activeChapter) {
      tts.play(activeChapter.body, activeChapter.id, idx);
    }
  }, [player.sentenceIndex, player.status, activeChapter]);

  const handleNextSentence = useCallback(() => {
    const idx = Math.min(player.sentences.length - 1, player.sentenceIndex + 1);
    tts.seekTo(idx);
    if (player.status !== 'playing' && activeChapter) {
      tts.play(activeChapter.body, activeChapter.id, idx);
    }
  }, [player.sentenceIndex, player.sentences.length, player.status, activeChapter]);

  useKeyboardShortcuts({
    onPlayPause: handlePlayPause,
    onNext: handleNextChapter,
    onPrev: handlePrevChapter,
    onStop: tts.stop,
  });

  const chapterIndex = chapters?.findIndex((c) => c.id === activeChapter?.id) ?? -1;
  const canPrev = chapterIndex > 0;
  const canNext = chapters ? chapterIndex < chapters.length - 1 : false;

  if (!book) {
    return (
      <div className="flex items-center justify-center flex-1 opacity-40">
        <p>Book not found</p>
      </div>
    );
  }

  return (
    <div className="flex flex-col h-screen overflow-hidden">
      {/* Top bar */}
      <header
        className="flex items-center gap-3 px-4 py-3 border-b border-white/10 shrink-0"
        style={{ backgroundColor: book.coverColor + '22' }}
      >
        <button
          onClick={() => navigate('/')}
          className="btn-icon w-9 h-9 hover:bg-white/10 rounded-lg"
          title="Back to library"
        >
          <ArrowLeft size={18} />
        </button>

        <button
          onClick={() => setSidebarOpen(!sidebarOpen)}
          className="btn-icon w-9 h-9 hover:bg-white/10 rounded-lg md:hidden"
          title="Toggle chapters"
        >
          <PanelLeft size={18} />
        </button>

        <div className="flex-1 min-w-0">
          <h1 className="text-sm font-semibold truncate">{book.title}</h1>
          {activeChapter && (
            <p className="text-xs opacity-50 truncate">{activeChapter.title}</p>
          )}
        </div>

        <button
          onClick={toggleTheme}
          className="btn-icon w-9 h-9 hover:bg-white/10 rounded-lg"
          title="Toggle theme"
        >
          {theme === 'dark' ? <Sun size={16} /> : <Moon size={16} />}
        </button>

        <button
          onClick={() => setSettingsOpen(true)}
          className="btn-icon w-9 h-9 hover:bg-white/10 rounded-lg"
          title="Settings"
        >
          <Settings size={18} />
        </button>
      </header>

      {/* Body */}
      <div className="flex flex-1 overflow-hidden">
        {/* Sidebar */}
        <aside
          className={clsx(
            'border-r border-white/10 shrink-0 flex flex-col',
            // Desktop: always visible
            'hidden md:flex md:w-72',
          )}
        >
          {chapters !== undefined && (
            <ChapterList
              bookId={bookId!}
              chapters={chapters}
              activeChapterId={activeChapter?.id ?? null}
              onSelectChapter={selectChapter}
              onChaptersChange={() => {}}
            />
          )}
        </aside>

        {/* Mobile chapter drawer */}
        {sidebarOpen && (
          <div className="fixed inset-0 z-30 md:hidden">
            <div
              className="absolute inset-0 bg-black/60"
              onClick={() => setSidebarOpen(false)}
            />
            <aside className="absolute left-0 top-0 bottom-0 w-72 bg-gray-900 border-r border-white/10 flex flex-col z-10">
              {chapters !== undefined && (
                <ChapterList
                  bookId={bookId!}
                  chapters={chapters}
                  activeChapterId={activeChapter?.id ?? null}
                  onSelectChapter={(ch) => {
                    selectChapter(ch);
                    setSidebarOpen(false);
                  }}
                  onChaptersChange={() => {}}
                />
              )}
            </aside>
          </div>
        )}

        {/* Reader */}
        <ReaderPanel
          chapter={activeChapter}
          className="flex-1"
          onSwipeLeft={handleNextChapter}
          onSwipeRight={handlePrevChapter}
        />
      </div>

      {/* Player bar */}
      <footer className="border-t border-white/10 px-4 py-3 shrink-0 space-y-3 mb-14 md:mb-0">
        <PlaybackControls
          status={player.status}
          onPlayPause={handlePlayPause}
          onStop={tts.stop}
          onPrevChapter={handlePrevChapter}
          onNextChapter={handleNextChapter}
          onPrevSentence={handlePrevSentence}
          onNextSentence={handleNextSentence}
          canPrev={canPrev}
          canNext={canNext}
        />

        <div className="flex items-center gap-4 max-w-sm mx-auto">
          <SpeedSlider
            value={settings.rate}
            onChange={(v) => settings.update({ rate: v })}
            className="flex-1"
          />
        </div>

        {/* Progress */}
        {player.sentences.length > 0 && (
          <div className="flex items-center gap-2 max-w-sm mx-auto">
            <div className="flex-1 bg-white/10 rounded-full h-1">
              <div
                className="bg-amber-500 h-1 rounded-full transition-all"
                style={{
                  width: `${((player.sentenceIndex + 1) / player.sentences.length) * 100}%`,
                }}
              />
            </div>
            <span className="text-xs opacity-40 shrink-0">
              {player.sentenceIndex + 1}/{player.sentences.length}
            </span>
          </div>
        )}
      </footer>

      <SettingsDrawer />
    </div>
  );
}

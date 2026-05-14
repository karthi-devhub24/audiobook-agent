import { useRef } from 'react';
import type { Chapter } from '@/db/dexie';
import { usePlayerStore } from '@/store/playerStore';
import { useSettingsStore } from '@/store/settingsStore';
import { WordHighlighter } from './WordHighlighter';
import { splitTextByParagraphs, stripDoubleQuotes } from '@/utils/textSplitter';
import { useSwipe } from '@/hooks/useSwipe';
import { clsx } from 'clsx';

interface Props {
  chapter: Chapter | null;
  onSwipeLeft?: () => void;
  onSwipeRight?: () => void;
  className?: string;
}

export function ReaderPanel({ chapter, onSwipeLeft, onSwipeRight, className }: Props) {
  const ref = useRef<HTMLDivElement>(null);
  const player = usePlayerStore();
  const settings = useSettingsStore();

  useSwipe(ref, { onSwipeLeft, onSwipeRight });

  if (!chapter) {
    return (
      <div className={clsx('flex items-center justify-center', className)}>
        <div className="text-center opacity-40 select-none">
          <div className="text-5xl mb-4">📖</div>
          <p className="text-lg">Select a chapter to begin</p>
        </div>
      </div>
    );
  }

  const isCurrentChapter = player.chapterId === chapter.id;
  const isHighlighting = settings.highlightSentences && isCurrentChapter && player.status !== 'idle';
  const activeSentence = isCurrentChapter ? player.sentenceIndex : -1;

  // Split from original body so paragraph/sentence indices match TTS exactly.
  // Quotes are stripped per-sentence inside WordHighlighter, not before splitting.
  const paragraphGroups = isHighlighting
    ? splitTextByParagraphs(chapter.body, settings.chunkMode)
    : null;

  return (
    <div
      ref={ref}
      className={clsx('overflow-y-auto px-6 md:px-12 py-8 select-text', className)}
    >
      <h2 className="text-2xl font-semibold mb-6 font-serif">{chapter.title}</h2>

      {isHighlighting && paragraphGroups ? (
        <WordHighlighter
          paragraphs={paragraphGroups}
          activeSentenceIndex={activeSentence}
        />
      ) : (
        <p className="reader-text whitespace-pre-wrap">{stripDoubleQuotes(chapter.body)}</p>
      )}
    </div>
  );
}

import {
  Play, Pause, Square, SkipBack, SkipForward,
  ChevronLeft, ChevronRight
} from 'lucide-react';
import { clsx } from 'clsx';
import type { PlayerStatus } from '@/store/playerStore';

interface Props {
  status: PlayerStatus;
  onPlayPause: () => void;
  onStop: () => void;
  onPrevChapter: () => void;
  onNextChapter: () => void;
  onPrevSentence: () => void;
  onNextSentence: () => void;
  canPrev: boolean;
  canNext: boolean;
  className?: string;
  compact?: boolean;
}

export function PlaybackControls({
  status,
  onPlayPause,
  onStop,
  onPrevChapter,
  onNextChapter,
  onPrevSentence,
  onNextSentence,
  canPrev,
  canNext,
  className,
  compact = false,
}: Props) {
  const isPlaying = status === 'playing';
  const isActive = status !== 'idle';

  const btnBase = 'btn-icon text-current transition-opacity disabled:opacity-30';
  const btnSm = clsx(btnBase, 'w-9 h-9');
  const btnMd = clsx(btnBase, 'w-11 h-11');
  const btnLg = clsx(
    btnBase,
    'w-14 h-14 bg-amber-500 hover:bg-amber-400 text-black rounded-full shadow-md'
  );

  if (compact) {
    return (
      <div className={clsx('flex items-center gap-2', className)}>
        <button
          className={btnSm}
          onClick={onPrevChapter}
          disabled={!canPrev}
          title="Previous chapter"
        >
          <SkipBack size={16} />
        </button>
        <button className={btnMd} onClick={onPlayPause} title={isPlaying ? 'Pause' : 'Play'}>
          {isPlaying ? <Pause size={18} /> : <Play size={18} />}
        </button>
        <button
          className={btnSm}
          onClick={onNextChapter}
          disabled={!canNext}
          title="Next chapter"
        >
          <SkipForward size={16} />
        </button>
      </div>
    );
  }

  return (
    <div className={clsx('flex items-center justify-center gap-3', className)}>
      <button
        className={clsx(btnSm, 'opacity-70 hover:opacity-100')}
        onClick={onPrevChapter}
        disabled={!canPrev}
        title="Previous chapter (←)"
      >
        <SkipBack size={18} />
      </button>

      <button
        className={clsx(btnSm, 'opacity-70 hover:opacity-100')}
        onClick={onPrevSentence}
        disabled={!isActive}
        title="Previous sentence"
      >
        <ChevronLeft size={20} />
      </button>

      <button className={btnLg} onClick={onPlayPause} title="Play/Pause (Space)">
        {isPlaying ? <Pause size={22} /> : <Play size={22} className="ml-0.5" />}
      </button>

      <button
        className={clsx(btnSm, 'opacity-70 hover:opacity-100')}
        onClick={onNextSentence}
        disabled={!isActive}
        title="Next sentence"
      >
        <ChevronRight size={20} />
      </button>

      <button
        className={clsx(btnSm, 'opacity-70 hover:opacity-100')}
        onClick={onNextChapter}
        disabled={!canNext}
        title="Next chapter (→)"
      >
        <SkipForward size={18} />
      </button>
    </div>
  );
}

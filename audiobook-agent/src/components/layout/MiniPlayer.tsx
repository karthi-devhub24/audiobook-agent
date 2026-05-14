import { useNavigate } from 'react-router-dom';
import { Play, Pause, SkipForward } from 'lucide-react';
import { clsx } from 'clsx';
import { usePlayerStore } from '@/store/playerStore';
import { useTTS } from '@/hooks/useTTS';

interface Props {
  bookId: string | null;
  chapterTitle?: string;
}

export function MiniPlayer({ bookId, chapterTitle }: Props) {
  const player = usePlayerStore();
  const { pause, resume, status } = useTTS();
  const navigate = useNavigate();

  if (!bookId || status === 'idle') return null;

  return (
    <div
      className={clsx(
        'fixed bottom-16 md:bottom-0 left-0 right-0 z-30',
        'bg-gray-900/95 border-t border-white/10 backdrop-blur-md',
        'px-4 py-2 flex items-center gap-3 shadow-xl',
        'md:left-0 md:right-0'
      )}
    >
      <div
        className="flex-1 min-w-0 cursor-pointer"
        onClick={() => navigate(`/book/${bookId}`)}
      >
        <p className="text-xs font-medium truncate">{chapterTitle ?? 'Playing...'}</p>
        <div className="w-full bg-white/10 rounded-full h-0.5 mt-1.5">
          <div
            className="bg-amber-500 h-0.5 rounded-full transition-all"
            style={{
              width:
                player.sentences.length > 0
                  ? `${(player.sentenceIndex / player.sentences.length) * 100}%`
                  : '0%',
            }}
          />
        </div>
      </div>

      <button
        className="btn-icon w-9 h-9 bg-amber-500 hover:bg-amber-400 text-black rounded-full"
        onClick={() => (status === 'playing' ? pause() : resume())}
      >
        {status === 'playing' ? <Pause size={15} /> : <Play size={15} className="ml-0.5" />}
      </button>
    </div>
  );
}

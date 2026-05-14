import { useState } from 'react';
import { Trash2, BookOpen, X, Check } from 'lucide-react';
import { clsx } from 'clsx';
import type { Book } from '@/db/dexie';

interface Props {
  book: Book;
  chapterTitle?: string;
  onClick: () => void;
  onDelete: () => void;
}

export function BookCard({ book, chapterTitle, onClick, onDelete }: Props) {
  const [confirming, setConfirming] = useState(false);

  const handleDeleteClick = (e: React.MouseEvent) => {
    e.stopPropagation();
    setConfirming(true);
  };

  const handleConfirm = (e: React.MouseEvent) => {
    e.stopPropagation();
    onDelete();
  };

  const handleCancel = (e: React.MouseEvent) => {
    e.stopPropagation();
    setConfirming(false);
  };

  return (
    <div
      className="group relative rounded-2xl overflow-hidden cursor-pointer transition-transform hover:-translate-y-1 hover:shadow-2xl duration-200 select-none"
      onClick={onClick}
    >
      {/* Cover */}
      <div
        className="w-full aspect-[3/4] flex flex-col justify-end p-4 relative"
        style={{ backgroundColor: book.coverColor }}
      >
        {/* Decorative lines */}
        <div className="absolute inset-0 opacity-10 pointer-events-none">
          {[...Array(8)].map((_, i) => (
            <div
              key={i}
              className="absolute left-4 right-4 border-t border-white"
              style={{ top: `${20 + i * 10}%` }}
            />
          ))}
        </div>
        <div className="relative">
          <h3 className="text-white font-bold text-base leading-tight drop-shadow-md line-clamp-3">
            {book.title}
          </h3>
          <p className="text-white/70 text-xs mt-1">{book.author}</p>
        </div>
      </div>

      {/* Footer */}
      <div className="bg-white/5 border-t border-white/5 px-3 py-2 min-h-[36px] flex items-center">
        {confirming ? (
          /* Confirmation row */
          <div className="flex items-center justify-between w-full gap-2" onClick={(e) => e.stopPropagation()}>
            <span className="text-xs text-red-400 font-medium">Delete book?</span>
            <div className="flex gap-1">
              <button
                onClick={handleCancel}
                className="flex items-center gap-1 px-2 py-1 rounded-lg text-xs bg-white/10 hover:bg-white/20 transition-colors"
              >
                <X size={10} /> No
              </button>
              <button
                onClick={handleConfirm}
                className="flex items-center gap-1 px-2 py-1 rounded-lg text-xs bg-red-500 hover:bg-red-400 text-white font-semibold transition-colors"
              >
                <Check size={10} /> Yes
              </button>
            </div>
          </div>
        ) : (
          /* Normal row */
          <div className="flex items-center justify-between w-full">
            <div className="flex items-center gap-1.5 min-w-0">
              <BookOpen size={11} className="opacity-40 shrink-0" />
              <span className="text-xs opacity-40 truncate">
                {chapterTitle ?? 'Not started'}
              </span>
            </div>
            <button
              onClick={handleDeleteClick}
              className={clsx(
                'btn-icon w-7 h-7 rounded-lg shrink-0 transition-all',
                'text-red-400 opacity-40 hover:opacity-100 hover:bg-red-500/20',
                // Always visible on touch devices via group class removed — just show at low opacity
              )}
              title="Delete book"
            >
              <Trash2 size={12} />
            </button>
          </div>
        )}
      </div>
    </div>
  );
}

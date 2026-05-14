import { useState } from 'react';
import { Pencil, Trash2, Check, X, GripVertical, BookOpen } from 'lucide-react';
import { clsx } from 'clsx';
import type { Chapter } from '@/db/dexie';

interface Props {
  chapter: Chapter;
  isActive: boolean;
  isPlaying: boolean;
  onSelect: () => void;
  onUpdate: (title: string, body: string) => void;
  onDelete: () => void;
  dragHandleProps?: Record<string, unknown>;
}

export function ChapterCard({
  chapter,
  isActive,
  isPlaying,
  onSelect,
  onUpdate,
  onDelete,
  dragHandleProps,
}: Props) {
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(chapter.title);
  const [body, setBody] = useState(chapter.body);

  const save = () => {
    if (title.trim()) {
      onUpdate(title.trim(), body);
      setEditing(false);
    }
  };

  const cancel = () => {
    setTitle(chapter.title);
    setBody(chapter.body);
    setEditing(false);
  };

  if (editing) {
    return (
      <div className="rounded-xl border border-amber-500/30 bg-white/5 p-4 space-y-3">
        <input
          className="w-full bg-transparent border-b border-white/20 pb-1 text-sm font-semibold focus:outline-none focus:border-amber-500 transition-colors"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Chapter title"
          autoFocus
        />
        <textarea
          className="w-full bg-transparent text-sm leading-relaxed resize-none focus:outline-none opacity-80 min-h-[120px]"
          value={body}
          onChange={(e) => setBody(e.target.value)}
          placeholder="Chapter content..."
          rows={6}
        />
        <div className="flex gap-2 justify-end">
          <button
            onClick={cancel}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs bg-white/5 hover:bg-white/10 transition-colors"
          >
            <X size={12} /> Cancel
          </button>
          <button
            onClick={save}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs bg-amber-500 hover:bg-amber-400 text-black font-semibold transition-colors"
          >
            <Check size={12} /> Save
          </button>
        </div>
      </div>
    );
  }

  return (
    <div
      className={clsx(
        'group flex items-start gap-2 rounded-xl p-3 cursor-pointer transition-all',
        isActive
          ? 'bg-amber-500/15 border border-amber-500/30'
          : 'hover:bg-white/5 border border-transparent'
      )}
      onClick={onSelect}
    >
      <div
        {...dragHandleProps}
        className="shrink-0 mt-1 cursor-grab opacity-0 group-hover:opacity-30 hover:!opacity-60 transition-opacity"
        onClick={(e) => e.stopPropagation()}
      >
        <GripVertical size={14} />
      </div>

      <div className="flex-1 min-w-0">
        <div className="flex items-center gap-2">
          {isPlaying && (
            <span className="inline-flex gap-0.5 items-end h-3 shrink-0">
              <span className="w-0.5 bg-amber-400 animate-bounce" style={{ height: '6px', animationDelay: '0ms' }} />
              <span className="w-0.5 bg-amber-400 animate-bounce" style={{ height: '10px', animationDelay: '150ms' }} />
              <span className="w-0.5 bg-amber-400 animate-bounce" style={{ height: '7px', animationDelay: '300ms' }} />
            </span>
          )}
          {isActive && !isPlaying && <BookOpen size={12} className="text-amber-400 shrink-0" />}
          <p className={clsx('text-sm font-medium truncate', isActive && 'text-amber-400')}>
            {chapter.title}
          </p>
        </div>
        <p className="text-xs opacity-40 mt-0.5">{chapter.wordCount.toLocaleString()} words</p>
      </div>

      <div
        className="flex gap-1 opacity-0 group-hover:opacity-100 transition-opacity shrink-0"
        onClick={(e) => e.stopPropagation()}
      >
        <button
          className="btn-icon w-7 h-7 hover:bg-white/10 rounded-lg"
          onClick={() => setEditing(true)}
          title="Edit"
        >
          <Pencil size={12} />
        </button>
        <button
          className="btn-icon w-7 h-7 hover:bg-red-500/20 text-red-400 rounded-lg"
          onClick={onDelete}
          title="Delete"
        >
          <Trash2 size={12} />
        </button>
      </div>
    </div>
  );
}

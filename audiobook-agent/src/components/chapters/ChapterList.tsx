import { useState } from 'react';
import { Plus } from 'lucide-react';
import type { DragEndEvent } from '@dnd-kit/core';
import {
  DndContext,
  closestCenter,
  PointerSensor,
  TouchSensor,
  useSensor,
  useSensors,
} from '@dnd-kit/core';
import {
  SortableContext,
  useSortable,
  verticalListSortingStrategy,
  arrayMove,
} from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import type { Chapter } from '@/db/dexie';
import { countWords, generateId, db } from '@/db/dexie';
import { usePlayerStore } from '@/store/playerStore';
import { ChapterCard } from './ChapterCard';

interface Props {
  bookId: string;
  chapters: Chapter[];
  activeChapterId: string | null;
  onSelectChapter: (chapter: Chapter) => void;
  onChaptersChange: () => void;
}

function SortableChapter({
  chapter,
  isActive,
  isPlaying,
  onSelect,
  onUpdate,
  onDelete,
}: {
  chapter: Chapter;
  isActive: boolean;
  isPlaying: boolean;
  onSelect: () => void;
  onUpdate: (t: string, b: string) => void;
  onDelete: () => void;
}) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } =
    useSortable({ id: chapter.id });

  return (
    <div
      ref={setNodeRef}
      style={{ transform: CSS.Transform.toString(transform), transition }}
      className={isDragging ? 'opacity-50 z-50' : ''}
    >
      <ChapterCard
        chapter={chapter}
        isActive={isActive}
        isPlaying={isPlaying}
        onSelect={onSelect}
        onUpdate={onUpdate}
        onDelete={onDelete}
        dragHandleProps={{ ...attributes, ...listeners }}
      />
    </div>
  );
}

export function ChapterList({
  bookId,
  chapters,
  activeChapterId,
  onSelectChapter,
  onChaptersChange,
}: Props) {
  const [adding, setAdding] = useState(false);
  const [newTitle, setNewTitle] = useState('');
  const [newBody, setNewBody] = useState('');
  const player = usePlayerStore();

  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 8 } }),
    useSensor(TouchSensor, { activationConstraint: { delay: 250, tolerance: 5 } })
  );

  const addChapter = async () => {
    if (!newTitle.trim() && !newBody.trim()) return;
    const chapter: Chapter = {
      id: generateId(),
      bookId,
      order: chapters.length,
      title: newTitle.trim() || `Chapter ${chapters.length + 1}`,
      body: newBody.trim(),
      wordCount: countWords(newBody),
      completedAt: null,
    };
    await db.chapters.add(chapter);
    setNewTitle('');
    setNewBody('');
    setAdding(false);
    onChaptersChange();
  };

  const updateChapter = async (id: string, title: string, body: string) => {
    await db.chapters.update(id, { title, body, wordCount: countWords(body) });
    onChaptersChange();
  };

  const deleteChapter = async (id: string) => {
    await db.chapters.delete(id);
    onChaptersChange();
  };

  const handleDragEnd = async (event: DragEndEvent) => {
    const { active, over } = event;
    if (!over || active.id === over.id) return;
    const oldIndex = chapters.findIndex((c) => c.id === active.id);
    const newIndex = chapters.findIndex((c) => c.id === over.id);
    const reordered = arrayMove(chapters, oldIndex, newIndex);
    await db.transaction('rw', db.chapters, async () => {
      for (let i = 0; i < reordered.length; i++) {
        await db.chapters.update(reordered[i].id, { order: i });
      }
    });
    onChaptersChange();
  };

  return (
    <div className="flex flex-col h-full">
      <div className="flex items-center justify-between px-4 py-3 border-b border-white/10 shrink-0">
        <span className="text-xs font-semibold uppercase tracking-wider opacity-50">
          Chapters ({chapters.length})
        </span>
        <button
          onClick={() => setAdding(true)}
          className="flex items-center gap-1 text-xs text-amber-400 hover:text-amber-300 transition-colors font-medium"
        >
          <Plus size={14} /> Add
        </button>
      </div>

      <div className="flex-1 overflow-y-auto px-3 py-2 space-y-1">
        {adding && (
          <div className="rounded-xl border border-amber-500/30 bg-white/5 p-4 space-y-3 mb-2">
            <input
              className="w-full bg-transparent border-b border-white/20 pb-1 text-sm font-semibold focus:outline-none focus:border-amber-500 transition-colors"
              value={newTitle}
              onChange={(e) => setNewTitle(e.target.value)}
              placeholder={`Chapter ${chapters.length + 1}`}
              autoFocus
              onKeyDown={(e) => e.key === 'Enter' && addChapter()}
            />
            <textarea
              className="w-full bg-transparent text-sm leading-relaxed resize-none focus:outline-none opacity-80 min-h-[100px]"
              value={newBody}
              onChange={(e) => setNewBody(e.target.value)}
              placeholder="Paste or type chapter content..."
              rows={5}
            />
            <div className="flex gap-2 justify-end">
              <button
                onClick={() => { setAdding(false); setNewTitle(''); setNewBody(''); }}
                className="px-3 py-1.5 rounded-lg text-xs bg-white/5 hover:bg-white/10 transition-colors"
              >
                Cancel
              </button>
              <button
                onClick={addChapter}
                className="px-3 py-1.5 rounded-lg text-xs bg-amber-500 hover:bg-amber-400 text-black font-semibold transition-colors"
              >
                Add Chapter
              </button>
            </div>
          </div>
        )}

        {chapters.length === 0 && !adding && (
          <div className="text-center py-12 opacity-30">
            <p className="text-sm">No chapters yet</p>
            <p className="text-xs mt-1">Click + Add to get started</p>
          </div>
        )}

        <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={handleDragEnd}>
          <SortableContext items={chapters.map((c) => c.id)} strategy={verticalListSortingStrategy}>
            {chapters.map((chapter) => (
              <SortableChapter
                key={chapter.id}
                chapter={chapter}
                isActive={activeChapterId === chapter.id}
                isPlaying={player.chapterId === chapter.id && player.status === 'playing'}
                onSelect={() => onSelectChapter(chapter)}
                onUpdate={(t, b) => updateChapter(chapter.id, t, b)}
                onDelete={() => deleteChapter(chapter.id)}
              />
            ))}
          </SortableContext>
        </DndContext>
      </div>
    </div>
  );
}

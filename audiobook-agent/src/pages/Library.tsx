import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Plus, BookOpen } from 'lucide-react';
import { useLiveQuery } from 'dexie-react-hooks';
import type { Book } from '@/db/dexie';
import { db } from '@/db/dexie';
import { BookCard } from '@/components/library/BookCard';
import { CreateBookModal } from '@/components/library/CreateBookModal';

export function Library() {
  const navigate = useNavigate();
  const [showCreate, setShowCreate] = useState(false);
  const [chapterTitles, setChapterTitles] = useState<Record<string, string>>({});

  const books = useLiveQuery(
    () => db.books.orderBy('createdAt').reverse().toArray(),
    []
  );

  useEffect(() => {
    if (!books) return;
    const load = async () => {
      const map: Record<string, string> = {};
      for (const book of books) {
        if (book.lastReadChapterId) {
          const ch = await db.chapters.get(book.lastReadChapterId);
          if (ch) map[book.id] = ch.title;
        }
      }
      setChapterTitles(map);
    };
    load();
  }, [books]);

  const deleteBook = async (bookId: string) => {
    await db.transaction('rw', [db.books, db.chapters], async () => {
      await db.chapters.where('bookId').equals(bookId).delete();
      await db.books.delete(bookId);
    });
  };

  return (
    <div className="flex-1 flex flex-col min-h-0">
      {/* Header */}
      <header className="flex items-center justify-between px-6 py-4 border-b border-white/10 shrink-0">
        <div className="flex items-center gap-3">
          <div className="w-8 h-8 bg-amber-500 rounded-lg flex items-center justify-center">
            <BookOpen size={16} className="text-black" />
          </div>
          <h1 className="text-xl font-bold">Audiobook Agent</h1>
        </div>
        <button
          onClick={() => setShowCreate(true)}
          className="flex items-center gap-2 px-4 py-2 bg-amber-500 hover:bg-amber-400 text-black text-sm font-semibold rounded-xl transition-colors"
        >
          <Plus size={16} />
          <span className="hidden sm:inline">New Book</span>
        </button>
      </header>

      {/* Content */}
      <main className="flex-1 overflow-y-auto px-6 py-6">
        {!books ? (
          <div className="flex items-center justify-center h-40 opacity-40">
            <p>Loading...</p>
          </div>
        ) : books.length === 0 ? (
          <div className="flex flex-col items-center justify-center h-[50vh] gap-4 opacity-40">
            <BookOpen size={48} strokeWidth={1} />
            <div className="text-center">
              <p className="font-semibold">No books yet</p>
              <p className="text-sm mt-1">Create a new book to get started</p>
            </div>
            <button
              onClick={() => setShowCreate(true)}
              className="flex items-center gap-2 px-5 py-2.5 bg-amber-500 hover:bg-amber-400 text-black text-sm font-semibold rounded-xl transition-colors opacity-100"
            >
              <Plus size={16} /> Create first book
            </button>
          </div>
        ) : (
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6 gap-4">
            {books.map((book) => (
              <BookCard
                key={book.id}
                book={book}
                chapterTitle={chapterTitles[book.id]}
                onClick={() => navigate(`/book/${book.id}`)}
                onDelete={() => deleteBook(book.id)}
              />
            ))}
          </div>
        )}
      </main>

      <CreateBookModal
        open={showCreate}
        onClose={() => setShowCreate(false)}
        onCreated={(book) => navigate(`/book/${book.id}`)}
      />
    </div>
  );
}

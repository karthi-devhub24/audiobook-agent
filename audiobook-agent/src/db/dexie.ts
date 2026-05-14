import Dexie from 'dexie';
import type { Table } from 'dexie';

export interface Book {
  id: string;
  title: string;
  author: string;
  coverColor: string;
  createdAt: number;
  lastReadChapterId: string | null;
  lastReadPosition: number;
}

export interface Chapter {
  id: string;
  bookId: string;
  order: number;
  title: string;
  body: string;
  wordCount: number;
  completedAt: number | null;
}

class AudiobookDB extends Dexie {
  books!: Table<Book>;
  chapters!: Table<Chapter>;

  constructor() {
    super('audiobookDB');
    this.version(1).stores({
      books: 'id, createdAt',
      chapters: 'id, bookId, order',
    });
  }
}

export const db = new AudiobookDB();

export function countWords(text: string): number {
  return text.trim().split(/\s+/).filter(Boolean).length;
}

export function generateId(): string {
  return Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
}

export const COVER_COLORS = [
  '#7c3aed', '#db2777', '#dc2626', '#d97706',
  '#16a34a', '#0891b2', '#1d4ed8', '#374151',
  '#9333ea', '#c2410c', '#065f46', '#1e40af',
];

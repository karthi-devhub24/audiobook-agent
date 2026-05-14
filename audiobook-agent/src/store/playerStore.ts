import { create } from 'zustand';

export type PlayerStatus = 'idle' | 'playing' | 'paused';

interface PlayerStore {
  status: PlayerStatus;
  bookId: string | null;
  chapterId: string | null;
  sentenceIndex: number;
  sentences: string[];

  setBook: (bookId: string) => void;
  setChapter: (chapterId: string, sentences: string[], startIndex?: number) => void;
  setStatus: (status: PlayerStatus) => void;
  setSentenceIndex: (index: number) => void;
  reset: () => void;
}

export const usePlayerStore = create<PlayerStore>((set) => ({
  status: 'idle',
  bookId: null,
  chapterId: null,
  sentenceIndex: 0,
  sentences: [],

  setBook: (bookId) => set({ bookId }),
  setChapter: (chapterId, sentences, startIndex = 0) =>
    set({ chapterId, sentences, sentenceIndex: startIndex }),
  setStatus: (status) => set({ status }),
  setSentenceIndex: (sentenceIndex) => set({ sentenceIndex }),
  reset: () =>
    set({ status: 'idle', chapterId: null, sentenceIndex: 0, sentences: [] }),
}));

import { create } from 'zustand';
import { persist } from 'zustand/middleware';

export interface TTSSettings {
  voiceURI: string;
  rate: number;
  pitch: number;
  volume: number;
  autoPlayNext: boolean;
  highlightSentences: boolean;
  chunkMode: 'sentence' | 'paragraph';
}

const defaults: TTSSettings = {
  voiceURI: '',
  rate: 1,
  pitch: 1,
  volume: 1,
  autoPlayNext: true,
  highlightSentences: true,
  chunkMode: 'sentence',
};

interface SettingsStore extends TTSSettings {
  update: (patch: Partial<TTSSettings>) => void;
  reset: () => void;
}

export const useSettingsStore = create<SettingsStore>()(
  persist(
    (set) => ({
      ...defaults,
      update: (patch) => set((s) => ({ ...s, ...patch })),
      reset: () => set(defaults),
    }),
    { name: 'audiobook-settings' }
  )
);

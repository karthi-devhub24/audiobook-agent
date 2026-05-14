import { useCallback, useEffect, useRef } from 'react';
import { usePlayerStore } from '@/store/playerStore';
import { useSettingsStore } from '@/store/settingsStore';
import { WebSpeechEngine } from '@/tts/WebSpeechEngine';
import { splitText, sanitizeForTTS, stripDoubleQuotes } from '@/utils/textSplitter';

export function useTTS() {
  const player = usePlayerStore();
  const settings = useSettingsStore();
  const engineRef = useRef<WebSpeechEngine | null>(null);

  const getEngine = useCallback((): WebSpeechEngine => {
    if (!engineRef.current) {
      engineRef.current = new WebSpeechEngine(
        {
          voiceURI: settings.voiceURI,
          rate: settings.rate,
          pitch: settings.pitch,
          volume: settings.volume,
        },
        {
          onSentenceStart: (index) => {
            usePlayerStore.getState().setSentenceIndex(index);
          },
          onEnd: () => {
            usePlayerStore.getState().setStatus('idle');
            if (useSettingsStore.getState().autoPlayNext) {
              // Signal to Book page to advance chapter
              window.dispatchEvent(new CustomEvent('audiobook:chapterEnd'));
            }
          },
          onError: (msg) => {
            console.warn('TTS error:', msg);
            usePlayerStore.getState().setStatus('idle');
          },
        }
      );
    }
    return engineRef.current;
  }, []);

  // Sync settings to engine whenever they change
  useEffect(() => {
    engineRef.current?.updateSettings({
      voiceURI: settings.voiceURI,
      rate: settings.rate,
      pitch: settings.pitch,
      volume: settings.volume,
    });
  }, [settings.voiceURI, settings.rate, settings.pitch, settings.volume]);

  const play = useCallback(
    (text: string, chapterId: string, startIndex = 0) => {
      // Always read latest settings from store — avoids stale closure when
      // voice/speed changed before the engine was ever created
      const { voiceURI, rate, pitch, volume, chunkMode } = useSettingsStore.getState();
      // Split from original text — no pre-cleaning so sentence boundaries are stable
      // and display indices always match TTS indices (same split, same count).
      const sentences = splitText(text, chunkMode);
      player.setChapter(chapterId, sentences, startIndex);
      player.setStatus('playing');
      const engine = getEngine();
      engine.updateSettings({ voiceURI, rate, pitch, volume });
      // Strip quotes + sanitize per-sentence only at speak time, after splitting.
      // This never changes sentence count so highlight indices stay in sync.
      engine.play(sentences.map((s) => stripDoubleQuotes(sanitizeForTTS(s))), startIndex);
    },
    [getEngine]
  );

  const pause = useCallback(() => {
    player.setStatus('paused');
    engineRef.current?.pause();
  }, []);

  const resume = useCallback(() => {
    player.setStatus('playing');
    engineRef.current?.resume();
  }, []);

  const stop = useCallback(() => {
    player.setStatus('idle');
    engineRef.current?.stop();
  }, []);

  const seekTo = useCallback(
    (index: number) => {
      player.setSentenceIndex(index);
      if (player.status === 'playing') {
        engineRef.current?.seekTo(index);
      }
    },
    [player.status]
  );

  const togglePlay = useCallback(
    (text: string, chapterId: string) => {
      const state = usePlayerStore.getState();
      if (state.status === 'playing' && state.chapterId === chapterId) {
        pause();
      } else if (state.status === 'paused' && state.chapterId === chapterId) {
        resume();
      } else {
        const startIndex =
          state.chapterId === chapterId ? state.sentenceIndex : 0;
        play(text, chapterId, startIndex);
      }
    },
    [play, pause, resume]
  );

  // Cleanup on unmount
  useEffect(() => {
    return () => {
      engineRef.current?.stop();
    };
  }, []);

  return {
    play,
    pause,
    resume,
    stop,
    seekTo,
    togglePlay,
    status: player.status,
    sentenceIndex: player.sentenceIndex,
    sentences: player.sentences,
    chapterId: player.chapterId,
  };
}

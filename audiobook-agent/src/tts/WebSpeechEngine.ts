export interface EngineCallbacks {
  onSentenceStart: (index: number) => void;
  onEnd: () => void;
  onError: (msg: string) => void;
}

export interface EngineSettings {
  voiceURI: string;
  rate: number;
  pitch: number;
  volume: number;
}

export class WebSpeechEngine {
  private sentences: string[] = [];
  private currentIndex: number = 0;
  private settings: EngineSettings;
  private callbacks: EngineCallbacks;
  private active = false;
  private paused = false;
  private watchdog: ReturnType<typeof setTimeout> | null = null;

  constructor(settings: EngineSettings, callbacks: EngineCallbacks) {
    this.settings = { ...settings };
    this.callbacks = callbacks;
  }

  private getVoice(): SpeechSynthesisVoice | null {
    const voices = window.speechSynthesis.getVoices();
    return voices.find((v) => v.voiceURI === this.settings.voiceURI) ?? voices[0] ?? null;
  }

  private speakCurrent(fromNaturalEnd = false) {
    if (!this.active || this.paused) return;
    if (this.currentIndex >= this.sentences.length) {
      this.active = false;
      this.callbacks.onEnd();
      return;
    }

    const text = this.sentences[this.currentIndex];
    if (!text.trim()) {
      this.currentIndex++;
      this.speakCurrent(fromNaturalEnd);
      return;
    }

    // For natural sentence transitions (onend → next sentence), the queue is
    // already empty so cancel() is unnecessary — skipping it removes the
    // silence gap that made the highlight appear to move at the end of a sentence
    // rather than the start of the next one.
    // For explicit operations (play/pause/resume/seekTo), cancel() is kept to
    // preserve the double-cancel pattern required for Chromium compatibility.
    if (!fromNaturalEnd) window.speechSynthesis.cancel();

    const utt = new SpeechSynthesisUtterance(text);
    const voice = this.getVoice();
    if (voice) utt.voice = voice;
    utt.rate = this.settings.rate;
    utt.pitch = this.settings.pitch;
    utt.volume = this.settings.volume;

    utt.onstart = () => {
      // Fire highlight here so it changes at the moment N+1 audio begins,
      // not during the silence between sentences.
      // With cancel() removed for natural transitions (fromNaturalEnd=true),
      // the gap before onstart is ~50ms (just audio prep), so the highlight
      // aligns with what the user hears rather than with when N ended.
      this.callbacks.onSentenceStart(this.currentIndex);
      this.startWatchdog(text);
    };

    utt.onend = () => {
      this.clearWatchdog();
      if (!this.active || this.paused) return;
      this.currentIndex++;
      this.speakCurrent(true);
    };

    utt.onerror = (e) => {
      this.clearWatchdog();
      if (e.error === 'interrupted' || e.error === 'canceled') return;
      this.callbacks.onError(e.error);
    };

    window.speechSynthesis.speak(utt);
  }

  // Watchdog: some browsers never fire onend for very short utterances
  private startWatchdog(text: string) {
    this.clearWatchdog();
    const wordsCount = text.split(/\s+/).length;
    const estimatedMs = (wordsCount / this.settings.rate) * 500 + 2000;
    this.watchdog = setTimeout(() => {
      if (this.active && !this.paused && !window.speechSynthesis.speaking) {
        this.currentIndex++;
        this.speakCurrent();
      }
    }, estimatedMs);
  }

  private clearWatchdog() {
    if (this.watchdog !== null) {
      clearTimeout(this.watchdog);
      this.watchdog = null;
    }
  }

  play(sentences: string[], startIndex = 0) {
    this.sentences = sentences;
    this.currentIndex = startIndex;
    this.active = true;
    this.paused = false;
    // Chromium bug: cancel() on an idle synthesis puts it in a frozen state so
    // the very next speak() silently fails. A pre-cancel here means speakCurrent()
    // will fire its own cancel() on a non-idle queue, which resets it correctly.
    window.speechSynthesis.cancel();
    this.speakCurrent();
  }

  pause() {
    if (!this.active) return;
    this.paused = true;
    this.clearWatchdog();
    // cancel() is more reliable than pause() in Chromium/Brave.
    // We track position via currentIndex, so we can resume from the same sentence.
    window.speechSynthesis.cancel();
  }

  resume() {
    if (!this.active) return;
    this.paused = false;
    // Pre-cancel so speakCurrent()'s own cancel resets Chromium's internal state.
    window.speechSynthesis.cancel();
    this.speakCurrent();
  }

  stop() {
    this.active = false;
    this.paused = false;
    this.clearWatchdog();
    window.speechSynthesis.cancel();
  }

  seekTo(index: number) {
    const wasActive = this.active && !this.paused;
    this.stop();
    this.currentIndex = index;
    if (wasActive) {
      this.active = true;
      this.speakCurrent();
    }
  }

  updateSettings(settings: Partial<EngineSettings>) {
    this.settings = { ...this.settings, ...settings };
    // If currently playing, restart current sentence with new settings
    if (this.active && !this.paused) {
      const idx = this.currentIndex;
      this.stop();
      this.active = true;
      this.currentIndex = idx;
      this.speakCurrent();
    }
  }

  get currentSentenceIndex() {
    return this.currentIndex;
  }
}

export function getAvailableVoices(): SpeechSynthesisVoice[] {
  return window.speechSynthesis?.getVoices() ?? [];
}

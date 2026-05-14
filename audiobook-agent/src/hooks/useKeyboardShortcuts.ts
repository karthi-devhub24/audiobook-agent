import { useEffect } from 'react';

interface ShortcutHandlers {
  onPlayPause?: () => void;
  onNext?: () => void;
  onPrev?: () => void;
  onStop?: () => void;
}

export function useKeyboardShortcuts(handlers: ShortcutHandlers) {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      // Don't fire when typing in input/textarea
      const tag = (e.target as HTMLElement).tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;

      switch (e.key) {
        case ' ':
          e.preventDefault();
          handlers.onPlayPause?.();
          break;
        case 'ArrowRight':
          e.preventDefault();
          handlers.onNext?.();
          break;
        case 'ArrowLeft':
          e.preventDefault();
          handlers.onPrev?.();
          break;
        case 'Escape':
          handlers.onStop?.();
          break;
      }
    };

    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [handlers.onPlayPause, handlers.onNext, handlers.onPrev, handlers.onStop]);
}

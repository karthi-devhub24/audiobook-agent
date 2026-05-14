import { useEffect, useState } from 'react';
import * as Select from '@radix-ui/react-select';
import { ChevronDown, Check } from 'lucide-react';
import { clsx } from 'clsx';

interface Props {
  value: string;
  onChange: (voiceURI: string) => void;
}

export function VoiceSelector({ value, onChange }: Props) {
  const [voices, setVoices] = useState<SpeechSynthesisVoice[]>([]);

  useEffect(() => {
    const load = () => {
      const v = window.speechSynthesis.getVoices();
      if (v.length > 0) setVoices(v);
    };
    load();
    window.speechSynthesis.addEventListener('voiceschanged', load);
    return () => window.speechSynthesis.removeEventListener('voiceschanged', load);
  }, []);

  if (voices.length === 0) {
    return <p className="text-sm opacity-50">No voices available</p>;
  }

  // Group by language, deduplicate by voiceURI
  const seen = new Set<string>();
  const groups: Record<string, SpeechSynthesisVoice[]> = {};
  for (const v of voices) {
    if (seen.has(v.voiceURI)) continue;
    seen.add(v.voiceURI);
    const lang = v.lang.split('-')[0].toUpperCase();
    if (!groups[lang]) groups[lang] = [];
    groups[lang].push(v);
  }

  const selected = voices.find((v) => v.voiceURI === value) ?? voices[0];

  return (
    <Select.Root value={value || selected?.voiceURI} onValueChange={onChange}>
      <Select.Trigger
        className={clsx(
          'flex items-center justify-between w-full px-3 py-2 rounded-lg text-sm',
          'bg-white/5 border border-white/10 hover:border-white/20',
          'focus:outline-none focus:ring-2 focus:ring-amber-500/50',
          'transition-colors cursor-pointer'
        )}
      >
        <Select.Value>
          <span className="truncate">{selected?.name ?? 'Select voice'}</span>
        </Select.Value>
        <ChevronDown size={14} className="opacity-50 ml-2 shrink-0" />
      </Select.Trigger>

      <Select.Portal>
        <Select.Content
          className={clsx(
            'z-50 overflow-hidden rounded-xl shadow-2xl border border-white/10',
            'bg-gray-900 dark:bg-gray-900 light:bg-white',
            'max-h-72 w-[var(--radix-select-trigger-width)]'
          )}
          position="popper"
          sideOffset={4}
        >
          <Select.ScrollUpButton className="flex items-center justify-center py-1 opacity-50">
            ▲
          </Select.ScrollUpButton>
          <Select.Viewport className="p-1">
            {Object.entries(groups).map(([lang, langVoices]) => (
              <Select.Group key={lang}>
                <Select.Label className="px-3 py-1.5 text-xs font-semibold opacity-40 uppercase tracking-wider">
                  {lang}
                </Select.Label>
                {langVoices.map((v) => (
                  <Select.Item
                    key={v.voiceURI}
                    value={v.voiceURI}
                    className={clsx(
                      'flex items-center gap-2 px-3 py-2 text-sm rounded-lg cursor-pointer',
                      'hover:bg-white/10 focus:bg-white/10 outline-none',
                      'data-[state=checked]:text-amber-400 transition-colors'
                    )}
                  >
                    <Select.ItemIndicator>
                      <Check size={12} className="text-amber-400" />
                    </Select.ItemIndicator>
                    <Select.ItemText>
                      {v.name}
                      {v.localService && (
                        <span className="ml-1 text-xs opacity-40">(offline)</span>
                      )}
                    </Select.ItemText>
                  </Select.Item>
                ))}
              </Select.Group>
            ))}
          </Select.Viewport>
          <Select.ScrollDownButton className="flex items-center justify-center py-1 opacity-50">
            ▼
          </Select.ScrollDownButton>
        </Select.Content>
      </Select.Portal>
    </Select.Root>
  );
}

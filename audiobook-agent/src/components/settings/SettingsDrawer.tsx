import * as Dialog from '@radix-ui/react-dialog';
import * as Slider from '@radix-ui/react-slider';
import * as Switch from '@radix-ui/react-switch';
import { X } from 'lucide-react';
import { clsx } from 'clsx';
import { useSettingsStore } from '@/store/settingsStore';
import { useUIStore } from '@/store/uiStore';
import { VoiceSelector } from '@/components/controls/VoiceSelector';
import { SpeedSlider } from '@/components/controls/SpeedSlider';

export function SettingsDrawer() {
  const { settingsOpen, setSettingsOpen } = useUIStore();
  const settings = useSettingsStore();

  return (
    <Dialog.Root open={settingsOpen} onOpenChange={setSettingsOpen}>
      <Dialog.Portal>
        <Dialog.Overlay className="fixed inset-0 bg-black/60 z-40 backdrop-blur-sm data-[state=open]:animate-in data-[state=closed]:animate-out data-[state=closed]:fade-out data-[state=open]:fade-in" />
        <Dialog.Content
          aria-describedby={undefined}
          className={clsx(
            'fixed right-0 top-0 bottom-0 z-50 w-full max-w-sm',
            'bg-gray-900 border-l border-white/10 shadow-2xl',
            'overflow-y-auto flex flex-col',
            'data-[state=open]:animate-in data-[state=closed]:animate-out',
            'data-[state=closed]:slide-out-to-right data-[state=open]:slide-in-from-right',
            'duration-300'
          )}
        >
          <div className="flex items-center justify-between px-6 py-4 border-b border-white/10 shrink-0">
            <Dialog.Title className="text-lg font-semibold">Playback Settings</Dialog.Title>
            <Dialog.Close className="btn-icon w-9 h-9 hover:bg-white/10 rounded-lg">
              <X size={18} />
            </Dialog.Close>
          </div>

          <div className="flex-1 px-6 py-6 space-y-8">
            {/* Voice */}
            <section>
              <h3 className="text-xs font-semibold uppercase tracking-wider opacity-50 mb-3">
                Voice
              </h3>
              <VoiceSelector
                value={settings.voiceURI}
                onChange={(v) => settings.update({ voiceURI: v })}
              />
            </section>

            {/* Speed */}
            <section>
              <h3 className="text-xs font-semibold uppercase tracking-wider opacity-50 mb-3">
                Speed
              </h3>
              <SpeedSlider
                value={settings.rate}
                onChange={(v) => settings.update({ rate: v })}
              />
              <div className="flex justify-between mt-2">
                {[0.75, 1, 1.25, 1.5, 1.75, 2].map((s) => (
                  <button
                    key={s}
                    onClick={() => settings.update({ rate: s })}
                    className={clsx(
                      'text-xs px-2 py-1 rounded transition-colors',
                      settings.rate === s
                        ? 'bg-amber-500 text-black font-semibold'
                        : 'bg-white/5 hover:bg-white/10'
                    )}
                  >
                    {s}×
                  </button>
                ))}
              </div>
            </section>

            {/* Pitch */}
            <section>
              <h3 className="text-xs font-semibold uppercase tracking-wider opacity-50 mb-3">
                Pitch
              </h3>
              <SliderRow
                min={0.5}
                max={2}
                step={0.05}
                value={settings.pitch}
                onChange={(v) => settings.update({ pitch: v })}
                label={settings.pitch.toFixed(1)}
                leftLabel="Low"
                rightLabel="High"
              />
            </section>

            {/* Volume */}
            <section>
              <h3 className="text-xs font-semibold uppercase tracking-wider opacity-50 mb-3">
                Volume
              </h3>
              <SliderRow
                min={0}
                max={1}
                step={0.05}
                value={settings.volume}
                onChange={(v) => settings.update({ volume: v })}
                label={`${Math.round(settings.volume * 100)}%`}
                leftLabel="0%"
                rightLabel="100%"
              />
            </section>

            {/* Chunk mode */}
            <section>
              <h3 className="text-xs font-semibold uppercase tracking-wider opacity-50 mb-3">
                Reading Unit
              </h3>
              <div className="flex gap-2">
                {(['sentence', 'paragraph'] as const).map((mode) => (
                  <button
                    key={mode}
                    onClick={() => settings.update({ chunkMode: mode })}
                    className={clsx(
                      'flex-1 py-2 rounded-lg text-sm capitalize transition-colors',
                      settings.chunkMode === mode
                        ? 'bg-amber-500 text-black font-semibold'
                        : 'bg-white/5 hover:bg-white/10'
                    )}
                  >
                    {mode}
                  </button>
                ))}
              </div>
            </section>

            {/* Toggles */}
            <section className="space-y-4">
              <h3 className="text-xs font-semibold uppercase tracking-wider opacity-50 mb-3">
                Options
              </h3>
              <ToggleRow
                label="Auto-play next chapter"
                description="Automatically start the next chapter when the current one ends"
                checked={settings.autoPlayNext}
                onCheckedChange={(v) => settings.update({ autoPlayNext: v })}
              />
              <ToggleRow
                label="Highlight sentences"
                description="Highlight the current sentence while reading"
                checked={settings.highlightSentences}
                onCheckedChange={(v) => settings.update({ highlightSentences: v })}
              />
            </section>
          </div>

          <div className="px-6 py-4 border-t border-white/10 shrink-0">
            <button
              onClick={() => settings.reset()}
              className="text-sm opacity-40 hover:opacity-60 transition-opacity"
            >
              Reset to defaults
            </button>
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}

function SliderRow({
  min, max, step, value, onChange, label, leftLabel, rightLabel,
}: {
  min: number; max: number; step: number; value: number;
  onChange: (v: number) => void; label: string;
  leftLabel: string; rightLabel: string;
}) {
  return (
    <div className="flex items-center gap-3">
      <span className="text-xs opacity-50 w-10 text-right shrink-0">{leftLabel}</span>
      <Slider.Root
        className="relative flex items-center select-none touch-none w-full h-5"
        min={min} max={max} step={step} value={[value]}
        onValueChange={([v]) => onChange(v)}
      >
        <Slider.Track className="bg-gray-600 relative grow rounded-full h-1">
          <Slider.Range className="absolute bg-amber-500 rounded-full h-full" />
        </Slider.Track>
        <Slider.Thumb className="block w-4 h-4 bg-amber-500 shadow-md rounded-full hover:bg-amber-400 focus:outline-none cursor-pointer" />
      </Slider.Root>
      <span className="text-xs opacity-50 w-10 shrink-0">{rightLabel}</span>
      <span className="text-xs font-mono text-amber-500 w-10 text-right shrink-0">{label}</span>
    </div>
  );
}

function ToggleRow({
  label, description, checked, onCheckedChange,
}: {
  label: string; description: string;
  checked: boolean; onCheckedChange: (v: boolean) => void;
}) {
  return (
    <div className="flex items-start justify-between gap-4">
      <div className="flex-1">
        <p className="text-sm font-medium">{label}</p>
        <p className="text-xs opacity-40 mt-0.5">{description}</p>
      </div>
      <Switch.Root
        checked={checked}
        onCheckedChange={onCheckedChange}
        className={clsx(
          'relative inline-flex h-6 w-11 shrink-0 cursor-pointer rounded-full border-2 border-transparent',
          'transition-colors duration-200 ease-in-out focus:outline-none',
          checked ? 'bg-amber-500' : 'bg-gray-600'
        )}
      >
        <Switch.Thumb
          className={clsx(
            'pointer-events-none inline-block h-5 w-5 rounded-full bg-white shadow-lg',
            'transform transition duration-200 ease-in-out',
            checked ? 'translate-x-5' : 'translate-x-0'
          )}
        />
      </Switch.Root>
    </div>
  );
}

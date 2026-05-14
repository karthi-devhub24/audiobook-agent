import * as Slider from '@radix-ui/react-slider';
import { clsx } from 'clsx';

const SPEED_STEPS = [0.5, 0.75, 1, 1.25, 1.5, 1.75, 2, 2.5, 3];

interface Props {
  value: number;
  onChange: (value: number) => void;
  className?: string;
}

function snapToStep(v: number): number {
  return SPEED_STEPS.reduce((a, b) => (Math.abs(b - v) < Math.abs(a - v) ? b : a));
}

export function SpeedSlider({ value, onChange, className }: Props) {
  return (
    <div className={clsx('flex items-center gap-3', className)}>
      <span className="text-xs opacity-50 w-6 text-right">0.5</span>
      <Slider.Root
        className="relative flex items-center select-none touch-none w-full h-5"
        min={0.5}
        max={3}
        step={0.05}
        value={[value]}
        onValueChange={([v]) => onChange(v)}
        onValueCommit={([v]) => onChange(snapToStep(v))}
      >
        <Slider.Track className="bg-gray-600 relative grow rounded-full h-1">
          <Slider.Range className="absolute bg-amber-500 rounded-full h-full" />
        </Slider.Track>
        <Slider.Thumb
          className="block w-4 h-4 bg-amber-500 shadow-md rounded-full hover:bg-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-500/50 cursor-pointer"
          aria-label="Speed"
        />
      </Slider.Root>
      <span className="text-xs opacity-50 w-6">3×</span>
      <span className="text-sm font-mono font-semibold text-amber-500 w-10 text-right">
        {value.toFixed(2).replace(/\.?0+$/, '')}×
      </span>
    </div>
  );
}

export function SpeedBadge({
  value,
  onClick,
}: {
  value: number;
  onClick: () => void;
}) {
  const label = value % 1 === 0 ? `${value}×` : `${value}×`;
  return (
    <button
      onClick={onClick}
      className="text-xs font-mono font-semibold text-amber-500 bg-amber-500/10 hover:bg-amber-500/20 rounded px-2 py-0.5 transition-colors"
      title="Change speed"
    >
      {label}
    </button>
  );
}

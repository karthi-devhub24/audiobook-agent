import { useEffect, useRef } from 'react';
import { clsx } from 'clsx';
import { stripDoubleQuotes } from '@/utils/textSplitter';

interface Props {
  paragraphs: string[][];   // sentences grouped by paragraph
  activeSentenceIndex: number;
  className?: string;
}

export function WordHighlighter({ paragraphs, activeSentenceIndex, className }: Props) {
  const activeRef = useRef<HTMLSpanElement | null>(null);

  useEffect(() => {
    activeRef.current?.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
  }, [activeSentenceIndex]);

  if (paragraphs.length === 0) return null;

  // Pre-compute flat index for each [paragraph][sentence] to avoid side-effects in render
  let counter = 0;
  const flatIndices = paragraphs.map((sentences) =>
    sentences.map(() => counter++)
  );

  return (
    <div className={clsx('reader-text space-y-4', className)}>
      {paragraphs.map((sentences, pi) => (
        <p key={pi}>
          {sentences.map((sentence, si) => {
            const idx = flatIndices[pi][si];
            return (
              <span
                key={si}
                ref={idx === activeSentenceIndex ? activeRef : null}
                className={clsx(
                  'rounded transition-colors duration-150',
                  idx === activeSentenceIndex
                    ? 'bg-amber-500/30 text-inherit'
                    : 'text-inherit'
                )}
              >
                {stripDoubleQuotes(sentence)}{' '}
              </span>
            );
          })}
        </p>
      ))}
    </div>
  );
}

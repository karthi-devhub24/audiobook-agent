// Strip all double-quote variants — applied at both display and TTS layers
// so existing chapters (imported before the scraper fix) are also cleaned.
// Uses explicit Unicode escapes to avoid editor/encoding corruption of the
// visually-identical smart-quote characters (U+201C/U+201D look like ASCII ").
export function stripDoubleQuotes(text: string): string {
  // " = ASCII "  “ = “ (left)  ” = ” (right)  „ = „  ‟ = ‟
  return text.replace(/["“”„‟]/g, '');
}

export function sanitizeForTTS(text: string): string {
  return text
    .replace(/[''‚‛]/g, "'")   // smart single quotes / apostrophes → ASCII '
    .replace(/—|–/g, ', ')     // em/en dash → pause
    .replace(/…/g, '...')      // ellipsis char → three dots
    .replace(/ /g, ' ');  // non-breaking space → regular space
}

export function splitIntoSentences(text: string): string[] {
  const cleaned = text.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
  // Split on sentence-ending punctuation, keep the punctuation
  const raw = cleaned.match(/[^.!?…]+(?:[.!?…]+['»]?|\n\n|$)/g) ?? [cleaned];
  return raw
    .map((s) => s.trim())
    .filter((s) => s.length > 0);
}

export function splitIntoParagraphs(text: string): string[] {
  return text
    .split(/\n\s*\n/)
    .map((p) => p.trim())
    .filter((p) => p.length > 0);
}

export function splitText(text: string, mode: 'sentence' | 'paragraph'): string[] {
  if (mode === 'paragraph') return splitIntoParagraphs(text);
  return splitIntoSentences(text);
}

// Returns sentences grouped by paragraph — preserves paragraph breaks for display.
// The flat() of the result has the same count/order as splitText(), so flat indices match.
export function splitTextByParagraphs(text: string, mode: 'sentence' | 'paragraph'): string[][] {
  const paras = text.split(/\n\s*\n/).map((p) => p.trim()).filter((p) => p.length > 0);
  if (mode === 'paragraph') return paras.map((p) => [p]);
  return paras.map((p) => splitIntoSentences(p));
}

export function estimateReadingTimeMin(text: string): number {
  const words = text.trim().split(/\s+/).length;
  return Math.ceil(words / 200);
}

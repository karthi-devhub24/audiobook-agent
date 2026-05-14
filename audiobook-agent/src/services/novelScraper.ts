export interface ScrapedChapter {
  title: string;
  body: string;
  nextUrl: string | null;
}

export interface ScrapedMeta {
  suggestedTitle: string;
  suggestedAuthor: string;
}

const PROXIES = [
  (url: string) => `https://corsproxy.io/?${encodeURIComponent(url)}`,
  (url: string) => `https://api.allorigins.win/raw?url=${encodeURIComponent(url)}`,
];

async function fetchHtml(url: string, signal?: AbortSignal): Promise<string> {
  let lastErr: unknown;
  for (const makeProxy of PROXIES) {
    try {
      const res = await fetch(makeProxy(url), {
        signal: signal ?? AbortSignal.timeout(20000),
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.text();
    } catch (e) {
      lastErr = e;
    }
  }
  throw lastErr ?? new Error('All proxies failed');
}

function resolveUrl(href: string, base: string): string {
  try { return new URL(href, base).href; } catch { return href; }
}

// All the junk to strip before extracting text
const STRIP_SELECTORS = [
  'script', 'style', 'noscript', 'img',
  // Pubfuture ads — [id^="pf-"] and data-format attr
  '[id^="pf-"]', '[data-format]',
  // Generic ad containers
  '.ads', '.adsbox', '[class*="adsbygoogle"]', '[id*="google"]',
  '[class*="ad-wrap"]', '[class*="ad_"]',
  // Navigation / UI chrome
  '.chr-nav', '.chapter-nav', '#chr-nav-top', '#chr-nav-bottom',
  '.chr-tools', '.chapter-tools', 'hr',
].join(',');

function extractBody(contentEl: Element): string {
  const clone = contentEl.cloneNode(true) as Element;

  // 1. Strip ads, scripts, nav
  clone.querySelectorAll(STRIP_SELECTORS).forEach((n) => n.remove());

  // 2. Remove heading tags that contain the chapter title
  //    (they're stored separately; don't duplicate in body)
  clone.querySelectorAll('h1,h2,h3,h4,h5').forEach((h) => {
    const t = h.textContent?.trim().toLowerCase() ?? '';
    if (t.startsWith('chapter') || t.match(/^ch\s*\d/)) h.remove();
  });

  // 3. Collect non-empty <p> tags; strip double-quote characters (all variants)
  const stripQuotes = (s: string) => s.replace(/[\u0022\u201C\u201D\u201E\u201F]/g, '');

  const paras = Array.from(clone.querySelectorAll('p'))
    .map((p) => stripQuotes(p.textContent?.trim() ?? ''))
    .filter((t) => t.length > 2);

  if (paras.length > 0) return paras.join('\n\n');

  // 4. Fallback: raw text, collapse whitespace
  return (clone.textContent ?? '')
    .split('\n')
    .map((l) => stripQuotes(l.trim()))
    .filter((l) => l.length > 0)
    .join('\n\n');
}

function extractTitle(doc: Document, contentEl: Element | null): string {
  // Priority 1: dedicated title element outside content
  const dedicated = doc.querySelector(
    'h2.chr-title, .chr-title, h1.chr-title, ' +
    '.chapter-title, h1.chapter-title, ' +
    'h1[class*="title"], h2[class*="title"]'
  );
  const t1 = dedicated?.textContent?.trim();
  if (t1) return t1;

  // Priority 2: h4 (or any heading) inside the content div
  // novelbin puts the chapter title as <h4>Chapter N: ...</h4> inside #chr-content
  if (contentEl) {
    const inlineH = contentEl.querySelector('h1,h2,h3,h4,h5');
    const t2 = inlineH?.textContent?.trim();
    if (t2) return t2;
  }

  // Priority 3: page title first segment
  return doc.title.split('|')[0].split(' - ')[0].trim();
}

function isDeadLink(href: string | null | undefined): boolean {
  if (!href) return true;
  const t = href.trim();
  return t === '' || t === 'null' || t === '#' || t.endsWith('/null');
}

export async function scrapeChapter(
  url: string,
  signal?: AbortSignal
): Promise<ScrapedChapter> {
  const html = await fetchHtml(url, signal);
  const doc = new DOMParser().parseFromString(html, 'text/html');

  const contentEl = doc.querySelector(
    '#chr-content, .chr-c, #chapter-content, ' +
    '.chapter-content, #content, .text-left, .reading-content'
  );

  const title = extractTitle(doc, contentEl);
  const body = contentEl
    ? extractBody(contentEl)
    : '(Content could not be extracted)';

  const nextAnchor = doc.querySelector<HTMLAnchorElement>('#next_chap');
  const rawHref = nextAnchor?.getAttribute('href') ?? null;
  const nextUrl =
    !isDeadLink(rawHref) && !nextAnchor?.hasAttribute('disabled')
      ? resolveUrl(rawHref!, url)
      : null;

  return { title, body, nextUrl };
}

export async function scrapeBookMeta(firstChapterUrl: string): Promise<ScrapedMeta> {
  const slugMatch = firstChapterUrl.match(/\/b\/([^/?#]+)/);
  const slug = slugMatch?.[1] ?? '';
  const suggestedTitle = slug
    .split('-')
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ');

  try {
    const html = await fetchHtml(firstChapterUrl, AbortSignal.timeout(15000));
    const doc = new DOMParser().parseFromString(html, 'text/html');
    const authorEl = doc.querySelector('.author a, [class*="author"] a, [href*="/author/"]');
    return { suggestedTitle, suggestedAuthor: authorEl?.textContent?.trim() ?? '' };
  } catch {
    return { suggestedTitle, suggestedAuthor: '' };
  }
}

import type { Season } from '../api/types';

const decimal = new Intl.NumberFormat('ro-RO', { minimumFractionDigits: 1, maximumFractionDigits: 1 });

/** 4.2 -> "4,2"; null -> "–". */
export function formatScore(score: number | null | undefined): string {
  return score == null ? '–' : decimal.format(score);
}

const integer = new Intl.NumberFormat('ro-RO');

/** 1 -> "1 vot", 5 -> "5 voturi", 154 -> "154 de voturi", 29858 -> "29.858 de voturi". */
export function formatCount(count: number, one: string, many: string): string {
  if (count === 1) return `1 ${one}`;
  const lastTwo = count % 100;
  return `${integer.format(count)} ${lastTwo === 0 || lastTwo >= 20 ? 'de ' : ''}${many}`;
}

/** Similarity 0.78 -> "78%" (visual closeness, design report 3.2). */
export function formatMatch(similarity: number): string {
  return `${Math.round(Math.max(0, Math.min(1, similarity)) * 100)}%`;
}

export const SEASON_LABELS: Record<Season, string> = {
  SPRING: 'Primăvară',
  SUMMER: 'Vară',
  AUTUMN: 'Toamnă',
  WINTER: 'Iarnă',
};

/** Longevity scale of the reviews (design report 3.3). */
export const LONGEVITY_LABELS: Record<number, string> = {
  1: '<2 h',
  2: '2–4 h',
  3: '4–6 h',
  4: '6–8 h',
  5: '>8 h',
};

/** The perfume page shows the average rounded to the nearest step. */
export function longevityStep(average: number | null | undefined): number | null {
  if (average == null) return null;
  return Math.min(5, Math.max(1, Math.round(average)));
}

export function perfumeSubtitle(p: { brand: string; concentration: string | null }, year?: number | null): string {
  return [p.brand, p.concentration, year].filter(Boolean).join(' · ');
}

export function formatDate(iso: string): string {
  const date = new Date(iso);
  return Number.isNaN(date.getTime())
    ? ''
    : date.toLocaleDateString('ro-RO', { day: 'numeric', month: 'short', year: 'numeric' });
}

export const WARDROBE_TABS: { status: 'OWNED' | 'WISHLIST' | 'TESTED'; label: string; single: string }[] = [
  { status: 'OWNED', label: 'Deținute', single: 'Deținut' },
  { status: 'WISHLIST', label: 'Dorite', single: 'Dorit' },
  { status: 'TESTED', label: 'Testate', single: 'Testat' },
];

export const ARTICLE_KIND_LABELS: Record<'SEASON_PICKS' | 'PERFUME_REVIEW', string> = {
  SEASON_PICKS: 'Recomandări pe sezon',
  PERFUME_REVIEW: 'Prezentare parfum',
};

/** Time of a notification: "acum", "acum 5 min", "acum 3 h", "ieri", then the date. */
export function formatWhen(iso: string, now: Date = new Date()): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '';
  const minutes = Math.floor((now.getTime() - date.getTime()) / 60_000);
  if (minutes < 1) return 'acum';
  if (minutes < 60) return `acum ${minutes} min`;
  if (minutes < 24 * 60) return `acum ${Math.floor(minutes / 60)} h`;
  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  if (date.toDateString() === yesterday.toDateString()) return 'ieri';
  return formatDate(iso);
}

import { api } from './client';
import type { PerfumeDetail, PerfumeSummary } from './types';

export function getPerfume(id: number | string): Promise<PerfumeDetail> {
  return api<PerfumeDetail>(`/perfumes/${encodeURIComponent(String(id))}`);
}

/** Manual search by name or brand, ordered by trigram similarity (F-G02, design report 8.5). */
export function searchPerfumes(query: string, signal?: AbortSignal): Promise<PerfumeSummary[]> {
  return api<PerfumeSummary[]>(`/perfumes?query=${encodeURIComponent(query)}`, { signal });
}

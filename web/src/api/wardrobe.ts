import { api, json } from './client';
import type { WardrobeItem, WardrobeStatus, WardrobeUpdate } from './types';

export function getWardrobe(): Promise<WardrobeItem[]> {
  return api<WardrobeItem[]>('/wardrobe');
}

/** Adds or moves a perfume; PUT, so repeating it never creates duplicates. */
export function putWardrobeItem(perfumeId: number, status: WardrobeStatus): Promise<WardrobeUpdate> {
  return api<WardrobeUpdate>(`/wardrobe/${perfumeId}`, json('PUT', { status }));
}

export function removeWardrobeItem(perfumeId: number): Promise<void> {
  return api<void>(`/wardrobe/${perfumeId}`, { method: 'DELETE' });
}

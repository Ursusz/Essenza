import { api } from './client';
import type { NewReview, Review, ReviewCreated, Season } from './types';

/** Influencer reviews first, then the others, newest first in each group (F-I01). */
export function getReviews(perfumeId: number | string, season?: Season): Promise<Review[]> {
  const query = season ? `?season=${season}` : '';
  return api<Review[]>(`/perfumes/${encodeURIComponent(String(perfumeId))}/reviews${query}`);
}

/** Multipart: the review as a JSON part and the optional real photo. 409 if the member already reviewed it. */
export function publishReview(perfumeId: number | string, review: NewReview, photo: Blob | null): Promise<ReviewCreated> {
  const form = new FormData();
  form.append('review', new Blob([JSON.stringify(review)], { type: 'application/json' }));
  if (photo) form.append('photo', photo, 'review.jpg');
  return api<ReviewCreated>(`/perfumes/${encodeURIComponent(String(perfumeId))}/reviews`, { method: 'POST', body: form });
}

/**
 * Keeps the server order but makes sure the influencer group comes first, even if a role changed
 * between pages of results.
 */
export function influencersFirst(reviews: Review[]): Review[] {
  return [...reviews.filter((r) => r.author.influencer), ...reviews.filter((r) => !r.author.influencer)];
}

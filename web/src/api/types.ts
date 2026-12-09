/**
 * Shapes of the API responses used by the web app. Scan endpoints mirror the Spring DTOs in
 * api/scan/dto. The catalog, review, wardrobe and auth shapes follow the design report (6.2–6.3,
 * 7.2, 8.3, 8.5) and are the contract expected from those modules (Implementare 5, 6, 13, 14).
 */

export type ScanStatus =
  | 'PROCESSING'
  | 'REJECTED_QUALITY'
  | 'MATCHED'
  | 'AMBIGUOUS'
  | 'NOT_FOUND'
  | 'CONFIRMED'
  | 'ERROR';

export type QualityIssue = 'LOW_RESOLUTION' | 'BLURRY' | 'TOO_DARK' | 'TOO_BRIGHT';

export type Season = 'SPRING' | 'SUMMER' | 'AUTUMN' | 'WINTER';
export const SEASONS: Season[] = ['SPRING', 'SUMMER', 'AUTUMN', 'WINTER'];

export interface PerfumeSummary {
  id: number;
  name: string;
  brand: string;
  concentration: string | null;
  /** Bayesian community score, null until the first review. */
  ratingScore: number | null;
}

/** GET /perfumes/{id} (F-G03, design report 3.3): aggregates are denormalised in `perfume`. */
export interface PerfumeDetail extends PerfumeSummary {
  releaseYear: number | null;
  description: string | null;
  ratingCount: number;
  /** Average on the 1–5 longevity scale (1: under 2 h ... 5: over 8 h). */
  longevityAvg: number | null;
  /** Share of reviews choosing each season, 0–1. */
  seasonShare: Partial<Record<Season, number>>;
  notes: { top: string[]; middle: string[]; base: string[] };
}

export interface ScanCreated {
  scanId: string;
  status: ScanStatus;
}

export interface ScanCandidate {
  rank: number;
  /** Cosine similarity, shown as a percentage of visual closeness (not a probability). */
  similarity: number;
  perfume: PerfumeSummary;
}

export interface Scan {
  scanId: string;
  status: ScanStatus;
  topScore: number | null;
  qualityIssues: QualityIssue[];
  perfume: PerfumeSummary | null;
  candidates: ScanCandidate[];
}

export interface ScanConfirmation {
  scanId: string;
  status: ScanStatus;
  perfumeId: number;
  xpAwarded: number;
}

export interface ScanRejection {
  scanId: string;
  status: ScanStatus;
}

export type Role = 'MEMBER' | 'INFLUENCER' | 'ADMIN';

export interface User {
  id: number;
  email: string;
  displayName: string;
  role: Role;
  xpTotal: number;
}

/** POST /auth/login and /auth/register (F-M01): a JWT for the Authorization header and the account. */
export interface AuthResponse {
  token: string;
  user: User;
}

export interface ReviewAuthor {
  id: number;
  displayName: string;
  level: number | null;
  /** Read from the author's current role when the list is served (F-I01). */
  influencer: boolean;
}

export interface Review {
  id: number;
  author: ReviewAuthor;
  rating: number;
  longevity: number;
  seasons: Season[];
  body: string | null;
  photoUrl: string | null;
  createdAt: string;
}

export interface NewReview {
  rating: number;
  longevity: number;
  seasons: Season[];
  body: string;
}

/** 201 of POST /perfumes/{id}/reviews (design report, 8.3). */
export interface ReviewCreated {
  review: Review;
  xpAwarded: number;
  level: number | null;
  newBadges: string[];
}

export type WardrobeStatus = 'OWNED' | 'WISHLIST' | 'TESTED';

export interface WardrobeItem {
  perfume: PerfumeSummary;
  status: WardrobeStatus;
  addedAt: string;
}

/** PUT /wardrobe/{perfumeId}: only the first addition of a perfume earns XP (design report, 8.5). */
export interface WardrobeUpdate {
  item: WardrobeItem;
  xpAwarded: number;
}

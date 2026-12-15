/**
 * Shapes of the API responses used by the web app. Scan endpoints mirror the Spring DTOs in
 * api/scan/dto. The catalog, review, wardrobe and auth shapes follow the design report (6.2–6.3,
 * 7.2, 8.3, 8.5) and are the contract expected from those modules (Implementare 5, 6, 13, 14).
 */

export type ScanStatus =
  | 'DRAFT'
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
  /** The source catalog's (Fragrantica) average of 1–5 and its number of votes. */
  catalogRating?: number | null;
  catalogVotes?: number | null;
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

/**
 * Where the member stands: the level starts at levelXp and the next one at nextLevelXp; scansToNextLevel
 * confirmed scans close the gap and the next level unlocks nextAvatar (null when it unlocks none).
 */
export interface LevelProgress {
  level: number;
  xp: number;
  levelXp: number;
  nextLevelXp: number;
  scansToNextLevel: number;
  nextAvatar: string | null;
}

/** What an action earned (design report 8.3 and 8.6); quest rewards are included in xpAwarded. */
export interface Rewards {
  xpAwarded: number;
  level?: number | null;
  newBadges?: string[];
  completedQuests?: string[];
  /** Names of the avatars a level-up unlocked. */
  unlockedAvatars?: string[];
  /** Progress towards the next level after the action; null when nothing was earned. */
  progress?: LevelProgress | null;
  /** New notes in the atlas, hunt targets found, streak milestones: one line each. */
  highlights?: string[];
  /** The streak, when this was the member's first action of the day. */
  streak?: number | null;
}

export interface ScanConfirmation extends Rewards {
  scanId: string;
  status: ScanStatus;
  perfumeId: number;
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
  /** Code of the chosen avatar (lib/avatars.ts); null or missing for the initials. */
  avatar?: string | null;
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
  avatar?: string | null;
}

export interface Review {
  id: number;
  perfumeId?: number;
  author: ReviewAuthor;
  rating: number;
  longevity: number;
  seasons: Season[];
  body: string | null;
  photoUrl: string | null;
  createdAt: string;
  /** "Utilă" votes, and whether the current member gave one. */
  helpful?: number;
  votedByMe?: boolean;
}

export interface NewReview {
  rating: number;
  longevity: number;
  seasons: Season[];
  body: string;
}

/** 201 of POST /perfumes/{id}/reviews (design report, 8.3). */
export interface ReviewCreated extends Rewards {
  review: Review;
}

export type WardrobeStatus = 'OWNED' | 'WISHLIST' | 'TESTED';

export interface WardrobeItem {
  perfume: PerfumeSummary;
  status: WardrobeStatus;
  addedAt: string;
}

/** PUT /wardrobe/{perfumeId}: only the first addition of a perfume earns XP (design report, 8.5). */
export interface WardrobeUpdate extends Rewards {
  item: WardrobeItem;
}

export type PerfumeRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

/** A member's request to add a perfume the scan or the search didn't find; an admin reviews it. */
export interface PerfumeRequest {
  id: number;
  scanId: string | null;
  brand: string;
  name: string;
  concentration: string | null;
  note: string | null;
  status: PerfumeRequestStatus;
  adminComment: string | null;
  /** The catalog perfume created on approval. */
  perfumeId: number | null;
  /** Display name of the member; only in the admin list. */
  requester: string | null;
  createdAt: string;
  reviewedAt: string | null;
}

export interface NewPerfumeRequest {
  scanId?: string;
  brand: string;
  name: string;
  concentration?: string;
  note?: string;
}

/** Blank fields keep what the member wrote. */
export interface ApprovePerfumeRequest {
  brand?: string;
  name?: string;
  concentration?: string;
  comment?: string;
}

export interface Badge {
  code: string;
  name: string;
  description: string;
  /** Null while the member hasn't earned it. */
  awardedAt: string | null;
}

/** S11 Profil: level L starts at levelXp and the next one at nextLevelXp. */
export interface Profile {
  user: User;
  level: number;
  levelXp: number;
  nextLevelXp: number;
  scansToNextLevel: number;
  nextAvatar: string | null;
  stats: { reviews: number; scansConfirmed: number; wardrobe: number; badges: number };
  badges: Badge[];
  streak?: StreakInfo;
}

export type LeaderboardPeriod = 'WEEK' | 'MONTH' | 'ALL';

export interface LeaderboardEntry {
  rank: number;
  userId: number;
  displayName: string;
  avatar?: string | null;
  level: number;
  points: number;
  influencer: boolean;
  me: boolean;
}

/** S12 Clasament: the first 50 and the member's own row (null without points in the period). */
export interface Leaderboard {
  period: LeaderboardPeriod;
  entries: LeaderboardEntry[];
  me: LeaderboardEntry | null;
}

/** An avatar of the picker, unlocked once the member's level reaches minLevel. */
export interface AvatarOption {
  code: string;
  name: string;
  minLevel: number;
  unlocked: boolean;
}

/** GET /me/avatars: the member's level and chosen avatar (null for the initials). */
export interface Avatars {
  level: number;
  current: string | null;
  avatars: AvatarOption[];
}

/** S17 Misiuni. */
export interface Quest {
  code: string;
  title: string;
  period: 'DAILY' | 'WEEKLY';
  target: number;
  progress: number;
  rewardXp: number;
  completedAt: string | null;
}

export type ArticleKind = 'SEASON_PICKS' | 'PERFUME_REVIEW';
export type ContentStatus = 'VISIBLE' | 'HIDDEN';

export interface ArticleAuthor {
  id: number;
  displayName: string;
  influencer: boolean;
}

/** S14 Articole: one row of the list. */
export interface ArticleCard {
  id: number;
  kind: ArticleKind;
  season: Season | null;
  title: string;
  excerpt: string;
  author: ArticleAuthor;
  perfumeCount: number;
  createdAt: string;
}

/** S15 Articol. */
export interface Article {
  id: number;
  kind: ArticleKind;
  season: Season | null;
  title: string;
  body: string;
  author: ArticleAuthor;
  perfumes: PerfumeSummary[];
  status: ContentStatus;
  createdAt: string;
  updatedAt: string;
  /** The current member wrote it and can edit or delete it. */
  mine: boolean;
}

/** S16 Scrie articol: 3–10 perfumes for season picks, exactly one for a perfume review. */
export interface ArticleInput {
  kind: ArticleKind;
  season: Season | null;
  title: string;
  body: string;
  perfumeIds: number[];
}

export type ReportTarget = 'REVIEW' | 'ARTICLE';

/** A reported or hidden review or article in the admin's moderation queue. */
export interface ModerationItem {
  targetType: ReportTarget;
  targetId: number;
  reports: number;
  reasons: string[];
  lastReportedAt: string | null;
  review: Review | null;
  perfume: PerfumeSummary | null;
  article: ArticleCard | null;
  hidden: boolean;
}

export type NotificationType =
  | 'CONTENT_REPORTED'
  | 'PERFUME_REQUESTED'
  | 'INFLUENCERS_CHOSEN'
  | 'REPORT_RECEIVED'
  | 'REPORT_RESOLVED'
  | 'PERFUME_REQUEST_APPROVED'
  | 'PERFUME_REQUEST_REJECTED';

/** An in-app notification; `link` is a path of this app. */
export interface AppNotification {
  id: number;
  type: NotificationType;
  title: string;
  body: string;
  link: string | null;
  createdAt: string;
  read: boolean;
}

/** Days in a row with an action; activeToday is false while today's is still to do. */
export interface StreakInfo {
  current: number;
  best: number;
  activeToday: boolean;
}

/** S02 at a glance: the streak, today's guess and this week's hunt. */
export interface Today {
  streak: StreakInfo;
  guessPlayed: boolean;
  huntFound: number;
  huntTotal: number;
}

export interface AtlasFamily {
  family: string;
  label: string;
  discovered: number;
  total: number;
  /** The discovered notes of this family. */
  notes: string[];
}

/** Every note of the catalog by family; a note is discovered once a tried perfume has it. */
export interface Atlas {
  discovered: number;
  total: number;
  families: AtlasFamily[];
}

/** The member's taste from owned, tested, scanned and rated perfumes; ready from 2 perfumes. */
export interface ScentProfile {
  ready: boolean;
  basedOn: number;
  families: { family: string; label: string; share: number }[];
  topNotes: string[];
}

export interface Match {
  /** 0–100, null without a scent profile. */
  match: number | null;
  huntTarget: boolean;
}

export interface Hunt {
  weekStart: string;
  weekEnd: string;
  found: number;
  targetXp: number;
  completeXp: number;
  targets: { perfume: PerfumeSummary; found: boolean }[];
}

export interface Guess {
  day: string;
  number: number;
  clues: { top: string[]; middle: string[]; base: string[]; releaseYear: number | null; concentration: string | null };
  options: PerfumeSummary[];
  /** Only after playing: what was chosen and the answer. */
  attempt: { chosenId: number; correct: boolean; answerId: number } | null;
  stats: { played: number; wins: number };
}

export interface GuessResult {
  correct: boolean;
  answer: PerfumeSummary;
  rewards: Rewards;
}

export interface MemberCard {
  id: number;
  displayName: string;
  avatar: string | null;
  level: number;
  influencer: boolean;
  following: boolean;
}

export interface Activity {
  kind: 'SCAN' | 'REVIEW';
  member: MemberCard;
  perfume: PerfumeSummary;
  rating: number | null;
  at: string;
}

export interface MemberProfile {
  member: MemberCard;
  xpTotal: number;
  reviews: number;
  scans: number;
  wardrobe: number;
  badges: number;
  followers: number;
  following: number;
  me: boolean;
  recent: Activity[];
}

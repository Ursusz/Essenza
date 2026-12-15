import { api, json } from './client';
import type { Avatars, Leaderboard, LeaderboardPeriod, Profile, Quest, User } from './types';

export function getProfile(): Promise<Profile> {
  return api<Profile>('/me/profile');
}

export function getAvatars(): Promise<Avatars> {
  return api<Avatars>('/me/avatars');
}

/** Null goes back to the initials; a locked avatar answers 403 AVATAR_LOCKED. */
export function chooseAvatar(code: string | null): Promise<User> {
  return api<User>('/me/avatar', json('PUT', { code }));
}

/** FRIENDS: only the member and the people they follow. */
export function getLeaderboard(period: LeaderboardPeriod, scope: 'ALL' | 'FRIENDS' = 'ALL'): Promise<Leaderboard> {
  return api<Leaderboard>(`/leaderboard?period=${period}${scope === 'FRIENDS' ? '&scope=FRIENDS' : ''}`);
}

export function getQuests(): Promise<Quest[]> {
  return api<Quest[]>('/quests');
}

/** Admin: the monthly influencer job, on the current month's ranking (for the demo). */
export function runInfluencerJob(): Promise<{ month: string; influencers: number[] }> {
  return api('/admin/influencers/run', json('POST'));
}

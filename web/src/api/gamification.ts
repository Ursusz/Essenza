import { api, json } from './client';
import type { Leaderboard, LeaderboardPeriod, Profile, Quest } from './types';

export function getProfile(): Promise<Profile> {
  return api<Profile>('/me/profile');
}

export function getLeaderboard(period: LeaderboardPeriod): Promise<Leaderboard> {
  return api<Leaderboard>(`/leaderboard?period=${period}`);
}

export function getQuests(): Promise<Quest[]> {
  return api<Quest[]>('/quests');
}

/** Admin: the monthly influencer job, on the current month's ranking (for the demo). */
export function runInfluencerJob(): Promise<{ month: string; influencers: number[] }> {
  return api('/admin/influencers/run', json('POST'));
}

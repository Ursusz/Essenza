import { api, json } from './client';
import type { Activity, Atlas, Guess, GuessResult, Hunt, Match, MemberCard, MemberProfile, ScentProfile, Today } from './types';

export const getToday = () => api<Today>('/me/today');
export const getAtlas = () => api<Atlas>('/me/atlas');
export const getScentProfile = () => api<ScentProfile>('/me/scent-profile');
export const getMatch = (perfumeId: number | string) => api<Match>(`/perfumes/${encodeURIComponent(String(perfumeId))}/match`);

export const getHunt = () => api<Hunt>('/hunt');

export const getGuess = () => api<Guess>('/guess');
/** 409 ALREADY_PLAYED after the day's answer. */
export const playGuess = (perfumeId: number) => api<GuessResult>('/guess', json('POST', { perfumeId }));

export function voteHelpful(reviewId: number, helpful: boolean): Promise<{ reviewId: number; helpful: number; voted: boolean }> {
  return api(`/reviews/${reviewId}/helpful`, { method: helpful ? 'POST' : 'DELETE' });
}

export const searchMembers = (query: string) => api<MemberCard[]>(`/users?query=${encodeURIComponent(query)}`);
export const getMember = (id: number | string) => api<MemberProfile>(`/users/${encodeURIComponent(String(id))}`);
export const follow = (id: number) => api<void>(`/users/${id}/follow`, { method: 'POST' });
export const unfollow = (id: number) => api<void>(`/users/${id}/follow`, { method: 'DELETE' });
export const getFollowing = () => api<MemberCard[]>('/me/following');
export const getFeed = () => api<Activity[]>('/me/feed');

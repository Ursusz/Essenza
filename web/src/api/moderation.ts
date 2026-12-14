import { api, json } from './client';
import type { ModerationItem, ReportTarget } from './types';

export function reportContent(target: ReportTarget, id: number, reason?: string): Promise<void> {
  const path = target === 'REVIEW' ? 'reviews' : 'articles';
  return api<void>(`/${path}/${id}/report`, json('POST', { reason: reason || undefined }));
}

export function getReports(): Promise<ModerationItem[]> {
  return api<ModerationItem[]>('/admin/moderation/reports');
}

export function getHidden(): Promise<ModerationItem[]> {
  return api<ModerationItem[]>('/admin/moderation/hidden');
}

export type ModerationAction = 'hide' | 'restore' | 'dismiss';

/** `comment` goes to the members who reported the content (hide and dismiss only). */
export function moderate(target: ReportTarget, id: number, action: ModerationAction, comment?: string): Promise<void> {
  const path = `/admin/moderation/${target}/${id}/${action}`;
  return api<void>(path, comment && action !== 'restore' ? json('POST', { comment }) : { method: 'POST' });
}

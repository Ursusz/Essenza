import { api } from './client';
import type { AppNotification } from './types';

export function getNotifications(limit = 50): Promise<AppNotification[]> {
  return api<AppNotification[]>(`/notifications?limit=${limit}`);
}

export async function getUnreadCount(): Promise<number> {
  return (await api<{ count: number }>('/notifications/unread-count')).count;
}

export function markNotificationRead(id: number): Promise<void> {
  return api<void>(`/notifications/${id}/read`, { method: 'POST' });
}

export function markAllNotificationsRead(): Promise<void> {
  return api<void>('/notifications/read-all', { method: 'POST' });
}

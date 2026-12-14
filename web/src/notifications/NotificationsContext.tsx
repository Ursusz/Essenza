import { createContext, ReactNode, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { getUnreadCount } from '../api/notifications';
import { useAuth } from '../auth/AuthContext';

/** How often the badge asks the API for new notifications (no push in the PoC). */
export const POLL_MS = 60_000;

interface NotificationsState {
  unread: number;
  /** Asks the API again, e.g. after an action that creates or reads notifications. */
  refresh: () => void;
}

const NotificationsContext = createContext<NotificationsState>({ unread: 0, refresh: () => {} });

/** Unread count for the bell and the Profile tab: polled while signed in and when the app comes back. */
export function NotificationsProvider({ children }: { children: ReactNode }) {
  const { isMember } = useAuth();
  const [unread, setUnread] = useState(0);

  const refresh = useCallback(() => {
    if (!isMember) return;
    getUnreadCount()
      .then(setUnread)
      .catch(() => {
        /* the badge is not worth an error message; the next poll tries again */
      });
  }, [isMember]);

  useEffect(() => {
    if (!isMember) {
      setUnread(0);
      return;
    }
    refresh();
    const timer = window.setInterval(refresh, POLL_MS);
    const onVisible = () => document.visibilityState === 'visible' && refresh();
    document.addEventListener('visibilitychange', onVisible);
    window.addEventListener('focus', refresh);
    return () => {
      window.clearInterval(timer);
      document.removeEventListener('visibilitychange', onVisible);
      window.removeEventListener('focus', refresh);
    };
  }, [isMember, refresh]);

  // The count also goes on the installed app's icon (Badging API) and in the browser tab title.
  useEffect(() => {
    const nav = navigator as Navigator & { setAppBadge?: (n?: number) => Promise<void>; clearAppBadge?: () => Promise<void> };
    (unread > 0 ? nav.setAppBadge?.(unread) : nav.clearAppBadge?.())?.catch(() => {});
    const base = document.title.replace(/^\(\d+\+?\) /, '');
    document.title = unread > 0 ? `(${badgeText(unread)}) ${base}` : base;
  }, [unread]);

  const value = useMemo(() => ({ unread, refresh }), [unread, refresh]);
  return <NotificationsContext.Provider value={value}>{children}</NotificationsContext.Provider>;
}

export function useNotifications(): NotificationsState {
  return useContext(NotificationsContext);
}

/** "9+" past nine, like the system badges. */
export function badgeText(unread: number): string {
  return unread > 9 ? '9+' : String(unread);
}

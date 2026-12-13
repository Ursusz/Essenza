import { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext';

/** Path of the screen to come back to after S01, e.g. /login?next=%2Fwardrobe. */
export function loginPath(next: string): string {
  return `/login?next=${encodeURIComponent(next)}`;
}

/** Only an internal path is followed after login, never an external URL. */
export function safeNext(next: string | null): string {
  return next && next.startsWith('/') && !next.startsWith('//') ? next : '/';
}

/** Member-only screens (S07–S12, S17): a visitor is sent to S01 and then back (design report, 5.1). */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { isMember } = useAuth();
  const location = useLocation();
  if (!isMember) {
    return <Navigate to={loginPath(location.pathname + location.search)} replace />;
  }
  return <>{children}</>;
}

import { createContext, ReactNode, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { tokenStore } from '../api/tokenStore';
import type { AuthResponse, User } from '../api/types';

const USER_KEY = 'essenza.user';

interface AuthState {
  user: User | null;
  isMember: boolean;
  signIn: (response: AuthResponse) => void;
  signOut: () => void;
  /** Keeps the stored account in step with the server (role and XP change over time). */
  updateUser: (user: User) => void;
}

const AuthContext = createContext<AuthState | null>(null);

function readUser(): User | null {
  if (!tokenStore.get()) return null;
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? (JSON.parse(raw) as User) : null;
  } catch {
    return null;
  }
}

/** Visitor or member (design report, 2): the JWT and the account are kept between visits. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(readUser);

  // The API client clears the token on a 401; the session ends with it.
  useEffect(
    () =>
      tokenStore.subscribe((token) => {
        if (!token) {
          localStorage.removeItem(USER_KEY);
          setUser(null);
        }
      }),
    [],
  );

  const signIn = useCallback((response: AuthResponse) => {
    localStorage.setItem(USER_KEY, JSON.stringify(response.user));
    tokenStore.set(response.token);
    setUser(response.user);
  }, []);

  const signOut = useCallback(() => tokenStore.set(null), []);

  const updateUser = useCallback((next: User) => {
    if (!tokenStore.get()) return;
    localStorage.setItem(USER_KEY, JSON.stringify(next));
    setUser(next);
  }, []);

  const value = useMemo(
    () => ({ user, isMember: user !== null, signIn, signOut, updateUser }),
    [user, signIn, signOut, updateUser],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const state = useContext(AuthContext);
  if (!state) throw new Error('useAuth outside AuthProvider');
  return state;
}

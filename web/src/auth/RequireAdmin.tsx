import { ReactNode } from 'react';
import { RequireAuth } from './RequireAuth';
import { useAuth } from './AuthContext';
import { TopBar } from '../components/TopBar';

/** Admin screens: a visitor signs in first; a member without the role sees a message (the API answers 403 anyway). */
export function RequireAdmin({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  return (
    <RequireAuth>
      {user?.role === 'ADMIN' ? (
        children
      ) : (
        <>
          <TopBar title="Administrare" backTo="/" />
          <p className="empty-state">Această pagină este doar pentru administratori.</p>
        </>
      )}
    </RequireAuth>
  );
}

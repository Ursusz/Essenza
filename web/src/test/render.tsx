import { render } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AppRoutes } from '../App';
import { AuthProvider } from '../auth/AuthContext';
import { tokenStore } from '../api/tokenStore';

/** Renders the whole app at a path, as a visitor or as a signed-in member. */
export function renderApp(path: string, { member = false, role = 'MEMBER' } = {}) {
  if (member) {
    localStorage.setItem(
      'essenza.user',
      JSON.stringify({ id: 1, email: 'ioana@example.com', displayName: 'Ioana', role, xpTotal: 0 }),
    );
    tokenStore.set('test-token');
  }
  return render(
    <AuthProvider>
      <MemoryRouter initialEntries={[path]}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>,
  );
}

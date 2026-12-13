import { describe, expect, it } from 'vitest';
import { fireEvent, screen } from '@testing-library/react';
import { mockApi, perfumeSummary } from '../test/mockApi';
import { renderApp } from '../test/render';

const user = { id: 3, email: 'ioana@example.com', displayName: 'Ioana', role: 'MEMBER', xpTotal: 0 };

describe('S01 and member-only screens', () => {
  it('sends a visitor to login and back to the screen they asked for', async () => {
    const { calls } = mockApi({
      'POST /auth/login': { body: { token: 'jwt-123', user } },
      'GET /wardrobe': { body: [{ perfume: perfumeSummary(1, 'Aventus'), status: 'OWNED', addedAt: '2026-12-01T10:00:00Z' }] },
    });

    renderApp('/wardrobe');

    expect(await screen.findByText('Continuă ca vizitator')).toBeTruthy();
    fireEvent.change(screen.getByPlaceholderText('Email'), { target: { value: 'ioana@example.com' } });
    fireEvent.change(screen.getByPlaceholderText('Parolă'), { target: { value: 'secret-password' } });
    fireEvent.click(screen.getAllByRole('button', { name: 'Autentificare' }).at(-1)!);

    expect(await screen.findByText('Garderoba mea')).toBeTruthy();
    expect(await screen.findByText('Aventus')).toBeTruthy();
    expect(localStorage.getItem('essenza.token')).toBe('jwt-123');
    const wardrobeCall = calls.find((c) => c.path === '/wardrobe');
    expect(new Headers(wardrobeCall?.init?.headers).get('Authorization')).toBe('Bearer jwt-123');
  });

  it('shows a clear message for wrong credentials', async () => {
    mockApi({ 'POST /auth/login': { status: 401, body: { code: 'BAD_CREDENTIALS', detail: 'x' } } });

    renderApp('/login');
    fireEvent.change(screen.getByPlaceholderText('Email'), { target: { value: 'a@b.ro' } });
    fireEvent.change(screen.getByPlaceholderText('Parolă'), { target: { value: 'wrong-password' } });
    fireEvent.click(screen.getAllByRole('button', { name: 'Autentificare' }).at(-1)!);

    expect(await screen.findByText('E-mailul sau parola nu sunt corecte.')).toBeTruthy();
    expect(localStorage.getItem('essenza.token')).toBeNull();
  });

  it('checks the password length before registering', async () => {
    const { calls } = mockApi({});

    renderApp('/login');
    fireEvent.click(screen.getByRole('tab', { name: 'Înregistrare' }));
    fireEvent.change(screen.getByPlaceholderText('Nume afișat'), { target: { value: 'Ioana' } });
    fireEvent.change(screen.getByPlaceholderText('Email'), { target: { value: 'a@b.ro' } });
    fireEvent.change(screen.getByPlaceholderText('Parolă'), { target: { value: 'short' } });
    fireEvent.click(screen.getByRole('button', { name: 'Creează contul' }));

    expect(await screen.findByText('Parola trebuie să aibă cel puțin 8 caractere.')).toBeTruthy();
    expect(calls).toHaveLength(0);
  });

  it('never redirects outside the app after login', async () => {
    mockApi({ 'POST /auth/login': { body: { token: 'jwt', user } } });

    renderApp('/login?next=//evil.example.com');
    fireEvent.change(screen.getByPlaceholderText('Email'), { target: { value: 'a@b.ro' } });
    fireEvent.change(screen.getByPlaceholderText('Parolă'), { target: { value: 'secret-password' } });
    fireEvent.click(screen.getAllByRole('button', { name: 'Autentificare' }).at(-1)!);

    expect(await screen.findByText('Scanează parfumul')).toBeTruthy();
  });
});

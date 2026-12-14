import { describe, expect, it } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { mockApi } from '../test/mockApi';
import { renderApp } from '../test/render';
import { RewardExtras } from '../components/RewardNotice';

const option = (code: string, name: string, minLevel: number, unlocked: boolean) => ({ code, name, minLevel, unlocked });

const avatars = {
  level: 2,
  current: null,
  avatars: [
    option('LAVENDER', 'Lavandă', 1, true),
    option('ROSE', 'Trandafir', 2, true),
    option('BLOSSOM', 'Floare de cireș', 3, false),
  ],
};

describe('Avatars unlocked by level', () => {
  it('locks the avatars above the level and saves an unlocked one', async () => {
    const { calls } = mockApi({
      'GET /me/avatars': { body: avatars },
      'PUT /me/avatar': {
        body: { id: 1, email: 'ioana@example.com', displayName: 'Ioana', role: 'MEMBER', xpTotal: 125, avatar: 'ROSE' },
      },
    });

    renderApp('/profile/avatar', { member: true });

    expect(await screen.findByText('Nivel 2 · următorul avatar la nivelul 3')).toBeTruthy();
    expect(screen.getByRole('button', { name: /Inițiale/ }).getAttribute('aria-pressed')).toBe('true');
    expect((screen.getByRole('button', { name: /Floare de cireș/ }) as HTMLButtonElement).disabled).toBe(true);
    expect(screen.getByText('🔒 Nivel 3')).toBeTruthy();

    fireEvent.click(screen.getByRole('button', { name: /Trandafir/ }));

    expect(await screen.findByText('Avatarul a fost salvat.')).toBeTruthy();
    const put = calls.find((c) => c.method === 'PUT');
    expect(JSON.parse(String(put?.init?.body))).toEqual({ code: 'ROSE' });
    expect(screen.getByRole('button', { name: /Trandafir/ }).getAttribute('aria-pressed')).toBe('true');
    expect(JSON.parse(localStorage.getItem('essenza.user')!).avatar).toBe('ROSE');
  });

  it('shows the API message when the avatar is still locked', async () => {
    mockApi({
      'GET /me/avatars': { body: { ...avatars, avatars: [option('ROSE', 'Trandafir', 2, true)] } },
      'PUT /me/avatar': {
        status: 403,
        body: { code: 'AVATAR_LOCKED', detail: 'Avatarul „Trandafir” se deblochează la nivelul 2.' },
      },
    });

    renderApp('/profile/avatar', { member: true });
    fireEvent.click(await screen.findByRole('button', { name: /Trandafir/ }));

    expect((await screen.findByRole('alert')).textContent).toBe('Avatarul „Trandafir” se deblochează la nivelul 2.');
  });

  it('links the profile avatar to the picker', async () => {
    mockApi({
      'GET /me/profile': {
        body: {
          user: { id: 1, email: 'ioana@example.com', displayName: 'Ioana', role: 'MEMBER', xpTotal: 125, avatar: 'ROSE' },
          level: 2,
          levelXp: 100,
          nextLevelXp: 300,
          scansToNextLevel: 35,
          nextAvatar: 'Floare de cireș',
          stats: { reviews: 2, scansConfirmed: 4, wardrobe: 3, badges: 0 },
          badges: [],
        },
      },
    });

    renderApp('/profile', { member: true });

    const link = await screen.findByRole('link', { name: 'Schimbă avatarul' });
    expect(link.getAttribute('href')).toBe('/profile/avatar');
    expect(await screen.findByText('🌹')).toBeTruthy();
  });

  it('announces the avatars a level-up unlocked and the scans the next level needs', () => {
    const progress = { level: 2, xp: 5, levelXp: 5, nextLevelXp: 25, scansToNextLevel: 4, nextAvatar: 'Floare de cireș' };
    render(
      <MemoryRouter>
        <RewardExtras rewards={{ xpAwarded: 5, level: 2, unlockedAvatars: ['Trandafir'], progress }} />
      </MemoryRouter>,
    );

    expect(screen.getByRole('status').textContent).toContain('Nivel nou (2)! Avatar deblocat: Trandafir');
    expect(screen.getByRole('link', { name: 'Alege avatarul' }).getAttribute('href')).toBe('/profile/avatar');
    expect(screen.getByText('5 / 25 XP')).toBeTruthy();
    expect(
      screen.getByText('Mai ai nevoie de 4 scanări (20 XP) pentru nivelul 3 și avatarul Floare de cireș'),
    ).toBeTruthy();
  });

  it('shows the progress after a scan that only earned XP', () => {
    const progress = { level: 3, xp: 45, levelXp: 25, nextLevelXp: 50, scansToNextLevel: 1, nextAvatar: 'Cafea' };
    render(
      <MemoryRouter>
        <RewardExtras rewards={{ xpAwarded: 5, level: 3, progress }} />
      </MemoryRouter>,
    );

    expect(screen.queryByRole('status')).toBeNull();
    expect(screen.getByText('Mai ai nevoie de o scanare (5 XP) pentru nivelul 4 și avatarul Cafea')).toBeTruthy();
  });
});

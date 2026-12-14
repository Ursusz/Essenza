import { describe, expect, it } from 'vitest';
import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { mockApi, perfumeSummary } from '../test/mockApi';
import { renderApp } from '../test/render';
import { formatWhen } from '../lib/format';

const notification = (id: number, title: string, link: string | null, read = false) => ({
  id,
  type: 'PERFUME_REQUEST_APPROVED',
  title,
  body: `Corpul notificării ${id}`,
  link,
  createdAt: '2026-12-14T10:00:00Z',
  read,
});

describe('notifications', () => {
  it('shows the unread count on the bell, the Profile tab and the tab title', async () => {
    mockApi({ 'GET /notifications/unread-count': { body: { count: 12 } } });
    document.title = 'ESSENZA';

    renderApp('/', { member: true });

    const bell = await screen.findByRole('link', { name: 'Notificări, 12 necitite' });
    expect(bell.getAttribute('href')).toBe('/notifications');
    expect(within(bell).getByText('9+')).toBeTruthy();
    expect(screen.getByTitle('12 notificări necitite').textContent).toBe('9+');
    await waitFor(() => expect(document.title).toBe('(9+) ESSENZA'));
  });

  it('has no bell for visitors and asks nothing', async () => {
    const { calls } = mockApi({});

    renderApp('/');

    expect(await screen.findByText('Descoperă parfumul')).toBeTruthy();
    expect(screen.queryByRole('link', { name: /Notificări/ })).toBeNull();
    expect(calls.some((c) => c.path.startsWith('/notifications'))).toBe(false);
  });

  it('marks a notification as read and opens its link', async () => {
    const { calls } = mockApi({
      'GET /notifications/unread-count': [{ body: { count: 1 } }, { body: { count: 0 } }],
      'GET /notifications': { body: [notification(5, 'Cerere aprobată', '/perfumes/7'), notification(4, 'Veche', null, true)] },
      'POST /notifications/5/read': { status: 204 },
      'GET /perfumes/7': { body: { ...perfumeSummary(7, 'Aventus'), ratingCount: 0, notes: { top: [], middle: [], base: [] } } },
    });

    renderApp('/notifications', { member: true });

    fireEvent.click(await screen.findByRole('button', { name: /Necitită: Cerere aprobată/ }));

    await waitFor(() => expect(calls.some((c) => c.method === 'POST' && c.path === '/notifications/5/read')).toBe(true));
    await waitFor(() => expect(calls.some((c) => c.path === '/perfumes/7')).toBe(true));
  });

  it('marks all as read', async () => {
    const { calls } = mockApi({
      'GET /notifications': { body: [notification(5, 'Unu', null), notification(6, 'Doi', null)] },
      'POST /notifications/read-all': { status: 204 },
    });

    renderApp('/notifications', { member: true });
    fireEvent.click(await screen.findByRole('button', { name: 'Marchează toate ca citite' }));

    await waitFor(() => expect(screen.queryByRole('button', { name: 'Marchează toate ca citite' })).toBeNull());
    expect(calls.some((c) => c.method === 'POST' && c.path === '/notifications/read-all')).toBe(true);
    expect(screen.queryByText('Necitită:', { exact: false })).toBeNull();
  });

  it('explains the empty list', async () => {
    mockApi({ 'GET /notifications': { body: [] } });
    renderApp('/notifications', { member: true });
    expect(await screen.findByText(/Nu ai notificări/)).toBeTruthy();
  });

  it('sends the admin message to the members who reported', async () => {
    const review = { id: 5, perfumeId: 7, author: { id: 8, displayName: 'Mihai', level: 1, influencer: false }, rating: 1, longevity: 1, seasons: [], body: 'Spam', photoUrl: null, createdAt: '2026-12-01T10:00:00Z' };
    const { calls } = mockApi({
      'GET /admin/moderation/reports': {
        body: [{ targetType: 'REVIEW', targetId: 5, reports: 1, reasons: [], lastReportedAt: '2026-12-12T10:00:00Z', review, perfume: perfumeSummary(7, 'Aventus'), article: null, hidden: false }],
      },
      'POST /admin/moderation/REVIEW/5/dismiss': { status: 204 },
    });

    renderApp('/admin/moderation', { member: true, role: 'ADMIN' });
    fireEvent.change(await screen.findByRole('textbox', { name: 'Mesaj pentru cei care au raportat' }), {
      target: { value: ' Recenzia respectă regulile. ' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Păstrează' }));

    await screen.findByText('Raportările au fost închise. Cei care au raportat au primit răspunsul.');
    const call = calls.find((c) => c.path === '/admin/moderation/REVIEW/5/dismiss');
    expect(JSON.parse(String(call?.init?.body))).toEqual({ comment: 'Recenzia respectă regulile.' });
  });
});

describe('formatWhen', () => {
  const now = new Date('2026-12-14T12:00:00');
  it('words recent times', () => {
    expect(formatWhen('2026-12-14T11:59:40', now)).toBe('acum');
    expect(formatWhen('2026-12-14T11:55:00', now)).toBe('acum 5 min');
    expect(formatWhen('2026-12-14T09:00:00', now)).toBe('acum 3 h');
    expect(formatWhen('2026-12-13T08:00:00', now)).toBe('ieri');
  });
});

import { describe, expect, it } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mockApi, perfumeSummary } from '../test/mockApi';
import { renderApp } from '../test/render';

const user = { id: 1, email: 'ioana@example.com', displayName: 'Ioana', role: 'MEMBER', xpTotal: 125 };

const badge = (code: string, name: string, awardedAt: string | null) => ({
  code,
  name,
  description: `Descriere ${name}`,
  awardedAt,
});

const entry = (rank: number, userId: number, name: string, points: number, extra = {}) => ({
  rank,
  userId,
  displayName: name,
  level: 2,
  points,
  influencer: false,
  me: false,
  ...extra,
});

const articleCard = (id: number, title: string) => ({
  id,
  kind: 'SEASON_PICKS',
  season: 'WINTER',
  title,
  excerpt: 'Parfumuri calde pentru iarnă.',
  author: { id: 3, displayName: 'Andreea', influencer: true },
  perfumeCount: 3,
  createdAt: '2026-12-10T10:00:00Z',
});

describe('S11, S12, S17 gamification', () => {
  it('shows the level progress, statistics and badges', async () => {
    mockApi({
      'GET /me/profile': {
        body: {
          user,
          level: 2,
          levelXp: 100,
          nextLevelXp: 300,
          scansToNextLevel: 35,
          nextAvatar: 'Floare de cireș',
          stats: { reviews: 2, scansConfirmed: 4, wardrobe: 3, badges: 1 },
          badges: [badge('FIRST_SCAN', 'Prima scanare', '2026-12-12T10:00:00Z'), badge('EXPLORER', 'Explorer', null)],
        },
      },
    });

    renderApp('/profile', { member: true });

    expect(await screen.findByText('Nivel 2')).toBeTruthy();
    expect(screen.getByText('125 / 300 XP')).toBeTruthy();
    expect(
      screen.getByText('Mai ai nevoie de 35 de scanări (175 XP) pentru nivelul 3 și avatarul Floare de cireș'),
    ).toBeTruthy();
    expect(screen.getByText('Prima scanare')).toBeTruthy();
    expect(screen.getByText('Descriere Explorer')).toBeTruthy();
    expect(screen.getByRole('link', { name: 'Misiuni' }).getAttribute('href')).toBe('/quests');
  });

  it('switches the leaderboard period and shows my row outside the top', async () => {
    const { calls } = mockApi({
      'GET /leaderboard': ({ url }) => ({
        body:
          url.searchParams.get('period') === 'MONTH'
            ? { period: 'MONTH', entries: [entry(1, 5, 'Radu', 900, { influencer: true })], me: null }
            : {
                period: 'WEEK',
                entries: [entry(1, 2, 'Andreea', 120), entry(2, 3, 'Mihai', 80)],
                me: entry(57, 1, 'Ioana', 5, { me: true }),
              },
      }),
    });

    renderApp('/leaderboard', { member: true });

    expect(await screen.findByText('Andreea')).toBeTruthy();
    expect(screen.getByText('Ioana (tu)')).toBeTruthy();
    expect(screen.getByText('57')).toBeTruthy();

    fireEvent.click(screen.getByRole('tab', { name: 'Luna' }));
    expect(await screen.findByText('Radu')).toBeTruthy();
    expect(screen.getByText('Influencer')).toBeTruthy();
    expect(screen.getByText('Nu ai încă puncte în această perioadă.')).toBeTruthy();
    expect(calls.map((c) => c.path)).toContain('/leaderboard?period=MONTH');
  });

  it('lists the daily and weekly quests with their progress', async () => {
    mockApi({
      'GET /quests': {
        body: [
          { code: 'DAILY_SCAN_3', title: 'Scanează 3 parfumuri', period: 'DAILY', target: 3, progress: 1, rewardXp: 10, completedAt: null },
          { code: 'WEEKLY_PHOTO_REVIEW', title: 'Scrie o recenzie cu poză', period: 'WEEKLY', target: 1, progress: 1, rewardXp: 15, completedAt: '2026-12-12T10:00:00Z' },
        ],
      },
    });

    renderApp('/quests', { member: true });

    expect(await screen.findByText('Scanează 3 parfumuri')).toBeTruthy();
    expect(screen.getByText('1 / 3')).toBeTruthy();
    expect(screen.getByText('✓ Încheiată')).toBeTruthy();
    expect(screen.getByText('+15 XP')).toBeTruthy();
  });

  it('shows the new badge after confirming a scan', async () => {
    const scan = '11111111-2222-3333-4444-555555555555';
    mockApi({
      'GET /perfumes/2': { body: { ...perfumeSummary(2, 'Aventus'), releaseYear: null, description: null, ratingCount: 0, longevityAvg: null, seasonShare: {}, notes: { top: [], middle: [], base: [] } } },
      [`GET /scans/${scan}`]: { body: { scanId: scan, status: 'MATCHED', topScore: 0.9, qualityIssues: [], perfume: perfumeSummary(2, 'Aventus'), candidates: [] } },
      [`POST /scans/${scan}/confirm`]: {
        body: { scanId: scan, status: 'CONFIRMED', perfumeId: 2, xpAwarded: 15, level: 1, newBadges: ['Prima scanare'], completedQuests: ['Scanează 3 parfumuri'] },
      },
    });

    renderApp(`/perfumes/2?scan=${scan}`, { member: true });

    fireEvent.click(await screen.findByRole('button', { name: 'Da, este acesta' }));
    expect(await screen.findByText('✓ Scanare confirmată · +15 XP')).toBeTruthy();
    expect(screen.getByText('🏅 Insignă nouă: Prima scanare')).toBeTruthy();
    expect(screen.getByText('🎯 Misiune încheiată: Scanează 3 parfumuri')).toBeTruthy();
  });
});

describe('S14–S16 articles', () => {
  it('lists articles for everyone and filters them by season', async () => {
    const { calls } = mockApi({ 'GET /articles': { body: [articleCard(4, 'Iarna mea')] } });

    renderApp('/articles');

    expect(await screen.findByText('Iarna mea')).toBeTruthy();
    expect(screen.queryByText('+ Scrie articol')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Vară' }));
    await waitFor(() => expect(calls.map((c) => c.path)).toContain('/articles?season=SUMMER'));
  });

  it('lets an influencer publish season picks with 3 perfumes', async () => {
    const { calls } = mockApi({
      'GET /articles': { body: [] },
      'GET /perfumes': ({ url }) => {
        const q = url.searchParams.get('query') ?? '';
        return { body: [perfumeSummary(q.length * 10, `Parfum ${q}`)] };
      },
      'POST /articles': { status: 201, body: { ...articleCard(9, 'Iarna'), body: 'Text', perfumes: [], status: 'VISIBLE', updatedAt: '', mine: true } },
      'GET /articles/9': { body: { ...articleCard(9, 'Iarna'), body: 'Text', perfumes: [], status: 'VISIBLE', updatedAt: '', mine: true } },
    });

    renderApp('/articles', { member: true, role: 'INFLUENCER' });
    fireEvent.click(await screen.findByText('+ Scrie articol'));

    fireEvent.click(await screen.findByRole('button', { name: 'Iarnă' }));
    fireEvent.change(screen.getByRole('textbox', { name: 'Titlu' }), { target: { value: 'Iarna' } });
    fireEvent.change(screen.getByRole('textbox', { name: /Text/ }), { target: { value: 'Text' } });
    const publish = screen.getByRole('button', { name: 'Publică articolul' }) as HTMLButtonElement;
    for (const q of ['ab', 'abc', 'abcd']) {
      fireEvent.change(screen.getByRole('searchbox', { name: 'Caută un parfum de adăugat' }), { target: { value: q } });
      fireEvent.click(await screen.findByText(`Parfum ${q}`));
    }
    expect(publish.disabled).toBe(false);
    fireEvent.click(publish);

    expect(await screen.findByText('Articolul a fost publicat.')).toBeTruthy();
    const sent = JSON.parse(String(calls.find((c) => c.method === 'POST')?.init?.body));
    expect(sent).toEqual({ kind: 'SEASON_PICKS', season: 'WINTER', title: 'Iarna', body: 'Text', perfumeIds: [20, 30, 40] });
  });
});

describe('moderation', () => {
  const review = { id: 5, perfumeId: 7, author: { id: 8, displayName: 'Mihai', level: 1, influencer: false }, rating: 1, longevity: 1, seasons: [], body: 'Spam', photoUrl: null, createdAt: '2026-12-01T10:00:00Z' };

  it('lets a member report a review', async () => {
    const { calls } = mockApi({
      'GET /perfumes/7': { body: { ...perfumeSummary(7, 'Aventus'), ratingCount: 1 } },
      'GET /perfumes/7/reviews': { body: [review] },
      'POST /reviews/5/report': { status: 204 },
    });

    renderApp('/perfumes/7/reviews', { member: true });
    fireEvent.click(await screen.findByRole('button', { name: 'Raportează' }));
    fireEvent.change(screen.getByRole('textbox', { name: 'Motivul raportării' }), { target: { value: 'Reclamă' } });
    fireEvent.click(screen.getByRole('button', { name: 'Trimite' }));

    expect(await screen.findByText('Mulțumim! Primești o notificare când un administrator verifică raportarea.')).toBeTruthy();
    expect(JSON.parse(String(calls.find((c) => c.method === 'POST')?.init?.body))).toEqual({ reason: 'Reclamă' });
  });

  it('lets an admin hide a reported review', async () => {
    const { calls } = mockApi({
      'GET /admin/moderation/reports': {
        body: [{ targetType: 'REVIEW', targetId: 5, reports: 2, reasons: ['Reclamă'], lastReportedAt: '2026-12-12T10:00:00Z', review, perfume: perfumeSummary(7, 'Aventus'), article: null, hidden: false }],
      },
      'POST /admin/moderation/REVIEW/5/hide': { status: 204 },
    });

    renderApp('/admin/moderation', { member: true, role: 'ADMIN' });
    expect(await screen.findByText('2 raportări')).toBeTruthy();
    expect(screen.getByText('„Reclamă”')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Ascunde' }));

    expect(await screen.findByText('Conținutul a fost ascuns. Cei care au raportat au primit răspunsul.')).toBeTruthy();
    expect(calls.some((c) => c.method === 'POST' && c.path === '/admin/moderation/REVIEW/5/hide')).toBe(true);
  });
});

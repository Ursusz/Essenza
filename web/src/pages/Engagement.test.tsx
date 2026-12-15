import { describe, expect, it } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mockApi, perfumeSummary } from '../test/mockApi';
import { renderApp } from '../test/render';

const options = [perfumeSummary(1, 'Aventus'), perfumeSummary(2, 'Sauvage'), perfumeSummary(3, 'Libre'), perfumeSummary(4, 'Idôle')];
const guess = {
  day: '2026-12-15',
  number: 15,
  clues: { top: ['bergamot'], middle: ['lavender'], base: ['ambroxan'], releaseYear: 2015, concentration: 'EDT' },
  options,
  attempt: null,
  stats: { played: 3, wins: 2 },
};
const member = (id: number, name: string, following = false) => ({ id, displayName: name, avatar: null, level: 3, influencer: false, following });

describe('engagement', () => {
  it('plays the daily guess once and marks the answer', async () => {
    const { calls } = mockApi({
      'GET /guess': { body: guess },
      'POST /guess': {
        body: { correct: true, answer: options[1], rewards: { xpAwarded: 13, highlights: [], streak: 4 } },
      },
    });

    renderApp('/guess', { member: true });
    expect(await screen.findByText('bergamot')).toBeTruthy();
    fireEvent.click(screen.getByText('Sauvage'));

    expect(await screen.findByText(/Ai ghicit!/)).toBeTruthy();
    expect(screen.getByText('🔥 4 zile la rând')).toBeTruthy();
    expect(JSON.parse(String(calls.find((c) => c.method === 'POST')?.init?.body))).toEqual({ perfumeId: 2 });
    expect(screen.getByRole('button', { name: 'Trimite rezultatul' })).toBeTruthy();
  });

  it('shows the weekly hunt with the targets found', async () => {
    mockApi({
      'GET /hunt': {
        body: {
          weekStart: '2026-12-14',
          weekEnd: '2026-12-20',
          found: 1,
          targetXp: 15,
          completeXp: 50,
          targets: [
            { perfume: perfumeSummary(5, 'Bleu de Chanel'), found: true },
            { perfume: perfumeSummary(6, 'Good Girl'), found: false },
          ],
        },
      },
    });

    renderApp('/hunt', { member: true });
    expect(await screen.findByText('1/2')).toBeTruthy();
    expect(screen.getByText('Bleu de Chanel')).toBeTruthy();
    expect(screen.getByText('✓')).toBeTruthy();
  });

  it('shows the scent profile and opens an atlas family', async () => {
    mockApi({
      'GET /me/scent-profile': {
        body: { ready: true, basedOn: 3, families: [{ family: 'WOODY', label: 'Lemnoase', share: 0.6 }], topNotes: ['cedar'] },
      },
      'GET /me/atlas': {
        body: {
          discovered: 12,
          total: 1500,
          families: [{ family: 'WOODY', label: 'Lemnoase', discovered: 2, total: 90, notes: ['cedar', 'vetiver'] }],
        },
      },
    });

    renderApp('/profile/scent', { member: true });
    expect(await screen.findByText('60%')).toBeTruthy();
    expect(screen.getByText('cedar', { selector: 'strong' })).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: /Lemnoase/ }));
    expect(screen.getByText('vetiver')).toBeTruthy();
  });

  it('votes a review as helpful', async () => {
    const review = {
      id: 9,
      author: { id: 7, displayName: 'Mihai', level: 2, influencer: false },
      rating: 4,
      longevity: 4,
      seasons: [],
      body: 'Foarte bun.',
      photoUrl: null,
      createdAt: '2026-12-10T10:00:00Z',
      helpful: 2,
      votedByMe: false,
    };
    const { calls } = mockApi({
      'GET /perfumes/3': { body: { ...perfumeSummary(3, 'Libre'), ratingCount: 1 } },
      'GET /perfumes/3/reviews': { body: [review] },
      'POST /reviews/9/helpful': { body: { reviewId: 9, helpful: 3, voted: true } },
    });

    renderApp('/perfumes/3/reviews', { member: true });
    fireEvent.click(await screen.findByRole('button', { name: '👍 Utilă · 2' }));
    expect(await screen.findByRole('button', { name: '👍 Utilă · 3' })).toBeTruthy();
    expect(calls.some((c) => c.method === 'POST' && c.path === '/reviews/9/helpful')).toBe(true);
  });

  it('finds a member and follows them', async () => {
    const { calls } = mockApi({
      'GET /me/feed': { body: [] },
      'GET /users': { body: [member(8, 'Andreea')] },
      'POST /users/8/follow': { status: 204 },
    });

    renderApp('/friends', { member: true });
    expect(await screen.findByText(/Când urmărești pe cineva/)).toBeTruthy();
    fireEvent.click(screen.getByRole('tab', { name: 'Caută' }));
    fireEvent.change(screen.getByRole('searchbox', { name: 'Caută membri' }), { target: { value: 'And' } });
    fireEvent.click(await screen.findByRole('button', { name: 'Urmărește' }));

    await waitFor(() => expect(screen.getByRole('button', { name: 'Urmărit' })).toBeTruthy());
    expect(calls.some((c) => c.method === 'POST' && c.path === '/users/8/follow')).toBe(true);
  });
});

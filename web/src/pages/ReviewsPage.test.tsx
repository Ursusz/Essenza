import { describe, expect, it } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mockApi, perfumeDetail } from '../test/mockApi';
import { renderApp } from '../test/render';

// jsdom's Blob has no text().
const readBlob = (blob: Blob) =>
  new Promise<string>((resolve) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.readAsText(blob);
  });

const review = (id: number, name: string, influencer: boolean) => ({
  id,
  author: { id, displayName: name, level: 3, influencer },
  rating: 4,
  longevity: 4,
  seasons: ['AUTUMN', 'WINTER'],
  body: 'Lemnos și cald.',
  photoUrl: null,
  createdAt: '2026-12-01T10:00:00Z',
});

describe('S06 and S07 reviews', () => {
  it('shows influencer reviews first, with their label', async () => {
    mockApi({
      'GET /perfumes/7': { body: perfumeDetail(7, 'Aventus') },
      'GET /perfumes/7/reviews': { body: [review(1, 'Utilizator A', false), review(2, 'Andreea', true)] },
    });

    renderApp('/perfumes/7/reviews');

    const authors = await screen.findAllByText(/Utilizator A|Andreea/);
    expect(authors[0].textContent).toContain('Andreea');
    expect(authors[0].textContent).toContain('Influencer');
    expect(screen.getAllByText('Longevitate 6–8 h · Toamnă, Iarnă')).toHaveLength(2);
    expect(screen.getByText('Recenzii (128)')).toBeTruthy();
  });

  it('filters by season', async () => {
    const { calls } = mockApi({
      'GET /perfumes/7': { body: perfumeDetail(7, 'Aventus') },
      'GET /perfumes/7/reviews': { body: [] },
    });

    renderApp('/perfumes/7/reviews');
    fireEvent.click(await screen.findByRole('button', { name: 'Iarnă' }));

    await waitFor(() => expect(calls.some((c) => c.path === '/perfumes/7/reviews?season=WINTER')).toBe(true));
    expect(await screen.findByText('Nu există încă recenzii pentru iarnă.')).toBeTruthy();
  });

  it('publishes a review only once rating and longevity are chosen', async () => {
    const { calls } = mockApi({
      'GET /perfumes/7': { body: perfumeDetail(7, 'Aventus') },
      'POST /perfumes/7/reviews': { status: 201, body: { review: review(9, 'Ioana', false), xpAwarded: 25, level: 1, newBadges: [] } },
      'GET /perfumes/7/reviews': { body: [review(9, 'Ioana', false)] },
    });

    renderApp('/perfumes/7/reviews/new', { member: true });

    const publish = (await screen.findByRole('button', { name: 'Publică recenzia' })) as HTMLButtonElement;
    expect(publish.disabled).toBe(true);
    fireEvent.click(screen.getByRole('radio', { name: '4 stele' }));
    fireEvent.click(screen.getByRole('button', { name: '6–8 h' }));
    fireEvent.click(screen.getByRole('button', { name: 'Toamnă' }));
    fireEvent.change(screen.getByLabelText('Părerea ta'), { target: { value: 'x'.repeat(80) } });
    expect(screen.getByText('✓ bonus text')).toBeTruthy();
    expect(publish.disabled).toBe(false);

    fireEvent.click(publish);

    expect(await screen.findByText('Recenzia a fost publicată · +25 XP')).toBeTruthy();
    const post = calls.find((c) => c.method === 'POST');
    const sent = JSON.parse(await readBlob((post?.init?.body as FormData).get('review') as Blob));
    expect(sent).toEqual({ rating: 4, longevity: 4, seasons: ['AUTUMN'], body: 'x'.repeat(80) });
  });

  it('explains a second review of the same perfume', async () => {
    mockApi({
      'GET /perfumes/7': { body: perfumeDetail(7, 'Aventus') },
      'POST /perfumes/7/reviews': { status: 409, body: { code: 'REVIEW_EXISTS', detail: 'x' } },
    });

    renderApp('/perfumes/7/reviews/new', { member: true });
    fireEvent.click(await screen.findByRole('radio', { name: '5 stele' }));
    fireEvent.click(screen.getByRole('button', { name: '>8 h' }));
    fireEvent.click(screen.getByRole('button', { name: 'Publică recenzia' }));

    expect(await screen.findByText('Ai scris deja o recenzie pentru acest parfum.')).toBeTruthy();
  });
});

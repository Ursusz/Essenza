import { describe, expect, it } from 'vitest';
import { fireEvent, screen } from '@testing-library/react';
import { mockApi, perfumeDetail, perfumeSummary } from '../test/mockApi';
import { renderApp } from '../test/render';

const item = (id: number, name: string, status: string) => ({
  perfume: perfumeSummary(id, name),
  status,
  addedAt: '2026-12-01T10:00:00Z',
});

describe('S10 wardrobe', () => {
  it('splits the perfumes in tabs with counts and moves one between them', async () => {
    const { calls } = mockApi({
      'GET /wardrobe': { body: [item(1, 'Aventus', 'OWNED'), item(2, 'Sauvage', 'WISHLIST'), item(3, 'Bleu', 'OWNED')] },
      'PUT /wardrobe/1': { body: { item: item(1, 'Aventus', 'TESTED'), xpAwarded: 0 } },
    });

    renderApp('/wardrobe', { member: true });

    expect(await screen.findByText('Aventus')).toBeTruthy();
    expect(screen.getByRole('tab', { name: 'Deținute (2)' })).toBeTruthy();
    expect(screen.getByRole('tab', { name: 'Dorite (1)' })).toBeTruthy();
    expect(screen.queryByText('Sauvage')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Opțiuni pentru Aventus' }));
    fireEvent.click(screen.getByRole('menuitem', { name: 'Mută la Testate' }));

    expect(await screen.findByRole('tab', { name: 'Testate (1)' })).toBeTruthy();
    expect(screen.queryByText('Aventus')).toBeNull();
    const put = calls.find((c) => c.method === 'PUT');
    expect(JSON.parse(String(put?.init?.body))).toEqual({ status: 'TESTED' });
  });

  it('adds a perfume from its page and shows the XP', async () => {
    mockApi({
      'GET /perfumes/7': { body: perfumeDetail(7, 'Aventus') },
      'PUT /wardrobe/7': { body: { item: item(7, 'Aventus', 'WISHLIST'), xpAwarded: 5 } },
    });

    renderApp('/perfumes/7', { member: true });
    fireEvent.click(await screen.findByRole('button', { name: '+ Garderobă' }));
    fireEvent.click(screen.getByRole('menuitem', { name: 'Dorit' }));

    expect(await screen.findByText('+5 XP')).toBeTruthy();
    expect(screen.getByRole('button', { name: '✓ Dorite' })).toBeTruthy();
  });

  it('sends a visitor to login before adding', async () => {
    mockApi({ 'GET /perfumes/7': { body: perfumeDetail(7, 'Aventus') } });

    renderApp('/perfumes/7');
    fireEvent.click(await screen.findByRole('button', { name: '+ Garderobă' }));

    expect(await screen.findByText('Continuă ca vizitator')).toBeTruthy();
  });
});

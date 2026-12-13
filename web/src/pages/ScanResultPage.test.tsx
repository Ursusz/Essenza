import { describe, expect, it } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mockApi, perfumeDetail, perfumeSummary } from '../test/mockApi';
import { renderApp } from '../test/render';

const SCAN = 'a1b2c3d4-0000-4000-8000-000000000001';

const scan = (status: string, extra: object = {}) => ({
  body: { scanId: SCAN, status, topScore: 0.9, qualityIssues: [], perfume: null, candidates: [], ...extra },
});

describe('scan result screens', () => {
  it('shows the analysis state, then opens the perfume page on a sure match', async () => {
    mockApi({
      [`GET /scans/${SCAN}`]: [scan('PROCESSING'), scan('MATCHED', { perfume: perfumeSummary(7, 'Aventus') })],
      'GET /perfumes/7': { body: perfumeDetail(7, 'Aventus') },
    });

    renderApp(`/scan/${SCAN}`);

    expect(await screen.findByText('Se analizează poza…')).toBeTruthy();
    expect(await screen.findByText('Aventus', {}, { timeout: 2000 })).toBeTruthy();
    expect(await screen.findByText('Da, este acesta')).toBeTruthy();
    expect(screen.getByText('bergamotă, lămâie')).toBeTruthy();
  });

  it('lists the quality problems of a rejected photo (S04a)', async () => {
    mockApi({ [`GET /scans/${SCAN}`]: scan('REJECTED_QUALITY', { qualityIssues: ['BLURRY', 'TOO_DARK'] }) });

    renderApp(`/scan/${SCAN}`);

    expect(await screen.findByText('Poza nu este suficient de clară')).toBeTruthy();
    expect(screen.getByText('✗ Imagine neclară (blur)')).toBeTruthy();
    expect(screen.getByText('✗ Lumină insuficientă')).toBeTruthy();
    expect(screen.getByText('Fotografiază la lumină naturală')).toBeTruthy();
    expect(screen.getByText('Alege din galerie')).toBeTruthy();
  });

  it('confirms the scan with the chosen candidate (S04b)', async () => {
    const candidates = [
      { rank: 1, similarity: 0.78, perfume: perfumeSummary(1, 'Nume parfum A') },
      { rank: 2, similarity: 0.71, perfume: perfumeSummary(2, 'Nume parfum B') },
      { rank: 3, similarity: 0.64, perfume: perfumeSummary(3, 'Nume parfum C') },
    ];
    const { calls } = mockApi({
      [`GET /scans/${SCAN}`]: [scan('AMBIGUOUS', { candidates }), scan('CONFIRMED', { perfume: perfumeSummary(2, 'Nume parfum B') })],
      [`POST /scans/${SCAN}/confirm`]: { body: { scanId: SCAN, status: 'CONFIRMED', perfumeId: 2, xpAwarded: 5 } },
      'GET /perfumes/2': { body: perfumeDetail(2, 'Nume parfum B') },
    });

    renderApp(`/scan/${SCAN}`);

    expect(await screen.findByText('potrivire 78%')).toBeTruthy();
    expect(screen.getByText('potrivire 64%')).toBeTruthy();
    fireEvent.click(screen.getByText('Nume parfum B'));

    expect(await screen.findByText('✓ Scanare confirmată · +5 XP')).toBeTruthy();
    const confirm = calls.find((c) => c.path === `/scans/${SCAN}/confirm`);
    expect(JSON.parse(String(confirm?.init?.body))).toEqual({ perfumeId: 2 });
  });

  it('turns "Niciunul dintre aceștia" into the not recognised screen (S04c)', async () => {
    mockApi({
      [`GET /scans/${SCAN}`]: scan('AMBIGUOUS', { candidates: [{ rank: 1, similarity: 0.7, perfume: perfumeSummary(1, 'A') }] }),
      [`POST /scans/${SCAN}/reject`]: { body: { scanId: SCAN, status: 'NOT_FOUND' } },
    });

    renderApp(`/scan/${SCAN}`);
    fireEvent.click(await screen.findByText('Niciunul dintre aceștia'));

    expect(await screen.findByText('Nu am găsit parfumul în catalog')).toBeTruthy();
    expect(screen.getByText('Caută manual')).toBeTruthy();
  });

  it('offers a new photo when the analysis timed out', async () => {
    mockApi({ [`GET /scans/${SCAN}`]: scan('ERROR') });

    renderApp(`/scan/${SCAN}`);

    expect(await screen.findByText('Analiza pozei nu s-a încheiat. Încearcă din nou.')).toBeTruthy();
    await waitFor(() => expect(screen.getByText('Refă poza')).toBeTruthy());
  });
});

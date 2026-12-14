import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import { mockApi, perfumeDetail } from '../test/mockApi';
import { renderApp } from '../test/render';

const description = 'Cedar Malaki by Chopard is a fragrance for women and men.';

describe('S05 perfume page scores', () => {
  it('shows the Fragrantica rating until the first Essenza review', async () => {
    mockApi({
      'GET /perfumes/7': {
        body: {
          ...perfumeDetail(7, 'Cedar Malaki'),
          ratingScore: null,
          ratingCount: 0,
          catalogRating: 4.01,
          catalogVotes: 154,
          description,
        },
      },
    });

    renderApp('/perfumes/7');

    expect(await screen.findByText('Cedar Malaki')).toBeTruthy();
    expect(screen.getByText('4,0')).toBeTruthy();
    expect(screen.getByText('Scor Fragrantica · 154 de voturi')).toBeTruthy();
    expect(screen.getByText('Încă nicio recenzie în Essenza')).toBeTruthy();
    expect(screen.getByText(description)).toBeTruthy();
  });

  it('shows the community score once there are reviews, with the Fragrantica rating below', async () => {
    mockApi({
      'GET /perfumes/7': {
        body: { ...perfumeDetail(7, 'Cedar Malaki'), catalogRating: 3.87, catalogVotes: 1 },
      },
    });

    renderApp('/perfumes/7');

    expect(await screen.findByText('4,2')).toBeTruthy();
    expect(screen.getByText('128 de recenzii')).toBeTruthy();
    expect(screen.getByText('3,9 pe Fragrantica · 1 vot')).toBeTruthy();
  });
});

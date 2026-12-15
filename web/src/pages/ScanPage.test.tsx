import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mockApi } from '../test/mockApi';
import { renderApp } from '../test/render';

// jsdom has neither createImageBitmap nor a canvas, so the gallery photo is used as it is.
vi.mock('../lib/resizeImage', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../lib/resizeImage')>()),
  resizeFile: async (file: File) => file,
}));

const SCAN = 'a1b2c3d4-0000-4000-8000-000000000002';

const pickPhoto = () =>
  fireEvent.change(screen.getByTestId('gallery-input'), {
    target: { files: [new File(['jpeg'], 'sticla.jpg', { type: 'image/jpeg' })] },
  });

describe('scan screen (S03)', () => {
  beforeEach(() => {
    Object.assign(URL, { createObjectURL: vi.fn(() => 'blob:scan-photo'), revokeObjectURL: vi.fn() });
  });

  const draftRoutes = {
    'POST /scans': { status: 201, body: { scanId: SCAN, status: 'DRAFT' } },
    [`POST /scans/${SCAN}/submit`]: { status: 202, body: { scanId: SCAN, status: 'PROCESSING' } },
    [`DELETE /scans/${SCAN}`]: { status: 204 },
    [`GET /scans/${SCAN}`]: {
      body: { scanId: SCAN, status: 'PROCESSING', topScore: null, qualityIssues: [], perfume: null, candidates: [] },
    },
  };
  const posted = (calls: { method: string; path: string }[], path: string) =>
    calls.filter((c) => c.method === 'POST' && c.path === path);

  it('uploads the photo as a draft and starts the analysis only after "Trimite"', async () => {
    const { calls } = mockApi(draftRoutes);
    renderApp('/scan');

    pickPhoto();

    const photo = await screen.findByAltText('Poza făcută');
    expect(photo.getAttribute('src')).toBe('blob:scan-photo');
    expect(screen.getByText('Verifică poza înainte să o trimiți')).toBeTruthy();
    await waitFor(() => expect(posted(calls, '/scans')).toHaveLength(1));
    expect(posted(calls, `/scans/${SCAN}/submit`)).toHaveLength(0);

    fireEvent.click(screen.getByText('Trimite'));

    expect(await screen.findByText('Se analizează poza…')).toBeTruthy();
    expect(posted(calls, `/scans/${SCAN}/submit`)).toHaveLength(1);
    expect(posted(calls, '/scans')).toHaveLength(1);
    expect(calls.some((c) => c.method === 'DELETE')).toBe(false);
  });

  it('"Refă poza" deletes the draft without sending it', async () => {
    const { calls } = mockApi(draftRoutes);
    renderApp('/scan');

    pickPhoto();
    fireEvent.click(await screen.findByText('Refă poza'));

    await waitFor(() => expect(screen.queryByAltText('Poza făcută')).toBeNull());
    expect(screen.getByLabelText('Fă poza')).toBeTruthy();
    expect(screen.getByText('Galerie')).toBeTruthy();
    await waitFor(() => expect(calls.filter((c) => c.method === 'DELETE' && c.path === `/scans/${SCAN}`)).toHaveLength(1));
    expect(posted(calls, `/scans/${SCAN}/submit`)).toHaveLength(0);
  });

  it('shows a photo the server refuses and uploads it again on "Trimite"', async () => {
    let uploads = 0;
    const { calls } = mockApi({
      ...draftRoutes,
      'POST /scans': () =>
        ++uploads === 1
          ? { status: 503, body: { code: 'UPLOAD_FAILED', detail: 'Poza nu a putut fi salvată. Încearcă din nou.' } }
          : { status: 201, body: { scanId: SCAN, status: 'DRAFT' } },
    });
    renderApp('/scan');

    pickPhoto();

    expect(await screen.findByText('Poza nu a putut fi salvată. Încearcă din nou.')).toBeTruthy();
    fireEvent.click(screen.getByText('Trimite'));

    expect(await screen.findByText('Se analizează poza…')).toBeTruthy();
    expect(posted(calls, '/scans')).toHaveLength(2);
    expect(posted(calls, `/scans/${SCAN}/submit`)).toHaveLength(1);
  });
});

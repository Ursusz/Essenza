import { describe, expect, it } from 'vitest';
import { fireEvent, screen } from '@testing-library/react';
import { mockApi } from '../test/mockApi';
import { renderApp } from '../test/render';

const request = (id: number, overrides: Record<string, unknown> = {}) => ({
  id,
  scanId: 'scan-1',
  brand: 'Maison X',
  name: 'Rare Oud',
  concentration: 'EDP',
  note: 'cutie neagră',
  status: 'PENDING',
  adminComment: null,
  perfumeId: null,
  requester: 'Ioana',
  createdAt: '2026-12-13T10:00:00Z',
  reviewedAt: null,
  ...overrides,
});

describe('perfume not recognized -> request -> admin review', () => {
  it('offers the request from S04c, linked to the scan', async () => {
    mockApi({
      'GET /scans/scan-1': {
        body: { scanId: 'scan-1', status: 'NOT_FOUND', topScore: null, qualityIssues: [], perfume: null, candidates: [] },
      },
    });

    renderApp('/scan/scan-1', { member: true });
    fireEvent.click(await screen.findByRole('button', { name: 'Propune adăugarea parfumului' }));

    expect(await screen.findByText('Cererea este legată de scanarea ta.')).toBeTruthy();
  });

  it('sends the request and confirms it', async () => {
    const { calls } = mockApi({ 'POST /perfume-requests': { status: 201, body: request(5) } });

    renderApp('/perfume-requests/new?scanId=scan-1', { member: true });
    fireEvent.change(screen.getByLabelText('Brand'), { target: { value: ' Maison X ' } });
    fireEvent.change(screen.getByLabelText('Numele parfumului'), { target: { value: 'Rare Oud' } });
    fireEvent.change(screen.getByLabelText('Concentrație (opțional)'), { target: { value: 'EDP' } });
    fireEvent.click(screen.getByRole('button', { name: 'Trimite cererea' }));

    expect(await screen.findByText('Cererea a fost trimisă')).toBeTruthy();
    const post = calls.find((c) => c.method === 'POST');
    expect(JSON.parse(String(post?.init?.body))).toEqual({
      scanId: 'scan-1',
      brand: 'Maison X',
      name: 'Rare Oud',
      concentration: 'EDP',
    });
  });

  it('shows the field errors of the API', async () => {
    mockApi({
      'POST /perfume-requests': {
        status: 400,
        body: { code: 'VALIDATION_FAILED', detail: 'Cererea conține date invalide.', errors: { brand: 'Brandul este prea lung.' } },
      },
    });

    renderApp('/perfume-requests/new', { member: true });
    fireEvent.change(screen.getByLabelText('Brand'), { target: { value: 'B' } });
    fireEvent.change(screen.getByLabelText('Numele parfumului'), { target: { value: 'N' } });
    fireEvent.click(screen.getByRole('button', { name: 'Trimite cererea' }));

    expect(await screen.findByText('Brandul este prea lung.')).toBeTruthy();
  });

  it('sends a visitor to login first', async () => {
    renderApp('/perfume-requests/new?scanId=scan-1');

    expect(await screen.findByText('Continuă ca vizitator')).toBeTruthy();
  });

  it('lists the member requests with the admin answer', async () => {
    mockApi({
      'GET /perfume-requests/mine': {
        body: [
          request(1, { status: 'APPROVED', perfumeId: 77, adminComment: 'Adăugat' }),
          request(2, { name: 'Alt parfum', status: 'REJECTED', adminComment: 'Există deja' }),
        ],
      },
    });

    renderApp('/perfume-requests', { member: true });

    expect(await screen.findByText('Aprobată')).toBeTruthy();
    expect(screen.getByText('Respinsă')).toBeTruthy();
    expect(screen.getByText('Administrator: Există deja')).toBeTruthy();
    expect(screen.getByRole('link', { name: 'Vezi parfumul' }).getAttribute('href')).toBe('/perfumes/77');
  });

  it('lets an admin approve a request, with a corrected name', async () => {
    const { calls } = mockApi({
      'GET /admin/perfume-requests': { body: [request(5)] },
      'POST /admin/perfume-requests/5/approve': {
        body: request(5, { name: 'Rare Oud Intense', status: 'APPROVED', perfumeId: 90 }),
      },
    });

    renderApp('/admin/perfume-requests', { member: true, role: 'ADMIN' });
    fireEvent.change(await screen.findByLabelText('Nume'), { target: { value: 'Rare Oud Intense' } });
    fireEvent.click(screen.getByRole('button', { name: 'Aprobă' }));

    expect(await screen.findByText('„Maison X Rare Oud Intense” a fost adăugat în catalog.')).toBeTruthy();
    expect(screen.getByText('Nu există cereri în așteptare.')).toBeTruthy();
    const approve = calls.find((c) => c.path.endsWith('/approve'));
    expect(JSON.parse(String(approve?.init?.body))).toMatchObject({ name: 'Rare Oud Intense' });
  });

  it('asks the admin for a reason before rejecting', async () => {
    const { calls } = mockApi({
      'GET /admin/perfume-requests': { body: [request(5)] },
      'POST /admin/perfume-requests/5/reject': { body: request(5, { status: 'REJECTED' }) },
    });

    renderApp('/admin/perfume-requests', { member: true, role: 'ADMIN' });
    fireEvent.click(await screen.findByRole('button', { name: 'Respinge' }));
    expect(await screen.findByText('Scrie motivul respingerii; utilizatorul îl va vedea.')).toBeTruthy();
    expect(calls.some((c) => c.path.endsWith('/reject'))).toBe(false);

    fireEvent.change(screen.getByLabelText('Comentariu pentru utilizator'), { target: { value: 'Duplicat' } });
    fireEvent.click(screen.getByRole('button', { name: 'Respinge' }));

    expect(await screen.findByText('Cererea pentru „Maison X Rare Oud” a fost respinsă.')).toBeTruthy();
  });

  it('keeps members out of the admin screen', async () => {
    renderApp('/admin/perfume-requests', { member: true });

    expect(await screen.findByText('Această pagină este doar pentru administratori.')).toBeTruthy();
  });
});

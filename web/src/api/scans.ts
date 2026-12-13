import { api, json } from './client';
import type { Scan, ScanConfirmation, ScanCreated, ScanRejection } from './types';

export function createScan(photo: Blob): Promise<ScanCreated> {
  const form = new FormData();
  form.append('photo', photo, 'scan.jpg');
  return api<ScanCreated>('/scans', { method: 'POST', body: form });
}

export function getScan(scanId: string): Promise<Scan> {
  return api<Scan>(`/scans/${encodeURIComponent(scanId)}`);
}

/** "Da, este acesta" (MATCHED, no body) or the chosen candidate (AMBIGUOUS). */
export function confirmScan(scanId: string, perfumeId?: number): Promise<ScanConfirmation> {
  return api<ScanConfirmation>(
    `/scans/${encodeURIComponent(scanId)}/confirm`,
    json('POST', perfumeId === undefined ? undefined : { perfumeId }),
  );
}

/** "Nu este acesta" (MATCHED -> AMBIGUOUS) or "Niciunul dintre aceștia" (AMBIGUOUS -> NOT_FOUND). */
export function rejectScan(scanId: string): Promise<ScanRejection> {
  return api<ScanRejection>(`/scans/${encodeURIComponent(scanId)}/reject`, { method: 'POST' });
}

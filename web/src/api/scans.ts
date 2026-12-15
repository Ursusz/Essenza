import { api, json } from './client';
import type { Scan, ScanConfirmation, ScanCreated, ScanRejection } from './types';

/** Uploads the photo as a DRAFT (201): nothing is analysed until submitScan. */
export function createScan(photo: Blob): Promise<ScanCreated> {
  const form = new FormData();
  form.append('photo', photo, 'scan.jpg');
  return api<ScanCreated>('/scans', { method: 'POST', body: form });
}

/** The user confirmed the photo: the analysis starts (202, PROCESSING). Repeating it changes nothing. */
export function submitScan(scanId: string): Promise<ScanCreated> {
  return api<ScanCreated>(`/scans/${encodeURIComponent(scanId)}/submit`, { method: 'POST' });
}

/** "Refă poza": deletes a DRAFT and its photo. */
export function discardScan(scanId: string): Promise<void> {
  return api<void>(`/scans/${encodeURIComponent(scanId)}`, { method: 'DELETE' });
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

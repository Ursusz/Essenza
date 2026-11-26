import { api } from './client';
import type { Scan, ScanCreated } from './types';

export function createScan(photo: Blob): Promise<ScanCreated> {
  const form = new FormData();
  form.append('photo', photo, 'scan.jpg');
  return api<ScanCreated>('/scans', { method: 'POST', body: form });
}

export function getScan(scanId: string): Promise<Scan> {
  return api<Scan>(`/scans/${encodeURIComponent(scanId)}`);
}

import { api, json } from './client';
import type { ApprovePerfumeRequest, NewPerfumeRequest, PerfumeRequest, PerfumeRequestStatus } from './types';

export function submitPerfumeRequest(request: NewPerfumeRequest): Promise<PerfumeRequest> {
  return api<PerfumeRequest>('/perfume-requests', json('POST', request));
}

export function getMyPerfumeRequests(): Promise<PerfumeRequest[]> {
  return api<PerfumeRequest[]>('/perfume-requests/mine');
}

/** Admin only: the queue of requests, oldest first. */
export function getPerfumeRequests(status: PerfumeRequestStatus = 'PENDING'): Promise<PerfumeRequest[]> {
  return api<PerfumeRequest[]>(`/admin/perfume-requests?status=${status}`);
}

export function approvePerfumeRequest(id: number, decision: ApprovePerfumeRequest): Promise<PerfumeRequest> {
  return api<PerfumeRequest>(`/admin/perfume-requests/${id}/approve`, json('POST', decision));
}

export function rejectPerfumeRequest(id: number, comment: string): Promise<PerfumeRequest> {
  return api<PerfumeRequest>(`/admin/perfume-requests/${id}/reject`, json('POST', { comment }));
}

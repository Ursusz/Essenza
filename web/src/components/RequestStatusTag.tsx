import type { PerfumeRequestStatus } from '../api/types';

const LABELS: Record<PerfumeRequestStatus, string> = {
  PENDING: 'În așteptare',
  APPROVED: 'Aprobată',
  REJECTED: 'Respinsă',
};

export function RequestStatusTag({ status }: { status: PerfumeRequestStatus }) {
  return <span className={`tag status-${status.toLowerCase()}`}>{LABELS[status]}</span>;
}

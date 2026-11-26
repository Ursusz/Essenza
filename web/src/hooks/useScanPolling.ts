import { useEffect, useState } from 'react';
import { getScan } from '../api/scans';
import { ApiError } from '../api/client';
import type { Scan } from '../api/types';

export const POLL_INTERVAL_MS = 500;

/**
 * Polls GET /scans/{id} every 0.5 s while the scan is PROCESSING (design report, 8.1).
 * The API turns a scan stuck for more than 30 s into ERROR, so the loop always ends.
 */
export function useScanPolling(scanId: string | undefined, refresh = 0) {
  const [scan, setScan] = useState<Scan | null>(null);
  const [error, setError] = useState<ApiError | null>(null);

  useEffect(() => {
    if (!scanId) return;
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;
    setError(null);

    const poll = async () => {
      try {
        const current = await getScan(scanId);
        if (cancelled) return;
        setScan(current);
        if (current.status === 'PROCESSING') timer = setTimeout(poll, POLL_INTERVAL_MS);
      } catch (e) {
        if (cancelled) return;
        // A dropped request while polling is retried; anything else is shown.
        if (e instanceof ApiError && e.code === 'NETWORK') {
          timer = setTimeout(poll, POLL_INTERVAL_MS * 2);
        } else {
          setError(e instanceof ApiError ? e : new ApiError(0, 'UNKNOWN', 'A apărut o eroare.'));
        }
      }
    };
    poll();

    return () => {
      cancelled = true;
      if (timer) clearTimeout(timer);
    };
  }, [scanId, refresh]);

  return { scan, error, setScan };
}

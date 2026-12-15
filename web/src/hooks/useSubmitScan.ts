import { useCallback, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { createScan, submitScan } from '../api/scans';
import type { ScanCreated } from '../api/types';

export const errorMessage = (e: unknown) => (e instanceof Error ? e.message : 'Poza nu a putut fi trimisă.');

/**
 * Sends a draft to the analysis (POST /scans/{id}/submit, 202) and moves to the result screen, which polls
 * the scan. `send` waits for the draft's upload if it hasn't finished; `submit` uploads and sends at once.
 */
export function useSubmitScan() {
  const navigate = useNavigate();
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const send = useCallback(
    async (draft: Promise<ScanCreated>) => {
      setSending(true);
      setError(null);
      try {
        const sent = await submitScan((await draft).scanId);
        navigate(`/scan/${sent.scanId}`, { replace: true });
      } catch (e) {
        setError(errorMessage(e));
        setSending(false);
      }
    },
    [navigate],
  );

  const submit = useCallback((photo: Blob) => send(createScan(photo)), [send]);

  return { send, submit, sending, error, setError };
}

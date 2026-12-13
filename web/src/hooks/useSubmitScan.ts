import { useCallback, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { createScan } from '../api/scans';
import { ApiError } from '../api/client';

/** Sends the photo (POST /scans, 202) and moves to the result screen, which polls the scan. */
export function useSubmitScan() {
  const navigate = useNavigate();
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = useCallback(
    async (photo: Blob) => {
      setSending(true);
      setError(null);
      try {
        const created = await createScan(photo);
        navigate(`/scan/${created.scanId}`, { replace: true });
      } catch (e) {
        setError(e instanceof ApiError || e instanceof Error ? e.message : 'Poza nu a putut fi trimisă.');
        setSending(false);
      }
    },
    [navigate],
  );

  return { submit, sending, error, setError };
}

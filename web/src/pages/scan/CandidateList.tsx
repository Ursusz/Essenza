import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { confirmScan, rejectScan } from '../../api/scans';
import type { Scan } from '../../api/types';
import { ApiError } from '../../api/client';
import { PerfumeRow } from '../../components/PerfumeRow';
import { formatMatch } from '../../lib/format';

interface Props {
  scan: Scan;
  onChange: (scan: Scan) => void;
}

/** S04b Rezultat: mai mulți candidați. Choosing one confirms the scan (design report, 8.6). */
export function CandidateList({ scan, onChange }: Props) {
  const navigate = useNavigate();
  const [busy, setBusy] = useState<number | 'none' | null>(null);
  const [error, setError] = useState<string | null>(null);

  const choose = async (perfumeId: number) => {
    setBusy(perfumeId);
    setError(null);
    try {
      const confirmation = await confirmScan(scan.scanId, perfumeId);
      navigate(`/perfumes/${perfumeId}?scan=${scan.scanId}`, {
        replace: true,
        state: { xpAwarded: confirmation.xpAwarded },
      });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Alegerea nu a putut fi salvată.');
      setBusy(null);
    }
  };

  const noneOfThese = async () => {
    setBusy('none');
    setError(null);
    try {
      const rejected = await rejectScan(scan.scanId);
      onChange({ ...scan, status: rejected.status, candidates: [] });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'A apărut o eroare.');
      setBusy(null);
    }
  };

  return (
    <div className="result">
      <div className="result-head">
        <div className="photo-placeholder" aria-hidden="true" />
        <p>
          <strong>Am găsit mai multe potriviri.</strong> Alege-l pe cel corect.
        </p>
      </div>

      <div className="list">
        {scan.candidates.map((candidate) => (
          <PerfumeRow
            key={candidate.rank}
            perfume={candidate.perfume}
            onClick={() => choose(candidate.perfume.id)}
            disabled={busy !== null}
            selected={busy === candidate.perfume.id}
            detail={<small className="match">potrivire {formatMatch(candidate.similarity)}</small>}
            aside={<span className="chevron" aria-hidden="true">›</span>}
          />
        ))}
      </div>

      {error && (
        <p className="error-banner" role="alert">
          {error}
        </p>
      )}
      <button type="button" className="link-button" onClick={noneOfThese} disabled={busy !== null}>
        Niciunul dintre aceștia
      </button>
      <div className="actions">
        <button type="button" className="btn" onClick={() => navigate('/scan', { replace: true })}>
          Refă poza
        </button>
      </div>
    </div>
  );
}

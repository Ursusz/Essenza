import { useState } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { useScanPolling } from '../hooks/useScanPolling';
import { QualityRejected } from './scan/QualityRejected';
import { CandidateList } from './scan/CandidateList';
import { NotRecognized } from './scan/NotRecognized';

/** Shows the screen matching the scan state (design report, Table 8.1 and Figure 5.1). */
export default function ScanResultPage() {
  const { scanId } = useParams();
  const navigate = useNavigate();
  const [refresh, setRefresh] = useState(0);
  const { scan, error, setScan } = useScanPolling(scanId, refresh);

  // A sure match (or an already confirmed scan) goes straight to the perfume page (S05).
  if (scan && (scan.status === 'MATCHED' || scan.status === 'CONFIRMED') && scan.perfume) {
    return <Navigate to={`/perfumes/${scan.perfume.id}?scan=${scan.scanId}`} replace />;
  }

  let title = 'Scanare';
  let body;
  if (error) {
    body = (
      <ErrorState message={error.message} onRetry={() => setRefresh((n) => n + 1)} onRescan={() => navigate('/scan')} />
    );
  } else if (!scan || scan.status === 'PROCESSING') {
    body = <Spinner label="Se analizează poza…" />;
  } else if (scan.status === 'REJECTED_QUALITY') {
    body = <QualityRejected issues={scan.qualityIssues} />;
  } else if (scan.status === 'AMBIGUOUS') {
    title = 'Care este parfumul tău?';
    body = <CandidateList scan={scan} onChange={setScan} />;
  } else if (scan.status === 'NOT_FOUND') {
    body = <NotRecognized scanId={scan.scanId} />;
  } else {
    body = (
      <ErrorState
        message="Analiza pozei nu s-a încheiat. Încearcă din nou."
        onRescan={() => navigate('/scan', { replace: true })}
      />
    );
  }

  return (
    <>
      <TopBar title={title} backTo="/" />
      <div className="content">{body}</div>
    </>
  );
}

function ErrorState({ message, onRetry, onRescan }: { message: string; onRetry?: () => void; onRescan: () => void }) {
  return (
    <div className="result centered">
      <div className="circle-icon" aria-hidden="true">!</div>
      <p role="alert">{message}</p>
      <div className="actions">
        {onRetry && (
          <button type="button" className="btn primary" onClick={onRetry}>
            Reîncearcă
          </button>
        )}
        <button type="button" className={onRetry ? 'btn' : 'btn primary'} onClick={onRescan}>
          Refă poza
        </button>
      </div>
    </div>
  );
}

import { useNavigate } from 'react-router-dom';

/** S04c Rezultat: nerecunoscut: manual search, a new photo, or a request to add the perfume. */
export function NotRecognized({ scanId }: { scanId?: string }) {
  const navigate = useNavigate();
  const requestPath = scanId ? `/perfume-requests/new?scanId=${encodeURIComponent(scanId)}` : '/perfume-requests/new';
  return (
    <div className="result centered">
      <div className="circle-icon" aria-hidden="true">?</div>
      <h2>Nu am găsit parfumul în catalog</h2>
      <p className="muted">Poate sticla nu se vede bine în poză sau parfumul nu este încă în baza de date.</p>
      <div className="actions">
        <button type="button" className="btn primary" onClick={() => navigate('/search')}>
          Caută manual
        </button>
        <button type="button" className="btn" onClick={() => navigate('/scan', { replace: true })}>
          Refă poza
        </button>
      </div>
      <p className="muted small">Nu este în catalog?</p>
      <button type="button" className="link-button" onClick={() => navigate(requestPath)}>
        Propune adăugarea parfumului
      </button>
    </div>
  );
}

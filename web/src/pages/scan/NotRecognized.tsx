import { useNavigate } from 'react-router-dom';

/** S04c Rezultat: nerecunoscut: manual search or a new photo. */
export function NotRecognized() {
  const navigate = useNavigate();
  return (
    <div className="result centered">
      <div className="circle-icon" aria-hidden="true">?</div>
      <h2>Nu am găsit parfumul în catalog</h2>
      <p className="muted">Poate eticheta nu este vizibilă sau parfumul nu este încă în baza de date.</p>
      <div className="actions">
        <button type="button" className="btn primary" onClick={() => navigate('/search')}>
          Caută manual
        </button>
        <button type="button" className="btn" onClick={() => navigate('/scan', { replace: true })}>
          Refă poza
        </button>
      </div>
    </div>
  );
}

import { useNavigate } from 'react-router-dom';
import type { QualityIssue } from '../../api/types';
import { GalleryButton } from '../../components/GalleryButton';
import { useSubmitScan } from '../../hooks/useSubmitScan';

const ISSUE_LABELS: Record<QualityIssue, string> = {
  LOW_RESOLUTION: 'Rezoluție prea mică',
  BLURRY: 'Imagine neclară (blur)',
  TOO_DARK: 'Lumină insuficientă',
  TOO_BRIGHT: 'Imagine supraexpusă',
};

const ISSUE_TIPS: Record<QualityIssue, string> = {
  LOW_RESOLUTION: 'Apropie-te de sticlă, astfel încât să umple chenarul',
  BLURRY: 'Ține telefonul nemișcat 1–2 secunde',
  TOO_DARK: 'Fotografiază la lumină naturală',
  TOO_BRIGHT: 'Evită lumina directă și reflexiile de pe sticlă',
};

const GENERAL_TIPS = ['Cuprinde eticheta în întregime', 'Evită reflexiile de pe sticlă'];

export function tipsFor(issues: QualityIssue[]): string[] {
  return [...new Set([...issues.map((i) => ISSUE_TIPS[i]), ...GENERAL_TIPS])];
}

/** S04a Rezultat: calitate slabă (NF-Q01): the reasons, tips and two ways to try again. */
export function QualityRejected({ issues }: { issues: QualityIssue[] }) {
  const navigate = useNavigate();
  const { submit, sending, error, setError } = useSubmitScan();

  return (
    <div className="result">
      <div className="result-head">
        <div className="photo-placeholder warn" aria-hidden="true">
          <span className="badge-warn">!</span>
        </div>
        <div>
          <h2>Poza nu este suficient de clară</h2>
          <small className="muted">Verdict în sub 2 s</small>
        </div>
      </div>

      <h3 className="section-title">Probleme detectate</h3>
      <ul className="issues">
        {issues.map((issue) => (
          <li key={issue}>✗ {ISSUE_LABELS[issue] ?? issue}</li>
        ))}
      </ul>

      <h3 className="section-title">Sfaturi</h3>
      <ul className="tips">
        {tipsFor(issues).map((tip) => (
          <li key={tip}>{tip}</li>
        ))}
      </ul>

      {error && (
        <p className="error-banner" role="alert">
          {error}
        </p>
      )}
      <div className="actions">
        <button type="button" className="btn primary" onClick={() => navigate('/scan', { replace: true })}>
          Refă poza
        </button>
        <GalleryButton className="btn" onPhoto={submit} onError={setError} disabled={sending}>
          {sending ? 'Se trimite…' : 'Alege din galerie'}
        </GalleryButton>
      </div>
    </div>
  );
}

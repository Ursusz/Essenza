import { FormEvent, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { submitPerfumeRequest } from '../api/perfumeRequests';
import type { PerfumeRequest } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';

/**
 * Asks to add a perfume that was not recognized or found; an admin reviews the request.
 * Opened from S04c (with ?scanId=) or from an empty search (with ?name=).
 */
export default function PerfumeRequestPage() {
  const [params] = useSearchParams();
  const scanId = params.get('scanId') ?? undefined;
  const [brand, setBrand] = useState('');
  const [name, setName] = useState(params.get('name') ?? '');
  const [concentration, setConcentration] = useState('');
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [sent, setSent] = useState<PerfumeRequest | null>(null);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      setSent(
        await submitPerfumeRequest({
          scanId,
          brand: brand.trim(),
          name: name.trim(),
          concentration: concentration.trim() || undefined,
          note: note.trim() || undefined,
        }),
      );
    } catch (e) {
      if (e instanceof ApiError) {
        setError(e.message);
        setFieldErrors(e.errors);
      } else {
        setError('Cererea nu a putut fi trimisă.');
      }
    } finally {
      setBusy(false);
    }
  };

  if (sent) {
    return (
      <>
        <TopBar title="Propune un parfum" backTo="/" />
        <div className="content">
          <div className="result centered">
            <div className="circle-icon" aria-hidden="true">✓</div>
            <h2>Cererea a fost trimisă</h2>
            <p className="muted">
              Un administrator va verifica „{sent.brand} {sent.name}”. După aprobare, parfumul apare în catalog și îl
              poți găsi prin căutare.
            </p>
            <div className="actions">
              <Link className="btn primary" to="/perfume-requests">
                Vezi cererile mele
              </Link>
              <Link className="btn" to="/">
                Acasă
              </Link>
            </div>
          </div>
        </div>
      </>
    );
  }

  return (
    <>
      <TopBar title="Propune un parfum" />
      <div className="content">
        <p className="notice">
          Nu am găsit parfumul în catalog. Spune-ne ce parfum este, iar un administrator îl va adăuga după verificare.
        </p>
        <form className="form" onSubmit={submit} noValidate>
          <label>
            Brand
            <input className="input" value={brand} onChange={(e) => setBrand(e.target.value)} maxLength={100} required />
            {fieldErrors.brand && <small className="field-error">{fieldErrors.brand}</small>}
          </label>
          <label>
            Numele parfumului
            <input className="input" value={name} onChange={(e) => setName(e.target.value)} maxLength={200} required />
            {fieldErrors.name && <small className="field-error">{fieldErrors.name}</small>}
          </label>
          <label>
            Concentrație (opțional)
            <input
              className="input"
              value={concentration}
              onChange={(e) => setConcentration(e.target.value)}
              placeholder="de exemplu EDT, EDP, Parfum"
              maxLength={30}
            />
          </label>
          <label>
            Detalii (opțional)
            <textarea
              className="input"
              rows={3}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder="ediție, an, de unde l-ai cumpărat…"
              maxLength={1000}
            />
            {fieldErrors.note && <small className="field-error">{fieldErrors.note}</small>}
          </label>
          {scanId && <small className="muted">Cererea este legată de scanarea ta.</small>}
          {error && (
            <p className="error-banner" role="alert">
              {error}
            </p>
          )}
          <button type="submit" className="btn primary" disabled={busy || !brand.trim() || !name.trim()}>
            {busy ? 'Se trimite…' : 'Trimite cererea'}
          </button>
        </form>
      </div>
    </>
  );
}

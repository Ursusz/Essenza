import { useEffect, useState } from 'react';
import { approvePerfumeRequest, getPerfumeRequests, rejectPerfumeRequest } from '../api/perfumeRequests';
import type { PerfumeRequest } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';

/** Admin queue of perfume requests: approve (the perfume enters the catalog) or reject with a reason. */
export default function AdminPerfumeRequestsPage() {
  const [requests, setRequests] = useState<PerfumeRequest[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    getPerfumeRequests('PENDING')
      .then(setRequests)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Cererile nu au putut fi încărcate.'));
  }, []);

  const done = (reviewed: PerfumeRequest, message: string) => {
    setRequests((current) => current?.filter((r) => r.id !== reviewed.id) ?? null);
    setNotice(message);
  };

  return (
    <>
      <TopBar title="Cereri de parfumuri" backTo="/admin" />
      <div className="content">
        {notice && (
          <p className="notice" role="status">
            {notice}
          </p>
        )}
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!requests && !error && <Spinner />}
        {requests?.length === 0 && <p className="empty-state">Nu există cereri în așteptare.</p>}
        <div className="list">
          {requests?.map((r) => (
            <RequestReview key={r.id} request={r} onDone={done} />
          ))}
        </div>
      </div>
    </>
  );
}

function RequestReview({
  request,
  onDone,
}: {
  request: PerfumeRequest;
  onDone: (reviewed: PerfumeRequest, message: string) => void;
}) {
  const [brand, setBrand] = useState(request.brand);
  const [name, setName] = useState(request.name);
  const [concentration, setConcentration] = useState(request.concentration ?? '');
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const label = `${request.brand} ${request.name}`;

  const run = async (action: () => Promise<PerfumeRequest>, message: (r: PerfumeRequest) => string) => {
    setBusy(true);
    setError(null);
    try {
      const reviewed = await action();
      onDone(reviewed, message(reviewed));
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Operația a eșuat.');
      setBusy(false);
    }
  };

  const approve = () =>
    run(
      () =>
        approvePerfumeRequest(request.id, {
          brand: brand.trim(),
          name: name.trim(),
          concentration: concentration.trim(),
          comment: comment.trim() || undefined,
        }),
      (r) => `„${r.brand} ${r.name}” a fost adăugat în catalog.`,
    );

  const reject = () => {
    if (!comment.trim()) {
      setError('Scrie motivul respingerii; utilizatorul îl va vedea.');
      return;
    }
    run(() => rejectPerfumeRequest(request.id, comment.trim()), () => `Cererea pentru „${label}” a fost respinsă.`);
  };

  return (
    <article className="request-card" aria-label={`Cerere: ${label}`}>
      <small className="muted">
        De la {request.requester ?? 'un membru'}, {new Date(request.createdAt).toLocaleDateString('ro-RO')}
        {request.scanId ? ' · din scanare' : ''}
      </small>
      {request.note && <p className="muted">„{request.note}”</p>}
      <div className="form">
        <label>
          Brand
          <input className="input" value={brand} onChange={(e) => setBrand(e.target.value)} />
        </label>
        <label>
          Nume
          <input className="input" value={name} onChange={(e) => setName(e.target.value)} />
        </label>
        <label>
          Concentrație
          <input className="input" value={concentration} onChange={(e) => setConcentration(e.target.value)} />
        </label>
        <label>
          Comentariu pentru utilizator
          <input
            className="input"
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            placeholder="obligatoriu la respingere"
          />
        </label>
      </div>
      {error && (
        <p className="error-banner" role="alert">
          {error}
        </p>
      )}
      <div className="actions">
        <button type="button" className="btn primary" onClick={approve} disabled={busy || !brand.trim() || !name.trim()}>
          Aprobă
        </button>
        <button type="button" className="btn" onClick={reject} disabled={busy}>
          Respinge
        </button>
      </div>
    </article>
  );
}

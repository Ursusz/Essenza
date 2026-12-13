import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getMyPerfumeRequests } from '../api/perfumeRequests';
import type { PerfumeRequest } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { RequestStatusTag } from '../components/RequestStatusTag';

/** The member's perfume requests and the admin's answers. */
export default function MyPerfumeRequestsPage() {
  const [requests, setRequests] = useState<PerfumeRequest[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getMyPerfumeRequests()
      .then(setRequests)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Cererile nu au putut fi încărcate.'));
  }, []);

  return (
    <>
      <TopBar title="Cererile mele" backTo="/profile" />
      <div className="content">
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!requests && !error && <Spinner />}
        {requests?.length === 0 && (
          <p className="empty-state">Nu ai trimis încă nicio cerere de adăugare a unui parfum.</p>
        )}
        <div className="list">
          {requests?.map((r) => (
            <article key={r.id} className="request-card">
              <div className="request-head">
                <strong>
                  {r.brand} {r.name}
                  {r.concentration ? ` ${r.concentration}` : ''}
                </strong>
                <RequestStatusTag status={r.status} />
              </div>
              {r.adminComment && <p className="muted">Administrator: {r.adminComment}</p>}
              {r.status === 'APPROVED' && r.perfumeId && <Link to={`/perfumes/${r.perfumeId}`}>Vezi parfumul</Link>}
            </article>
          ))}
        </div>
      </div>
    </>
  );
}

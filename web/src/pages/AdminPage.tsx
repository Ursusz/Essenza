import { useState } from 'react';
import { Link } from 'react-router-dom';
import { runInfluencerJob } from '../api/gamification';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';

/** Admin hub: perfume requests, moderation, and the influencer job on demand. */
export default function AdminPage() {
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const run = async () => {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      const result = await runInfluencerJob();
      setMessage(
        result.influencers.length
          ? `${result.influencers.length} influenceri aleși din clasamentul lunii ${result.month}.`
          : `Nimeni nu are puncte în luna ${result.month}.`,
      );
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Operația a eșuat.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <TopBar title="Administrare" backTo="/profile" />
      <div className="content">
        <nav className="admin-links">
          <Link to="/admin/perfume-requests" className="admin-link">
            <strong>Cereri de parfumuri</strong>
            <small className="muted">Parfumuri propuse de membri, de aprobat sau respins</small>
          </Link>
          <Link to="/admin/moderation" className="admin-link">
            <strong>Moderare</strong>
            <small className="muted">Recenzii și articole raportate sau ascunse</small>
          </Link>
        </nav>
        <section className="admin-job">
          <h2 className="section-title">Influencerii lunii</h2>
          <small className="muted">
            Jobul lunar rulează automat pe 1 ale lunii. Pentru demonstrație îl poți rula acum, pe clasamentul lunii
            curente: primii 10 devin influenceri.
          </small>
          {message && (
            <p className="notice" role="status">
              {message}
            </p>
          )}
          {error && (
            <p className="error-banner" role="alert">
              {error}
            </p>
          )}
          <button type="button" className="btn" onClick={run} disabled={busy}>
            {busy ? 'Se calculează…' : 'Alege influencerii acum'}
          </button>
        </section>
      </div>
    </>
  );
}

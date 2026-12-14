import { FormEvent, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { reportContent } from '../api/moderation';
import type { ReportTarget } from '../api/types';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { loginPath } from '../auth/RequireAuth';
import { useNotifications } from '../notifications/NotificationsContext';

/** "Raportează": a member flags a review or an article for the admins (F-A01, F-A02). */
export function ReportButton({ target, id }: { target: ReportTarget; id: number }) {
  const { isMember } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const { refresh } = useNotifications();
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState('');
  const [state, setState] = useState<'idle' | 'busy' | 'sent'>('idle');
  const [error, setError] = useState<string | null>(null);

  if (state === 'sent') {
    return <small className="muted">Mulțumim! Primești o notificare când un administrator verifică raportarea.</small>;
  }

  const start = () => {
    if (!isMember) navigate(loginPath(location.pathname + location.search));
    else setOpen((o) => !o);
  };

  const send = async (e: FormEvent) => {
    e.preventDefault();
    setState('busy');
    setError(null);
    try {
      await reportContent(target, id, reason.trim());
      setState('sent');
      refresh();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Raportarea a eșuat.');
      setState('idle');
    }
  };

  return (
    <div className="report">
      <button type="button" className="link-button small" onClick={start} aria-expanded={open}>
        Raportează
      </button>
      {open && (
        <form className="report-form" onSubmit={send}>
          <input
            className="input"
            maxLength={300}
            placeholder="Motivul (opțional)"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            aria-label="Motivul raportării"
          />
          <button type="submit" className="btn small" disabled={state === 'busy'}>
            Trimite
          </button>
        </form>
      )}
      {error && (
        <small className="field-error" role="alert">
          {error}
        </small>
      )}
    </div>
  );
}

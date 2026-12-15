import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { putWardrobeItem } from '../api/wardrobe';
import type { WardrobeStatus, WardrobeUpdate } from '../api/types';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { loginPath } from '../auth/RequireAuth';
import { WARDROBE_TABS } from '../lib/format';
import { RewardExtras } from './RewardNotice';

/** "+ Garderobă" on S05: a visitor goes to S01 first and comes back to the perfume page. */
export function AddToWardrobe({ perfumeId }: { perfumeId: number }) {
  const { isMember } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [open, setOpen] = useState(false);
  const [saved, setSaved] = useState<{ status: WardrobeStatus; xp: number; rewards: WardrobeUpdate } | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const start = () => {
    if (!isMember) {
      navigate(loginPath(location.pathname + location.search));
      return;
    }
    setOpen((o) => !o);
  };

  const add = async (status: WardrobeStatus) => {
    setBusy(true);
    setError(null);
    try {
      const update = await putWardrobeItem(perfumeId, status);
      setSaved({ status, xp: update.xpAwarded, rewards: update });
      setOpen(false);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Parfumul nu a putut fi adăugat.');
    } finally {
      setBusy(false);
    }
  };

  const savedLabel = saved && WARDROBE_TABS.find((t) => t.status === saved.status)?.label;
  return (
    <div className="add-wardrobe">
      <button type="button" className="btn" onClick={start} aria-expanded={open}>
        {saved ? `✓ ${savedLabel}` : '+ Garderobă'}
      </button>
      {open && (
        <div className="menu" role="menu">
          {WARDROBE_TABS.map((t) => (
            <button key={t.status} type="button" role="menuitem" disabled={busy} onClick={() => add(t.status)}>
              {t.single}
            </button>
          ))}
        </div>
      )}
      {saved && saved.xp > 0 && (
        <small className="xp" role="status">
          +{saved.xp} XP
        </small>
      )}
      {saved && <RewardExtras rewards={{ ...saved.rewards, progress: null }} />}
      {error && (
        <small className="field-error" role="alert">
          {error}
        </small>
      )}
    </div>
  );
}

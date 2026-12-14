import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { chooseAvatar, getAvatars } from '../api/gamification';
import type { AvatarOption, Avatars } from '../api/types';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { Avatar } from '../components/Avatar';
import { Spinner } from '../components/Spinner';
import { TopBar } from '../components/TopBar';

/** Alege avatarul: scans and reviews earn XP, and each level unlocks more avatars. */
export default function AvatarPage() {
  const { user, updateUser } = useAuth();
  const [data, setData] = useState<Avatars | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    let cancelled = false;
    getAvatars()
      .then((d) => !cancelled && setData(d))
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Avatarele nu au putut fi încărcate.'));
    return () => {
      cancelled = true;
    };
  }, []);

  const choose = async (code: string | null) => {
    if (!data || saving || code === data.current) return;
    setSaving(true);
    setSaved(false);
    setError(null);
    try {
      const next = await chooseAvatar(code);
      updateUser(next);
      setData({ ...data, current: next.avatar ?? null });
      setSaved(true);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Avatarul nu a putut fi salvat.');
    } finally {
      setSaving(false);
    }
  };

  const nextLocked = data?.avatars.find((a) => !a.unlocked);
  return (
    <>
      <TopBar title="Avatar" />
      <div className="content">
        <div className="avatar-preview">
          <Avatar name={user?.displayName} avatar={data ? data.current : user?.avatar} size="large" />
          {data && (
            <small className="muted">
              Nivel {data.level} ·{' '}
              {nextLocked ? `următorul avatar la nivelul ${nextLocked.minLevel}` : 'ai deblocat toate avatarele'}
            </small>
          )}
        </div>

        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {saved && (
          <p className="notice" role="status">
            Avatarul a fost salvat.
          </p>
        )}
        {!data && !error && <Spinner />}
        {data && (
          <ul className="avatar-grid">
            <li>
              <button
                type="button"
                className={data.current === null ? 'avatar-option glass chosen' : 'avatar-option glass'}
                aria-pressed={data.current === null}
                disabled={saving}
                onClick={() => choose(null)}
              >
                <Avatar name={user?.displayName} />
                <strong>Inițiale</strong>
              </button>
            </li>
            {data.avatars.map((option) => (
              <li key={option.code}>
                <AvatarTile option={option} chosen={data.current === option.code} disabled={saving} onChoose={choose} />
              </li>
            ))}
          </ul>
        )}

        <p className="muted center">
          Scanează parfumuri și scrie recenzii ca să câștigi XP și să crești în nivel.{' '}
          <Link to="/quests">Vezi misiunile</Link>
        </p>
      </div>
    </>
  );
}

function AvatarTile({
  option,
  chosen,
  disabled,
  onChoose,
}: {
  option: AvatarOption;
  chosen: boolean;
  disabled: boolean;
  onChoose: (code: string) => void;
}) {
  const classes = ['avatar-option', 'glass', chosen && 'chosen', !option.unlocked && 'locked'].filter(Boolean).join(' ');
  return (
    <button
      type="button"
      className={classes}
      aria-pressed={chosen}
      disabled={disabled || !option.unlocked}
      onClick={() => onChoose(option.code)}
    >
      <Avatar name={option.name} avatar={option.code} />
      <strong>{option.name}</strong>
      {!option.unlocked && <small className="muted">🔒 Nivel {option.minLevel}</small>}
    </button>
  );
}

import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getProfile } from '../api/gamification';
import type { Profile } from '../api/types';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { Spinner } from '../components/Spinner';
import { Avatar } from '../components/Avatar';
import { Icon } from '../components/Icon';
import { formatDate } from '../lib/format';
import { badgeText, useNotifications } from '../notifications/NotificationsContext';

/** S11 Profil (F-M01, F-M06, F-M08): level and XP progress, statistics, badges, quests and leaderboard. */
export default function ProfilePage() {
  const { user, signOut, updateUser } = useAuth();
  const { unread } = useNotifications();
  const [profile, setProfile] = useState<Profile | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    getProfile()
      .then((p) => {
        if (cancelled) return;
        setProfile(p);
        updateUser(p.user);
      })
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Profilul nu a putut fi încărcat.'));
    return () => {
      cancelled = true;
    };
  }, [updateUser]);

  const role = profile?.user.role ?? user?.role;
  return (
    <>
      <header className="page-header">
        <h1>Profil</h1>
      </header>
      <div className="content profile">
        <div className="profile-head">
          <Avatar name={profile?.user.displayName ?? user?.displayName} size="large" />
          <div className="profile-name">
            <h2>{profile?.user.displayName ?? user?.displayName}</h2>
            <small className="muted">{user?.email}</small>
            <div>
              {role === 'INFLUENCER' && <span className="tag">Influencer</span>}
              {role === 'ADMIN' && <span className="tag">Administrator</span>}
            </div>
          </div>
        </div>

        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!profile && !error && <Spinner />}
        {profile && (
          <>
            <LevelProgress profile={profile} />
            <dl className="stats">
              <div>
                <dt>Recenzii</dt>
                <dd>{profile.stats.reviews}</dd>
              </div>
              <div>
                <dt>Scanări</dt>
                <dd>{profile.stats.scansConfirmed}</dd>
              </div>
              <div>
                <dt>Garderobă</dt>
                <dd>{profile.stats.wardrobe}</dd>
              </div>
              <div>
                <dt>Insigne</dt>
                <dd>{profile.stats.badges}</dd>
              </div>
            </dl>
            <div className="actions row tight">
              <Link className="btn" to="/quests">
                <Icon name="target" size={20} />
                Misiuni
              </Link>
              <Link className="btn" to="/leaderboard">
                <Icon name="trophy" size={20} />
                Clasament
              </Link>
            </div>
            <h3 className="section-title">Insigne</h3>
            <ul className="badges">
              {profile.badges.map((badge) => (
                <li key={badge.code} className={badge.awardedAt ? 'badge earned' : 'badge'}>
                  <span className="badge-icon" aria-hidden="true">
                    {badge.awardedAt ? '🏅' : '🔒'}
                  </span>
                  <strong>{badge.name}</strong>
                  <small className="muted">
                    {badge.awardedAt ? `obținută ${formatDate(badge.awardedAt)}` : badge.description}
                  </small>
                </li>
              ))}
            </ul>
          </>
        )}

        <nav className="profile-links">
          <Link to="/notifications">
            <span>
              Notificări {unread > 0 && <span className="tag">{badgeText(unread)} noi</span>}
            </span>
          </Link>
          <Link to="/perfume-requests">Cererile mele de parfumuri</Link>
          {role === 'ADMIN' && <Link to="/admin">Administrare</Link>}
        </nav>
        <div className="actions">
          <button type="button" className="btn" onClick={signOut}>
            Ieși din cont
          </button>
        </div>
      </div>
    </>
  );
}

function LevelProgress({ profile }: { profile: Profile }) {
  const xp = profile.user.xpTotal;
  const span = Math.max(1, profile.nextLevelXp - profile.levelXp);
  const share = Math.min(1, Math.max(0, (xp - profile.levelXp) / span));
  return (
    <section className="level" aria-label="Nivel">
      <div className="level-line">
        <strong>Nivel {profile.level}</strong>
        <small className="muted">
          {xp} / {profile.nextLevelXp} XP
        </small>
      </div>
      <span className="bar thick" aria-hidden="true">
        <span style={{ width: `${share * 100}%` }} />
      </span>
      <small className="muted">
        Încă {profile.nextLevelXp - xp} XP până la nivelul {profile.level + 1}
      </small>
    </section>
  );
}

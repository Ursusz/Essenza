import { FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { Avatar } from '../components/Avatar';
import { Icon, IconName } from '../components/Icon';
import { badgeText, useNotifications } from '../notifications/NotificationsContext';

const SHORTCUTS: { to: string; label: string; icon: IconName }[] = [
  { to: '/wardrobe', label: 'Garderoba mea', icon: 'wardrobe' },
  { to: '/leaderboard', label: 'Clasament', icon: 'trophy' },
  { to: '/quests', label: 'Misiuni', icon: 'target' },
  { to: '/search', label: 'Căutare manuală', icon: 'search' },
];

/** S02 Acasă: scanning is one tap away (NF-Q03). */
export default function HomePage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const { unread } = useNotifications();
  const [query, setQuery] = useState('');

  const search = (e: FormEvent) => {
    e.preventDefault();
    const q = query.trim();
    if (q) navigate(`/search?q=${encodeURIComponent(q)}`);
  };

  return (
    <div className="home">
      <header className="home-header">
        <div>
          <span className="logo">ESSENZA</span>
          <h1 className="home-greeting">{user ? `Bună, ${user.displayName.split(' ')[0]}` : 'Descoperă parfumul'}</h1>
        </div>
        <div className="home-actions">
          {user && (
            <Link
              to="/notifications"
              className="avatar-link bell-link"
              aria-label={unread ? `Notificări, ${unread} necitite` : 'Notificări'}
            >
              <Icon name="bell" size={24} />
              {unread > 0 && (
                <span className="count-badge" aria-hidden="true">
                  {badgeText(unread)}
                </span>
              )}
            </Link>
          )}
          <Link to={user ? '/profile' : '/login'} className="avatar-link" aria-label="Profil">
            {user ? <Avatar name={user.displayName} avatar={user.avatar} /> : <Icon name="person" size={22} />}
          </Link>
        </div>
      </header>

      <form onSubmit={search} role="search">
        <input
          className="input"
          type="search"
          placeholder="Caută parfum sau brand"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          aria-label="Caută parfum sau brand"
        />
      </form>

      <Link to="/scan" className="scan-card">
        <span className="liquid" aria-hidden="true">
          <span className="wave back" />
          <span className="wave front" />
        </span>
        <span className="scan-icon" aria-hidden="true">
          <Icon name="camera" size={30} />
        </span>
        <strong>Scanează parfumul</strong>
        <small>Fotografiază sticla sau cutia</small>
      </Link>

      <h2 className="section-title">Scurtături</h2>
      <div className="shortcuts">
        {SHORTCUTS.map((s) => (
          <Link key={s.to} to={s.to} className="shortcut">
            <span className="shortcut-icon">
              <Icon name={s.icon} size={22} />
            </span>
            {s.label}
          </Link>
        ))}
      </div>

      <h2 className="section-title">Cum funcționează</h2>
      <ol className="how-it-works">
        <li>Fă o poză sticlei sau cutiei.</li>
        <li>Vezi notele, scorul comunității și recenziile.</li>
        <li>Verifică autenticitatea înainte să cumperi.</li>
      </ol>
    </div>
  );
}

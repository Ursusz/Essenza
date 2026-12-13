import { FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';

/** S02 Acasă: scanning is one tap away (NF-Q03). */
export default function HomePage() {
  const navigate = useNavigate();
  const [query, setQuery] = useState('');

  const search = (e: FormEvent) => {
    e.preventDefault();
    const q = query.trim();
    if (q) navigate(`/search?q=${encodeURIComponent(q)}`);
  };

  return (
    <div className="home">
      <header className="home-header">
        <span className="logo">ESSENZA</span>
        <Link to="/profile" className="avatar" aria-label="Profil" />
      </header>

      <form onSubmit={search} role="search">
        <input
          className="input"
          type="search"
          placeholder="Caută parfum sau brand..."
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          aria-label="Caută parfum sau brand"
        />
      </form>

      <Link to="/scan" className="scan-card">
        <span className="scan-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="30" height="30">
            <rect x="3" y="6" width="18" height="14" rx="3" fill="none" stroke="currentColor" strokeWidth="2" />
            <circle cx="12" cy="13" r="3.5" fill="none" stroke="currentColor" strokeWidth="2" />
            <path d="M8 6l1.5-2h5L16 6" fill="none" stroke="currentColor" strokeWidth="2" />
          </svg>
        </span>
        <strong>Scanează parfumul</strong>
        <small>Fotografiază sticla sau cutia</small>
      </Link>

      <h2 className="section-title">Scurtături</h2>
      <div className="shortcuts">
        <Link to="/wardrobe" className="shortcut">Garderoba mea</Link>
        <Link to="/leaderboard" className="shortcut">Clasament</Link>
        <Link to="/quests" className="shortcut">Misiuni</Link>
        <Link to="/search" className="shortcut">Căutare manuală</Link>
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

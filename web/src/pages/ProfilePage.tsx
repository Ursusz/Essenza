import { useAuth } from '../auth/AuthContext';

/** S11 Profil; level, XP, badges and quests come with the gamification core (Sprint 4–5). */
export default function ProfilePage() {
  const { user, signOut } = useAuth();
  return (
    <>
      <header className="page-header">
        <h1>Profil</h1>
      </header>
      <div className="content profile">
        <div className="avatar large" aria-hidden="true" />
        <h2>{user?.displayName}</h2>
        <small className="muted">{user?.email}</small>
        {user?.role === 'INFLUENCER' && <span className="tag">Influencer</span>}
        <p className="muted center">Nivelul, punctele XP și insignele vor apărea aici în curând.</p>
        <div className="actions">
          <button type="button" className="btn" onClick={signOut}>
            Ieși din cont
          </button>
        </div>
      </div>
    </>
  );
}

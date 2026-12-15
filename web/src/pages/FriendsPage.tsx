import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getFeed, getFollowing, searchMembers } from '../api/engage';
import type { Activity, MemberCard } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { Avatar } from '../components/Avatar';
import { FollowButton } from '../components/FollowButton';
import { ActivityList } from '../components/ActivityList';

type Tab = 'feed' | 'following' | 'search';

/** Friends: what the people you follow scan and review, who you follow, and finding new people. */
export default function FriendsPage() {
  const [tab, setTab] = useState<Tab>('feed');
  return (
    <>
      <TopBar title="Prieteni" />
      <div className="content">
        <div className="chips segmented-full" role="tablist">
          {(
            [
              ['feed', 'Activitate'],
              ['following', 'Urmăriți'],
              ['search', 'Caută'],
            ] as [Tab, string][]
          ).map(([t, label]) => (
            <button key={t} type="button" role="tab" className="chip" aria-selected={tab === t} onClick={() => setTab(t)}>
              {label}
            </button>
          ))}
        </div>
        {tab === 'feed' && <Feed onFind={() => setTab('search')} />}
        {tab === 'following' && <Following onFind={() => setTab('search')} />}
        {tab === 'search' && <Search />}
        <Link className="btn" to="/leaderboard?scope=FRIENDS">
          Clasamentul prietenilor
        </Link>
      </div>
    </>
  );
}

function Feed({ onFind }: { onFind: () => void }) {
  const [items, setItems] = useState<Activity[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    getFeed()
      .then(setItems)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Activitatea nu a putut fi încărcată.'));
  }, []);
  if (error) return <p className="error-banner">{error}</p>;
  if (!items) return <Spinner />;
  if (!items.length) {
    return (
      <div className="empty-state">
        <p>Când urmărești pe cineva, îi vezi aici scanările și recenziile.</p>
        <button type="button" className="btn small primary" onClick={onFind}>
          Găsește prieteni
        </button>
      </div>
    );
  }
  return <ActivityList items={items} />;
}

function Following({ onFind }: { onFind: () => void }) {
  const [members, setMembers] = useState<MemberCard[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    getFollowing()
      .then(setMembers)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Lista nu a putut fi încărcată.'));
  }, []);
  if (error) return <p className="error-banner">{error}</p>;
  if (!members) return <Spinner />;
  if (!members.length) {
    return (
      <div className="empty-state">
        <p>Nu urmărești pe nimeni încă.</p>
        <button type="button" className="btn small primary" onClick={onFind}>
          Găsește prieteni
        </button>
      </div>
    );
  }
  return <MemberList members={members} />;
}

function Search() {
  const [query, setQuery] = useState('');
  const [members, setMembers] = useState<MemberCard[] | null>(null);
  useEffect(() => {
    const q = query.trim();
    if (q.length < 2) {
      setMembers(null);
      return;
    }
    const timer = setTimeout(() => {
      searchMembers(q).then(setMembers).catch(() => setMembers([]));
    }, 300);
    return () => clearTimeout(timer);
  }, [query]);
  return (
    <>
      <input
        className="input"
        type="search"
        placeholder="Numele unui membru"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        aria-label="Caută membri"
      />
      {members && members.length === 0 && <p className="empty-state">Niciun membru cu acest nume.</p>}
      {members && <MemberList members={members} />}
    </>
  );
}

export function MemberList({ members }: { members: MemberCard[] }) {
  return (
    <ul className="member-list">
      {members.map((m) => (
        <li key={m.id} className="member-row">
          <Link to={`/users/${m.id}`} className="member-link">
            <Avatar name={m.displayName} avatar={m.avatar} />
            <span className="member-name">
              <strong>
                {m.displayName}
                {m.influencer && <span className="tag">Influencer</span>}
              </strong>
              <small className="muted">Nivel {m.level}</small>
            </span>
          </Link>
          <FollowButton memberId={m.id} initial={m.following} />
        </li>
      ))}
    </ul>
  );
}

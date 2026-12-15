import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getLeaderboard } from '../api/gamification';
import type { Leaderboard, LeaderboardEntry, LeaderboardPeriod } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { Avatar } from '../components/Avatar';

const PERIODS: { period: LeaderboardPeriod; label: string }[] = [
  { period: 'WEEK', label: 'Săptămâna' },
  { period: 'MONTH', label: 'Luna' },
  { period: 'ALL', label: 'Total' },
];

/** S12 Clasament (F-M06): the first 50 of the week, month or all time, with the member's own position. */
export default function LeaderboardPage() {
  const [params, setParams] = useSearchParams();
  const scope = params.get('scope') === 'FRIENDS' ? 'FRIENDS' : 'ALL';
  const [period, setPeriod] = useState<LeaderboardPeriod>('WEEK');
  const [board, setBoard] = useState<Leaderboard | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setBoard(null);
    setError(null);
    getLeaderboard(period, scope)
      .then((b) => !cancelled && setBoard(b))
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Clasamentul nu a putut fi încărcat.'));
    return () => {
      cancelled = true;
    };
  }, [period, scope]);

  const meOutside = board?.me && !board.entries.some((e) => e.me);
  return (
    <>
      <TopBar title="Clasament" />
      <div className="content">
        <div className="chips scope-toggle" role="group" aria-label="Cine apare în clasament">
          <button type="button" className="chip" aria-pressed={scope === 'ALL'} onClick={() => setParams({}, { replace: true })}>
            Toată lumea
          </button>
          <button
            type="button"
            className="chip"
            aria-pressed={scope === 'FRIENDS'}
            onClick={() => setParams({ scope: 'FRIENDS' }, { replace: true })}
          >
            Prieteni
          </button>
        </div>
        <div className="chips segmented-full" role="tablist">
          {PERIODS.map((p) => (
            <button
              key={p.period}
              type="button"
              role="tab"
              className="chip"
              aria-selected={period === p.period}
              onClick={() => setPeriod(p.period)}
            >
              {p.label}
            </button>
          ))}
        </div>
        {period === 'MONTH' && (
          <small className="muted center">Primii 10 ai lunii devin influencerii lunii următoare.</small>
        )}
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!board && !error && <Spinner />}
        {board && board.entries.length === 0 && <p className="empty-state">Nimeni nu are încă puncte în această perioadă.</p>}
        {board && scope === 'FRIENDS' && board.entries.length <= 1 && (
          <p className="muted center">
            Urmărește alți membri ca să te compari cu ei. <Link to="/friends">Găsește prieteni</Link>
          </p>
        )}
        {board && (
          <ol className="leaderboard">
            {board.entries.map((entry) => (
              <Row key={entry.userId} entry={entry} />
            ))}
            {meOutside && board.me && (
              <>
                <li className="leaderboard-gap" aria-hidden="true">
                  ⋯
                </li>
                <Row entry={board.me} />
              </>
            )}
          </ol>
        )}
        {board && !board.me && <small className="muted center">Nu ai încă puncte în această perioadă.</small>}
      </div>
    </>
  );
}

function Row({ entry }: { entry: LeaderboardEntry }) {
  return (
    <li className={entry.me ? 'leaderboard-row me' : 'leaderboard-row'}>
      <span className={`rank${entry.rank <= 3 ? ` top${entry.rank}` : ''}`}>{entry.rank}</span>
      <Avatar name={entry.displayName} avatar={entry.avatar} size="small" />
      <span className="leaderboard-name">
        <strong>
          {entry.me ? (
            `${entry.displayName} (tu)`
          ) : (
            <Link to={`/users/${entry.userId}`} className="plain-link">
              {entry.displayName}
            </Link>
          )}
        </strong>
        <small className="muted">
          Nivel {entry.level}
          {entry.influencer && <span className="tag">Influencer</span>}
        </small>
      </span>
      <span className="points">{entry.points} XP</span>
    </li>
  );
}

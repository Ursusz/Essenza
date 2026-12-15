import { Link } from 'react-router-dom';
import type { Activity } from '../api/types';
import { Avatar } from './Avatar';
import { PerfumeImage } from './PerfumeImage';
import { formatDate } from '../lib/format';

/** Scans and reviews of followed members, newest first. */
export function ActivityList({ items, showMember = true }: { items: Activity[]; showMember?: boolean }) {
  return (
    <ul className="activity">
      {items.map((a, i) => (
        <li key={`${a.kind}-${a.member.id}-${a.perfume.id}-${i}`} className="activity-item">
          {showMember && (
            <Link to={`/users/${a.member.id}`} aria-label={a.member.displayName}>
              <Avatar name={a.member.displayName} avatar={a.member.avatar} size="small" />
            </Link>
          )}
          <p>
            {showMember && <strong>{a.member.displayName} </strong>}
            {a.kind === 'SCAN' ? 'a scanat ' : `a dat ${a.rating ?? ''}★ pentru `}
            <Link to={`/perfumes/${a.perfume.id}`}>{a.perfume.name}</Link>
            <small className="muted"> · {a.perfume.brand} · {formatDate(a.at)}</small>
          </p>
          <PerfumeImage perfumeId={a.perfume.id} size="small" />
        </li>
      ))}
    </ul>
  );
}

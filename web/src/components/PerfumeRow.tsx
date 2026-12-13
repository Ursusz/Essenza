import { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import type { PerfumeSummary } from '../api/types';
import { perfumeSubtitle } from '../lib/format';
import { PerfumeImage } from './PerfumeImage';

interface Props {
  perfume: PerfumeSummary;
  to?: string;
  onClick?: () => void;
  aside?: ReactNode;
  detail?: ReactNode;
  selected?: boolean;
  disabled?: boolean;
}

/** Perfume card of the lists (candidates, search results, wardrobe). */
export function PerfumeRow({ perfume, to, onClick, aside, detail, selected, disabled }: Props) {
  const body = (
    <>
      <PerfumeImage perfumeId={perfume.id} size="small" />
      <span className="perfume-row-text">
        <strong>{perfume.name}</strong>
        <small className="muted">{perfumeSubtitle(perfume)}</small>
        {detail}
      </span>
      {aside}
    </>
  );
  const className = selected ? 'perfume-row selected' : 'perfume-row';
  if (to) {
    return (
      <Link to={to} className={className}>
        {body}
      </Link>
    );
  }
  if (onClick) {
    return (
      <button type="button" className={className} onClick={onClick} disabled={disabled}>
        {body}
      </button>
    );
  }
  return <div className={className}>{body}</div>;
}

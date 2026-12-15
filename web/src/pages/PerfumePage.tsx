import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { getPerfume } from '../api/perfumes';
import { confirmScan, getScan, rejectScan } from '../api/scans';
import type { PerfumeDetail, Rewards, Scan } from '../api/types';
import { SEASONS } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { Stars } from '../components/Stars';
import { AddToWardrobe } from '../components/AddToWardrobe';
import { PerfumeImage } from '../components/PerfumeImage';
import { RewardExtras } from '../components/RewardNotice';
import { getMatch } from '../api/engage';
import type { Match } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { formatCount, formatScore, LONGEVITY_LABELS, longevityStep, perfumeSubtitle, SEASON_LABELS } from '../lib/format';

/** S05 Fișa parfumului (F-G03): community data instead of marketing copy. */
export default function PerfumePage() {
  const { perfumeId } = useParams();
  const [params] = useSearchParams();
  const scanId = params.get('scan');
  const location = useLocation();
  const [perfume, setPerfume] = useState<PerfumeDetail | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!perfumeId) return;
    let cancelled = false;
    setPerfume(null);
    setError(null);
    getPerfume(perfumeId)
      .then((p) => !cancelled && setPerfume(p))
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Fișa nu a putut fi încărcată.'));
    return () => {
      cancelled = true;
    };
  }, [perfumeId]);

  const fromCandidate = (location.state as { rewards?: Rewards } | null)?.rewards;

  return (
    <>
      <TopBar title="Fișa parfumului" />
      <div className="content">
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!perfume && !error && <Spinner />}
        {perfume && (
          <>
            <PerfumeHeader perfume={perfume} />
            <MatchLine perfumeId={perfume.id} />
            <Pyramid perfume={perfume} />
            {perfume.description && (
              <section>
                <h3 className="section-title">Despre</h3>
                <p className="muted description">{perfume.description}</p>
              </section>
            )}
            <Longevity average={perfume.longevityAvg} />
            <Seasons perfume={perfume} />
            <PerfumeActions perfume={perfume} />
            {scanId && <ScanConfirmation scanId={scanId} perfumeId={perfume.id} initialRewards={fromCandidate} />}
          </>
        )}
      </div>
    </>
  );
}

/**
 * The community score of the Essenza reviews; until the first one, the source catalog's (Fragrantica)
 * rating, which is always shown with its number of votes.
 */
/** For members: how close the perfume is to their scent profile, and whether it is a hunt target. */
function MatchLine({ perfumeId }: { perfumeId: number }) {
  const { isMember } = useAuth();
  const [match, setMatch] = useState<Match | null>(null);
  useEffect(() => {
    if (!isMember) return;
    let cancelled = false;
    getMatch(perfumeId)
      .then((m) => !cancelled && setMatch(m))
      .catch(() => undefined);
    return () => {
      cancelled = true;
    };
  }, [perfumeId, isMember]);
  if (!match || (match.match == null && !match.huntTarget)) return null;
  const tone = match.match == null ? '' : match.match >= 70 ? ' high' : match.match >= 40 ? ' mid' : ' low';
  return (
    <div className="match-line">
      {match.match != null && (
        <Link to="/profile/scent" className={`match-pill${tone}`}>
          <span className="match-ring" style={{ ['--p' as string]: `${match.match}` }} aria-hidden="true" />
          <span>
            <strong>{match.match}%</strong> potrivire cu gustul tău
          </span>
        </Link>
      )}
      {match.huntTarget && (
        <Link to="/hunt" className="hunt-pill">
          🎯 Țintă în vânătoarea săptămânii
        </Link>
      )}
    </div>
  );
}

function PerfumeHeader({ perfume }: { perfume: PerfumeDetail }) {
  const community = perfume.ratingCount > 0;
  const score = community ? perfume.ratingScore : (perfume.catalogRating ?? null);
  const catalog = perfume.catalogRating != null && perfume.catalogVotes ? perfume.catalogVotes : null;
  return (
    <section className="perfume-header">
      <PerfumeImage perfumeId={perfume.id} size="large" />
      <div>
        <h2>{perfume.name}</h2>
        <small className="muted">{perfumeSubtitle(perfume, perfume.releaseYear)}</small>
        <div className="score-line">
          <span className="score">{formatScore(score)}</span>
          <Stars value={score} />
        </div>
        {catalog !== null && (
          <small className="muted">
            {community ? `${formatScore(perfume.catalogRating)} pe Fragrantica` : 'Scor Fragrantica'} ·{' '}
            {formatCount(catalog, 'vot', 'voturi')}
          </small>
        )}
        <small className="muted">
          {community ? formatCount(perfume.ratingCount, 'recenzie', 'recenzii') : 'Încă nicio recenzie în Essenza'}
        </small>
      </div>
    </section>
  );
}

function Pyramid({ perfume }: { perfume: PerfumeDetail }) {
  const layers = [
    { label: 'Vârf', notes: perfume.notes?.top ?? [] },
    { label: 'Mijloc', notes: perfume.notes?.middle ?? [] },
    { label: 'Bază', notes: perfume.notes?.base ?? [] },
  ];
  return (
    <section>
      <h3 className="section-title">Piramida olfactivă</h3>
      <dl className="pyramid">
        {layers.map((layer) => (
          <div key={layer.label}>
            <dt>{layer.label}</dt>
            <dd>{layer.notes.length ? layer.notes.join(', ') : '–'}</dd>
          </div>
        ))}
      </dl>
    </section>
  );
}

function Longevity({ average }: { average: number | null }) {
  const step = longevityStep(average);
  return (
    <section className="inline-stat">
      <h3 className="section-title">Longevitate</h3>
      <span className="bar" aria-hidden="true">
        <span style={{ width: `${((average ?? 0) / 5) * 100}%` }} />
      </span>
      <span>{step ? LONGEVITY_LABELS[step] : 'fără date'}</span>
    </section>
  );
}

function Seasons({ perfume }: { perfume: PerfumeDetail }) {
  return (
    <section>
      <h3 className="section-title">Sezoane</h3>
      <div className="seasons">
        {SEASONS.map((season) => {
          const share = perfume.seasonShare?.[season] ?? 0;
          return (
            <div key={season} className="season">
              <small>{SEASON_LABELS[season]}</small>
              <span className="bar" aria-label={`${Math.round(share * 100)}%`}>
                <span style={{ width: `${share * 100}%` }} />
              </span>
            </div>
          );
        })}
      </div>
    </section>
  );
}

function PerfumeActions({ perfume }: { perfume: PerfumeDetail }) {
  return (
    <section className="perfume-actions">
      <div className="actions row">
        <AddToWardrobe perfumeId={perfume.id} />
        <Link className="btn primary" to={`/perfumes/${perfume.id}/reviews/new`}>
          Scrie recenzie
        </Link>
      </div>
      <Link className="btn" to={`/perfumes/${perfume.id}/authenticity`}>
        Verifică autenticitatea
      </Link>
      <Link className="center" to={`/perfumes/${perfume.id}/reviews`}>
        Vezi recenziile ({perfume.ratingCount}) ›
      </Link>
    </section>
  );
}

/**
 * Only after a scan: "Da, este acesta" confirms it, "Nu este acesta" goes to the candidates (S04b).
 * Confirming is the only moment a scan earns XP (design report, 8.6).
 */
function ScanConfirmation({ scanId, perfumeId, initialRewards }: { scanId: string; perfumeId: number; initialRewards?: Rewards }) {
  const navigate = useNavigate();
  const [scan, setScan] = useState<Scan | null>(null);
  const [rewards, setRewards] = useState<Rewards | undefined>(initialRewards);
  const xp = rewards?.xpAwarded;
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    getScan(scanId)
      .then((s) => !cancelled && setScan(s))
      .catch(() => !cancelled && setScan(null));
    return () => {
      cancelled = true;
    };
  }, [scanId]);

  if (!scan || scan.perfume?.id !== perfumeId) return null;

  if (scan.status === 'CONFIRMED') {
    return (
      <>
        <p className="notice" role="status">
          ✓ Scanare confirmată{xp ? ` · +${xp} XP` : ''}
        </p>
        <RewardExtras rewards={rewards} />
      </>
    );
  }
  if (scan.status !== 'MATCHED') return null;

  const confirm = async () => {
    setBusy(true);
    setError(null);
    try {
      const confirmation = await confirmScan(scanId);
      setRewards(confirmation);
      setScan({ ...scan, status: 'CONFIRMED' });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Confirmarea a eșuat.');
    } finally {
      setBusy(false);
    }
  };

  const reject = async () => {
    setBusy(true);
    setError(null);
    try {
      await rejectScan(scanId);
      navigate(`/scan/${scanId}`, { replace: true });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'A apărut o eroare.');
      setBusy(false);
    }
  };

  return (
    <section className="scan-confirm">
      <small className="muted center">Este parfumul scanat?</small>
      {error && (
        <p className="error-banner" role="alert">
          {error}
        </p>
      )}
      <div className="actions row">
        <button type="button" className="btn primary small-text" onClick={confirm} disabled={busy}>
          Da, este acesta
        </button>
        <button type="button" className="btn small-text" onClick={reject} disabled={busy}>
          Nu este acesta
        </button>
      </div>
    </section>
  );
}

import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getHunt } from '../api/engage';
import type { Hunt } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { PerfumeRow } from '../components/PerfumeRow';
import { formatDate } from '../lib/format';

/** The weekly hunt: 5 perfumes to find in a shop and scan before Sunday night. */
export default function HuntPage() {
  const [hunt, setHunt] = useState<Hunt | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getHunt()
      .then(setHunt)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Nu am putut încărca vânătoarea.'));
  }, []);

  const complete = hunt && hunt.targets.length > 0 && hunt.found === hunt.targets.length;
  return (
    <>
      <TopBar title="Vânătoarea săptămânii" />
      <div className="content">
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!hunt && !error && <Spinner />}
        {hunt && (
          <>
            <section className="hunt-hero">
              <div className="hunt-count">
                <strong>
                  {hunt.found}/{hunt.targets.length}
                </strong>
                <small>găsite</small>
              </div>
              <p>
                Găsește aceste parfumuri într-o parfumerie și scanează-le până duminică,{' '}
                {formatDate(hunt.weekEnd)}. Fiecare îți aduce +{hunt.targetXp} XP, iar toate cinci încă +
                {hunt.completeXp} XP și insigna Vânător.
              </p>
            </section>
            {complete && (
              <p className="notice" role="status">
                Ai găsit toate țintele săptămânii. Lunea apar altele noi.
              </p>
            )}
            {hunt.targets.length === 0 ? (
              <p className="empty-state">Vânătoarea nu este disponibilă încă: catalogul nu are parfumuri populare.</p>
            ) : (
              <div className="list">
                {hunt.targets.map((t) => (
                  <PerfumeRow
                    key={t.perfume.id}
                    perfume={t.perfume}
                    to={`/perfumes/${t.perfume.id}`}
                    selected={t.found}
                    aside={<span className={t.found ? 'hunt-mark found' : 'hunt-mark'}>{t.found ? '✓' : '?'}</span>}
                  />
                ))}
              </div>
            )}
            <Link className="btn primary" to="/scan">
              Scanează un parfum
            </Link>
          </>
        )}
      </div>
    </>
  );
}

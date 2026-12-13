import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { searchPerfumes } from '../api/perfumes';
import type { PerfumeSummary } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { PerfumeRow } from '../components/PerfumeRow';
import { Spinner } from '../components/Spinner';
import { formatScore } from '../lib/format';

const DEBOUNCE_MS = 300;
const MIN_LENGTH = 2;

/** S13 Căutare: by name or brand (F-G02); the olfactory filters come after the MVP. */
export default function SearchPage() {
  const [params, setParams] = useSearchParams();
  const [query, setQuery] = useState(params.get('q') ?? '');
  const [results, setResults] = useState<PerfumeSummary[] | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const q = query.trim();
    setParams(q ? { q } : {}, { replace: true });
    if (q.length < MIN_LENGTH) {
      setResults(null);
      setLoading(false);
      return;
    }
    const controller = new AbortController();
    const timer = setTimeout(async () => {
      setLoading(true);
      setError(null);
      try {
        setResults(await searchPerfumes(q, controller.signal));
      } catch (e) {
        if (!controller.signal.aborted) setError(e instanceof ApiError ? e.message : 'Căutarea a eșuat.');
      } finally {
        if (!controller.signal.aborted) setLoading(false);
      }
    }, DEBOUNCE_MS);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [query, setParams]);

  return (
    <>
      <TopBar title="Căutare" />
      <div className="content">
        <div className="search-box">
          <input
            className="input"
            type="search"
            autoFocus
            placeholder="nume parfum sau brand"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            aria-label="Caută parfum sau brand"
          />
          {query && (
            <button type="button" className="clear" onClick={() => setQuery('')} aria-label="Șterge căutarea">
              ×
            </button>
          )}
        </div>

        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {loading && <Spinner />}
        {!loading && results && (
          <>
            <small className="muted">
              {results.length === 1 ? '1 rezultat' : `${results.length} rezultate`}
            </small>
            <div className="list">
              {results.map((perfume) => (
                <PerfumeRow
                  key={perfume.id}
                  perfume={perfume}
                  to={`/perfumes/${perfume.id}`}
                  aside={<span className="score-aside">{formatScore(perfume.ratingScore)} ★</span>}
                />
              ))}
            </div>
          </>
        )}
        {!loading && results?.length === 0 && (
          <p className="muted center">
            Nu îl găsești?{' '}
            <Link to={`/perfume-requests/new?name=${encodeURIComponent(query.trim())}`}>Propune adăugarea lui</Link>
          </p>
        )}
        {!loading && !results && !error && (
          <p className="muted center">Scrie cel puțin {MIN_LENGTH} litere din numele parfumului sau al brandului.</p>
        )}
        <p className="muted center small">Filtrele după note olfactive vor fi adăugate după MVP.</p>
      </div>
    </>
  );
}

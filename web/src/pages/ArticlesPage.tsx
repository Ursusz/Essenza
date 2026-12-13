import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getArticles } from '../api/articles';
import type { ArticleCard, ArticleKind, Season } from '../api/types';
import { SEASONS } from '../api/types';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { Spinner } from '../components/Spinner';
import { ARTICLE_KIND_LABELS, formatDate, SEASON_LABELS } from '../lib/format';

/** S14 Articole (F-I02): visible to everyone; only influencers get "Scrie articol". */
export default function ArticlesPage() {
  const { user } = useAuth();
  const [kind, setKind] = useState<ArticleKind | undefined>();
  const [season, setSeason] = useState<Season | undefined>();
  const [articles, setArticles] = useState<ArticleCard[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setArticles(null);
    setError(null);
    getArticles(kind, season)
      .then((a) => !cancelled && setArticles(a))
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Articolele nu au putut fi încărcate.'));
    return () => {
      cancelled = true;
    };
  }, [kind, season]);

  return (
    <>
      <header className="page-header">
        <h1>Articole</h1>
        <small className="muted">Recomandări scrise de influencerii comunității</small>
      </header>
      <div className="content">
        <div className="chips scroll" role="group" aria-label="Tip articol">
          <button type="button" className="chip" aria-pressed={!kind} onClick={() => setKind(undefined)}>
            Toate
          </button>
          {(Object.keys(ARTICLE_KIND_LABELS) as ArticleKind[]).map((k) => (
            <button key={k} type="button" className="chip" aria-pressed={kind === k} onClick={() => setKind(k)}>
              {ARTICLE_KIND_LABELS[k]}
            </button>
          ))}
        </div>
        <div className="chips scroll" role="group" aria-label="Sezon">
          {SEASONS.map((s) => (
            <button
              key={s}
              type="button"
              className="chip"
              aria-pressed={season === s}
              onClick={() => setSeason(season === s ? undefined : s)}
            >
              {SEASON_LABELS[s]}
            </button>
          ))}
        </div>

        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!articles && !error && <Spinner />}
        {articles?.length === 0 && <p className="empty-state">Nu există încă articole aici.</p>}
        <ul className="article-list">
          {articles?.map((article) => (
            <li key={article.id}>
              <Link to={`/articles/${article.id}`} className="article-card">
                <small className="muted">
                  {ARTICLE_KIND_LABELS[article.kind]}
                  {article.season && ` · ${SEASON_LABELS[article.season]}`}
                </small>
                <strong>{article.title}</strong>
                <p>{article.excerpt}</p>
                <small className="muted">
                  {article.author.displayName}
                  {article.author.influencer && <span className="tag">Influencer</span>} · {formatDate(article.createdAt)} ·{' '}
                  {article.perfumeCount === 1 ? '1 parfum' : `${article.perfumeCount} parfumuri`}
                </small>
              </Link>
            </li>
          ))}
        </ul>
      </div>
      {user?.role === 'INFLUENCER' && (
        <Link to="/articles/new" className="fab-pill above-nav">
          + Scrie articol
        </Link>
      )}
    </>
  );
}

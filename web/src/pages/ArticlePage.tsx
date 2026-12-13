import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { deleteArticle, getArticle } from '../api/articles';
import { moderate } from '../api/moderation';
import type { Article } from '../api/types';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { PerfumeRow } from '../components/PerfumeRow';
import { ReportButton } from '../components/ReportButton';
import { ARTICLE_KIND_LABELS, formatDate, formatScore, SEASON_LABELS } from '../lib/format';

/** S15 Articol (F-I02): each perfume links to its page (S05). */
export default function ArticlePage() {
  const { articleId } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { user } = useAuth();
  const [article, setArticle] = useState<Article | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const published = (location.state as { published?: boolean } | null)?.published;

  useEffect(() => {
    if (!articleId) return;
    let cancelled = false;
    getArticle(articleId)
      .then((a) => !cancelled && setArticle(a))
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Articolul nu a putut fi încărcat.'));
    return () => {
      cancelled = true;
    };
  }, [articleId]);

  const remove = async () => {
    if (!article || !window.confirm('Ștergi articolul?')) return;
    setBusy(true);
    try {
      await deleteArticle(article.id);
      navigate('/articles', { replace: true });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Ștergerea a eșuat.');
      setBusy(false);
    }
  };

  const hide = async () => {
    if (!article) return;
    setBusy(true);
    try {
      await moderate('ARTICLE', article.id, article.status === 'HIDDEN' ? 'restore' : 'hide');
      setArticle({ ...article, status: article.status === 'HIDDEN' ? 'VISIBLE' : 'HIDDEN' });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Operația a eșuat.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <TopBar title="Articol" />
      <div className="content">
        {published && (
          <p className="notice" role="status">
            Articolul a fost publicat.
          </p>
        )}
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!article && !error && <Spinner />}
        {article && (
          <article className="article">
            {article.status === 'HIDDEN' && <p className="error-banner">Articol ascuns de un administrator.</p>}
            <small className="muted">
              {ARTICLE_KIND_LABELS[article.kind]}
              {article.season && ` · ${SEASON_LABELS[article.season]}`}
            </small>
            <h2>{article.title}</h2>
            <small className="muted">
              {article.author.displayName}
              {article.author.influencer && <span className="tag">Influencer</span>} · {formatDate(article.createdAt)}
            </small>
            <p className="article-body">{article.body}</p>
            <h3 className="section-title">{article.perfumes.length === 1 ? 'Parfumul' : 'Parfumurile recomandate'}</h3>
            <div className="list">
              {article.perfumes.map((perfume) => (
                <PerfumeRow
                  key={perfume.id}
                  perfume={perfume}
                  to={`/perfumes/${perfume.id}`}
                  aside={<span className="score-aside">{formatScore(perfume.ratingScore)} ★</span>}
                />
              ))}
            </div>
            {article.mine && (
              <div className="actions row">
                <Link className="btn" to={`/articles/${article.id}/edit`}>
                  Editează
                </Link>
                <button type="button" className="btn danger" onClick={remove} disabled={busy}>
                  Șterge
                </button>
              </div>
            )}
            {user?.role === 'ADMIN' && (
              <button type="button" className="btn" onClick={hide} disabled={busy}>
                {article.status === 'HIDDEN' ? 'Afișează din nou' : 'Ascunde (moderare)'}
              </button>
            )}
            {!article.mine && user?.role !== 'ADMIN' && <ReportButton target="ARTICLE" id={article.id} />}
          </article>
        )}
      </div>
    </>
  );
}

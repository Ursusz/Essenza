import { FormEvent, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { getArticle, publishArticle, updateArticle } from '../api/articles';
import { searchPerfumes } from '../api/perfumes';
import type { ArticleKind, PerfumeSummary, Season } from '../api/types';
import { SEASONS } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { PerfumeRow } from '../components/PerfumeRow';
import { ARTICLE_KIND_LABELS, SEASON_LABELS } from '../lib/format';

export const MAX_BODY = 5000;
const LIMITS: Record<ArticleKind, { min: number; max: number }> = {
  SEASON_PICKS: { min: 3, max: 10 },
  PERFUME_REVIEW: { min: 1, max: 1 },
};

/** S16 Scrie articol (F-I02): influencers only; also used to edit one's own article. */
export default function WriteArticlePage() {
  const { articleId } = useParams();
  const editing = articleId !== undefined;
  const navigate = useNavigate();
  const [kind, setKind] = useState<ArticleKind>('SEASON_PICKS');
  const [season, setSeason] = useState<Season | null>(null);
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const [perfumes, setPerfumes] = useState<PerfumeSummary[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!articleId) return;
    getArticle(articleId)
      .then((a) => {
        setKind(a.kind);
        setSeason(a.season);
        setTitle(a.title);
        setBody(a.body);
        setPerfumes(a.perfumes);
      })
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Articolul nu a putut fi încărcat.'));
  }, [articleId]);

  const limits = LIMITS[kind];
  const add = (perfume: PerfumeSummary) =>
    setPerfumes((current) =>
      current.some((p) => p.id === perfume.id) ? current : kind === 'PERFUME_REVIEW' ? [perfume] : [...current, perfume].slice(0, limits.max),
    );
  const remove = (id: number) => setPerfumes((current) => current.filter((p) => p.id !== id));
  const changeKind = (next: ArticleKind) => {
    setKind(next);
    if (next === 'PERFUME_REVIEW') setPerfumes((current) => current.slice(0, 1));
  };

  const valid =
    title.trim().length > 0 &&
    body.trim().length > 0 &&
    (kind === 'PERFUME_REVIEW' || season !== null) &&
    perfumes.length >= limits.min &&
    perfumes.length <= limits.max;

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!valid) return;
    setBusy(true);
    setError(null);
    const input = {
      kind,
      season: kind === 'SEASON_PICKS' ? season : null,
      title: title.trim(),
      body: body.trim(),
      perfumeIds: perfumes.map((p) => p.id),
    };
    try {
      const saved = editing ? await updateArticle(Number(articleId), input) : await publishArticle(input);
      navigate(`/articles/${saved.id}`, { replace: true, state: { published: !editing } });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Articolul nu a putut fi salvat.');
      setBusy(false);
    }
  };

  return (
    <>
      <TopBar title={editing ? 'Editează articolul' : 'Scrie articol'} />
      <form className="content review-form" onSubmit={submit}>
        <fieldset>
          <legend>Tip</legend>
          <div className="chips">
            {(Object.keys(LIMITS) as ArticleKind[]).map((k) => (
              <button key={k} type="button" className="chip" aria-pressed={kind === k} onClick={() => changeKind(k)}>
                {ARTICLE_KIND_LABELS[k]}
              </button>
            ))}
          </div>
        </fieldset>

        {kind === 'SEASON_PICKS' && (
          <fieldset>
            <legend>Sezon</legend>
            <div className="chips">
              {SEASONS.map((s) => (
                <button key={s} type="button" className="chip" aria-pressed={season === s} onClick={() => setSeason(s)}>
                  {SEASON_LABELS[s]}
                </button>
              ))}
            </div>
          </fieldset>
        )}

        <label className="field">
          <span>Titlu</span>
          <input className="input" maxLength={200} value={title} onChange={(e) => setTitle(e.target.value)} />
        </label>

        <label className="field">
          <span>Text</span>
          <div className="textarea-box">
            <textarea
              className="input"
              rows={7}
              maxLength={MAX_BODY}
              value={body}
              onChange={(e) => setBody(e.target.value)}
            />
            <small className="counter">
              {body.length} / {MAX_BODY}
            </small>
          </div>
        </label>

        <fieldset>
          <legend>
            {kind === 'SEASON_PICKS' ? `Parfumuri (${perfumes.length} din 3–10)` : 'Parfumul prezentat'}
          </legend>
          <div className="list">
            {perfumes.map((perfume) => (
              <PerfumeRow
                key={perfume.id}
                perfume={perfume}
                aside={
                  <button type="button" className="icon-button" onClick={() => remove(perfume.id)} aria-label={`Scoate ${perfume.name}`}>
                    ×
                  </button>
                }
              />
            ))}
          </div>
          {perfumes.length < limits.max && <PerfumePicker onPick={add} exclude={perfumes.map((p) => p.id)} />}
        </fieldset>

        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        <div className="actions">
          <button type="submit" className="btn primary" disabled={busy || !valid}>
            {busy ? 'Se salvează…' : editing ? 'Salvează' : 'Publică articolul'}
          </button>
        </div>
      </form>
    </>
  );
}

function PerfumePicker({ onPick, exclude }: { onPick: (p: PerfumeSummary) => void; exclude: number[] }) {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<PerfumeSummary[]>([]);

  useEffect(() => {
    const q = query.trim();
    if (q.length < 2) {
      setResults([]);
      return;
    }
    const controller = new AbortController();
    const timer = setTimeout(() => {
      searchPerfumes(q, controller.signal)
        .then((r) => setResults(r.slice(0, 6)))
        .catch(() => undefined);
    }, 300);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [query]);

  const pick = (perfume: PerfumeSummary) => {
    onPick(perfume);
    setQuery('');
    setResults([]);
  };

  return (
    <div className="picker">
      <input
        className="input"
        type="search"
        placeholder="Caută un parfum de adăugat"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        aria-label="Caută un parfum de adăugat"
      />
      {results.length > 0 && (
        <div className="list">
          {results
            .filter((p) => !exclude.includes(p.id))
            .map((perfume) => (
              <PerfumeRow key={perfume.id} perfume={perfume} onClick={() => pick(perfume)} aside={<span className="chevron">+</span>} />
            ))}
        </div>
      )}
    </div>
  );
}

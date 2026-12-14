import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getHidden, getReports, moderate, ModerationAction } from '../api/moderation';
import type { ModerationItem } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { Stars } from '../components/Stars';
import { formatDate } from '../lib/format';

type Tab = 'reports' | 'hidden';

/** F-A01, F-A02: reported reviews and articles; hide them, keep them, or restore hidden ones. */
export default function AdminModerationPage() {
  const [tab, setTab] = useState<Tab>('reports');
  const [items, setItems] = useState<ModerationItem[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setItems(null);
    setError(null);
    (tab === 'reports' ? getReports() : getHidden())
      .then((i) => !cancelled && setItems(i))
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Lista nu a putut fi încărcată.'));
    return () => {
      cancelled = true;
    };
  }, [tab]);

  const act = async (item: ModerationItem, action: ModerationAction, comment?: string) => {
    setError(null);
    try {
      await moderate(item.targetType, item.targetId, action, comment?.trim() || undefined);
      setItems((current) => current?.filter((i) => i !== item) ?? null);
      setNotice(
        action === 'restore'
          ? 'Conținutul este din nou vizibil.'
          : `${action === 'hide' ? 'Conținutul a fost ascuns.' : 'Raportările au fost închise.'} Cei care au raportat au primit răspunsul.`,
      );
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Operația a eșuat.');
    }
  };

  return (
    <>
      <TopBar title="Moderare" backTo="/admin" />
      <div className="content">
        <div className="chips segmented-full" role="tablist">
          <button type="button" role="tab" className="chip" aria-selected={tab === 'reports'} onClick={() => setTab('reports')}>
            Raportate
          </button>
          <button type="button" role="tab" className="chip" aria-selected={tab === 'hidden'} onClick={() => setTab('hidden')}>
            Ascunse
          </button>
        </div>
        {notice && (
          <p className="notice" role="status">
            {notice}
          </p>
        )}
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!items && !error && <Spinner />}
        {items?.length === 0 && (
          <p className="empty-state">{tab === 'reports' ? 'Nu există raportări noi.' : 'Nu există conținut ascuns.'}</p>
        )}
        <div className="list">
          {items?.map((item) => (
            <ModerationCard key={`${item.targetType}-${item.targetId}`} item={item} onAction={act} />
          ))}
        </div>
      </div>
    </>
  );
}

interface CardProps {
  item: ModerationItem;
  onAction: (i: ModerationItem, a: ModerationAction, comment?: string) => void;
}

function ModerationCard({ item, onAction }: CardProps) {
  const [comment, setComment] = useState('');
  const review = item.review;
  const article = item.article;
  return (
    <div className="request-card">
      <div className="request-head">
        <strong>{item.targetType === 'REVIEW' ? 'Recenzie' : 'Articol'}</strong>
        {item.reports > 0 && <span className="tag status-rejected">{item.reports === 1 ? '1 raportare' : `${item.reports} raportări`}</span>}
      </div>
      {review && (
        <>
          <small className="muted">
            {review.author.displayName} · {formatDate(review.createdAt)}
            {item.perfume && (
              <>
                {' · '}
                <Link to={`/perfumes/${item.perfume.id}`}>{item.perfume.name}</Link>
              </>
            )}
          </small>
          <Stars value={review.rating} />
          {review.body && <p className="quote">{review.body}</p>}
          {review.photoUrl && <img className="moderation-photo" src={review.photoUrl} alt="Poza din recenzie" />}
        </>
      )}
      {article && (
        <>
          <small className="muted">
            {article.author.displayName} · {formatDate(article.createdAt)}
          </small>
          <Link to={`/articles/${article.id}`}>
            <strong>{article.title}</strong>
          </Link>
          <p className="quote">{article.excerpt}</p>
        </>
      )}
      {item.reasons.length > 0 && (
        <ul className="reasons">
          {item.reasons.map((reason, i) => (
            <li key={i}>„{reason}”</li>
          ))}
        </ul>
      )}
      {!item.hidden && item.reports > 0 && (
        <input
          className="input"
          maxLength={300}
          placeholder="Mesaj pentru cei care au raportat (opțional)"
          aria-label="Mesaj pentru cei care au raportat"
          value={comment}
          onChange={(e) => setComment(e.target.value)}
        />
      )}
      <div className="actions row">
        {item.hidden ? (
          <button type="button" className="btn" onClick={() => onAction(item, 'restore')}>
            Afișează din nou
          </button>
        ) : (
          <>
            <button type="button" className="btn danger" onClick={() => onAction(item, 'hide', comment)}>
              Ascunde
            </button>
            <button type="button" className="btn" onClick={() => onAction(item, 'dismiss', comment)}>
              Păstrează
            </button>
          </>
        )}
      </div>
    </div>
  );
}

import { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { getPerfume } from '../api/perfumes';
import { getReviews, influencersFirst } from '../api/reviews';
import type { PerfumeDetail, Review, Rewards, Season } from '../api/types';
import { moderate } from '../api/moderation';
import { useAuth } from '../auth/AuthContext';
import { ReportButton } from '../components/ReportButton';
import { Avatar } from '../components/Avatar';
import { RewardExtras } from '../components/RewardNotice';
import { SEASONS } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { Stars } from '../components/Stars';
import { formatDate, formatScore, LONGEVITY_LABELS, SEASON_LABELS } from '../lib/format';

/** S06 Recenzii (F-G03, CU-05, F-I01): influencer reviews come first, with their label. */
export default function ReviewsPage() {
  const { perfumeId } = useParams();
  const location = useLocation();
  const rewards = (location.state as { rewards?: Rewards } | null)?.rewards;
  const published = rewards?.xpAwarded;
  const { user } = useAuth();
  const [perfume, setPerfume] = useState<PerfumeDetail | null>(null);
  const [reviews, setReviews] = useState<Review[] | null>(null);
  const [season, setSeason] = useState<Season | undefined>();
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!perfumeId) return;
    getPerfume(perfumeId).then(setPerfume).catch(() => setPerfume(null));
  }, [perfumeId]);

  useEffect(() => {
    if (!perfumeId) return;
    let cancelled = false;
    setReviews(null);
    setError(null);
    getReviews(perfumeId, season)
      .then((r) => !cancelled && setReviews(influencersFirst(r)))
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Recenziile nu au putut fi încărcate.'));
    return () => {
      cancelled = true;
    };
  }, [perfumeId, season]);

  const count = perfume?.ratingCount;
  return (
    <>
      <TopBar title={count == null ? 'Recenzii' : `Recenzii (${count})`} />
      <div className="content">
        {published !== undefined && (
          <p className="notice" role="status">
            Recenzia a fost publicată{published > 0 ? ` · +${published} XP` : ''}
          </p>
        )}
        <RewardExtras rewards={rewards} />
        {perfume && (
          <div className="reviews-summary">
            <span className="score big">{formatScore(perfume.ratingScore)}</span>
            <Stars value={perfume.ratingScore} />
            <small className="muted push-right">scor mediu comunitate</small>
          </div>
        )}

        <div className="chips scroll" role="group" aria-label="Filtru sezon">
          <button type="button" className="chip" aria-pressed={!season} onClick={() => setSeason(undefined)}>
            Toate
          </button>
          {SEASONS.map((s) => (
            <button key={s} type="button" className="chip" aria-pressed={season === s} onClick={() => setSeason(s)}>
              {SEASON_LABELS[s]}
            </button>
          ))}
        </div>

        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!reviews && !error && <Spinner />}
        {reviews && reviews.length === 0 && (
          <p className="empty-state">Nu există încă recenzii{season ? ` pentru ${SEASON_LABELS[season].toLowerCase()}` : ''}.</p>
        )}
        {reviews && (
          <ul className="reviews">
            {reviews.map((review) => (
              <ReviewCard
                key={review.id}
                review={review}
                viewerId={user?.id}
                isAdmin={user?.role === 'ADMIN'}
                onHidden={() => setReviews((current) => current?.filter((r) => r.id !== review.id) ?? null)}
              />
            ))}
          </ul>
        )}
      </div>
      {perfumeId && (
        <Link to={`/perfumes/${perfumeId}/reviews/new`} className="fab-pill">
          + Recenzie
        </Link>
      )}
    </>
  );
}

interface CardProps {
  review: Review;
  viewerId?: number;
  isAdmin: boolean;
  onHidden: () => void;
}

function ReviewCard({ review, viewerId, isAdmin, onHidden }: CardProps) {
  const [error, setError] = useState<string | null>(null);
  const hide = async () => {
    try {
      await moderate('REVIEW', review.id, 'hide');
      onHidden();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Operația a eșuat.');
    }
  };
  const details = [`Longevitate ${LONGEVITY_LABELS[review.longevity] ?? ''}`, review.seasons.map((s) => SEASON_LABELS[s]).join(', ')]
    .filter(Boolean)
    .join(' · ');
  return (
    <li className="review-card">
      <div className="review-head">
        <Avatar name={review.author.displayName} avatar={review.author.avatar} />
        <div className="review-author">
          <strong>
            {review.author.displayName}
            {review.author.influencer && <span className="tag">Influencer</span>}
          </strong>
          <small className="muted">
            {review.author.level != null ? `Nivel ${review.author.level} · ` : ''}
            {formatDate(review.createdAt)}
          </small>
        </div>
        <Stars value={review.rating} />
      </div>
      <small className="muted">{details}</small>
      <div className="review-body">
        {review.body && <p>{review.body}</p>}
        {review.photoUrl && <img src={review.photoUrl} alt="Poza reală a parfumului" loading="lazy" />}
      </div>
      <div className="review-actions">
        {isAdmin ? (
          <button type="button" className="link-button small danger" onClick={hide}>
            Ascunde (moderare)
          </button>
        ) : (
          review.author.id !== viewerId && <ReportButton target="REVIEW" id={review.id} />
        )}
        {error && (
          <small className="field-error" role="alert">
            {error}
          </small>
        )}
      </div>
    </li>
  );
}

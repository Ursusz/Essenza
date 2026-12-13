import { FormEvent, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { getPerfume } from '../api/perfumes';
import { publishReview } from '../api/reviews';
import type { PerfumeDetail, Season } from '../api/types';
import { SEASONS } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Stars } from '../components/Stars';
import { GalleryButton } from '../components/GalleryButton';
import { LONGEVITY_LABELS, SEASON_LABELS } from '../lib/format';

/** Text length that earns the REVIEW_TEXT bonus (design report, Table 3.3). */
export const BONUS_TEXT_LENGTH = 80;
export const MAX_TEXT_LENGTH = 2000;

/** S07 Scrie recenzie (F-M04): rating, longevity, seasons, text and a real photo. */
export default function WriteReviewPage() {
  const { perfumeId } = useParams();
  const navigate = useNavigate();
  const [perfume, setPerfume] = useState<PerfumeDetail | null>(null);
  const [rating, setRating] = useState(0);
  const [longevity, setLongevity] = useState(0);
  const [seasons, setSeasons] = useState<Season[]>([]);
  const [body, setBody] = useState('');
  const [photo, setPhoto] = useState<Blob | null>(null);
  const [preview, setPreview] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (perfumeId) getPerfume(perfumeId).then(setPerfume).catch(() => setPerfume(null));
  }, [perfumeId]);

  useEffect(() => {
    if (!photo) {
      setPreview(null);
      return;
    }
    const url = URL.createObjectURL(photo);
    setPreview(url);
    return () => URL.revokeObjectURL(url);
  }, [photo]);

  const toggleSeason = (season: Season) =>
    setSeasons((current) => (current.includes(season) ? current.filter((s) => s !== season) : [...current, season]));

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!perfumeId || !rating || !longevity) return;
    setBusy(true);
    setError(null);
    try {
      const created = await publishReview(perfumeId, { rating, longevity, seasons, body: body.trim() }, photo);
      navigate(`/perfumes/${perfumeId}/reviews`, { replace: true, state: { xpAwarded: created.xpAwarded } });
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) setError('Ai scris deja o recenzie pentru acest parfum.');
      else setError(err instanceof ApiError ? err.message : 'Recenzia nu a putut fi publicată.');
      setBusy(false);
    }
  };

  const textLength = body.trim().length;
  return (
    <>
      <TopBar title="Scrie recenzie" />
      <form className="content review-form" onSubmit={submit}>
        {perfume && (
          <strong>
            {perfume.name} · {perfume.brand}
          </strong>
        )}

        <fieldset>
          <legend>Evaluare</legend>
          <Stars value={rating} onChange={setRating} size="large" />
        </fieldset>

        <fieldset>
          <legend>Longevitate</legend>
          <div className="chips segmented">
            {[1, 2, 3, 4, 5].map((step) => (
              <button key={step} type="button" className="chip" aria-pressed={longevity === step} onClick={() => setLongevity(step)}>
                {LONGEVITY_LABELS[step]}
              </button>
            ))}
          </div>
        </fieldset>

        <fieldset>
          <legend>Sezon potrivit</legend>
          <div className="chips">
            {SEASONS.map((season) => (
              <button key={season} type="button" className="chip" aria-pressed={seasons.includes(season)} onClick={() => toggleSeason(season)}>
                {SEASON_LABELS[season]}
              </button>
            ))}
          </div>
        </fieldset>

        <fieldset>
          <legend>Părerea ta</legend>
          <div className="textarea-box">
            <textarea
              className="input"
              rows={5}
              maxLength={MAX_TEXT_LENGTH}
              placeholder="Descrie cum miroase pe piele..."
              value={body}
              onChange={(e) => setBody(e.target.value)}
              aria-label="Părerea ta"
            />
            <small className={textLength >= BONUS_TEXT_LENGTH ? 'counter done' : 'counter'}>
              {textLength >= BONUS_TEXT_LENGTH
                ? '✓ bonus text'
                : `${textLength} / ${BONUS_TEXT_LENGTH} car. pentru bonus`}
            </small>
          </div>
        </fieldset>

        <div className="photo-pick">
          {preview ? (
            <>
              <img src={preview} alt="Poza aleasă" />
              <button type="button" className="link-button" onClick={() => setPhoto(null)}>
                Șterge poza
              </button>
            </>
          ) : (
            <GalleryButton className="dashed-button" onPhoto={setPhoto} onError={setError}>
              + Poză reală
            </GalleryButton>
          )}
        </div>

        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        <div className="actions">
          <button type="submit" className="btn primary" disabled={busy || !rating || !longevity}>
            {busy ? 'Se publică…' : 'Publică recenzia'}
          </button>
          <small className="muted center">Poți câștiga până la +35 XP</small>
        </div>
      </form>
    </>
  );
}

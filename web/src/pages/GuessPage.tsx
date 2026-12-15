import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { getGuess, playGuess } from '../api/engage';
import type { Guess, GuessResult } from '../api/types';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { loginPath } from '../auth/RequireAuth';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { PerfumeRow } from '../components/PerfumeRow';
import { RewardExtras } from '../components/RewardNotice';

/** "Ghicește parfumul": one puzzle a day, the same for everyone; the notes and the year are the clues. */
export default function GuessPage() {
  const { isMember } = useAuth();
  const location = useLocation();
  const [guess, setGuess] = useState<Guess | null>(null);
  const [result, setResult] = useState<GuessResult | null>(null);
  const [busy, setBusy] = useState(false);
  const [copied, setCopied] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getGuess()
      .then(setGuess)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Jocul zilei nu a putut fi încărcat.'));
  }, []);

  const choose = async (perfumeId: number) => {
    if (!guess) return;
    setBusy(true);
    setError(null);
    try {
      const played = await playGuess(perfumeId);
      setResult(played);
      setGuess({
        ...guess,
        attempt: { chosenId: perfumeId, correct: played.correct, answerId: played.answer.id },
        stats: { played: guess.stats.played + 1, wins: guess.stats.wins + (played.correct ? 1 : 0) },
      });
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Răspunsul nu a putut fi trimis.');
    } finally {
      setBusy(false);
    }
  };

  const share = async () => {
    if (!guess?.attempt) return;
    const text = `ESSENZA · Ghicește parfumul #${guess.number}: ${guess.attempt.correct ? '✅ ghicit' : '❌ ratat'} · ${guess.stats.wins}/${guess.stats.played} câștigate`;
    try {
      if (navigator.share) await navigator.share({ text });
      else {
        await navigator.clipboard.writeText(text);
        setCopied(true);
      }
    } catch {
      // The member closed the share sheet.
    }
  };

  const attempt = guess?.attempt;
  return (
    <>
      <TopBar title="Ghicește parfumul" />
      <div className="content">
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!guess && !error && <Spinner />}
        {guess && (
          <>
            <section className="guess-clues">
              <small className="muted">Jocul zilei #{guess.number}</small>
              <h2>Ce parfum are aceste note?</h2>
              <dl className="pyramid">
                <div>
                  <dt>Vârf</dt>
                  <dd>{guess.clues.top.join(', ') || '–'}</dd>
                </div>
                <div>
                  <dt>Mijloc</dt>
                  <dd>{guess.clues.middle.join(', ') || '–'}</dd>
                </div>
                <div>
                  <dt>Bază</dt>
                  <dd>{guess.clues.base.join(', ') || '–'}</dd>
                </div>
              </dl>
              {(guess.clues.releaseYear || guess.clues.concentration) && (
                <small className="muted">
                  {[guess.clues.releaseYear && `Lansat în ${guess.clues.releaseYear}`, guess.clues.concentration]
                    .filter(Boolean)
                    .join(', ')}
                </small>
              )}
            </section>

            {attempt && (
              <p className={attempt.correct ? 'notice' : 'error-banner'} role="status">
                {attempt.correct ? 'Ai ghicit! Revino mâine pentru un parfum nou.' : 'Nu de data asta. Răspunsul e marcat mai jos.'}
                {result && result.rewards.xpAwarded > 0 ? ` +${result.rewards.xpAwarded} XP` : ''}
              </p>
            )}
            {result && <RewardExtras rewards={{ ...result.rewards, progress: null }} />}

            <div className="list guess-options">
              {guess.options.map((option) => {
                const state = !attempt
                  ? ''
                  : option.id === attempt.answerId
                    ? ' answer'
                    : option.id === attempt.chosenId
                      ? ' wrong'
                      : ' dim';
                return isMember || attempt ? (
                  <div key={option.id} className={`guess-option${state}`}>
                    <PerfumeRow
                      perfume={option}
                      onClick={attempt ? undefined : () => choose(option.id)}
                      to={attempt ? `/perfumes/${option.id}` : undefined}
                      disabled={busy}
                    />
                  </div>
                ) : (
                  <div key={option.id} className="guess-option">
                    <PerfumeRow perfume={option} to={loginPath(location.pathname)} />
                  </div>
                );
              })}
            </div>
            {!isMember && <small className="muted center">Autentifică-te ca să răspunzi și să câștigi XP.</small>}

            {attempt && (
              <div className="actions">
                <button type="button" className="btn" onClick={share}>
                  {copied ? 'Copiat!' : 'Trimite rezultatul'}
                </button>
                <small className="muted center">
                  {guess.stats.wins} ghicite din {guess.stats.played} jucate · <Link to="/hunt">Vânătoarea săptămânii</Link>
                </small>
              </div>
            )}
          </>
        )}
      </div>
    </>
  );
}

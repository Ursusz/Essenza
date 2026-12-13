import { useEffect, useState } from 'react';
import { getQuests } from '../api/gamification';
import type { Quest } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';

/** S17 Misiuni (F-M08): read-only; progress comes from the XP events. */
export default function QuestsPage() {
  const [quests, setQuests] = useState<Quest[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getQuests()
      .then(setQuests)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Misiunile nu au putut fi încărcate.'));
  }, []);

  const groups: { period: Quest['period']; title: string; hint: string }[] = [
    { period: 'DAILY', title: 'Zilnice', hint: 'se reiau în fiecare zi la miezul nopții' },
    { period: 'WEEKLY', title: 'Săptămânale', hint: 'se reiau în fiecare luni' },
  ];
  return (
    <>
      <TopBar title="Misiuni" />
      <div className="content">
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!quests && !error && <Spinner />}
        {quests &&
          groups.map((group) => (
            <section key={group.period} className="quest-group">
              <h2 className="section-title">
                {group.title} <small className="muted">· {group.hint}</small>
              </h2>
              <ul className="quests">
                {quests
                  .filter((q) => q.period === group.period)
                  .map((quest) => (
                    <li key={quest.code} className={quest.completedAt ? 'quest done' : 'quest'}>
                      <div className="quest-head">
                        <strong>{quest.title}</strong>
                        <span className="xp">+{quest.rewardXp} XP</span>
                      </div>
                      <span className="bar thick" aria-hidden="true">
                        <span style={{ width: `${(quest.progress / quest.target) * 100}%` }} />
                      </span>
                      <small className="muted">
                        {quest.completedAt ? '✓ Încheiată' : `${quest.progress} / ${quest.target}`}
                      </small>
                    </li>
                  ))}
              </ul>
            </section>
          ))}
      </div>
    </>
  );
}

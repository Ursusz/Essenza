import type { LevelProgress as Progress } from '../api/types';

/** "o scanare", "4 scanări", "20 de scanări" (Romanian takes "de" from 20 on). */
export function scansText(count: number): string {
  if (count === 1) return 'o scanare';
  const lastTwo = count % 100;
  return lastTwo === 0 || lastTwo >= 20 ? `${count} de scanări` : `${count} scanări`;
}

/** Level, XP bar and how many confirmed scans the next level (and its avatar) still needs. */
export function LevelProgress({ level, xp, levelXp, nextLevelXp, scansToNextLevel, nextAvatar }: Progress) {
  const span = Math.max(1, nextLevelXp - levelXp);
  const share = Math.min(1, Math.max(0, (xp - levelXp) / span));
  return (
    <section className="level" aria-label="Nivel">
      <div className="level-line">
        <strong>Nivel {level}</strong>
        <small className="muted">
          {xp} / {nextLevelXp} XP
        </small>
      </div>
      <span className="bar thick" aria-hidden="true">
        <span style={{ width: `${share * 100}%` }} />
      </span>
      <small className="muted">
        Mai ai nevoie de {scansText(scansToNextLevel)} ({nextLevelXp - xp} XP) pentru nivelul {level + 1}
        {nextAvatar ? ` și avatarul ${nextAvatar}` : ''}
      </small>
    </section>
  );
}

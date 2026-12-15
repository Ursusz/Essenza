import { Link } from 'react-router-dom';
import type { Rewards } from '../api/types';
import { LevelProgress } from './LevelProgress';

/**
 * New badges, completed quests and avatars unlocked by a level-up after an action, then the progress
 * towards the next level; the XP line stays with the action's own message.
 */
export function RewardExtras({ rewards }: { rewards?: Partial<Rewards> | null }) {
  const badges = rewards?.newBadges ?? [];
  const quests = rewards?.completedQuests ?? [];
  const avatars = rewards?.unlockedAvatars ?? [];
  const progress = rewards?.progress;
  const highlights = rewards?.highlights ?? [];
  const milestone = highlights.some((h) => h.startsWith('Serie de'));
  const streak = !milestone && rewards?.streak && rewards.streak >= 2 ? rewards.streak : null;
  return (
    <>
      {(badges.length > 0 || quests.length > 0 || avatars.length > 0 || highlights.length > 0 || streak) && (
        <ul className="reward-extras" role="status">
          {streak && <li>🔥 {streak} zile la rând</li>}
          {highlights.map((h) => (
            <li key={`h-${h}`}>✦ {h}</li>
          ))}
          {badges.map((badge) => (
            <li key={`b-${badge}`}>🏅 Insignă nouă: {badge}</li>
          ))}
          {quests.map((quest) => (
            <li key={`q-${quest}`}>🎯 Misiune încheiată: {quest}</li>
          ))}
          {avatars.length > 0 && (
            <li>
              ✨ Nivel nou{rewards?.level ? ` (${rewards.level})` : ''}!{' '}
              {avatars.length === 1 ? 'Avatar deblocat' : 'Avatare deblocate'}: {avatars.join(', ')} ·{' '}
              <Link to="/profile/avatar">Alege avatarul</Link>
            </li>
          )}
        </ul>
      )}
      {progress && <LevelProgress {...progress} />}
    </>
  );
}

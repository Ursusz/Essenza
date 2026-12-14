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
  return (
    <>
      {(badges.length > 0 || quests.length > 0 || avatars.length > 0) && (
        <ul className="reward-extras" role="status">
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

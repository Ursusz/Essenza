import type { Rewards } from '../api/types';

/** New badges and completed quests after an action; the XP line stays with the action's own message. */
export function RewardExtras({ rewards }: { rewards?: Partial<Rewards> | null }) {
  const badges = rewards?.newBadges ?? [];
  const quests = rewards?.completedQuests ?? [];
  if (!badges.length && !quests.length) return null;
  return (
    <ul className="reward-extras" role="status">
      {badges.map((badge) => (
        <li key={`b-${badge}`}>🏅 Insignă nouă: {badge}</li>
      ))}
      {quests.map((quest) => (
        <li key={`q-${quest}`}>🎯 Misiune încheiată: {quest}</li>
      ))}
    </ul>
  );
}

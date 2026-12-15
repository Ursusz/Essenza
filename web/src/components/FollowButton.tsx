import { useState } from 'react';
import { follow, unfollow } from '../api/engage';
import { ApiError } from '../api/client';

/** "Urmărește" / "Urmărit": follows or unfollows a member right away. */
export function FollowButton({ memberId, initial, onChange }: { memberId: number; initial: boolean; onChange?: (following: boolean) => void }) {
  const [following, setFollowing] = useState(initial);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const toggle = async () => {
    setBusy(true);
    setError(null);
    try {
      await (following ? unfollow(memberId) : follow(memberId));
      setFollowing(!following);
      onChange?.(!following);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Nu a mers. Încearcă din nou.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <button
        type="button"
        className={following ? 'btn small' : 'btn small primary'}
        onClick={toggle}
        disabled={busy}
        aria-pressed={following}
      >
        {following ? 'Urmărit' : 'Urmărește'}
      </button>
      {error && (
        <small className="field-error" role="alert">
          {error}
        </small>
      )}
    </>
  );
}

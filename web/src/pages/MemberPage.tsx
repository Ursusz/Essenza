import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getMember } from '../api/engage';
import type { MemberProfile } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { Avatar } from '../components/Avatar';
import { FollowButton } from '../components/FollowButton';
import { ActivityList } from '../components/ActivityList';

/** Another member's public profile: level, what they did lately, and following them. */
export default function MemberPage() {
  const { userId } = useParams();
  const [profile, setProfile] = useState<MemberProfile | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!userId) return;
    setProfile(null);
    getMember(userId)
      .then(setProfile)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Profilul nu a putut fi încărcat.'));
  }, [userId]);

  const m = profile?.member;
  return (
    <>
      <TopBar title={m?.displayName ?? 'Profil'} />
      <div className="content profile">
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!profile && !error && <Spinner />}
        {profile && m && (
          <>
            <div className="profile-head">
              <Avatar name={m.displayName} avatar={m.avatar} size="large" />
              <div className="profile-name">
                <h2>{m.displayName}</h2>
                <small className="muted">
                  Nivel {m.level} · {profile.followers} {profile.followers === 1 ? 'urmăritor' : 'urmăritori'}
                </small>
                {m.influencer && <span className="tag">Influencer</span>}
              </div>
              {profile.me ? (
                <Link className="btn small" to="/profile">
                  Profilul meu
                </Link>
              ) : (
                <FollowButton
                  memberId={m.id}
                  initial={m.following}
                  onChange={(f) => setProfile({ ...profile, followers: profile.followers + (f ? 1 : -1) })}
                />
              )}
            </div>
            <dl className="stats">
              <div>
                <dt>Recenzii</dt>
                <dd>{profile.reviews}</dd>
              </div>
              <div>
                <dt>Scanări</dt>
                <dd>{profile.scans}</dd>
              </div>
              <div>
                <dt>Garderobă</dt>
                <dd>{profile.wardrobe}</dd>
              </div>
              <div>
                <dt>Insigne</dt>
                <dd>{profile.badges}</dd>
              </div>
            </dl>
            <h3 className="section-title">Recent</h3>
            {profile.recent.length ? (
              <ActivityList items={profile.recent} showMember={false} />
            ) : (
              <p className="empty-state">Nicio scanare sau recenzie în ultimele 30 de zile.</p>
            )}
          </>
        )}
      </div>
    </>
  );
}

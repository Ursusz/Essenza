import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getAtlas, getScentProfile } from '../api/engage';
import type { Atlas, ScentProfile } from '../api/types';
import { ApiError } from '../api/client';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';

/** "Nasul tău": the scent profile built from what the member tried, and the notes atlas. */
export default function ScentPage() {
  const [profile, setProfile] = useState<ScentProfile | null>(null);
  const [atlas, setAtlas] = useState<Atlas | null>(null);
  const [open, setOpen] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([getScentProfile(), getAtlas()])
      .then(([p, a]) => {
        setProfile(p);
        setAtlas(a);
      })
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Nu am putut încărca profilul olfactiv.'));
  }, []);

  return (
    <>
      <TopBar title="Nasul tău" />
      <div className="content">
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {(!profile || !atlas) && !error && <Spinner />}
        {profile && (
          <section className="scent-profile">
            <h2 className="section-title">Profilul tău olfactiv</h2>
            {profile.ready ? (
              <>
                <ul className="family-bars">
                  {profile.families.slice(0, 6).map((f) => (
                    <li key={f.family} className={`fam-${f.family.toLowerCase()}`}>
                      <span className="family-name">{f.label}</span>
                      <span className="bar thick" aria-hidden="true">
                        <span style={{ width: `${(f.share / profile.families[0].share) * 100}%` }} />
                      </span>
                      <span className="family-share">{Math.round(f.share * 100)}%</span>
                    </li>
                  ))}
                </ul>
                {profile.topNotes.length > 0 && (
                  <p className="muted">
                    Notele pe care le întâlnești cel mai des: <strong>{profile.topNotes.join(', ')}</strong>
                  </p>
                )}
                <small className="muted">
                  Din {profile.basedOn} parfumuri din garderobă, scanate sau notate. Pe fișa fiecărui parfum vezi cât
                  de bine ți se potrivește.
                </small>
              </>
            ) : (
              <p className="empty-state">
                Adaugă în garderobă sau notează cel puțin 2 parfumuri și îți arătăm ce familii de note îți plac.
              </p>
            )}
          </section>
        )}
        {atlas && (
          <section className="atlas">
            <h2 className="section-title">Atlasul notelor</h2>
            <div className="atlas-total">
              <strong>{atlas.discovered}</strong>
              <span className="muted"> din {atlas.total} note descoperite</span>
              <span className="bar thick" aria-hidden="true">
                <span style={{ width: `${(atlas.discovered / Math.max(1, atlas.total)) * 100}%` }} />
              </span>
            </div>
            <small className="muted">
              Fiecare parfum pe care îl scanezi, îl notezi sau îl ai în garderobă îți descoperă notele. +1 XP pentru
              fiecare notă nouă.
            </small>
            <ul className="atlas-families">
              {atlas.families.map((f) => (
                <li key={f.family} className={`atlas-family fam-${f.family.toLowerCase()}`}>
                  <button
                    type="button"
                    className="atlas-head"
                    aria-expanded={open === f.family}
                    onClick={() => setOpen(open === f.family ? null : f.family)}
                  >
                    <span className="family-dot" aria-hidden="true" />
                    <span className="family-name">{f.label}</span>
                    <span className="family-count">
                      {f.discovered}/{f.total}
                    </span>
                  </button>
                  <span className="bar" aria-hidden="true">
                    <span style={{ width: `${(f.discovered / Math.max(1, f.total)) * 100}%` }} />
                  </span>
                  {open === f.family && (
                    <div className="note-chips">
                      {f.notes.length ? (
                        f.notes.map((n) => (
                          <span key={n} className="note-chip">
                            {n}
                          </span>
                        ))
                      ) : (
                        <small className="muted">Încă nicio notă din această familie.</small>
                      )}
                    </div>
                  )}
                </li>
              ))}
            </ul>
            <Link className="btn" to="/scan">
              Scanează un parfum nou
            </Link>
          </section>
        )}
      </div>
    </>
  );
}

import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getWardrobe, putWardrobeItem, removeWardrobeItem } from '../api/wardrobe';
import type { WardrobeItem, WardrobeStatus } from '../api/types';
import { ApiError } from '../api/client';
import { PerfumeRow } from '../components/PerfumeRow';
import { Spinner } from '../components/Spinner';
import { WARDROBE_TABS } from '../lib/format';

/** S10 Garderoba mea (F-M02): Deținute, Dorite, Testate. */
export default function WardrobePage() {
  const [items, setItems] = useState<WardrobeItem[] | null>(null);
  const [tab, setTab] = useState<WardrobeStatus>('OWNED');
  const [menuFor, setMenuFor] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getWardrobe()
      .then(setItems)
      .catch((e) => setError(e instanceof ApiError ? e.message : 'Garderoba nu a putut fi încărcată.'));
  }, []);

  const move = async (item: WardrobeItem, status: WardrobeStatus) => {
    setMenuFor(null);
    setError(null);
    try {
      const { item: updated } = await putWardrobeItem(item.perfume.id, status);
      setItems((current) => current?.map((i) => (i.perfume.id === updated.perfume.id ? updated : i)) ?? null);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Mutarea a eșuat.');
    }
  };

  const remove = async (item: WardrobeItem) => {
    setMenuFor(null);
    setError(null);
    try {
      await removeWardrobeItem(item.perfume.id);
      setItems((current) => current?.filter((i) => i.perfume.id !== item.perfume.id) ?? null);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Ștergerea a eșuat.');
    }
  };

  const count = (status: WardrobeStatus) => items?.filter((i) => i.status === status).length ?? 0;
  const visible = items?.filter((i) => i.status === tab) ?? [];

  return (
    <>
      <header className="page-header center">
        <h1>Garderoba mea</h1>
      </header>
      <div className="content">
        <div className="chips tabs" role="tablist">
          {WARDROBE_TABS.map((t) => (
            <button
              key={t.status}
              type="button"
              role="tab"
              className="chip"
              aria-selected={tab === t.status}
              onClick={() => {
                setTab(t.status);
                setMenuFor(null);
              }}
            >
              {t.label} ({count(t.status)})
            </button>
          ))}
        </div>

        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!items && !error && <Spinner />}
        {items && visible.length === 0 && (
          <div className="empty-state">
            <p>Nu ai parfumuri aici încă.</p>
            <Link to="/search">Caută un parfum</Link> sau <Link to="/scan">scanează unul</Link>.
          </div>
        )}
        <div className="list">
          {visible.map((item) => (
            <div key={item.perfume.id} className="wardrobe-item">
              <PerfumeRow
                perfume={item.perfume}
                to={`/perfumes/${item.perfume.id}`}
              />
              <button
                type="button"
                className="kebab"
                aria-label={`Opțiuni pentru ${item.perfume.name}`}
                aria-expanded={menuFor === item.perfume.id}
                onClick={() => setMenuFor(menuFor === item.perfume.id ? null : item.perfume.id)}
              >
                ⋮
              </button>
              {menuFor === item.perfume.id && (
                <div className="menu" role="menu">
                  {WARDROBE_TABS.filter((t) => t.status !== item.status).map((t) => (
                    <button key={t.status} type="button" role="menuitem" onClick={() => move(item, t.status)}>
                      Mută la {t.label}
                    </button>
                  ))}
                  <button type="button" role="menuitem" className="danger" onClick={() => remove(item)}>
                    Șterge din garderobă
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>
      </div>
      <Link to="/search" className="fab" aria-label="Adaugă parfum">
        +
      </Link>
    </>
  );
}

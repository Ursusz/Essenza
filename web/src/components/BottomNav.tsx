import { NavLink } from 'react-router-dom';

const TABS = [
  { to: '/', label: 'Acasă', end: true },
  { to: '/articles', label: 'Articole', end: false },
  { to: '/wardrobe', label: 'Garderobă', end: false },
  { to: '/profile', label: 'Profil', end: false },
];

/** Bottom navigation of the mobile-first layout (design report, 5.1). */
export function BottomNav() {
  return (
    <nav className="bottom-nav" aria-label="Navigare principală">
      {TABS.map((tab) => (
        <NavLink key={tab.to} to={tab.to} end={tab.end} className={({ isActive }) => (isActive ? 'active' : undefined)}>
          <span className="dot" aria-hidden="true" />
          {tab.label}
        </NavLink>
      ))}
    </nav>
  );
}

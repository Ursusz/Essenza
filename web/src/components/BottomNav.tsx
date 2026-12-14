import { NavLink, useLocation } from 'react-router-dom';
import { CSSProperties } from 'react';
import { Icon, IconName } from './Icon';
import { badgeText, useNotifications } from '../notifications/NotificationsContext';

const TABS: { to: string; label: string; icon: IconName; end: boolean }[] = [
  { to: '/', label: 'Acasă', icon: 'home', end: true },
  { to: '/articles', label: 'Articole', icon: 'articles', end: false },
  { to: '/wardrobe', label: 'Garderobă', icon: 'wardrobe', end: false },
  { to: '/profile', label: 'Profil', icon: 'person', end: false },
];

/** Floating glass tab bar; the lens slides to the active tab (design report, 5.1). */
export function BottomNav() {
  const { pathname } = useLocation();
  const { unread } = useNotifications();
  const active = TABS.findIndex((t) => (t.end ? pathname === t.to : pathname.startsWith(t.to)));
  return (
    <nav className="bottom-nav" aria-label="Navigare principală">
      {active >= 0 && <span className="tab-lens" style={{ '--i': active } as CSSProperties} aria-hidden="true" />}
      {TABS.map((tab) => (
        <NavLink key={tab.to} to={tab.to} end={tab.end} className={({ isActive }) => (isActive ? 'active' : undefined)}>
          <Icon name={tab.icon} size={24} />
          {tab.label}
          {tab.to === '/profile' && unread > 0 && (
            <span className="nav-badge" title={`${unread} notificări necitite`}>
              {badgeText(unread)}
            </span>
          )}
        </NavLink>
      ))}
    </nav>
  );
}

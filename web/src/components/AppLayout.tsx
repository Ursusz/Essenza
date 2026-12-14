import { Outlet, useLocation } from 'react-router-dom';
import { BottomNav } from './BottomNav';
import { Ambient } from './Ambient';

/** Screens reachable from the bottom navigation. */
export function TabLayout() {
  const { pathname } = useLocation();
  return (
    <div className="screen with-nav">
      <Ambient />
      <main className="content page" key={pathname}>
        <Outlet />
      </main>
      <BottomNav />
    </div>
  );
}

/** Full-screen flows (scan, results, forms), with a back arrow instead of the navigation. */
export function FlowLayout() {
  const { pathname } = useLocation();
  return (
    <div className="screen">
      <Ambient />
      <div className="page" key={pathname}>
        <Outlet />
      </div>
    </div>
  );
}

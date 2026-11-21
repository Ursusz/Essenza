import { Outlet } from 'react-router-dom';
import { BottomNav } from './BottomNav';

/** Screens reachable from the bottom navigation. */
export function TabLayout() {
  return (
    <div className="screen with-nav">
      <main className="content">
        <Outlet />
      </main>
      <BottomNav />
    </div>
  );
}

/** Full-screen flows (scan, results, forms), with a back arrow instead of the navigation. */
export function FlowLayout() {
  return (
    <div className="screen">
      <Outlet />
    </div>
  );
}

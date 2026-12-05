import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { FlowLayout, TabLayout } from './components/AppLayout';
import HomePage from './pages/HomePage';
import ScanPage from './pages/ScanPage';
import ScanResultPage from './pages/ScanResultPage';
import ComingSoonPage from './pages/ComingSoonPage';
import PerfumePage from './pages/PerfumePage';
import SearchPage from './pages/SearchPage';

export function AppRoutes() {
  return (
    <Routes>
      <Route element={<TabLayout />}>
        <Route index element={<HomePage />} />
        <Route path="articles" element={<ComingSoonPage title="Articole" />} />
        <Route path="wardrobe" element={<ComingSoonPage title="Garderoba mea" />} />
        <Route path="profile" element={<ComingSoonPage title="Profil" />} />
      </Route>
      <Route element={<FlowLayout />}>
        <Route path="scan" element={<ScanPage />} />
        <Route path="scan/:scanId" element={<ScanResultPage />} />
        <Route path="search" element={<SearchPage />} />
        <Route path="perfumes/:perfumeId" element={<PerfumePage />} />
        <Route path="perfumes/:perfumeId/reviews" element={<ComingSoonPage title="Recenzii" withBack />} />
        <Route path="perfumes/:perfumeId/reviews/new" element={<ComingSoonPage title="Scrie recenzie" withBack />} />
        <Route path="perfumes/:perfumeId/authenticity" element={<ComingSoonPage title="Verificare autenticitate" withBack />} />
        <Route path="leaderboard" element={<ComingSoonPage title="Clasament" withBack />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <AppRoutes />
    </BrowserRouter>
  );
}

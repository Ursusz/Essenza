import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { FlowLayout, TabLayout } from './components/AppLayout';
import { AuthProvider } from './auth/AuthContext';
import { RequireAuth } from './auth/RequireAuth';
import HomePage from './pages/HomePage';
import ScanPage from './pages/ScanPage';
import ScanResultPage from './pages/ScanResultPage';
import ComingSoonPage from './pages/ComingSoonPage';
import PerfumePage from './pages/PerfumePage';
import SearchPage from './pages/SearchPage';
import LoginPage from './pages/LoginPage';
import ProfilePage from './pages/ProfilePage';
import ReviewsPage from './pages/ReviewsPage';
import WriteReviewPage from './pages/WriteReviewPage';
import WardrobePage from './pages/WardrobePage';

/** S01–S06, S13–S15 are public; S07–S12 and S17 need an account (design report, 5.1). */
export function AppRoutes() {
  return (
    <Routes>
      <Route element={<TabLayout />}>
        <Route index element={<HomePage />} />
        <Route path="articles" element={<ComingSoonPage title="Articole" />} />
        <Route path="wardrobe" element={<RequireAuth><WardrobePage /></RequireAuth>} />
        <Route path="profile" element={<RequireAuth><ProfilePage /></RequireAuth>} />
      </Route>
      <Route element={<FlowLayout />}>
        <Route path="login" element={<LoginPage />} />
        <Route path="scan" element={<ScanPage />} />
        <Route path="scan/:scanId" element={<ScanResultPage />} />
        <Route path="search" element={<SearchPage />} />
        <Route path="perfumes/:perfumeId" element={<PerfumePage />} />
        <Route path="perfumes/:perfumeId/reviews" element={<ReviewsPage />} />
        <Route
          path="perfumes/:perfumeId/reviews/new"
          element={<RequireAuth><WriteReviewPage /></RequireAuth>}
        />
        <Route
          path="perfumes/:perfumeId/authenticity"
          element={<RequireAuth><ComingSoonPage title="Verificare autenticitate" withBack /></RequireAuth>}
        />
        <Route path="leaderboard" element={<RequireAuth><ComingSoonPage title="Clasament" withBack /></RequireAuth>} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </AuthProvider>
  );
}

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
import PerfumeRequestPage from './pages/PerfumeRequestPage';
import MyPerfumeRequestsPage from './pages/MyPerfumeRequestsPage';
import AdminPerfumeRequestsPage from './pages/AdminPerfumeRequestsPage';
import { RequireAdmin } from './auth/RequireAdmin';
import LeaderboardPage from './pages/LeaderboardPage';
import QuestsPage from './pages/QuestsPage';
import ArticlesPage from './pages/ArticlesPage';
import ArticlePage from './pages/ArticlePage';
import WriteArticlePage from './pages/WriteArticlePage';
import AdminPage from './pages/AdminPage';
import AdminModerationPage from './pages/AdminModerationPage';
import NotificationsPage from './pages/NotificationsPage';
import AvatarPage from './pages/AvatarPage';
import ScentPage from './pages/ScentPage';
import HuntPage from './pages/HuntPage';
import GuessPage from './pages/GuessPage';
import FriendsPage from './pages/FriendsPage';
import MemberPage from './pages/MemberPage';
import { NotificationsProvider } from './notifications/NotificationsContext';

/** S01–S06, S13–S15 are public; S07–S12, S16 and S17 need an account (design report, 5.1). */
export function AppRoutes() {
  return (
    <NotificationsProvider>
      <Routes>
        <Route element={<TabLayout />}>
          <Route index element={<HomePage />} />
          <Route path="articles" element={<ArticlesPage />} />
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
          <Route path="leaderboard" element={<RequireAuth><LeaderboardPage /></RequireAuth>} />
          <Route path="quests" element={<RequireAuth><QuestsPage /></RequireAuth>} />
          <Route path="profile/avatar" element={<RequireAuth><AvatarPage /></RequireAuth>} />
          <Route path="profile/scent" element={<RequireAuth><ScentPage /></RequireAuth>} />
          <Route path="hunt" element={<HuntPage />} />
          <Route path="guess" element={<GuessPage />} />
          <Route path="friends" element={<RequireAuth><FriendsPage /></RequireAuth>} />
          <Route path="users/:userId" element={<RequireAuth><MemberPage /></RequireAuth>} />
          <Route path="articles/new" element={<RequireAuth><WriteArticlePage /></RequireAuth>} />
          <Route path="articles/:articleId" element={<ArticlePage />} />
          <Route path="articles/:articleId/edit" element={<RequireAuth><WriteArticlePage /></RequireAuth>} />
          <Route path="admin" element={<RequireAdmin><AdminPage /></RequireAdmin>} />
          <Route path="admin/moderation" element={<RequireAdmin><AdminModerationPage /></RequireAdmin>} />
          <Route path="notifications" element={<RequireAuth><NotificationsPage /></RequireAuth>} />
          <Route path="perfume-requests" element={<RequireAuth><MyPerfumeRequestsPage /></RequireAuth>} />
          <Route path="perfume-requests/new" element={<RequireAuth><PerfumeRequestPage /></RequireAuth>} />
          <Route path="admin/perfume-requests" element={<RequireAdmin><AdminPerfumeRequestsPage /></RequireAdmin>} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </NotificationsProvider>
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

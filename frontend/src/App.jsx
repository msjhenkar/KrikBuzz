import { Navigate, Route, Routes } from 'react-router-dom'
import { AdminLayout } from './components/admin/AdminLayout'
import { AppShell } from './components/layout/AppShell'
import { AdminAccountPage } from './pages/admin/AdminAccountPage'
import { AdminMonitorPage } from './pages/admin/AdminMonitorPage'
import { AdminOverviewPage } from './pages/admin/AdminOverviewPage'
import { AdminScoringPage } from './pages/admin/AdminScoringPage'
import { AdminSimulationPage } from './pages/admin/AdminSimulationPage'
import { AuthPage } from './pages/AuthPage'
import { HomePage } from './pages/HomePage'
import { MatchCentrePage } from './pages/MatchCentrePage'
import { MatchesPage } from './pages/MatchesPage'

export default function App() {
  return (
    <Routes>
      {/* Standalone Admin Console (completely separate shell from fan site) */}
      <Route path="/admin/login" element={<Navigate to="/login" replace />} />
      <Route path="/admin" element={<AdminLayout />}>
        <Route index element={<AdminOverviewPage />} />
        <Route path="scoring" element={<AdminScoringPage />} />
        <Route path="simulation" element={<AdminSimulationPage />} />
        <Route path="monitor" element={<AdminMonitorPage />} />
        <Route path="account" element={<AdminAccountPage />} />
      </Route>

      {/* Public Fan Application */}
      <Route
        path="/*"
        element={
          <AppShell>
            <Routes>
              <Route path="/" element={<HomePage />} />
              <Route path="/matches" element={<MatchesPage />} />
              <Route path="/matches/:publicId" element={<MatchCentrePage />} />
              <Route path="/predictions" element={<Navigate to="/matches/demo?tab=predictions" replace />} />
              <Route path="/leaderboard" element={<Navigate to="/matches/demo?tab=leaderboard" replace />} />
              <Route path="/login" element={<AuthPage mode="login" />} />
              <Route path="/signup" element={<AuthPage mode="signup" />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </AppShell>
        }
      />
    </Routes>
  )
}

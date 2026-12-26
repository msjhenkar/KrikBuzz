import { Navigate, Route, Routes } from 'react-router-dom'
import { AppShell } from './components/layout/AppShell'
import { AuthPage } from './pages/AuthPage'
import { HomePage } from './pages/HomePage'
import { MatchCentrePage } from './pages/MatchCentrePage'
import { MatchesPage } from './pages/MatchesPage'

export default function App() {
  return (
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
  )
}

import { Navigate, Route, Routes } from 'react-router-dom'
import { ProtectedRoute } from './components/ProtectedRoute'
import { AppLayout } from './layouts/AppLayout'
import { ChangePasswordPage } from './pages/ChangePasswordPage'
import { CleaningPage } from './pages/CleaningPage'
import { CookingPage } from './pages/CookingPage'
import { DashboardPage } from './pages/DashboardPage'
import { FoodPage } from './pages/FoodPage'
import { HistoryPage } from './pages/HistoryPage'
import { LoginPage } from './pages/LoginPage'
import { MembersPage } from './pages/MembersPage'
import { NotificationsPage } from './pages/NotificationsPage'
import { ProfilePage } from './pages/ProfilePage'

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      <Route
        element={
          <ProtectedRoute>
            <AppLayout />
          </ProtectedRoute>
        }
      >
        <Route path="/" element={<DashboardPage />} />
        <Route path="/cooking" element={<CookingPage />} />
        <Route path="/cleaning" element={<CleaningPage />} />
        <Route path="/food" element={<FoodPage />} />
        <Route
          path="/members"
          element={
            <ProtectedRoute requiredRole="ADMIN">
              <MembersPage />
            </ProtectedRoute>
          }
        />
        <Route path="/notifications" element={<NotificationsPage />} />
        <Route path="/history" element={<HistoryPage />} />
        <Route path="/profile" element={<ProfilePage />} />
        <Route path="/account/password" element={<ChangePasswordPage />} />
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}

export default App

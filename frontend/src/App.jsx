import { Suspense, lazy } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { ToastProvider } from './contexts/ToastContext';
import { AuthProvider } from './contexts/AuthContext';
import PublicLayout from './components/layouts/PublicLayout';
import AdminLayout from './components/layouts/AdminLayout';
import ProtectedRoute from './components/common/ProtectedRoute';
import BrandIntroOverlay from './components/common/BrandIntroOverlay';
import { LoadingState } from './components/common/StatusStates';

import HomePage from './pages/HomePage';
import AuthPage from './pages/AuthPage';

// Lazy-load các route nặng & trang quản trị (giảm bundle ban đầu cho Guest/Student)
const ResetPasswordPage = lazy(() => import('./pages/ResetPasswordPage'));
const ExamRoomPage = lazy(() => import('./pages/ExamRoomPage'));
const ExamResultPage = lazy(() => import('./pages/ExamResultPage'));
const HistoryPage = lazy(() => import('./pages/HistoryPage'));
const ProfilePage = lazy(() => import('./pages/ProfilePage'));
const ProgressPage = lazy(() => import('./pages/ProgressPage'));
const LeaderboardPage = lazy(() => import('./pages/LeaderboardPage'));

const AdminLoginPage = lazy(() => import('./pages/admin/AdminLoginPage'));
const AdminDashboardPage = lazy(() => import('./pages/admin/AdminDashboardPage'));
const AdminQuestionsPage = lazy(() => import('./pages/admin/AdminQuestionsPage'));
const AdminExamsPage = lazy(() => import('./pages/admin/AdminExamsPage'));
const AdminSpeakingWritingPage = lazy(() => import('./pages/admin/AdminSpeakingWritingPage'));
const AdminUsersPage = lazy(() => import('./pages/admin/AdminUsersPage'));
const AdminCategoriesPage = lazy(() => import('./pages/admin/AdminCategoriesPage'));
const AdminStimulusMediaPage = lazy(() => import('./pages/admin/AdminStimulusMediaPage'));
const AdminImportExportPage = lazy(() => import('./pages/admin/AdminImportExportPage'));

export default function App() {
  return (
    <ToastProvider>
      <AuthProvider>
        <BrowserRouter>
          <BrandIntroOverlay />
          <Suspense
            fallback={
              <div className="flex min-h-[60vh] items-center justify-center px-4">
                <LoadingState label="Đang tải giao diện..." />
              </div>
            }
          >
            <Routes>
            {/* Guest & Student Routes */}
            <Route element={<PublicLayout />}>
              <Route path="/" element={<HomePage />} />
              <Route path="/login" element={<AuthPage initialMode="login" />} />
              <Route path="/register" element={<AuthPage initialMode="register" />} />
              <Route path="/forgot-password" element={<AuthPage initialMode="forgot" />} />
              <Route path="/reset-password" element={<ResetPasswordPage />} />
              <Route path="/exams/:id" element={<ExamRoomPage />} />
              <Route path="/result" element={<ExamResultPage />} />
              <Route path="/leaderboard" element={<LeaderboardPage />} />

              <Route
                path="/history"
                element={
                  <ProtectedRoute>
                    <HistoryPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/profile"
                element={
                  <ProtectedRoute>
                    <ProfilePage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/progress"
                element={
                  <ProtectedRoute>
                    <ProgressPage />
                  </ProtectedRoute>
                }
              />
            </Route>

            {/* Admin Auth Route */}
            <Route path="/admin/login" element={<AdminLoginPage />} />

            {/* Admin Console Routes */}
            <Route
              path="/admin"
              element={
                <ProtectedRoute requiredRole="ADMIN">
                  <AdminLayout />
                </ProtectedRoute>
              }
            >
              <Route index element={<AdminDashboardPage />} />
              <Route path="questions" element={<AdminQuestionsPage />} />
              <Route path="exams" element={<AdminExamsPage />} />
              <Route path="speaking-writing" element={<AdminSpeakingWritingPage />} />
              <Route path="categories" element={<AdminCategoriesPage />} />
              <Route path="stimuli" element={<AdminStimulusMediaPage />} />
              <Route path="stimuli-media" element={<AdminStimulusMediaPage />} />
              <Route path="media" element={<AdminStimulusMediaPage />} />
              <Route path="users" element={<AdminUsersPage />} />
              <Route path="import-export" element={<AdminImportExportPage />} />
            </Route>

            {/* Legacy / fallback redirects */}
            <Route path="/index.html" element={<Navigate to="/" replace />} />
            <Route path="/admin.html" element={<Navigate to="/admin" replace />} />
            <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </Suspense>
        </BrowserRouter>
      </AuthProvider>
    </ToastProvider>
  );
}

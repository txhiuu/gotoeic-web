import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { ArrowLeft, LogOut, ShieldAlert } from 'lucide-react';
import { useAuth } from '../../contexts/AuthContext';
import { LoadingState } from './StatusStates';

function AdminForbiddenView({ currentUser, requestedPath, onSwitchAdmin }) {
  const [switching, setSwitching] = useState(false);

  const handleSwitch = async () => {
    setSwitching(true);
    try {
      await onSwitchAdmin();
    } finally {
      setSwitching(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#f5f6fb] px-4 py-12">
      <div className="w-full max-w-lg rounded-xl border border-rose-200 bg-white p-8 text-center">
        <div className="mx-auto grid h-12 w-12 place-items-center rounded-lg bg-rose-50 text-rose-600">
          <ShieldAlert className="h-6 w-6" />
        </div>

        <p className="mt-4 text-xs font-bold uppercase tracking-wide text-rose-700">
          Không có quyền truy cập (403)
        </p>

        <h1 className="mt-2 text-xl font-bold text-[#111936]">
          Khu vực dành riêng cho Quản trị viên
        </h1>
        <p className="mt-2 text-sm leading-relaxed text-[#5c6580]">
          Trang này yêu cầu tài khoản có quyền <strong className="text-[#16204f]">Quản trị viên</strong>. Vui lòng quay lại trang học viên hoặc chuyển tài khoản.
        </p>

        <div className="mt-5 rounded-lg border border-slate-200 bg-slate-50 px-4 py-3 text-left text-xs text-slate-600">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span>
              Tài khoản:{' '}
              <strong className="text-slate-900">{currentUser?.fullName || currentUser?.email}</strong>
            </span>
            <span className="rounded bg-slate-200 px-2 py-0.5 text-[11px] font-semibold text-slate-700">
              {currentUser?.role || 'STUDENT'}
            </span>
          </div>
          {currentUser?.email && (
            <p className="mt-1 text-[11px] text-slate-500">{currentUser.email}</p>
          )}
        </div>

        <div className="mt-6 flex flex-col gap-2.5 sm:flex-row sm:justify-center">
          <Link
            to="/"
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-[#16204f] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#0f1738]"
          >
            <ArrowLeft className="h-4 w-4" /> Về trang chủ
          </Link>
          <button
            type="button"
            disabled={switching}
            onClick={handleSwitch}
            className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 disabled:opacity-60"
          >
            <LogOut className="h-4 w-4" />
            {switching ? 'Đang đăng xuất...' : 'Đăng nhập tài khoản Admin'}
          </button>
        </div>
      </div>
    </div>
  );
}

export default function ProtectedRoute({ children, requiredRole = null }) {
  const { currentUser, authLoading, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  if (authLoading) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-16">
        <LoadingState label="Đang kiểm tra phiên đăng nhập..." />
      </div>
    );
  }

  if (!currentUser) {
    const target = requiredRole === 'ADMIN' ? '/admin/login' : '/login';
    return <Navigate to={target} state={{ from: location.pathname }} replace />;
  }

  if (requiredRole && currentUser.role !== requiredRole) {
    if (requiredRole === 'ADMIN') {
      return (
        <AdminForbiddenView
          currentUser={currentUser}
          requestedPath={location.pathname}
          onSwitchAdmin={async () => {
            await logout();
            navigate('/admin/login', { state: { from: location.pathname }, replace: true });
          }}
        />
      );
    }
    return <Navigate to="/" replace />;
  }

  return children;
}

import { useState } from 'react';
import { Link, Outlet, useNavigate } from 'react-router-dom';
import {
  Menu,
  X,
  ChevronDown,
  Headphones,
  Mic,
  BookOpen,
  PenTool,
  User,
  Clock,
  TrendingUp,
  LogOut,
  Shield,
} from 'lucide-react';
import { useAuth } from '../../contexts/AuthContext';
import { useToast } from '../../contexts/ToastContext';
import BrandMark from '../common/BrandMark';
import ConfirmModal from '../common/ConfirmModal';

export default function PublicLayout() {
  const { currentUser, isAdmin, logout } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [mobileOpen, setMobileOpen] = useState(false);
  const [practiceMenuOpen, setPracticeMenuOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [logoutConfirmOpen, setLogoutConfirmOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const scrollToHomeSection = (sectionId, skillKey) => {
    setMobileOpen(false);
    setPracticeMenuOpen(false);
    const params = new URLSearchParams();
    if (sectionId) params.set('section', sectionId);
    if (skillKey) params.set('skill', skillKey);
    const search = params.toString();
    navigate(`/${search ? `?${search}` : ''}`);
  };

  const handleLogout = () => {
    setUserMenuOpen(false);
    setMobileOpen(false);
    setLogoutConfirmOpen(true);
  };

  const confirmLogout = async () => {
    setLoggingOut(true);
    try {
      await logout();
      setLogoutConfirmOpen(false);
      showToast('Đã đăng xuất', 'Hẹn gặp lại bạn trong các bài ôn luyện tiếp theo.', 'info');
      navigate('/');
    } finally {
      setLoggingOut(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#f5f6fb] text-[#111936]">
      <header className="sticky top-0 z-50 border-b border-[#e3e6f0] bg-white">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-4 py-2.5 sm:px-6">
          <div className="flex items-center gap-6">
            <Link
              to="/"
              onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
              className="flex items-center"
            >
              <BrandMark />
            </Link>

            <nav className="hidden items-center gap-1 lg:flex">
              <button
                type="button"
                onClick={() => scrollToHomeSection('top')}
                className="rounded-lg px-3 py-2 text-sm font-medium text-[#5c6580] hover:bg-[#f5f6fb] hover:text-[#16204f]"
              >
                Trang chủ
              </button>

              <div
                className="relative"
                onMouseLeave={() => setPracticeMenuOpen(false)}
              >
                <button
                  type="button"
                  aria-expanded={practiceMenuOpen}
                  onClick={() => setPracticeMenuOpen((v) => !v)}
                  className="inline-flex items-center gap-1 rounded-lg px-3 py-2 text-sm font-medium text-[#5c6580] hover:bg-[#f5f6fb] hover:text-[#16204f]"
                >
                  Luyện tập <ChevronDown className="h-4 w-4" />
                </button>
                {practiceMenuOpen && (
                  <div className="absolute left-0 top-full mt-1 w-56 rounded-lg border border-[#e3e6f0] bg-white p-1.5 shadow-md">
                    <button
                      type="button"
                      onClick={() => scrollToHomeSection('luyentap', 'listening')}
                      className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-left text-sm font-medium hover:bg-slate-50"
                    >
                      <Headphones className="h-4 w-4 text-[#0e9384]" /> Nghe (Listening)
                    </button>
                    <button
                      type="button"
                      onClick={() => scrollToHomeSection('luyentap', 'speaking')}
                      className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-left text-sm font-medium hover:bg-slate-50"
                    >
                      <Mic className="h-4 w-4 text-[#e5484d]" /> Nói (Speaking)
                    </button>
                    <button
                      type="button"
                      onClick={() => scrollToHomeSection('luyentap', 'reading')}
                      className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-left text-sm font-medium hover:bg-slate-50"
                    >
                      <BookOpen className="h-4 w-4 text-[#3e63dd]" /> Đọc (Reading)
                    </button>
                    <button
                      type="button"
                      onClick={() => scrollToHomeSection('luyentap', 'writing')}
                      className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-left text-sm font-medium hover:bg-slate-50"
                    >
                      <PenTool className="h-4 w-4 text-[#d97706]" /> Viết (Writing)
                    </button>
                  </div>
                )}
              </div>

              <button
                type="button"
                onClick={() => scrollToHomeSection('dethi')}
                className="rounded-lg px-3 py-2 text-sm font-medium text-[#5c6580] hover:bg-[#f5f6fb] hover:text-[#16204f]"
              >
                Đề thi thử
              </button>
              <Link
                to="/leaderboard"
                onClick={() => setPracticeMenuOpen(false)}
                className="rounded-lg px-3 py-2 text-sm font-medium text-[#5c6580] hover:bg-[#f5f6fb] hover:text-[#16204f]"
              >
                Bảng xếp hạng
              </Link>
              <button
                type="button"
                onClick={() => scrollToHomeSection('huongdan')}
                className="rounded-lg px-3 py-2 text-sm font-medium text-[#5c6580] hover:bg-[#f5f6fb] hover:text-[#16204f]"
              >
                Cách học
              </button>
            </nav>
          </div>

          <div className="hidden items-center gap-2 lg:flex">
            {!currentUser ? (
              <>
                <Link
                  to="/login"
                  className="rounded-lg border border-[#c5cbe0] px-3.5 py-1.5 text-sm font-semibold text-[#16204f] hover:border-[#16204f] hover:bg-white"
                >
                  Đăng nhập
                </Link>
                <Link
                  to="/register"
                  className="rounded-lg bg-[#16204f] px-3.5 py-1.5 text-sm font-semibold text-white hover:bg-[#0f1738]"
                >
                  Đăng ký
                </Link>
              </>
            ) : (
              <div className="relative">
                <button
                  type="button"
                  aria-expanded={userMenuOpen}
                  onClick={() => setUserMenuOpen((v) => !v)}
                  className="inline-flex items-center gap-2 rounded-lg border border-[#c5cbe0] bg-white px-3.5 py-1.5 text-sm font-semibold text-[#16204f] hover:border-[#16204f]"
                >
                  <User className="h-4 w-4" />
                  <span>{currentUser.fullName}</span>
                  <ChevronDown className="h-4 w-4" />
                </button>
                {userMenuOpen && (
                  <div className="absolute right-0 top-full mt-1.5 w-56 rounded-lg border border-[#e3e6f0] bg-white p-1.5 shadow-md">
                    {isAdmin && (
                      <Link
                        to="/admin"
                        onClick={() => setUserMenuOpen(false)}
                        className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-semibold text-blue-700 hover:bg-blue-50"
                      >
                        <Shield className="h-4 w-4" /> Bảng điều khiển Admin
                      </Link>
                    )}
                    <Link
                      to="/profile"
                      onClick={() => setUserMenuOpen(false)}
                      className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium hover:bg-slate-50"
                    >
                      <User className="h-4 w-4 text-slate-500" /> Hồ sơ sinh viên
                    </Link>
                    <Link
                      to="/history"
                      onClick={() => setUserMenuOpen(false)}
                      className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium hover:bg-slate-50"
                    >
                      <Clock className="h-4 w-4 text-slate-500" /> Lịch sử làm bài
                    </Link>
                    <Link
                      to="/progress"
                      onClick={() => setUserMenuOpen(false)}
                      className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium hover:bg-slate-50"
                    >
                      <TrendingUp className="h-4 w-4 text-slate-500" /> Tiến độ học tập
                    </Link>
                    <div className="my-1 border-t border-slate-100" />
                    <button
                      type="button"
                      onClick={handleLogout}
                      className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-left text-sm font-semibold text-rose-600 hover:bg-rose-50"
                    >
                      <LogOut className="h-4 w-4" /> Đăng xuất
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>

          <button
            type="button"
            aria-expanded={mobileOpen}
            onClick={() => setMobileOpen((v) => !v)}
            className="rounded-lg p-2 text-[#16204f] hover:bg-slate-100 lg:hidden"
            aria-label="Mở menu"
          >
            {mobileOpen ? <X className="h-6 w-6" /> : <Menu className="h-6 w-6" />}
          </button>
        </div>

        {mobileOpen && (
          <div className="border-t border-[#e3e6f0] bg-white px-4 py-3 lg:hidden">
            <div className="flex flex-col gap-1 text-sm font-medium text-[#5c6580]">
              <button
                type="button"
                onClick={() => scrollToHomeSection('top')}
                className="rounded-lg px-3 py-2 text-left hover:bg-slate-50"
              >
                Trang chủ
              </button>
              <button
                type="button"
                onClick={() => scrollToHomeSection('luyentap')}
                className="rounded-lg px-3 py-2 text-left hover:bg-slate-50"
              >
                Luyện tập theo kỹ năng
              </button>
              <button
                type="button"
                onClick={() => scrollToHomeSection('dethi')}
                className="rounded-lg px-3 py-2 text-left hover:bg-slate-50"
              >
                Đề thi thử
              </button>
              <Link
                to="/leaderboard"
                onClick={() => setMobileOpen(false)}
                className="rounded-lg px-3 py-2 text-left hover:bg-slate-50"
              >
                Bảng xếp hạng
              </Link>
              <button
                type="button"
                onClick={() => scrollToHomeSection('huongdan')}
                className="rounded-lg px-3 py-2 text-left hover:bg-slate-50"
              >
                Cách học
              </button>
            </div>
            <div className="mt-3 border-t border-slate-100 pt-3">
              {!currentUser ? (
                <div className="flex gap-2">
                  <Link
                    to="/login"
                    onClick={() => setMobileOpen(false)}
                    className="flex-1 rounded-xl border border-[#c5cbe0] py-2 text-center text-sm font-semibold text-[#16204f]"
                  >
                    Đăng nhập
                  </Link>
                  <Link
                    to="/register"
                    onClick={() => setMobileOpen(false)}
                    className="flex-1 rounded-xl bg-[#16204f] py-2 text-center text-sm font-semibold text-white"
                  >
                    Đăng ký
                  </Link>
                </div>
              ) : (
                <div className="flex flex-col gap-1 text-sm">
                  <div className="px-3 py-1.5 text-xs font-bold uppercase text-slate-400">
                    {currentUser.fullName}
                  </div>
                  {isAdmin && (
                    <Link
                      to="/admin"
                      onClick={() => setMobileOpen(false)}
                      className="rounded-lg px-3 py-2 font-semibold text-blue-700 hover:bg-blue-50"
                    >
                      Quản trị Admin
                    </Link>
                  )}
                  <Link
                    to="/profile"
                    onClick={() => setMobileOpen(false)}
                    className="rounded-lg px-3 py-2 hover:bg-slate-50"
                  >
                    Hồ sơ sinh viên
                  </Link>
                  <Link
                    to="/history"
                    onClick={() => setMobileOpen(false)}
                    className="rounded-lg px-3 py-2 hover:bg-slate-50"
                  >
                    Lịch sử làm bài
                  </Link>
                  <Link
                    to="/progress"
                    onClick={() => setMobileOpen(false)}
                    className="rounded-lg px-3 py-2 hover:bg-slate-50"
                  >
                    Tiến độ học tập
                  </Link>
                  <button
                    type="button"
                    onClick={handleLogout}
                    className="rounded-lg px-3 py-2 text-left font-semibold text-rose-600 hover:bg-rose-50"
                  >
                    Đăng xuất
                  </button>
                </div>
              )}
            </div>
          </div>
        )}
      </header>

      <main className="flex-1">
        <Outlet />
      </main>

      <footer className="border-t border-[#e3e6f0] bg-white py-5 text-sm text-[#5c6580]">
        <div className="mx-auto flex max-w-7xl flex-wrap justify-between gap-2 px-4 sm:px-6">
          <span>GoToeic — Nền tảng ôn luyện &amp; thi thử TOEIC 4 kỹ năng.</span>
          <span>&copy; 2026 GoToeic</span>
        </div>
      </footer>

      <ConfirmModal
        open={logoutConfirmOpen}
        title="Xác nhận đăng xuất"
        message="Bạn có chắc chắn muốn đăng xuất?"
        confirmLabel="Đồng ý"
        cancelLabel="Hủy"
        danger
        loading={loggingOut}
        onConfirm={confirmLogout}
        onClose={() => !loggingOut && setLogoutConfirmOpen(false)}
      />
    </div>
  );
}

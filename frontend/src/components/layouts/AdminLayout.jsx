import { useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  GraduationCap,
  LayoutDashboard,
  Database,
  FileText,
  Mic,
  Layers,
  Image,
  Users,
  ArrowLeftRight,
  LogOut,
  Menu,
  X,
  ShieldCheck,
  Home,
} from 'lucide-react';
import { useAuth } from '../../contexts/AuthContext';
import { useToast } from '../../contexts/ToastContext';
import ConfirmModal from '../common/ConfirmModal';

const NAV_ITEMS = [
  {
    to: '/admin',
    end: true,
    label: 'Bảng điều khiển',
    title: 'Bảng điều khiển & Thống kê',
    sub: 'Tổng quan số liệu người dùng, câu hỏi và lượt thi',
    icon: LayoutDashboard,
  },
  {
    to: '/admin/questions',
    label: 'Ngân hàng câu hỏi',
    title: 'Quản lý Ngân hàng Câu hỏi',
    sub: 'Tìm kiếm, lọc theo Part và cập nhật câu hỏi 4 kỹ năng',
    icon: Database,
  },
  {
    to: '/admin/exams',
    label: 'Quản lý đề thi',
    title: 'Quản lý Đề thi TOEIC',
    sub: 'Biên soạn đề, cấu hình phần thi và trạng thái công khai',
    icon: FileText,
  },
  {
    to: '/admin/speaking-writing',
    label: 'Speaking & Writing',
    title: 'Cấu trúc Speaking & Writing',
    sub: 'Tham chiếu cấu trúc đề và nhiệm vụ Speaking & Writing',
    icon: Mic,
  },
  {
    to: '/admin/categories',
    label: 'Part & Chủ đề',
    title: 'Part TOEIC, Chủ đề & Mức độ',
    sub: 'Quản lý danh mục phân loại câu hỏi',
    icon: Layers,
  },
  {
    to: '/admin/stimuli',
    matchPrefixes: ['/admin/stimuli', '/admin/media'],
    label: 'Stimulus & Media',
    title: 'Stimulus & Thư viện Media',
    sub: 'Quản lý đoạn đọc, hội thoại và tệp ảnh / âm thanh',
    icon: Image,
  },
  {
    to: '/admin/users',
    label: 'Tài khoản & Quyền',
    title: 'Quản lý Tài khoản',
    sub: 'Tra cứu người dùng và khóa hoặc mở khóa tài khoản',
    icon: Users,
  },
  {
    to: '/admin/import-export',
    label: 'Nhập / Xuất dữ liệu',
    title: 'Nhập / Xuất Excel & CSV',
    sub: 'Import câu hỏi từ Excel và xuất báo cáo',
    icon: ArrowLeftRight,
  },
];

export default function AdminLayout() {
  const { currentUser, logout } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [logoutConfirmOpen, setLogoutConfirmOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const activeMeta =
    NAV_ITEMS.find((item) =>
      item.end
        ? location.pathname === item.to
        : item.matchPrefixes
        ? item.matchPrefixes.some((p) => location.pathname.startsWith(p))
        : location.pathname.startsWith(item.to)
    ) || NAV_ITEMS[0];

  const handleLogout = () => {
    setDrawerOpen(false);
    setLogoutConfirmOpen(true);
  };

  const confirmLogout = async () => {
    setLoggingOut(true);
    try {
      await logout();
      setLogoutConfirmOpen(false);
      showToast('Đã đăng xuất Admin', 'Phiên quản trị đã được đóng.', 'info');
      navigate('/');
    } finally {
      setLoggingOut(false);
    }
  };

  const renderSidebarLinks = () => (
    <nav className="flex-1 space-y-1">
      {NAV_ITEMS.map((item) => {
        const Icon = item.icon;
        return (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.end}
            onClick={() => setDrawerOpen(false)}
            className={({ isActive }) =>
              `flex items-center gap-2.5 rounded-lg px-3.5 py-2.5 text-sm font-medium transition ${
                isActive
                  ? 'bg-blue-600 font-semibold text-white'
                  : 'text-slate-400 hover:bg-slate-800 hover:text-white'
              }`
            }
          >
            <Icon className="h-4 w-4 shrink-0" />
            <span>{item.label}</span>
          </NavLink>
        );
      })}
    </nav>
  );

  return (
    <div className="flex min-h-screen bg-slate-50 text-slate-800">
      {/* Desktop Sidebar */}
      <aside className="hidden w-64 shrink-0 flex-col bg-[#0f172a] p-4 text-slate-200 lg:flex">
        <div className="mb-4 flex items-center gap-2.5 border-b border-slate-700 pb-4 text-lg font-bold text-white">
          <span className="rounded-lg bg-blue-600 p-2 text-white">
            <GraduationCap className="h-5 w-5" />
          </span>
          <span>GoToeic Admin</span>
        </div>

        {renderSidebarLinks()}

        <div className="mt-4 space-y-2 border-t border-slate-700 pt-4">
          <Link
            to="/"
            className="flex w-full items-center justify-center gap-1.5 rounded-lg border border-slate-600 px-3 py-2 text-xs font-semibold text-slate-200 hover:bg-slate-800"
          >
            <Home className="h-4 w-4" /> Về Trang chủ
          </Link>
          <button
            type="button"
            onClick={handleLogout}
            className="flex w-full items-center justify-center gap-1.5 rounded-lg border border-slate-500 px-3 py-2 text-xs font-semibold text-slate-200 hover:bg-slate-800"
          >
            <LogOut className="h-4 w-4" /> Đăng xuất
          </button>
        </div>
      </aside>

      {/* Mobile Drawer */}
      {drawerOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="fixed inset-0 bg-slate-900/60" onClick={() => setDrawerOpen(false)} />
          <aside className="relative z-10 flex w-64 flex-col bg-[#0f172a] p-4 text-slate-200">
            <div className="mb-4 flex items-center justify-between border-b border-slate-700 pb-4">
              <div className="flex items-center gap-2 text-base font-bold text-white">
                <span className="rounded-lg bg-blue-600 p-1.5 text-white">
                  <GraduationCap className="h-5 w-5" />
                </span>
                <span>GoToeic Admin</span>
              </div>
              <button
                type="button"
                onClick={() => setDrawerOpen(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-800 hover:text-white"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            {renderSidebarLinks()}
            <div className="mt-4 space-y-2 border-t border-slate-700 pt-4">
              <Link
                to="/"
                onClick={() => setDrawerOpen(false)}
                className="flex w-full items-center justify-center gap-1.5 rounded-xl border border-slate-600 px-3 py-2 text-xs font-semibold text-slate-200"
              >
                <Home className="h-4 w-4" /> Về Trang chủ
              </Link>
              <button
                type="button"
                onClick={handleLogout}
                className="flex w-full items-center justify-center gap-1.5 rounded-xl border border-slate-500 px-3 py-2 text-xs font-semibold text-slate-200"
              >
                <LogOut className="h-4 w-4" /> Đăng xuất
              </button>
            </div>
          </aside>
        </div>
      )}

      {/* Main Content */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 bg-white px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setDrawerOpen(true)}
              className="rounded-lg border border-slate-200 p-2 text-slate-600 hover:bg-slate-50 lg:hidden"
              aria-label="Mở menu quản trị"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div>
              <h1 className="text-base font-bold text-slate-900 sm:text-lg">{activeMeta.title}</h1>
              <p className="text-xs text-slate-500">{activeMeta.sub}</p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2 sm:gap-2.5">
            <div className="inline-flex items-center gap-2 rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs text-slate-700">
              <ShieldCheck className="h-4 w-4 shrink-0 text-emerald-600" />
              <span className="font-semibold text-slate-900">
                {currentUser?.fullName || currentUser?.email || 'Quản trị viên'}
              </span>
              {currentUser?.fullName && currentUser?.email && (
                <span className="hidden text-slate-500 sm:inline">({currentUser.email})</span>
              )}
            </div>
            <button
              type="button"
              onClick={() => setLogoutConfirmOpen(true)}
              className="rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:border-rose-300 hover:bg-rose-50 hover:text-rose-700"
            >
              Đăng xuất
            </button>
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-6">
          <Outlet />
        </main>
      </div>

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

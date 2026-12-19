import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Shield, Loader2, ArrowLeft } from 'lucide-react';
import { useAuth } from '../../contexts/AuthContext';
import { useToast } from '../../contexts/ToastContext';

export default function AdminLoginPage() {
  const { currentUser, login, logout } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [email, setEmail] = useState('admin@gmail.com');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState(
    location.state?.unauthorized ? 'Tài khoản hiện tại không có quyền Quản trị viên (ADMIN).' : ''
  );

  useEffect(() => {
    if (currentUser?.role === 'ADMIN') {
      navigate('/admin', { replace: true });
    }
  }, [currentUser, navigate]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setErrorMsg('');
    if (!email.trim() || !password) {
      setErrorMsg('Vui lòng nhập đầy đủ email và mật khẩu Admin.');
      return;
    }

    setSubmitting(true);
    try {
      const user = await login({ email: email.trim(), password });
      if (user?.role !== 'ADMIN') {
        await logout();
        setErrorMsg('Tài khoản này không có quyền Quản trị viên (ADMIN).');
        return;
      }
      showToast('Đăng nhập Admin thành công!', '', 'admin');
      navigate(location.state?.from || '/admin', { replace: true });
    } catch (err) {
      setErrorMsg(err.message || 'Đăng nhập thất bại!');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#16204f] p-4">
      <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-7">
        <div className="flex items-center gap-2.5">
          <span className="rounded-lg bg-blue-600 p-2 text-white">
            <Shield className="h-5 w-5" />
          </span>
          <h1 className="text-lg font-extrabold text-slate-900">Đăng nhập Quản trị viên</h1>
        </div>
        <p className="mt-2 text-xs text-slate-500">
          Dùng tài khoản có quyền Quản trị viên (ADMIN) để truy cập bảng điều khiển.
        </p>

        {errorMsg && (
          <div className="mt-4 rounded-lg border border-rose-200 bg-rose-50 p-3 text-xs font-medium text-rose-700">
            {errorMsg}
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <div>
            <label htmlFor="adminEmail" className="mb-1.5 block text-xs font-semibold text-slate-700">
              Email Admin *
            </label>
            <input
              id="adminEmail"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm focus:border-blue-600 focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor="adminPass" className="mb-1.5 block text-xs font-semibold text-slate-700">
              Mật khẩu *
            </label>
            <input
              id="adminPass"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Nhập mật khẩu Admin"
              className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm focus:border-blue-600 focus:outline-none"
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="flex w-full items-center justify-center gap-2 rounded-lg bg-blue-600 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
            Đăng nhập Quản trị
          </button>
        </form>

        <div className="mt-5 border-t border-slate-100 pt-4 text-center">
          <Link
            to="/"
            className="inline-flex items-center gap-1 text-xs font-semibold text-slate-600 hover:text-slate-900"
          >
            <ArrowLeft className="h-3.5 w-3.5" /> Quay về Trang chủ Sinh viên
          </Link>
        </div>
      </div>
    </div>
  );
}

import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Eye, EyeOff, Loader2, CheckCircle2, ArrowRight } from 'lucide-react';
import { authApi } from '../api';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import BrandMark from '../components/common/BrandMark';

const NAME_REGEX =
  /^[a-zA-ZÀÁÂÃÈÉÊÌÍÒÓÔÕÙÚĂĐĨŨƠàáâãèéêìíòóôõùúăđĩũơƯĂẠẢẤẦẨẪẬẮẰẲẴẶẸẺẼỀỀỂẾưăạảấầẩẫậắằẳẵặẹẻẽềềểếỄỆỈỊỌỎỐỒỔỖỘỚỜỞỠỢỤỦỨỪễệỉịọỏốồổỗộớờởỡợụủứừửữựỳỵỷỹ\s]+$/;
const EMAIL_REGEX = /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;

export default function AuthPage({ initialMode = 'login' }) {
  const { login, registerAndLogin, currentUser } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [mode, setMode] = useState(initialMode);
  const [showPw, setShowPw] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');

  // Login form
  const [loginEmail, setLoginEmail] = useState('');
  const [loginPass, setLoginPass] = useState('');

  // Register form
  const [regName, setRegName] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regPass, setRegPass] = useState('');
  const [regConfirm, setRegConfirm] = useState('');
  const [forgotEmail, setForgotEmail] = useState('');
  const [forgotResult, setForgotResult] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});

  useEffect(() => {
    setMode(initialMode);
    setErrorMsg('');
    setForgotResult(null);
    setFieldErrors({});
  }, [initialMode]);

  useEffect(() => {
    if (currentUser) {
      navigate(currentUser.role === 'ADMIN' ? '/admin' : '/', { replace: true });
    }
  }, [currentUser, navigate]);

  const handleLogin = async (e) => {
    e.preventDefault();
    setErrorMsg('');
    const errs = {};
    const email = loginEmail.trim();
    if (!EMAIL_REGEX.test(email)) errs.loginEmail = 'Vui lòng nhập đúng định dạng Email.';
    if (!loginPass) errs.loginPass = 'Vui lòng nhập mật khẩu.';
    setFieldErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSubmitting(true);
    try {
      const user = await login({ email, password: loginPass });
      if (user?.role === 'ADMIN') {
        showToast('Đăng nhập Quản trị viên', 'Đang chuyển sang Bảng điều khiển Admin...', 'admin');
        navigate('/admin', { replace: true });
      } else {
        showToast('Đăng nhập thành công', `Chào mừng ${user?.fullName || 'bạn'} quay lại với GoToeic!`, 'success');
        const nextPath = location.state?.from || '/';
        navigate(nextPath, { replace: true });
      }
    } catch (err) {
      const msg = err.message || 'Sai tài khoản hoặc mật khẩu!';
      setErrorMsg(msg);
      showToast('Đăng nhập thất bại', msg, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleRegister = async (e) => {
    e.preventDefault();
    setErrorMsg('');
    const errs = {};
    const name = regName.trim();
    const email = regEmail.trim();

    if (name.length < 2 || !NAME_REGEX.test(name)) {
      errs.regName = 'Họ tên tối thiểu 2 ký tự và chỉ chứa chữ cái.';
    }
    if (!EMAIL_REGEX.test(email)) {
      errs.regEmail = 'Email không đúng định dạng.';
    }
    if (regPass.length < 8) {
      errs.regPass = 'Mật khẩu phải có ít nhất 8 ký tự.';
    }
    if (regConfirm !== regPass || regConfirm.length < 8) {
      errs.regConfirm = 'Mật khẩu xác nhận chưa khớp.';
    }
    setFieldErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSubmitting(true);
    try {
      const user = await registerAndLogin({ email, password: regPass, fullName: name });
      showToast('Đăng ký thành công', `Chào mừng ${user?.fullName || name}! Tài khoản đã sẵn sàng.`, 'success');
      navigate('/', { replace: true });
    } catch (err) {
      const msg = err.message || 'Đăng ký không thành công.';
      setErrorMsg(msg);
      showToast('Đăng ký thất bại', msg, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto flex min-h-[calc(100vh-140px)] max-w-md items-center px-4 py-10">
      <div className="w-full rounded-xl border border-[#e3e6f0] bg-white p-6 sm:p-8">
        <div className="mb-5">
          <BrandMark />
        </div>

        {mode !== 'forgot' && (
          <div className="mb-6 grid grid-cols-2 rounded-lg bg-[#f5f6fb] p-1">
            <Link
              to="/login"
              className={`rounded-md py-2 text-center text-sm font-semibold transition ${
                mode === 'login' ? 'border border-[#e3e6f0] bg-white text-[#111936]' : 'text-[#5c6580]'
              }`}
            >
              Đăng nhập
            </Link>
            <Link
              to="/register"
              className={`rounded-md py-2 text-center text-sm font-semibold transition ${
                mode === 'register' ? 'border border-[#e3e6f0] bg-white text-[#111936]' : 'text-[#5c6580]'
              }`}
            >
              Đăng ký
            </Link>
          </div>
        )}

        {errorMsg && (
          <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs font-medium text-rose-700">
            {errorMsg}
          </div>
        )}

        {mode === 'login' && (
          <form onSubmit={handleLogin} noValidate className="space-y-4">
            <div>
              <h1 className="text-xl font-bold text-[#111936]">Chào mừng quay lại</h1>
              <p className="mt-1 text-xs text-[#5c6580]">Đăng nhập tài khoản để tiếp tục ôn luyện và lưu điểm.</p>
            </div>

            <div>
              <label htmlFor="loginEmail" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Email tài khoản
              </label>
              <input
                id="loginEmail"
                type="email"
                autoComplete="username"
                value={loginEmail}
                onChange={(e) => setLoginEmail(e.target.value)}
                placeholder="name@example.com"
                className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
              />
              {fieldErrors.loginEmail && (
                <p className="mt-1 text-xs text-rose-600">{fieldErrors.loginEmail}</p>
              )}
            </div>

            <div>
              <label htmlFor="loginPass" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Mật khẩu
              </label>
              <div className="relative">
                <input
                  id="loginPass"
                  type={showPw ? 'text' : 'password'}
                  autoComplete="current-password"
                  value={loginPass}
                  onChange={(e) => setLoginPass(e.target.value)}
                  placeholder="Nhập mật khẩu"
                  className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 pr-10 text-sm focus:border-[#16204f] focus:outline-none"
                />
                <button
                  type="button"
                  onClick={() => setShowPw((v) => !v)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                  aria-label={showPw ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                >
                  {showPw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
              {fieldErrors.loginPass && (
                <p className="mt-1 text-xs text-rose-600">{fieldErrors.loginPass}</p>
              )}
            </div>

            <div className="text-right">
              <Link to="/forgot-password" className="text-xs font-semibold text-[#16204f] hover:underline">
                Quên mật khẩu?
              </Link>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-[#16204f] py-2.5 text-sm font-semibold text-white hover:bg-[#0f1738] disabled:opacity-50"
            >
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Đăng nhập
            </button>
          </form>
        )}

        {mode === 'register' && (
          <form onSubmit={handleRegister} noValidate className="space-y-4">
            <div>
              <h1 className="text-xl font-bold text-[#111936]">Tạo tài khoản học viên</h1>
              <p className="mt-1 text-xs text-[#5c6580]">Đăng ký để lưu lịch sử làm bài và theo dõi điểm số.</p>
            </div>

            <div>
              <label htmlFor="regName" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Họ và tên *
              </label>
              <input
                id="regName"
                type="text"
                autoComplete="name"
                value={regName}
                onChange={(e) => setRegName(e.target.value)}
                placeholder="Nguyễn Văn A"
                className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
              />
              {fieldErrors.regName && <p className="mt-1 text-xs text-rose-600">{fieldErrors.regName}</p>}
            </div>

            <div>
              <label htmlFor="regEmail" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Email tài khoản *
              </label>
              <input
                id="regEmail"
                type="email"
                autoComplete="email"
                value={regEmail}
                onChange={(e) => setRegEmail(e.target.value)}
                placeholder="name@example.com"
                className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
              />
              {fieldErrors.regEmail && <p className="mt-1 text-xs text-rose-600">{fieldErrors.regEmail}</p>}
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div>
                <label htmlFor="regPass" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                  Mật khẩu *
                </label>
                <input
                  id="regPass"
                  type="password"
                  autoComplete="new-password"
                  value={regPass}
                  onChange={(e) => setRegPass(e.target.value)}
                  placeholder="Từ 8 ký tự"
                  className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
                />
                {fieldErrors.regPass && <p className="mt-1 text-xs text-rose-600">{fieldErrors.regPass}</p>}
              </div>

              <div>
                <label htmlFor="regConfirm" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                  Nhập lại *
                </label>
                <input
                  id="regConfirm"
                  type="password"
                  autoComplete="new-password"
                  value={regConfirm}
                  onChange={(e) => setRegConfirm(e.target.value)}
                  placeholder="Khớp mật khẩu"
                  className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
                />
                {fieldErrors.regConfirm && (
                  <p className="mt-1 text-xs text-rose-600">{fieldErrors.regConfirm}</p>
                )}
              </div>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-[#16204f] py-2.5 text-sm font-semibold text-white hover:bg-[#0f1738] disabled:opacity-50"
            >
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Đăng ký tài khoản
            </button>
          </form>
        )}

        {mode === 'forgot' && (
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              setErrorMsg('');
              setForgotResult(null);
              const trimmedEmail = forgotEmail.trim();
              if (!EMAIL_REGEX.test(trimmedEmail)) {
                setFieldErrors({ forgotEmail: 'Vui lòng nhập đúng định dạng Email.' });
                return;
              }
              setFieldErrors({});
              setSubmitting(true);
              try {
                const res = await authApi.forgotPassword({ email: trimmedEmail });
                let relativeDemoPath = '';
                if (res?.demoResetUrl) {
                  try {
                    const parsed = new URL(res.demoResetUrl, window.location.origin);
                    relativeDemoPath = `${parsed.pathname}${parsed.search}`;
                  } catch {
                    relativeDemoPath = res.demoResetUrl;
                  }
                }
                setForgotResult({
                  message: res?.message || 'Yêu cầu đặt lại mật khẩu đã được ghi nhận.',
                  demoPath: relativeDemoPath,
                });
                showToast('Đã tiếp nhận yêu cầu', 'Kiểm tra email hoặc liên kết khôi phục có hiệu lực trong 15 phút.', 'info');
              } catch (err) {
                const msg = err.message || 'Không thể gửi yêu cầu đặt lại mật khẩu.';
                setErrorMsg(msg);
                showToast('Yêu cầu thất bại', msg, 'error');
              } finally {
                setSubmitting(false);
              }
            }}
            noValidate
            className="space-y-4"
          >
            <div>
              <h1 className="text-xl font-bold text-[#111936]">Quên &amp; Đặt lại mật khẩu</h1>
              <p className="mt-1 text-xs text-[#5c6580]">
                Nhập email đã đăng ký để nhận liên kết khôi phục mật khẩu (hiệu lực 15 phút, dùng 1 lần).
              </p>
            </div>

            <div>
              <label htmlFor="forgotEmail" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Email tài khoản *
              </label>
              <input
                id="forgotEmail"
                type="email"
                autoComplete="email"
                value={forgotEmail}
                onChange={(e) => setForgotEmail(e.target.value)}
                placeholder="name@example.com"
                className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
              />
              {fieldErrors.forgotEmail && (
                <p className="mt-1 text-xs text-rose-600">{fieldErrors.forgotEmail}</p>
              )}
            </div>

            {forgotResult && (
              <div className="space-y-2.5 rounded-lg border border-emerald-200 bg-emerald-50 p-3.5 text-xs text-emerald-900">
                <div className="flex items-start gap-2 font-medium">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
                  <span>{forgotResult.message}</span>
                </div>
                {forgotResult.demoPath ? (
                  <Link
                    to={forgotResult.demoPath}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-800"
                  >
                    Mở trang đặt lại mật khẩu <ArrowRight className="h-3.5 w-3.5" />
                  </Link>
                ) : (
                  <p className="text-[11px] text-emerald-800">
                    Kiểm tra hộp thư đến hoặc thư mục Spam. Liên kết có hiệu lực 15 phút và dùng một lần.
                  </p>
                )}
              </div>
            )}

            <button
              type="submit"
              disabled={submitting}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-[#16204f] py-2.5 text-sm font-semibold text-white hover:bg-[#0f1738] disabled:opacity-50"
            >
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Gửi yêu cầu đặt lại mật khẩu
            </button>

            <Link
              to="/login"
              className="block w-full rounded-lg border border-[#c5cbe0] py-2.5 text-center text-sm font-semibold text-[#16204f] hover:bg-slate-50"
            >
              Quay lại đăng nhập
            </Link>
          </form>
        )}
      </div>
    </div>
  );
}

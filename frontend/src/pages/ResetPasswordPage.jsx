import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { GraduationCap, KeyRound, Eye, EyeOff, Loader2, CheckCircle2 } from 'lucide-react';
import { authApi } from '../api';
import { useToast } from '../contexts/ToastContext';
import { ErrorState, LoadingState } from '../components/common/StatusStates';

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const token = (searchParams.get('token') || '').trim();
  const navigate = useNavigate();
  const { showToast } = useToast();

  const [checking, setChecking] = useState(true);
  const [tokenValid, setTokenValid] = useState(false);
  const [tokenError, setTokenError] = useState('');

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPw, setShowPw] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [resetDone, setResetDone] = useState(false);

  useEffect(() => {
    let active = true;
    const checkToken = async () => {
      if (!token) {
        if (active) {
          setTokenValid(false);
          setTokenError('Thiếu mã xác thực đặt lại mật khẩu trên đường dẫn.');
          setChecking(false);
        }
        return;
      }
      setChecking(true);
      setTokenError('');
      try {
        await authApi.validateResetToken(token);
        if (active) {
          setTokenValid(true);
        }
      } catch (err) {
        if (active) {
          setTokenValid(false);
          setTokenError(err.message || 'Đường link không hợp lệ hoặc đã hết hạn.');
        }
      } finally {
        if (active) {
          setChecking(false);
        }
      }
    };
    checkToken();
    return () => {
      active = false;
    };
  }, [token]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError('');
    const errs = {};
    if (newPassword.length < 8) {
      errs.newPassword = 'Mật khẩu mới phải có ít nhất 8 ký tự.';
    }
    if (confirmPassword !== newPassword || confirmPassword.length < 8) {
      errs.confirmPassword = 'Mật khẩu xác nhận không khớp.';
    }
    setFieldErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSubmitting(true);
    try {
      await authApi.resetPassword({ token, newPassword, confirmPassword });
      setResetDone(true);
      showToast('Đặt lại mật khẩu thành công', 'Bạn có thể đăng nhập bằng mật khẩu mới.', 'success');
      setTimeout(() => navigate('/login', { replace: true }), 1200);
    } catch (err) {
      const msg = err.message || 'Không thể đặt lại mật khẩu.';
      setSubmitError(msg);
      showToast('Đặt lại mật khẩu thất bại', msg, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto flex min-h-[calc(100vh-140px)] max-w-md items-center px-4 py-10">
      <div className="w-full rounded-xl border border-[#e3e6f0] bg-white p-6 sm:p-8">
        <div className="mb-5 flex items-center gap-2.5">
          <span className="grid h-8 w-8 place-items-center rounded-lg bg-[#16204f] text-[#ffc933]">
            <GraduationCap className="h-5 w-5" />
          </span>
          <h1 className="text-lg font-extrabold text-[#16204f]">Đặt lại mật khẩu</h1>
        </div>

        {checking ? (
          <LoadingState label="Đang kiểm tra liên kết khôi phục..." />
        ) : !tokenValid ? (
          <div className="space-y-4">
            <h2 className="text-sm font-bold text-[#111936]">Liên kết khôi phục không hợp lệ</h2>
            <ErrorState message={tokenError} />
            <div className="flex flex-col gap-2 sm:flex-row">
              <Link
                to="/forgot-password"
                className="flex-1 rounded-lg bg-[#16204f] py-2.5 text-center text-sm font-semibold text-white hover:bg-[#0f1738]"
              >
                Gửi yêu cầu mới
              </Link>
              <Link
                to="/login"
                className="flex-1 rounded-lg border border-[#c5cbe0] py-2.5 text-center text-sm font-semibold text-[#16204f] hover:bg-slate-50"
              >
                Về đăng nhập
              </Link>
            </div>
          </div>
        ) : resetDone ? (
          <div className="space-y-4 text-center">
            <div className="mx-auto grid h-12 w-12 place-items-center rounded-full bg-emerald-100 text-emerald-700">
              <CheckCircle2 className="h-6 w-6" />
            </div>
            <div>
              <h2 className="text-base font-bold text-[#111936]">Đặt lại mật khẩu thành công</h2>
              <p className="mt-1 text-xs text-[#5c6580]">Đang chuyển bạn về màn hình đăng nhập...</p>
            </div>
            <Link
              to="/login"
              className="block w-full rounded-lg bg-[#16204f] py-2.5 text-sm font-semibold text-white hover:bg-[#0f1738]"
            >
              Đăng nhập ngay
            </Link>
          </div>
        ) : (
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            <h2 className="text-sm font-bold text-[#111936]">Thiết lập mật khẩu mới</h2>
            <div className="flex items-start gap-2 rounded-lg bg-[#f5f6fb] p-3 text-xs text-[#5c6580]">
              <KeyRound className="mt-0.5 h-4 w-4 shrink-0 text-[#16204f]" />
              <span>Nhập mật khẩu mới tối thiểu 8 ký tự. Liên kết chỉ dùng được một lần.</span>
            </div>

            {submitError && (
              <div className="rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs font-medium text-rose-700">
                {submitError}
              </div>
            )}

            <div>
              <label htmlFor="resetNewPass" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Mật khẩu mới *
              </label>
              <div className="relative">
                <input
                  id="resetNewPass"
                  type={showPw ? 'text' : 'password'}
                  autoComplete="new-password"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="Từ 8 ký tự"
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
              {fieldErrors.newPassword && (
                <p className="mt-1 text-xs text-rose-600">{fieldErrors.newPassword}</p>
              )}
            </div>

            <div>
              <label htmlFor="resetConfirmPass" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Xác nhận mật khẩu mới *
              </label>
              <input
                id="resetConfirmPass"
                type={showPw ? 'text' : 'password'}
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                placeholder="Nhập lại mật khẩu mới"
                className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
              />
              {fieldErrors.confirmPassword && (
                <p className="mt-1 text-xs text-rose-600">{fieldErrors.confirmPassword}</p>
              )}
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-[#16204f] py-2.5 text-sm font-semibold text-white hover:bg-[#0f1738] disabled:opacity-50"
            >
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Đặt lại mật khẩu
            </button>
          </form>
        )}
      </div>
    </div>
  );
}

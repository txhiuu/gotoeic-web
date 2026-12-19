import { useCallback, useEffect, useState } from 'react';
import {
  User,
  Mail,
  Shield,
  Calendar,
  KeyRound,
  Save,
  RotateCcw,
  Eye,
  EyeOff,
  Loader2,
  CheckCircle2,
} from 'lucide-react';
import { authApi } from '../api';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import { ErrorState, LoadingState } from '../components/common/StatusStates';
import { formatDateTime } from '../utils/format';

export default function ProfilePage() {
  const { currentUser, updateUserProfileState } = useAuth();
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [profile, setProfile] = useState(null);

  // Form cập nhật hồ sơ
  const [fullNameInput, setFullNameInput] = useState('');
  const [profileError, setProfileError] = useState('');
  const [profileSuccess, setProfileSuccess] = useState('');
  const [savingProfile, setSavingProfile] = useState(false);

  // Form đổi mật khẩu
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPasswords, setShowPasswords] = useState(false);
  const [pwFieldErrors, setPwFieldErrors] = useState({});
  const [pwServerError, setPwServerError] = useState('');
  const [pwSuccess, setPwSuccess] = useState('');
  const [savingPassword, setSavingPassword] = useState(false);

  const loadProfile = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const data = await authApi.getProfile();
      const loadedUser = data?.user || currentUser;
      setProfile(loadedUser);
      setFullNameInput(loadedUser?.fullName || '');
      if (loadedUser) {
        updateUserProfileState(loadedUser);
      }
    } catch (err) {
      setLoadError(err.message || 'Không thể tải hồ sơ cá nhân.');
    } finally {
      setLoading(false);
    }
  }, [updateUserProfileState]);

  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    setProfileError('');
    setProfileSuccess('');

    const trimmed = fullNameInput.trim();
    if (!trimmed) {
      setProfileError('Họ tên không được để trống.');
      return;
    }
    if (trimmed.length < 2 || trimmed.length > 100) {
      setProfileError('Họ tên phải có từ 2 đến 100 ký tự.');
      return;
    }

    setSavingProfile(true);
    try {
      const res = await authApi.updateProfile({ fullName: trimmed });
      const updatedUser = res?.user;
      if (updatedUser) {
        setProfile(updatedUser);
        setFullNameInput(updatedUser.fullName || trimmed);
        updateUserProfileState(updatedUser);
      }
      const msg = res?.message || 'Cập nhật thành công!';
      setProfileSuccess(msg);
      showToast('Đã lưu hồ sơ', 'Thông tin tài khoản đã được cập nhật.', 'success');
    } catch (err) {
      const msg = err.message || 'Không thể cập nhật thông tin.';
      setProfileError(msg);
      showToast('Cập nhật thất bại', msg, 'error');
    } finally {
      setSavingProfile(false);
    }
  };

  const handleCancelProfile = () => {
    setFullNameInput(profile?.fullName || '');
    setProfileError('');
    setProfileSuccess('');
  };

  const handleChangePassword = async (e) => {
    e.preventDefault();
    setPwServerError('');
    setPwSuccess('');
    const errs = {};

    if (!currentPassword) {
      errs.currentPassword = 'Vui lòng nhập mật khẩu hiện tại.';
    }
    if (newPassword.length < 8) {
      errs.newPassword = 'Mật khẩu mới phải có ít nhất 8 ký tự.';
    } else if (newPassword === currentPassword) {
      errs.newPassword = 'Mật khẩu mới không được trùng với mật khẩu hiện tại.';
    }
    if (confirmPassword !== newPassword || confirmPassword.length < 8) {
      errs.confirmPassword = 'Mật khẩu xác nhận không khớp.';
    }

    setPwFieldErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSavingPassword(true);
    try {
      const res = await authApi.changePassword({
        currentPassword,
        newPassword,
        confirmPassword,
      });
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setPwFieldErrors({});
      const msg = res?.message || 'Đổi mật khẩu thành công!';
      setPwSuccess(msg);
      showToast('Đổi mật khẩu thành công', 'Hãy sử dụng mật khẩu mới cho lần đăng nhập tiếp theo.', 'success');
    } catch (err) {
      const msg = err.message || 'Đổi mật khẩu không thành công.';
      setPwServerError(msg);
      showToast('Đổi mật khẩu thất bại', msg, 'error');
    } finally {
      setSavingPassword(false);
    }
  };

  const displayUser = profile || currentUser;
  const initials = (displayUser?.fullName || 'SV')
    .split(' ')
    .filter(Boolean)
    .map((w) => w[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  if (loading) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6">
        <LoadingState label="Đang tải hồ sơ tài khoản..." />
      </div>
    );
  }

  if (loadError) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-8 sm:px-6">
        <ErrorState message={loadError} onRetry={loadProfile} />
      </div>
    );
  }

  const profileDirty = fullNameInput.trim() !== (profile?.fullName || '');

  return (
    <div className="mx-auto max-w-3xl space-y-6 px-4 py-8 sm:px-6">
      <div>
        <h1 className="text-2xl font-extrabold text-[#111936]">Hồ sơ cá nhân &amp; Bảo mật</h1>
        <p className="mt-1 text-sm text-[#5c6580]">
          Xem thông tin tài khoản, cập nhật họ tên và đổi mật khẩu bảo vệ tài khoản.
        </p>
      </div>

      {/* Thẻ thông tin tổng quan */}
      <div className="rounded-xl border border-[#e3e6f0] bg-white p-6">
        <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl bg-[#f5f6fb] p-4">
          <div className="flex items-center gap-4">
            <div className="grid h-14 w-14 shrink-0 place-items-center rounded-full bg-[#16204f] text-lg font-extrabold text-[#ffc933]">
              {initials}
            </div>
            <div className="min-w-0">
              <div className="truncate text-lg font-bold text-[#111936]">{displayUser?.fullName}</div>
              <div className="truncate text-xs text-[#5c6580]">{displayUser?.email}</div>
              <div className="mt-1.5 flex flex-wrap items-center gap-2">
                <span className="inline-flex items-center gap-1 rounded-full bg-indigo-100 px-2.5 py-0.5 text-xs font-semibold text-[#16204f]">
                  <Shield className="h-3 w-3" /> {displayUser?.role}
                </span>
                <span className="inline-flex items-center gap-1 text-xs text-[#5c6580]">
                  <Calendar className="h-3.5 w-3.5 text-slate-400" />
                  Ngày tạo: {formatDateTime(displayUser?.createdAt)}
                </span>
              </div>
            </div>
          </div>
        </div>

        {/* Form cập nhật hồ sơ */}
        <form onSubmit={handleSaveProfile} noValidate className="mt-6 space-y-4">
          <div className="flex items-center gap-2 border-b border-slate-100 pb-2">
            <User className="h-4 w-4 text-[#16204f]" />
            <h2 className="text-base font-bold text-[#111936]">Thông tin cá nhân</h2>
          </div>

          {profileError && (
            <div className="rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs font-medium text-rose-700">
              {profileError}
            </div>
          )}
          {profileSuccess && (
            <div className="flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-2.5 text-xs font-medium text-emerald-800">
              <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-600" />
              <span>{profileSuccess}</span>
            </div>
          )}

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="profileFullName" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Họ và tên *
              </label>
              <input
                id="profileFullName"
                type="text"
                value={fullNameInput}
                onChange={(e) => setFullNameInput(e.target.value)}
                placeholder="Nhập họ tên hiển thị..."
                className="w-full rounded-xl border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor="profileEmail" className="mb-1.5 block text-xs font-semibold text-[#5c6580]">
                Email tài khoản (không thể thay đổi)
              </label>
              <div className="relative">
                <Mail className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <input
                  id="profileEmail"
                  type="email"
                  disabled
                  value={displayUser?.email || ''}
                  className="w-full cursor-not-allowed rounded-xl border border-slate-200 bg-slate-50 py-2.5 pl-10 pr-3.5 text-sm text-slate-500"
                />
              </div>
            </div>
          </div>

          <div className="flex flex-wrap justify-end gap-2.5 pt-1">
            {profileDirty && (
              <button
                type="button"
                disabled={savingProfile}
                onClick={handleCancelProfile}
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
              >
                <RotateCcw className="h-4 w-4" /> Hủy
              </button>
            )}
            <button
              type="submit"
              disabled={savingProfile || !profileDirty}
              className="inline-flex items-center gap-1.5 rounded-xl bg-[#16204f] px-4 py-2 text-sm font-semibold text-white hover:bg-[#0f1738] disabled:opacity-50"
            >
              {savingProfile ? <Loader2 className="h-4 w-4 animate-spin" /> : <Save className="h-4 w-4" />}
              Cập nhật hồ sơ
            </button>
          </div>
        </form>
      </div>

      {/* Form đổi mật khẩu */}
      <div className="rounded-xl border border-[#e3e6f0] bg-white p-6">
        <form onSubmit={handleChangePassword} noValidate className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-2">
            <div className="flex items-center gap-2">
              <KeyRound className="h-4 w-4 text-[#16204f]" />
              <h2 className="text-base font-bold text-[#111936]">Đổi mật khẩu</h2>
            </div>
            <button
              type="button"
              onClick={() => setShowPasswords((v) => !v)}
              className="inline-flex items-center gap-1 text-xs font-semibold text-[#5c6580] hover:text-[#16204f]"
            >
              {showPasswords ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />}
              {showPasswords ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
            </button>
          </div>

          {pwServerError && (
            <div className="rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs font-medium text-rose-700">
              {pwServerError}
            </div>
          )}
          {pwSuccess && (
            <div className="flex items-center gap-2 rounded-lg border border-emerald-200 bg-emerald-50 px-3.5 py-2.5 text-xs font-medium text-emerald-800">
              <CheckCircle2 className="h-4 w-4 shrink-0 text-emerald-600" />
              <span>{pwSuccess}</span>
            </div>
          )}

          <div>
            <label htmlFor="currentPassword" className="mb-1.5 block text-xs font-semibold text-[#111936]">
              Mật khẩu hiện tại *
            </label>
            <input
              id="currentPassword"
              type={showPasswords ? 'text' : 'password'}
              autoComplete="current-password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              placeholder="Nhập mật khẩu đang sử dụng"
              className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
            />
            {pwFieldErrors.currentPassword && (
              <p className="mt-1 text-xs text-rose-600">{pwFieldErrors.currentPassword}</p>
            )}
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="newPassword" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Mật khẩu mới *
              </label>
              <input
                id="newPassword"
                type={showPasswords ? 'text' : 'password'}
                autoComplete="new-password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                placeholder="Tối thiểu 8 ký tự"
                className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
              />
              {pwFieldErrors.newPassword && (
                <p className="mt-1 text-xs text-rose-600">{pwFieldErrors.newPassword}</p>
              )}
            </div>

            <div>
              <label htmlFor="confirmPassword" className="mb-1.5 block text-xs font-semibold text-[#111936]">
                Xác nhận mật khẩu mới *
              </label>
              <input
                id="confirmPassword"
                type={showPasswords ? 'text' : 'password'}
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                placeholder="Nhập lại mật khẩu mới"
                className="w-full rounded-lg border border-[#d3d8e8] px-3.5 py-2.5 text-sm focus:border-[#16204f] focus:outline-none"
              />
              {pwFieldErrors.confirmPassword && (
                <p className="mt-1 text-xs text-rose-600">{pwFieldErrors.confirmPassword}</p>
              )}
            </div>
          </div>

          <div className="flex justify-end pt-1">
            <button
              type="submit"
              disabled={savingPassword}
              className="inline-flex items-center gap-1.5 rounded-lg bg-[#16204f] px-4 py-2 text-sm font-semibold text-white hover:bg-[#0f1738] disabled:opacity-50"
            >
              {savingPassword ? <Loader2 className="h-4 w-4 animate-spin" /> : <KeyRound className="h-4 w-4" />}
              Đổi mật khẩu
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

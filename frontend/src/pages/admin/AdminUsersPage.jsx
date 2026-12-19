import { useCallback, useEffect, useState } from 'react';
import {
  Search,
  RefreshCw,
  Eye,
  Lock,
  Unlock,
  ShieldCheck,
  UserCheck,
  UserX,
  Users,
  ChevronLeft,
  ChevronRight,
  X,
  RotateCcw,
} from 'lucide-react';
import { userApi } from '../../api';
import { useAuth } from '../../contexts/AuthContext';
import { useToast } from '../../contexts/ToastContext';
import { formatDate, formatDateTime } from '../../utils/format';
import { LoadingState, ErrorState, EmptyState } from '../../components/common/StatusStates';
import ConfirmModal from '../../components/common/ConfirmModal';

function RoleBadge({ role }) {
  const isAdmin = String(role || '').toUpperCase() === 'ADMIN';
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-bold uppercase tracking-wide ${
        isAdmin
          ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
          : 'border-slate-200 bg-slate-100 text-slate-700'
      }`}
    >
      {isAdmin && <ShieldCheck className="h-3 w-3" />}
      {isAdmin ? 'ADMIN' : 'STUDENT'}
    </span>
  );
}

function StatusBadge({ isActive }) {
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${
        isActive
          ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
          : 'border-rose-200 bg-rose-50 text-rose-700'
      }`}
    >
      <span className={`h-1.5 w-1.5 rounded-full ${isActive ? 'bg-emerald-500' : 'bg-rose-500'}`} />
      {isActive ? 'Hoạt động' : 'Đã khóa'}
    </span>
  );
}

export default function AdminUsersPage() {
  const { currentUser } = useAuth();
  const { showToast } = useToast();

  const [users, setUsers] = useState([]);
  const [summary, setSummary] = useState(null);
  const [totalItems, setTotalItems] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(10);

  const [searchInput, setSearchInput] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');

  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  // Detail modal state
  const [detailOpen, setDetailOpen] = useState(false);
  const [detailUser, setDetailUser] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  // Status confirmation modal state
  const [statusTarget, setStatusTarget] = useState(null);
  const [nextActiveState, setNextActiveState] = useState(false);
  const [statusSubmitting, setStatusSubmitting] = useState(false);
  const [statusError, setStatusError] = useState('');

  useEffect(() => {
    const timer = setTimeout(() => {
      const trimmed = searchInput.trim();
      if (trimmed !== debouncedSearch) {
        setPage(1);
        setDebouncedSearch(trimmed);
      }
    }, 300);
    return () => clearTimeout(timer);
  }, [searchInput, debouncedSearch]);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const data = await userApi.list({
        page,
        size,
        search: debouncedSearch,
        role: roleFilter,
        status: statusFilter,
      });
      const resolvedPages = Math.max(1, Number(data.totalPages || 1));
      if (page > resolvedPages && resolvedPages >= 1) {
        setPage(resolvedPages);
        return;
      }
      setUsers(Array.isArray(data.items) ? data.items : []);
      setTotalItems(Number(data.totalItems || 0));
      setTotalPages(resolvedPages);
      setSummary(data.summary || null);
    } catch (err) {
      setErrorMsg(err.message || 'Không tải được danh sách người dùng.');
    } finally {
      setLoading(false);
    }
  }, [page, size, debouncedSearch, roleFilter, statusFilter]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const hasActiveFilters = Boolean(searchInput.trim() || roleFilter !== 'ALL' || statusFilter !== 'ALL');

  const handleClearFilters = () => {
    setSearchInput('');
    setDebouncedSearch('');
    setRoleFilter('ALL');
    setStatusFilter('ALL');
    setPage(1);
  };

  const openDetailModal = async (userRow) => {
    setDetailOpen(true);
    setDetailUser(userRow);
    setDetailLoading(true);
    setDetailError('');
    try {
      const res = await userApi.getById(userRow.id);
      if (res?.user) {
        setDetailUser(res.user);
      }
    } catch (err) {
      setDetailError(err.message || 'Không tải được chi tiết tài khoản.');
    } finally {
      setDetailLoading(false);
    }
  };

  const getLockRestrictionReason = (user) => {
    if (!user || !user.isActive) return '';
    if (currentUser?.userId && user.id === currentUser.userId) {
      return 'Không thể tự khóa tài khoản đang đăng nhập';
    }
    if (
      String(user.role || '').toUpperCase() === 'ADMIN' &&
      summary &&
      Number(summary.activeAdmins) <= 1
    ) {
      return 'Không thể khóa Quản trị viên hoạt động cuối cùng';
    }
    return '';
  };

  const openStatusConfirm = (user, nextActive) => {
    setStatusTarget(user);
    setNextActiveState(nextActive);
    setStatusError('');
  };

  const handleConfirmStatusChange = async () => {
    if (!statusTarget || statusSubmitting) return;
    setStatusSubmitting(true);
    setStatusError('');
    try {
      const res = await userApi.updateStatus(statusTarget.id, nextActiveState);
      showToast(
        res.message || (nextActiveState ? 'Đã mở khóa tài khoản' : 'Đã khóa tài khoản'),
        `${statusTarget.fullName} (${statusTarget.email})`,
        'success'
      );
      if (detailOpen && detailUser?.id === statusTarget.id && res?.user) {
        setDetailUser(res.user);
      }
      setStatusTarget(null);
      await loadUsers();
    } catch (err) {
      setStatusError(err.message || 'Cập nhật trạng thái tài khoản thất bại.');
    } finally {
      setStatusSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      {/* Header */}
      <div className="rounded-xl border border-slate-200 bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-extrabold text-slate-900">Quản lý người dùng</h2>
            <p className="mt-1 text-xs text-slate-500 sm:text-sm">
              Tìm kiếm, lọc theo vai trò và quản lý trạng thái khóa/mở khóa tài khoản.
            </p>
          </div>
          <button
            type="button"
            onClick={loadUsers}
            disabled={loading}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Tải lại
          </button>
        </div>

        {/* Summary KPI Strip */}
        {summary && (
          <div className="mt-4 grid divide-y divide-slate-200 rounded-lg border border-slate-200 sm:grid-cols-2 sm:divide-y-0 sm:divide-x lg:grid-cols-4">
            <div className="flex items-center justify-between px-4 py-3">
              <div>
                <div className="text-[11px] font-medium text-slate-500">Tổng tài khoản</div>
                <div className="text-lg font-extrabold text-slate-900">{summary.totalUsers ?? 0}</div>
              </div>
              <Users className="h-4 w-4 text-blue-600" />
            </div>

            <div className="flex items-center justify-between px-4 py-3">
              <div>
                <div className="text-[11px] font-medium text-slate-500">Đang hoạt động</div>
                <div className="text-lg font-extrabold text-emerald-700">{summary.activeUsers ?? 0}</div>
              </div>
              <UserCheck className="h-4 w-4 text-emerald-600" />
            </div>

            <div className="flex items-center justify-between px-4 py-3">
              <div>
                <div className="text-[11px] font-medium text-slate-500">Đã khóa</div>
                <div className="text-lg font-extrabold text-rose-700">{summary.inactiveUsers ?? 0}</div>
              </div>
              <UserX className="h-4 w-4 text-rose-600" />
            </div>

            <div className="flex items-center justify-between px-4 py-3">
              <div>
                <div className="text-[11px] font-medium text-slate-500">Admin hoạt động</div>
                <div className="text-lg font-extrabold text-indigo-700">{summary.activeAdmins ?? 0}</div>
              </div>
              <ShieldCheck className="h-4 w-4 text-indigo-600" />
            </div>
          </div>
        )}
      </div>

      {/* Filters & Table Card */}
      <div className="rounded-xl border border-slate-200 bg-white p-5">
        <div className="flex flex-wrap items-center gap-2.5">
          <div className="relative min-w-[220px] flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="search"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Tìm theo họ tên hoặc email..."
              aria-label="Tìm kiếm người dùng theo họ tên hoặc email"
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-xs focus:border-blue-600 focus:outline-none sm:text-sm"
            />
          </div>

          <select
            value={roleFilter}
            onChange={(e) => {
              setRoleFilter(e.target.value);
              setPage(1);
            }}
            aria-label="Lọc theo vai trò"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 focus:border-blue-600 focus:outline-none sm:text-sm"
          >
            <option value="ALL">Tất cả vai trò</option>
            <option value="ADMIN">Quản trị viên (ADMIN)</option>
            <option value="STUDENT">Học viên (STUDENT)</option>
          </select>

          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(1);
            }}
            aria-label="Lọc theo trạng thái"
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 focus:border-blue-600 focus:outline-none sm:text-sm"
          >
            <option value="ALL">Tất cả trạng thái</option>
            <option value="ACTIVE">Đang hoạt động</option>
            <option value="INACTIVE">Đã khóa</option>
          </select>

          {hasActiveFilters && (
            <button
              type="button"
              onClick={handleClearFilters}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              <RotateCcw className="h-3.5 w-3.5" />
              Xóa bộ lọc
            </button>
          )}
        </div>

        <div className="mt-4">
          {loading ? (
            <LoadingState label="Đang tải danh sách người dùng..." />
          ) : errorMsg ? (
            <ErrorState message={errorMsg} onRetry={loadUsers} />
          ) : users.length === 0 ? (
            <EmptyState
              title="Không tìm thấy người dùng phù hợp"
              description={
                hasActiveFilters
                  ? 'Thử thay đổi từ khóa tìm kiếm hoặc bấm "Xóa bộ lọc" để xem lại toàn bộ danh sách.'
                  : 'Chưa có dữ liệu tài khoản trong hệ thống.'
              }
            />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[760px] text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
                  <tr>
                    <th className="px-4 py-3">ID</th>
                    <th className="px-4 py-3">Họ và tên</th>
                    <th className="px-4 py-3">Email</th>
                    <th className="px-4 py-3">Vai trò</th>
                    <th className="px-4 py-3">Trạng thái</th>
                    <th className="px-4 py-3">Ngày tạo</th>
                    <th className="px-4 py-3 text-right">Thao tác</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {users.map((u) => {
                    const isSelf = currentUser?.userId && u.id === currentUser.userId;
                    const restriction = getLockRestrictionReason(u);
                    return (
                      <tr
                        key={u.id}
                        onClick={() => openDetailModal(u)}
                        className="cursor-pointer transition hover:bg-slate-50/80"
                      >
                        <td className="px-4 py-3 font-mono text-xs text-slate-600">#{u.id}</td>
                        <td className="px-4 py-3 font-semibold text-slate-900">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <span>{u.fullName || '—'}</span>
                            {isSelf && (
                              <span className="rounded-full bg-blue-100 px-2 py-0.5 text-[10px] font-bold text-blue-700">
                                Bạn
                              </span>
                            )}
                          </div>
                        </td>
                        <td className="px-4 py-3 text-xs text-slate-600">{u.email}</td>
                        <td className="px-4 py-3">
                          <RoleBadge role={u.role} />
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge isActive={Boolean(u.isActive)} />
                        </td>
                        <td className="px-4 py-3 text-xs text-slate-500">{formatDate(u.createdAt)}</td>
                        <td className="px-4 py-3 text-right whitespace-nowrap">
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              openDetailModal(u);
                            }}
                            className="mr-1.5 inline-flex items-center gap-1 rounded-lg border border-blue-200 px-2.5 py-1.5 text-xs font-semibold text-blue-700 hover:bg-blue-50"
                            title="Xem chi tiết tài khoản"
                          >
                            <Eye className="h-3.5 w-3.5" />
                            Chi tiết
                          </button>

                          {u.isActive ? (
                            <button
                              type="button"
                              disabled={Boolean(restriction)}
                              title={restriction || 'Khóa tài khoản'}
                              onClick={(e) => {
                                e.stopPropagation();
                                openStatusConfirm(u, false);
                              }}
                              className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-45"
                            >
                              <Lock className="h-3.5 w-3.5" />
                              Khóa
                            </button>
                          ) : (
                            <button
                              type="button"
                              title="Mở khóa tài khoản"
                              onClick={(e) => {
                                e.stopPropagation();
                                openStatusConfirm(u, true);
                              }}
                              className="inline-flex items-center gap-1 rounded-lg border border-emerald-200 px-2.5 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
                            >
                              <Unlock className="h-3.5 w-3.5" />
                              Mở khóa
                            </button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {/* Pagination */}
        <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3 text-xs text-slate-500">
          <div>
            Trang {page} / {totalPages} · {totalItems} tài khoản phù hợp
          </div>
          <div className="flex items-center gap-2">
            <select
              value={size}
              onChange={(e) => {
                setSize(Number(e.target.value));
                setPage(1);
              }}
              aria-label="Số dòng mỗi trang"
              className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-xs"
            >
              <option value={5}>5 / trang</option>
              <option value={10}>10 / trang</option>
              <option value={20}>20 / trang</option>
            </select>
            <button
              type="button"
              disabled={page <= 1 || loading}
              onClick={() => setPage((p) => Math.max(1, p - 1))}
              className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
            >
              <ChevronLeft className="h-3.5 w-3.5" /> Trước
            </button>
            <button
              type="button"
              disabled={page >= totalPages || loading}
              onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
              className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
            >
              Sau <ChevronRight className="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
      </div>

      {/* User Details Modal */}
      {detailOpen && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-[70] flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-lg rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <div>
                <h3 className="text-base font-bold text-slate-900">
                  Chi tiết tài khoản {detailUser?.id ? `#${detailUser.id}` : ''}
                </h3>
                <p className="text-xs text-slate-500">Thông tin hồ sơ người dùng</p>
              </div>
              <button
                type="button"
                onClick={() => setDetailOpen(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
                aria-label="Đóng"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="mt-4">
              {detailLoading ? (
                <LoadingState label="Đang tải thông tin tài khoản..." />
              ) : detailError ? (
                <ErrorState
                  message={detailError}
                  onRetry={() => detailUser?.id && openDetailModal(detailUser)}
                />
              ) : detailUser ? (
                <dl className="divide-y divide-slate-100 rounded-xl border border-slate-200 bg-slate-50/50 text-sm">
                  <div className="flex items-center justify-between gap-4 px-4 py-3">
                    <dt className="text-xs font-semibold text-slate-500">Họ và tên</dt>
                    <dd className="font-bold text-slate-900">{detailUser.fullName || '—'}</dd>
                  </div>
                  <div className="flex items-center justify-between gap-4 px-4 py-3">
                    <dt className="text-xs font-semibold text-slate-500">Email</dt>
                    <dd className="text-xs font-medium text-slate-800">{detailUser.email}</dd>
                  </div>
                  <div className="flex items-center justify-between gap-4 px-4 py-3">
                    <dt className="text-xs font-semibold text-slate-500">Vai trò</dt>
                    <dd>
                      <RoleBadge role={detailUser.role} />
                    </dd>
                  </div>
                  <div className="flex items-center justify-between gap-4 px-4 py-3">
                    <dt className="text-xs font-semibold text-slate-500">Trạng thái</dt>
                    <dd>
                      <StatusBadge isActive={Boolean(detailUser.isActive)} />
                    </dd>
                  </div>
                  <div className="flex items-center justify-between gap-4 px-4 py-3">
                    <dt className="text-xs font-semibold text-slate-500">Ngày tạo</dt>
                    <dd className="text-xs text-slate-600">{formatDateTime(detailUser.createdAt)}</dd>
                  </div>
                </dl>
              ) : null}
            </div>

            <div className="mt-5 flex flex-wrap items-center justify-end gap-2 border-t border-slate-100 pt-4">
              {detailUser && !detailLoading && !detailError && (
                detailUser.isActive ? (
                  <button
                    type="button"
                    disabled={Boolean(getLockRestrictionReason(detailUser))}
                    title={getLockRestrictionReason(detailUser) || 'Khóa tài khoản'}
                    onClick={() => openStatusConfirm(detailUser, false)}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-rose-200 bg-rose-50 px-3.5 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-100 disabled:cursor-not-allowed disabled:opacity-45"
                  >
                    <Lock className="h-3.5 w-3.5" />
                    Khóa tài khoản
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={() => openStatusConfirm(detailUser, true)}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-emerald-200 bg-emerald-50 px-3.5 py-2 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                  >
                    <Unlock className="h-3.5 w-3.5" />
                    Mở khóa tài khoản
                  </button>
                )
              )}

              <button
                type="button"
                onClick={() => setDetailOpen(false)}
                className="rounded-lg bg-[#16204f] px-4 py-2 text-xs font-semibold text-white hover:bg-[#0f1738]"
              >
                Đóng
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Confirm Status Toggle Modal */}
      <ConfirmModal
        open={Boolean(statusTarget)}
        title={nextActiveState ? 'Xác nhận mở khóa tài khoản' : 'Xác nhận khóa tài khoản'}
        message={
          statusTarget
            ? nextActiveState
              ? `Bạn có chắc chắn muốn mở khóa tài khoản "${statusTarget.fullName}" (${statusTarget.email})?`
              : `Bạn có chắc chắn muốn khóa tài khoản "${statusTarget.fullName}" (${statusTarget.email})?`
            : ''
        }
        detail={
          nextActiveState
            ? 'Tài khoản sau khi mở khóa sẽ có thể đăng nhập lại bình thường.'
            : 'Tài khoản bị khóa sẽ không thể đăng nhập và mọi phiên làm việc đang mở sẽ bị thu hồi.'
        }
        confirmLabel={nextActiveState ? 'Mở khóa tài khoản' : 'Khóa tài khoản'}
        cancelLabel="Hủy"
        danger={!nextActiveState}
        loading={statusSubmitting}
        error={statusError}
        onConfirm={handleConfirmStatusChange}
        onClose={() => !statusSubmitting && setStatusTarget(null)}
      />
    </div>
  );
}

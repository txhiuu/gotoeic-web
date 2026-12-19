import { useCallback, useEffect, useState } from 'react';
import {
  Plus,
  RefreshCw,
  Search,
  Eye,
  Pencil,
  Trash2,
  Globe,
  EyeOff,
  Lock,
  BookOpen,
  Layers,
  FilterX,
  CheckCircle2,
  X,
  ChevronLeft,
  ChevronRight,
  ShieldCheck,
} from 'lucide-react';
import { examApi } from '../../api';
import { formatDate } from '../../utils/format';
import { useToast } from '../../contexts/ToastContext';
import { LoadingState, ErrorState, EmptyState } from '../../components/common/StatusStates';
import ConfirmModal from '../../components/common/ConfirmModal';
import ExamComposerModal from '../../components/admin/ExamComposerModal';

const PAGE_SIZES = [10, 20, 50];

function SkillBadge({ skill }) {
  const styles = {
    LISTENING: 'bg-teal-50 text-teal-700 border-teal-200',
    READING: 'bg-indigo-50 text-indigo-700 border-indigo-200',
    SPEAKING: 'bg-rose-50 text-rose-700 border-rose-200',
    WRITING: 'bg-amber-50 text-amber-800 border-amber-200',
  };
  return (
    <span
      className={`inline-flex rounded-full border px-2 py-0.5 text-[10px] font-bold ${
        styles[skill] || 'bg-slate-100 text-slate-700 border-slate-200'
      }`}
    >
      {skill}
    </span>
  );
}

export default function AdminExamsPage() {
  const { showToast } = useToast();

  // Table & filter state
  const [exams, setExams] = useState([]);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(10);
  const [totalItems, setTotalItems] = useState(0);
  const [totalPages, setTotalPages] = useState(1);

  const [searchInput, setSearchInput] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [publicFilter, setPublicFilter] = useState('ALL');
  const [skillFilter, setSkillFilter] = useState('ALL');

  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  // Composer Modal (Create / Edit Exam + Sections + Composition + Order)
  const [composerOpen, setComposerOpen] = useState(false);
  const [composerExamId, setComposerExamId] = useState(null);

  // Admin Detail Modal
  const [detailExam, setDetailExam] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  // Learner Safe Preview Modal
  const [previewExam, setPreviewExam] = useState(null);
  const [previewLoading, setPreviewLoading] = useState(false);
  const [previewError, setPreviewError] = useState('');

  // Publish / Unpublish Confirm Modal
  const [visibilityTarget, setVisibilityTarget] = useState(null);
  const [visibilityLoading, setVisibilityLoading] = useState(false);
  const [visibilityError, setVisibilityError] = useState('');

  // Delete Confirm Modal
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleteLoading, setDeleteLoading] = useState(false);
  const [deleteError, setDeleteError] = useState('');

  useEffect(() => {
    const t = setTimeout(() => {
      setDebouncedSearch(searchInput.trim());
      setPage(1);
    }, 300);
    return () => clearTimeout(t);
  }, [searchInput]);

  const loadExams = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const data = await examApi.adminList({
        page,
        size,
        search: debouncedSearch,
        isPublic: publicFilter,
        skill: skillFilter,
      });
      setExams(Array.isArray(data?.items) ? data.items : []);
      setTotalItems(Number(data?.totalItems ?? 0));
      setTotalPages(Math.max(1, Number(data?.totalPages ?? 1)));
    } catch (err) {
      setErrorMsg(err.message || 'Không thể tải danh sách đề thi.');
      setExams([]);
    } finally {
      setLoading(false);
    }
  }, [page, size, debouncedSearch, publicFilter, skillFilter]);

  useEffect(() => {
    loadExams();
  }, [loadExams]);

  const hasFilters = Boolean(debouncedSearch) || publicFilter !== 'ALL' || skillFilter !== 'ALL';

  const resetFilters = () => {
    setSearchInput('');
    setDebouncedSearch('');
    setPublicFilter('ALL');
    setSkillFilter('ALL');
    setPage(1);
  };

  const openDetailModal = async (exam) => {
    setDetailExam({ ...exam, questions: [], sections: [] });
    setDetailLoading(true);
    setDetailError('');
    try {
      const detail = await examApi.getAdminById(exam.id);
      setDetailExam(detail);
    } catch (err) {
      setDetailError(err.message || 'Không tải được chi tiết đề thi.');
    } finally {
      setDetailLoading(false);
    }
  };

  const openPreviewModal = async (exam) => {
    setPreviewExam({ ...exam, questions: [], sections: [], stimuli: [] });
    setPreviewLoading(true);
    setPreviewError('');
    try {
      const data = await examApi.adminPreview(exam.id);
      setPreviewExam(data);
    } catch (err) {
      setPreviewError(err.message || 'Không tải được bản xem trước.');
    } finally {
      setPreviewLoading(false);
    }
  };

  const handleConfirmVisibility = async () => {
    if (!visibilityTarget) return;
    const nextPublic = !visibilityTarget.isPublic;
    setVisibilityLoading(true);
    setVisibilityError('');
    try {
      const res = await examApi.adminToggleVisibility(visibilityTarget.id, nextPublic);
      showToast(res.message || 'Đã cập nhật trạng thái đề thi', '', 'success');
      setVisibilityTarget(null);
      await loadExams();
    } catch (err) {
      setVisibilityError(err.message || 'Không thể thay đổi trạng thái công khai của đề thi.');
    } finally {
      setVisibilityLoading(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleteLoading(true);
    setDeleteError('');
    try {
      const res = await examApi.adminRemove(deleteTarget.id);
      showToast(res.message || 'Đã xóa đề thi', '', 'success');
      setDeleteTarget(null);
      if (exams.length === 1 && page > 1) {
        setPage((p) => p - 1);
      } else {
        await loadExams();
      }
    } catch (err) {
      setDeleteError(err.message || 'Không thể xóa đề thi này.');
    } finally {
      setDeleteLoading(false);
    }
  };

  const rangeStart = totalItems === 0 ? 0 : (page - 1) * size + 1;
  const rangeEnd = Math.min(totalItems, page * size);

  return (
    <div className="space-y-5">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-extrabold text-slate-900">Quản lý đề thi</h1>
          <p className="mt-1 text-sm text-slate-500">
            Tạo bản nháp, cấu hình Section, sắp xếp câu hỏi và quản lý trạng thái công khai.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={loadExams}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Làm mới
          </button>
          <button
            type="button"
            onClick={() => {
              setComposerExamId(null);
              setComposerOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
          >
            <Plus className="h-4 w-4" />
            Tạo đề thi mới
          </button>
        </div>
      </div>

      {/* Filters Toolbar */}
      <div className="rounded-xl border border-slate-200 bg-white p-4">
        <div className="grid gap-3 md:grid-cols-12">
          <div className="relative md:col-span-5">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="search"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Tìm theo mã đề, tên đề hoặc mô tả..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-xs focus:border-blue-600 focus:outline-none"
            />
          </div>

          <div className="md:col-span-3">
            <select
              aria-label="Lọc trạng thái công khai"
              value={publicFilter}
              onChange={(e) => {
                setPublicFilter(e.target.value);
                setPage(1);
              }}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700"
            >
              <option value="ALL">Tất cả trạng thái</option>
              <option value="true">Đang công khai</option>
              <option value="false">Bản nháp / Ẩn</option>
            </select>
          </div>

          <div className="md:col-span-2">
            <select
              aria-label="Lọc theo kỹ năng"
              value={skillFilter}
              onChange={(e) => {
                setSkillFilter(e.target.value);
                setPage(1);
              }}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700"
            >
              <option value="ALL">Tất cả kỹ năng</option>
              <option value="LISTENING">Listening</option>
              <option value="READING">Reading</option>
              <option value="SPEAKING">Speaking</option>
              <option value="WRITING">Writing</option>
              <option value="LR">Nhóm L&amp;R</option>
              <option value="SW">Nhóm S&amp;W</option>
            </select>
          </div>

          <div className="flex items-center justify-end gap-2 md:col-span-2 text-xs">
            {hasFilters && (
              <button
                type="button"
                onClick={resetFilters}
                className="inline-flex items-center gap-1 rounded-lg bg-rose-50 px-3 py-2 font-semibold text-rose-700 hover:bg-rose-100"
              >
                <FilterX className="h-3.5 w-3.5" />
                Xóa lọc
              </button>
            )}
          </div>
        </div>
      </div>

      {/* Table */}
      {loading ? (
        <LoadingState message="Đang tải danh sách đề thi..." />
      ) : errorMsg ? (
        <ErrorState message={errorMsg} onRetry={loadExams} />
      ) : exams.length === 0 ? (
        <EmptyState
          title="Chưa tìm thấy đề thi phù hợp"
          description={
            hasFilters
              ? 'Hãy thử điều chỉnh từ khóa hoặc xóa bộ lọc đang áp dụng.'
              : 'Hệ thống chưa có đề thi nào. Hãy bấm Tạo đề thi mới để bắt đầu.'
          }
          action={
            hasFilters ? (
              <button
                type="button"
                onClick={resetFilters}
                className="rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white"
              >
                Xóa bộ lọc
              </button>
            ) : null
          }
        />
      ) : (
        <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
              <thead className="bg-slate-50 text-[11px] font-bold uppercase text-slate-600">
                <tr>
                  <th className="px-4 py-3">ID / Mã đề</th>
                  <th className="px-4 py-3">Tên đề thi</th>
                  <th className="px-4 py-3">Kỹ năng &amp; Section</th>
                  <th className="px-4 py-3 text-center">Câu hỏi / Thời lượng</th>
                  <th className="px-4 py-3 text-center">Trạng thái</th>
                  <th className="px-4 py-3">Ngày tạo</th>
                  <th className="px-4 py-3 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {exams.map((ex) => {
                  const locked = ex.isProtectedMock01;
                  return (
                    <tr key={ex.id} className="hover:bg-slate-50/70">
                      <td className="px-4 py-3 align-top whitespace-nowrap">
                        <div className="font-mono font-bold text-slate-900">#{ex.id}</div>
                        <div className="mt-0.5 rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-slate-700">
                          {ex.examCode || 'Chưa gán mã'}
                        </div>
                      </td>

                      <td className="max-w-sm px-4 py-3 align-top">
                        <div className="flex flex-wrap items-center gap-1.5">
                          <span className="font-bold text-slate-900 text-sm">{ex.title}</span>
                          {locked && (
                            <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-bold text-amber-800">
                              <ShieldCheck className="h-3 w-3" />
                              Mock Test 01 (Bảo vệ)
                            </span>
                          )}
                          {!locked && ex.hasResults && (
                            <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-semibold text-slate-700">
                              <Lock className="h-3 w-3" />
                              Đã có {ex.resultCount} lượt thi
                            </span>
                          )}
                        </div>
                        {ex.description && (
                          <p className="mt-1 line-clamp-2 text-slate-500">{ex.description}</p>
                        )}
                      </td>

                      <td className="px-4 py-3 align-top">
                        <div className="flex flex-wrap gap-1">
                          {Array.isArray(ex.skills) && ex.skills.length > 0 ? (
                            ex.skills.map((s) => <SkillBadge key={s} skill={s} />)
                          ) : (
                            <span className="text-slate-400">Chưa gắn kỹ năng</span>
                          )}
                        </div>
                        <div className="mt-1 text-[11px] text-slate-500">
                          <Layers className="mr-1 inline h-3 w-3" />
                          {ex.sectionCount > 0 ? `${ex.sectionCount} sections` : 'Chế độ bài thi đơn'}
                        </div>
                      </td>

                      <td className="px-4 py-3 align-top text-center whitespace-nowrap">
                        <div className="font-bold text-slate-900">{ex.questionCount} câu</div>
                        <div className="mt-0.5 text-slate-500">{ex.durationMinutes} phút tổng</div>
                      </td>

                      <td className="px-4 py-3 align-top text-center whitespace-nowrap">
                        {ex.isPublic ? (
                          <span className="inline-flex items-center gap-1 rounded-full bg-emerald-100 px-2.5 py-1 text-[11px] font-bold text-emerald-700">
                            <Globe className="h-3 w-3" />
                            Công khai
                          </span>
                        ) : (
                          <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-bold text-slate-600">
                            <EyeOff className="h-3 w-3" />
                            Bản nháp
                          </span>
                        )}
                      </td>

                      <td className="px-4 py-3 align-top whitespace-nowrap text-slate-500">
                        {formatDate(ex.createdAt)}
                      </td>

                      <td className="px-4 py-3 align-top text-right whitespace-nowrap">
                        <div className="inline-flex items-center gap-1">
                          <button
                            type="button"
                            onClick={() => openDetailModal(ex)}
                            className="rounded-lg border border-blue-200 p-1.5 text-blue-600 hover:bg-blue-50"
                            title="Chi tiết quản trị (kèm đáp án & lời giải)"
                          >
                            <Eye className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => openPreviewModal(ex)}
                            className="rounded-lg border border-teal-200 p-1.5 text-teal-700 hover:bg-teal-50"
                            title="Xem trước dưới góc nhìn học viên (ẩn đáp án)"
                          >
                            <BookOpen className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setComposerExamId(ex.id);
                              setComposerOpen(true);
                            }}
                            className="rounded-lg border border-slate-300 p-1.5 text-slate-700 hover:bg-slate-100"
                            title={locked ? 'Xem cấu hình (Mock Test 01 được bảo vệ)' : 'Biên soạn / Chỉnh sửa đề thi'}
                          >
                            <Pencil className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            disabled={locked}
                            onClick={() => {
                              setVisibilityError('');
                              setVisibilityTarget(ex);
                            }}
                            className={`rounded-lg border p-1.5 disabled:opacity-40 ${
                              ex.isPublic
                                ? 'border-amber-200 text-amber-700 hover:bg-amber-50'
                                : 'border-emerald-200 text-emerald-700 hover:bg-emerald-50'
                            }`}
                            title={
                              locked
                                ? 'Không thể thay đổi hiển thị Mock Test 01'
                                : ex.isPublic
                                ? 'Chuyển về Bản nháp (Ẩn)'
                                : 'Công khai đề thi'
                            }
                          >
                            {ex.isPublic ? <EyeOff className="h-3.5 w-3.5" /> : <Globe className="h-3.5 w-3.5" />}
                          </button>
                          <button
                            type="button"
                            disabled={locked}
                            onClick={() => {
                              setDeleteError('');
                              setDeleteTarget(ex);
                            }}
                            className="rounded-lg border border-rose-200 p-1.5 text-rose-600 hover:bg-rose-50 disabled:opacity-40"
                            title={
                              locked
                                ? 'Mock Test 01 được bảo vệ'
                                : ex.hasResults
                                ? 'Đề đã có lịch sử thi (bị chặn xóa 409)'
                                : 'Xóa đề thi'
                            }
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {/* Pagination Footer */}
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-4 py-3 text-xs text-slate-600">
            <div className="flex items-center gap-3">
              <span>
                Hiển thị <strong>{rangeStart}</strong>–<strong>{rangeEnd}</strong> /{' '}
                <strong>{totalItems}</strong> đề thi
              </span>
              <select
                aria-label="Số đề mỗi trang"
                value={size}
                onChange={(e) => {
                  setSize(Number(e.target.value));
                  setPage(1);
                }}
                className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-xs"
              >
                {PAGE_SIZES.map((n) => (
                  <option key={n} value={n}>
                    {n} / trang
                  </option>
                ))}
              </select>
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                disabled={page <= 1}
                onClick={() => setPage((p) => Math.max(1, p - 1))}
                className="inline-flex items-center rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold hover:bg-slate-100 disabled:opacity-40"
              >
                <ChevronLeft className="h-3.5 w-3.5" />
                Trước
              </button>
              <span className="px-2 font-semibold text-slate-800">
                Trang {page} / {totalPages}
              </span>
              <button
                type="button"
                disabled={page >= totalPages}
                onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                className="inline-flex items-center rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold hover:bg-slate-100 disabled:opacity-40"
              >
                Sau
                <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Composer Wizard Modal (Create / Edit / Sections / Picker / Order) */}
      <ExamComposerModal
        open={composerOpen}
        editingExamId={composerExamId}
        onClose={() => setComposerOpen(false)}
        onSaved={loadExams}
      />

      {/* Admin Detail Modal */}
      {detailExam && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="flex max-h-[90vh] w-full max-w-4xl flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-lg">
            <div className="flex items-start justify-between border-b border-slate-200 px-6 py-4">
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-mono text-xs font-bold text-blue-700">{detailExam.examCode || `ID ${detailExam.id}`}</span>
                  <span
                    className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${
                      detailExam.isPublic ? 'bg-emerald-100 text-emerald-700' : 'bg-slate-100 text-slate-600'
                    }`}
                  >
                    {detailExam.isPublic ? 'Công khai' : 'Bản nháp'}
                  </span>
                </div>
                <h3 className="mt-1 text-base font-extrabold text-slate-900">{detailExam.title}</h3>
                <p className="text-xs text-slate-500">
                  {detailExam.durationMinutes} phút tổng · {detailExam.questionCount ?? (detailExam.questions || []).length} câu hỏi
                </p>
              </div>
              <button
                type="button"
                onClick={() => setDetailExam(null)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto p-6 text-xs space-y-4">
              {detailExam.description && <p className="text-slate-600">{detailExam.description}</p>}

              <div className="rounded-lg bg-blue-50 px-3 py-2.5 text-blue-900">
                Chế độ <strong>Quản trị viên</strong> — hiển thị đầy đủ đáp án đúng, tiêu chí chấm và lời giải chi tiết.
              </div>

              {detailLoading ? (
                <LoadingState message="Đang tải chi tiết đề thi..." />
              ) : detailError ? (
                <ErrorState message={detailError} />
              ) : (
                <>
                  {Array.isArray(detailExam.sections) && detailExam.sections.length > 0 && (
                    <div>
                      <h4 className="mb-2 font-bold text-slate-800">Cấu trúc Section ({detailExam.sections.length})</h4>
                      <div className="grid gap-2 sm:grid-cols-2">
                        {detailExam.sections.map((sec) => (
                          <div key={sec.id || sec.skill} className="rounded-xl border border-slate-200 bg-slate-50 p-3">
                            <div className="flex items-center justify-between">
                              <SkillBadge skill={sec.skill} />
                              <span className="font-bold text-slate-700">
                                {sec.questionCount} câu · {sec.durationMinutes}p
                              </span>
                            </div>
                            <div className="mt-1 font-bold text-slate-900">{sec.title}</div>
                            {sec.description && <p className="mt-0.5 text-slate-500">{sec.description}</p>}
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {(detailExam.questions || []).length === 0 ? (
                    <EmptyState title="Đề thi chưa có câu hỏi" />
                  ) : (
                    <div className="space-y-2.5">
                      <h4 className="font-bold text-slate-800">
                        Danh sách câu hỏi theo thứ tự ({detailExam.questions.length})
                      </h4>
                      {detailExam.questions.map((q, idx) => (
                        <div key={q.id} className="rounded-xl border border-slate-200 p-3.5">
                          <div className="mb-1.5 flex flex-wrap items-center justify-between gap-2">
                            <span className="font-bold text-slate-900">
                              Câu {idx + 1} (#{q.id}
                              {q.questionCode ? ` · ${q.questionCode}` : ''})
                            </span>
                            <div className="flex items-center gap-1.5">
                              <SkillBadge skill={q.skill} />
                              <span className="rounded bg-slate-100 px-2 py-0.5 font-semibold text-slate-700">
                                {q.part}
                              </span>
                              {q.correctAnswer && (
                                <span className="inline-flex items-center gap-1 rounded bg-emerald-100 px-2 py-0.5 font-bold text-emerald-700">
                                  <CheckCircle2 className="h-3 w-3" />
                                  Đáp án: {q.correctAnswer}
                                </span>
                              )}
                            </div>
                          </div>
                          <p className="font-medium text-slate-800">{q.content}</p>
                          {q.questionType === 'MCQ' ? (
                            <ul className="mt-2 grid gap-1 text-slate-600 sm:grid-cols-2">
                              <li>A. {q.optionA}</li>
                              <li>B. {q.optionB}</li>
                              <li>C. {q.optionC}</li>
                              {q.optionD && <li>D. {q.optionD}</li>}
                            </ul>
                          ) : (
                            <div className="mt-2 rounded-lg bg-amber-50/70 p-2 text-amber-900">
                              <div>Thời lượng: Chuẩn bị {q.prepSeconds ?? 0}s / Trả lời {q.responseSeconds ?? 0}s</div>
                              {q.rubric && (
                                <div className="mt-1">
                                  Rubric:{' '}
                                  {typeof q.rubric === 'string'
                                    ? q.rubric
                                    : q.rubric.scale || JSON.stringify(q.rubric)}
                                </div>
                              )}
                            </div>
                          )}
                          {q.explanation && (
                            <p className="mt-2 text-slate-500">Giải thích: {q.explanation}</p>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Safe Learner Preview Modal (NO answer keys) */}
      {previewExam && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="flex max-h-[90vh] w-full max-w-4xl flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-lg">
            <div className="flex items-start justify-between border-b border-slate-200 px-6 py-4">
              <div>
                <span className="text-[11px] font-bold uppercase tracking-wider text-teal-700">
                  Xem trước giao diện học viên
                </span>
                <h3 className="mt-0.5 text-base font-extrabold text-slate-900">{previewExam.title}</h3>
                <p className="text-xs text-slate-500">
                  {previewExam.durationMinutes} phút · {previewExam.questionCount ?? 0} câu (đã ẩn toàn bộ đáp án &amp; giải thích)
                </p>
              </div>
              <button
                type="button"
                onClick={() => setPreviewExam(null)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto p-6 text-xs space-y-4">
              {previewLoading ? (
                <LoadingState message="Đang dựng bản xem trước học viên..." />
              ) : previewError ? (
                <ErrorState message={previewError} />
              ) : (previewExam.questions || []).length === 0 ? (
                <EmptyState title="Đề thi chưa có câu hỏi để xem trước" />
              ) : (
                <div className="space-y-3">
                  {previewExam.questions.map((q, idx) => (
                    <div key={q.id} className="rounded-xl border border-slate-200 p-4">
                      <div className="mb-1.5 flex items-center justify-between text-slate-500">
                        <span className="font-bold text-slate-800">
                          Câu {idx + 1} · {q.part}
                        </span>
                        <span>{q.questionType}</span>
                      </div>
                      <p className="text-sm font-medium text-slate-900">{q.content}</p>
                      {q.questionType === 'MCQ' ? (
                        <ul className="mt-2 space-y-1 text-slate-700">
                          {q.hideOptionsDuringTest ? (
                            <li className="italic text-slate-500">
                              Phương án A/B/C{q.optionD !== undefined ? '/D' : ''} ẩn khi đang làm bài nghe
                            </li>
                          ) : (
                            <>
                              <li>A. {q.optionA}</li>
                              <li>B. {q.optionB}</li>
                              <li>C. {q.optionC}</li>
                              {q.optionD && <li>D. {q.optionD}</li>}
                            </>
                          )}
                        </ul>
                      ) : (
                        <div className="mt-2 text-slate-500">
                          Học viên thực hiện trả lời trực tiếp trên hệ thống (không hiển thị bài mẫu trước khi nộp).
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Visibility Publish / Unpublish Confirm Modal */}
      <ConfirmModal
        open={Boolean(visibilityTarget)}
        title={
          visibilityTarget?.isPublic
            ? `Ẩn đề thi "${visibilityTarget?.title}"?`
            : `Công khai đề thi "${visibilityTarget?.title}"?`
        }
        message={
          visibilityTarget?.isPublic
            ? 'Đề thi sẽ chuyển về trạng thái Bản nháp và không hiển thị trong danh sách thi thử của học viên nữa.'
            : 'Sau khi công khai, học viên có thể nhìn thấy và tham gia làm bài đề thi này.'
        }
        detail={
          visibilityTarget?.isPublic
            ? 'Lịch sử thi và chi tiết kết quả đã nộp của học viên trước đây vẫn được bảo toàn nguyên vẹn.'
            : `Hệ thống sẽ kiểm tra tính toàn vẹn của ${visibilityTarget?.questionCount || 0} câu hỏi và cấu trúc Section trước khi công khai.`
        }
        confirmLabel={visibilityTarget?.isPublic ? 'Chuyển về Bản nháp' : 'Xác nhận Công khai'}
        danger={Boolean(visibilityTarget?.isPublic)}
        loading={visibilityLoading}
        error={visibilityError}
        onConfirm={handleConfirmVisibility}
        onClose={() => {
          setVisibilityTarget(null);
          setVisibilityError('');
        }}
      />

      {/* Delete Safe Confirm Modal */}
      <ConfirmModal
        open={Boolean(deleteTarget)}
        title={`Xóa đề thi "${deleteTarget?.title}"?`}
        message={`Xác nhận xóa vĩnh viễn đề thi #${deleteTarget?.id} (${deleteTarget?.examCode || 'Chưa có mã'}).`}
        detail={
          deleteTarget?.hasResults
            ? 'Cảnh báo: Đề thi đã có lượt làm bài của học viên. Hệ thống sẽ chặn xóa (HTTP 409) để bảo vệ lịch sử thi.'
            : 'Chỉ xóa bản ghi đề thi và liên kết exams_questions/exam_sections. Câu hỏi, Stimulus và Media trong ngân hàng vẫn được giữ nguyên.'
        }
        confirmLabel="Xóa đề thi"
        danger
        loading={deleteLoading}
        error={deleteError}
        onConfirm={handleConfirmDelete}
        onClose={() => {
          setDeleteTarget(null);
          setDeleteError('');
        }}
      />
    </div>
  );
}

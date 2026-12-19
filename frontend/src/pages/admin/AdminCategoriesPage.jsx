import { useCallback, useEffect, useState } from 'react';
import {
  Plus,
  RefreshCw,
  Pencil,
  Trash2,
  Search,
  Layers,
  Tag,
  BarChart3,
  X,
} from 'lucide-react';
import { categoryAdminApi } from '../../api';
import { useToast } from '../../contexts/ToastContext';
import { LoadingState, ErrorState, EmptyState } from '../../components/common/StatusStates';
import ConfirmModal from '../../components/common/ConfirmModal';

const SKILLS = [
  { value: 'LISTENING', label: 'LISTENING (Nghe)' },
  { value: 'READING', label: 'READING (Đọc)' },
  { value: 'SPEAKING', label: 'SPEAKING (Nói)' },
  { value: 'WRITING', label: 'WRITING (Viết)' },
];

function SkillBadge({ skill }) {
  const styles = {
    LISTENING: 'bg-teal-50 text-teal-700 border-teal-200',
    READING: 'bg-indigo-50 text-indigo-700 border-indigo-200',
    SPEAKING: 'bg-rose-50 text-rose-700 border-rose-200',
    WRITING: 'bg-amber-50 text-amber-800 border-amber-200',
  };
  return (
    <span className={`inline-flex rounded-full border px-2.5 py-0.5 text-[11px] font-bold ${styles[skill] || 'bg-slate-100 text-slate-700 border-slate-200'}`}>
      {skill || '—'}
    </span>
  );
}

export default function AdminCategoriesPage() {
  const { showToast } = useToast();
  const [activeTab, setActiveTab] = useState('parts'); // 'parts' | 'topics' | 'levels'

  const [parts, setParts] = useState([]);
  const [topics, setTopics] = useState([]);
  const [levels, setLevels] = useState([]);
  const [topicSearch, setTopicSearch] = useState('');
  const [debouncedTopicSearch, setDebouncedTopicSearch] = useState('');

  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  // Form Modal
  const [formOpen, setFormOpen] = useState(false);
  const [formKind, setFormKind] = useState('parts');
  const [editingItem, setEditingItem] = useState(null);
  const [form, setForm] = useState({
    code: '',
    name: '',
    skill: 'LISTENING',
    description: '',
    defaultQuestionCount: 0,
    sortOrder: 0,
  });
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  // Delete Modal
  const [deletingTarget, setDeletingTarget] = useState(null); // { kind, item }
  const [deleteError, setDeleteError] = useState('');
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    const t = setTimeout(() => {
      setDebouncedTopicSearch(topicSearch.trim());
    }, 300);
    return () => clearTimeout(t);
  }, [topicSearch]);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const [pRes, tRes, lRes] = await Promise.all([
        categoryAdminApi.listParts(),
        categoryAdminApi.listTopics(debouncedTopicSearch),
        categoryAdminApi.listLevels(),
      ]);
      setParts(pRes.items || []);
      setTopics(tRes.items || []);
      setLevels(lRes.items || []);
    } catch (err) {
      setErrorMsg(err.message || 'Không tải được dữ liệu danh mục TOEIC.');
    } finally {
      setLoading(false);
    }
  }, [debouncedTopicSearch]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const openCreateModal = (kind) => {
    setFormKind(kind);
    setEditingItem(null);
    setForm({
      code: '',
      name: '',
      skill: 'LISTENING',
      description: '',
      defaultQuestionCount: 0,
      sortOrder: kind === 'parts' ? parts.length + 1 : kind === 'levels' ? levels.length + 1 : 0,
    });
    setFormError('');
    setFormOpen(true);
  };

  const openEditModal = (kind, item) => {
    setFormKind(kind);
    setEditingItem(item);
    setForm({
      code: item.code || '',
      name: item.name || '',
      skill: item.skill || 'LISTENING',
      description: item.description || '',
      defaultQuestionCount: item.defaultQuestionCount ?? 0,
      sortOrder: item.sortOrder ?? 0,
    });
    setFormError('');
    setFormOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setFormError('');

    if (formKind === 'parts') {
      if (!form.code.trim() || !form.name.trim()) {
        setFormError('Vui lòng nhập đầy đủ mã Part và tên Part.');
        return;
      }
    } else if (!form.name.trim()) {
      setFormError('Tên danh mục không được để trống.');
      return;
    }

    setSaving(true);
    try {
      let res;
      if (formKind === 'parts') {
        const payload = {
          code: form.code.trim(),
          name: form.name.trim(),
          skill: form.skill,
          description: form.description.trim(),
          defaultQuestionCount: Number(form.defaultQuestionCount) || 0,
          sortOrder: Number(form.sortOrder) || 0,
        };
        res = editingItem
          ? await categoryAdminApi.updatePart(editingItem.id, payload)
          : await categoryAdminApi.createPart(payload);
      } else if (formKind === 'topics') {
        const payload = {
          name: form.name.trim(),
          description: form.description.trim(),
        };
        res = editingItem
          ? await categoryAdminApi.updateTopic(editingItem.id, payload)
          : await categoryAdminApi.createTopic(payload);
      } else {
        const payload = {
          name: form.name.trim(),
          description: form.description.trim(),
          sortOrder: Number(form.sortOrder) || 0,
        };
        res = editingItem
          ? await categoryAdminApi.updateLevel(editingItem.id, payload)
          : await categoryAdminApi.createLevel(payload);
      }

      showToast(res.message || 'Lưu danh mục thành công', '', 'success');
      setFormOpen(false);
      await loadAll();
    } catch (err) {
      setFormError(err.message || 'Thao tác lưu danh mục thất bại.');
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deletingTarget || deleting) return;
    setDeleting(true);
    setDeleteError('');
    try {
      const { kind, item } = deletingTarget;
      const res =
        kind === 'parts'
          ? await categoryAdminApi.deletePart(item.id)
          : kind === 'topics'
            ? await categoryAdminApi.deleteTopic(item.id)
            : await categoryAdminApi.deleteLevel(item.id);
      showToast(res.message || 'Đã xóa danh mục', '', 'success');
      setDeletingTarget(null);
      await loadAll();
    } catch (err) {
      setDeleteError(err.message || 'Không thể xóa danh mục.');
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="space-y-5">
      {/* Header & Tabs */}
      <div className="rounded-xl border border-slate-200 bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-extrabold text-slate-900">Part TOEIC, Chủ đề &amp; Mức độ</h2>
            <p className="mt-1 text-xs text-slate-500 sm:text-sm">
              Quản lý danh mục phân loại câu hỏi 4 kỹ năng.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={loadAll}
              disabled={loading}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
              Tải lại
            </button>
            <button
              type="button"
              onClick={() => openCreateModal(activeTab)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
            >
              <Plus className="h-4 w-4" />
              {activeTab === 'parts' ? 'Thêm Part' : activeTab === 'topics' ? 'Thêm Chủ đề' : 'Thêm Mức độ'}
            </button>
          </div>
        </div>

        <div className="mt-4 flex flex-wrap gap-2 border-t border-slate-100 pt-4">
          <button
            type="button"
            onClick={() => setActiveTab('parts')}
            className={`inline-flex items-center gap-2 rounded-lg px-4 py-2 text-xs font-semibold transition ${
              activeTab === 'parts' ? 'bg-[#16204f] text-white' : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
            }`}
          >
            <Layers className="h-4 w-4" />
            Part TOEIC ({parts.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('topics')}
            className={`inline-flex items-center gap-2 rounded-lg px-4 py-2 text-xs font-semibold transition ${
              activeTab === 'topics' ? 'bg-[#16204f] text-white' : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
            }`}
          >
            <Tag className="h-4 w-4" />
            Chủ đề ({topics.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('levels')}
            className={`inline-flex items-center gap-2 rounded-lg px-4 py-2 text-xs font-semibold transition ${
              activeTab === 'levels' ? 'bg-[#16204f] text-white' : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
            }`}
          >
            <BarChart3 className="h-4 w-4" />
            Mức độ ({levels.length})
          </button>
        </div>
      </div>

      {/* Main List Card */}
      <div className="rounded-xl border border-slate-200 bg-white p-5">
        {activeTab === 'topics' && (
          <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
            <div className="relative w-full max-w-sm">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <input
                type="search"
                value={topicSearch}
                onChange={(e) => setTopicSearch(e.target.value)}
                placeholder="Tìm theo tên hoặc mô tả chủ đề..."
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-xs focus:border-blue-600 focus:outline-none sm:text-sm"
              />
            </div>
          </div>
        )}

        {loading ? (
          <LoadingState label="Đang tải danh mục TOEIC..." />
        ) : errorMsg ? (
          <ErrorState message={errorMsg} onRetry={loadAll} />
        ) : activeTab === 'parts' ? (
          parts.length === 0 ? (
            <EmptyState title="Chưa có Part nào" description='Bấm "Thêm Part" để tạo mới.' />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[760px] text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
                  <tr>
                    <th className="px-4 py-3">ID</th>
                    <th className="px-4 py-3">Mã Part</th>
                    <th className="px-4 py-3">Tên Part</th>
                    <th className="px-4 py-3">Kỹ năng</th>
                    <th className="px-4 py-3">Số câu chuẩn</th>
                    <th className="px-4 py-3">Thứ tự</th>
                    <th className="px-4 py-3">Đang tham chiếu</th>
                    <th className="px-4 py-3 text-right">Thao tác</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {parts.map((p) => (
                    <tr key={p.id} className="hover:bg-slate-50/70">
                      <td className="px-4 py-3 font-mono text-xs text-slate-500">#{p.id}</td>
                      <td className="px-4 py-3 font-bold text-slate-900">{p.code}</td>
                      <td className="px-4 py-3">
                        <div className="font-semibold text-slate-800">{p.name}</div>
                        {p.description && <div className="text-xs text-slate-500">{p.description}</div>}
                      </td>
                      <td className="px-4 py-3">
                        <SkillBadge skill={p.skill} />
                      </td>
                      <td className="px-4 py-3 text-xs font-semibold text-slate-700">{p.defaultQuestionCount}</td>
                      <td className="px-4 py-3 text-xs text-slate-600">{p.sortOrder}</td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {p.questionCount || 0} câu · {p.stimulusCount || 0} stimulus
                      </td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => openEditModal('parts', p)}
                          className="mr-1.5 inline-flex rounded-lg border border-slate-300 p-1.5 text-slate-600 hover:bg-slate-100"
                          title="Sửa Part"
                        >
                          <Pencil className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          disabled={Boolean(p.inUse)}
                          title={p.inUse ? 'Part đang được tham chiếu bởi câu hỏi/Stimulus' : 'Xóa Part'}
                          onClick={() => {
                            setDeletingTarget({ kind: 'parts', item: p });
                            setDeleteError('');
                          }}
                          className="inline-flex rounded-lg border border-rose-200 p-1.5 text-rose-600 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-40"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        ) : activeTab === 'topics' ? (
          topics.length === 0 ? (
            <EmptyState
              title="Không có chủ đề phù hợp"
              description={debouncedTopicSearch ? 'Thử từ khóa tìm kiếm khác.' : 'Bấm "Thêm Chủ đề" để tạo mới.'}
            />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[680px] text-left text-sm">
                <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
                  <tr>
                    <th className="px-4 py-3">ID</th>
                    <th className="px-4 py-3">Tên Chủ đề</th>
                    <th className="px-4 py-3">Mô tả</th>
                    <th className="px-4 py-3">Số câu hỏi</th>
                    <th className="px-4 py-3 text-right">Thao tác</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {topics.map((t) => (
                    <tr key={t.id} className="hover:bg-slate-50/70">
                      <td className="px-4 py-3 font-mono text-xs text-slate-500">#{t.id}</td>
                      <td className="px-4 py-3 font-semibold text-slate-900">{t.name}</td>
                      <td className="px-4 py-3 text-xs text-slate-600">{t.description || '—'}</td>
                      <td className="px-4 py-3 text-xs font-semibold text-slate-700">{t.questionCount || 0}</td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => openEditModal('topics', t)}
                          className="mr-1.5 inline-flex rounded-lg border border-slate-300 p-1.5 text-slate-600 hover:bg-slate-100"
                          title="Sửa Chủ đề"
                        >
                          <Pencil className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          disabled={Boolean(t.inUse)}
                          title={t.inUse ? 'Chủ đề đang được sử dụng bởi câu hỏi' : 'Xóa Chủ đề'}
                          onClick={() => {
                            setDeletingTarget({ kind: 'topics', item: t });
                            setDeleteError('');
                          }}
                          className="inline-flex rounded-lg border border-rose-200 p-1.5 text-rose-600 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-40"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        ) : levels.length === 0 ? (
          <EmptyState title="Chưa có Mức độ nào" description='Bấm "Thêm Mức độ" để tạo mới.' />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[680px] text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
                <tr>
                  <th className="px-4 py-3">ID</th>
                  <th className="px-4 py-3">Tên Mức độ</th>
                  <th className="px-4 py-3">Mô tả</th>
                  <th className="px-4 py-3">Thứ tự</th>
                  <th className="px-4 py-3">Số câu hỏi</th>
                  <th className="px-4 py-3 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {levels.map((lv) => (
                  <tr key={lv.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3 font-mono text-xs text-slate-500">#{lv.id}</td>
                    <td className="px-4 py-3 font-semibold text-slate-900">{lv.name}</td>
                    <td className="px-4 py-3 text-xs text-slate-600">{lv.description || '—'}</td>
                    <td className="px-4 py-3 text-xs text-slate-600">{lv.sortOrder}</td>
                    <td className="px-4 py-3 text-xs font-semibold text-slate-700">{lv.questionCount || 0}</td>
                    <td className="px-4 py-3 text-right whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => openEditModal('levels', lv)}
                        className="mr-1.5 inline-flex rounded-lg border border-slate-300 p-1.5 text-slate-600 hover:bg-slate-100"
                        title="Sửa Mức độ"
                      >
                        <Pencil className="h-3.5 w-3.5" />
                      </button>
                      <button
                        type="button"
                        disabled={Boolean(lv.inUse)}
                        title={lv.inUse ? 'Mức độ đang được sử dụng bởi câu hỏi' : 'Xóa Mức độ'}
                        onClick={() => {
                          setDeletingTarget({ kind: 'levels', item: lv });
                          setDeleteError('');
                        }}
                        className="inline-flex rounded-lg border border-rose-200 p-1.5 text-rose-600 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-40"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Create / Edit Category Modal */}
      {formOpen && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-[70] flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-lg rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-base font-bold text-slate-900">
                {editingItem ? 'Cập nhật ' : 'Thêm '}
                {formKind === 'parts' ? 'Part TOEIC' : formKind === 'topics' ? 'Chủ đề' : 'Mức độ'}
              </h3>
              <button
                type="button"
                onClick={() => setFormOpen(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleSave} className="mt-4 space-y-4">
              {formKind === 'parts' && (
                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-slate-700">Mã Part *</label>
                    <input
                      type="text"
                      value={form.code}
                      onChange={(e) => setForm({ ...form, code: e.target.value })}
                      placeholder="VD: Part 5"
                      className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-slate-700">Kỹ năng *</label>
                    <select
                      value={form.skill}
                      onChange={(e) => setForm({ ...form, skill: e.target.value })}
                      className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                    >
                      {SKILLS.map((s) => (
                        <option key={s.value} value={s.value}>
                          {s.label}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>
              )}

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  {formKind === 'parts' ? 'Tên Part *' : formKind === 'topics' ? 'Tên Chủ đề *' : 'Tên Mức độ *'}
                </label>
                <input
                  type="text"
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  placeholder={formKind === 'levels' ? 'VD: Advanced (855-990)' : 'Nhập tên danh mục...'}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              {(formKind === 'parts' || formKind === 'levels') && (
                <div className="grid gap-3 sm:grid-cols-2">
                  {formKind === 'parts' && (
                    <div>
                      <label className="mb-1 block text-xs font-semibold text-slate-700">Số câu mặc định</label>
                      <input
                        type="number"
                        min={0}
                        value={form.defaultQuestionCount}
                        onChange={(e) => setForm({ ...form, defaultQuestionCount: e.target.value })}
                        className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                      />
                    </div>
                  )}
                  <div>
                    <label className="mb-1 block text-xs font-semibold text-slate-700">Thứ tự hiển thị</label>
                    <input
                      type="number"
                      min={0}
                      value={form.sortOrder}
                      onChange={(e) => setForm({ ...form, sortOrder: e.target.value })}
                      className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                </div>
              )}

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Mô tả</label>
                <textarea
                  rows={2}
                  value={form.description}
                  onChange={(e) => setForm({ ...form, description: e.target.value })}
                  placeholder="Mô tả ngắn gọn..."
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              {formError && (
                <div className="rounded-lg bg-rose-50 p-3 text-xs font-medium text-rose-700">{formError}</div>
              )}

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setFormOpen(false)}
                  className="rounded-lg border border-slate-300 px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
                >
                  {saving ? 'Đang lưu...' : 'Lưu thay đổi'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      <ConfirmModal
        open={Boolean(deletingTarget)}
        title="Xác nhận xóa danh mục"
        message={
          deletingTarget
            ? `Bạn có chắc chắn muốn xóa ${
                deletingTarget.kind === 'parts'
                  ? `Part "${deletingTarget.item.code}"`
                  : deletingTarget.kind === 'topics'
                    ? `Chủ đề "${deletingTarget.item.name}"`
                    : `Mức độ "${deletingTarget.item.name}"`
              }?`
            : ''
        }
        confirmLabel="Xóa danh mục"
        danger
        loading={deleting}
        error={deleteError}
        onConfirm={handleConfirmDelete}
        onClose={() => !deleting && setDeletingTarget(null)}
      />
    </div>
  );
}

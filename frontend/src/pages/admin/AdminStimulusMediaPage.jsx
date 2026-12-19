import { useCallback, useEffect, useState } from 'react';
import { useLocation } from 'react-router-dom';
import {
  Plus,
  RefreshCw,
  Pencil,
  Trash2,
  Search,
  Eye,
  Image as ImageIcon,
  Music,
  FileText,
  Upload,
  ChevronLeft,
  ChevronRight,
  X,
  RotateCcw,
} from 'lucide-react';
import { categoryAdminApi, mediaAdminApi, stimulusApi } from '../../api';
import { useToast } from '../../contexts/ToastContext';
import { formatDateTime } from '../../utils/format';
import { LoadingState, ErrorState, EmptyState } from '../../components/common/StatusStates';
import ConfirmModal from '../../components/common/ConfirmModal';

const STIMULUS_TYPES = [
  'AUDIO_GROUP',
  'PASSAGE',
  'MULTIPLE_PASSAGE',
  'INFO_TABLE',
  'EMAIL_THREAD',
  'NOTICE',
  'ARTICLE',
];

function formatFileSize(bytes) {
  if (!bytes || Number.isNaN(Number(bytes))) return '—';
  const n = Number(bytes);
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
  return `${(n / (1024 * 1024)).toFixed(2)} MB`;
}

export default function AdminStimulusMediaPage() {
  const { showToast } = useToast();
  const location = useLocation();
  const [activeTab, setActiveTab] = useState(
    location.pathname === '/admin/media' ? 'media' : 'stimuli'
  );

  // Reference categories
  const [parts, setParts] = useState([]);

  // ==================== STIMULI STATE ====================
  const [stimuli, setStimuli] = useState([]);
  const [stimPage, setStimPage] = useState(1);
  const [stimSize, setStimSize] = useState(10);
  const [stimTotal, setStimTotal] = useState(0);
  const [stimPages, setStimPages] = useState(1);
  const [stimSearchInput, setStimSearchInput] = useState('');
  const [stimDebouncedSearch, setStimDebouncedSearch] = useState('');
  const [stimSkillFilter, setStimSkillFilter] = useState('ALL');
  const [stimPartFilter, setStimPartFilter] = useState('');
  const [stimTypeFilter, setStimTypeFilter] = useState('ALL');
  const [stimLoading, setStimLoading] = useState(true);
  const [stimError, setStimError] = useState('');

  // Stimulus Detail & Form Modals
  const [stimDetail, setStimDetail] = useState(null);
  const [stimDetailLoading, setStimDetailLoading] = useState(false);
  const [stimFormOpen, setStimFormOpen] = useState(false);
  const [editingStim, setEditingStim] = useState(null);
  const [stimForm, setStimForm] = useState({
    stimulusCode: '',
    skill: 'READING',
    partId: '',
    stimulusType: 'PASSAGE',
    title: '',
    contentText: '',
    translationVi: '',
    audioUrl: '',
    imageUrl: '',
    transcriptEn: '',
    transcriptVi: '',
    documentsJson: '',
  });
  const [stimFormError, setStimFormError] = useState('');
  const [stimSaving, setStimSaving] = useState(false);
  const [deletingStim, setDeletingStim] = useState(null);
  const [deleteStimError, setDeleteStimError] = useState('');
  const [deletingStimLoading, setDeletingStimLoading] = useState(false);

  // ==================== MEDIA STATE ====================
  const [mediaItems, setMediaItems] = useState([]);
  const [mediaPage, setMediaPage] = useState(1);
  const [mediaSize, setMediaSize] = useState(10);
  const [mediaTotal, setMediaTotal] = useState(0);
  const [mediaPages, setMediaPages] = useState(1);
  const [mediaSearchInput, setMediaSearchInput] = useState('');
  const [mediaDebouncedSearch, setMediaDebouncedSearch] = useState('');
  const [mediaTypeFilter, setMediaTypeFilter] = useState('ALL');
  const [mediaLoading, setMediaLoading] = useState(true);
  const [mediaError, setMediaError] = useState('');

  // Upload & Replace Modals
  const [uploadOpen, setUploadOpen] = useState(false);
  const [uploadType, setUploadType] = useState('IMAGE');
  const [uploadFile, setUploadFile] = useState(null);
  const [uploadAltText, setUploadAltText] = useState('');
  const [uploadCode, setUploadCode] = useState('');
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState('');

  const [replaceTarget, setReplaceTarget] = useState(null);
  const [replaceFile, setReplaceFile] = useState(null);
  const [replaceAltText, setReplaceAltText] = useState('');
  const [replaceConfirmed, setReplaceConfirmed] = useState(false);
  const [replacing, setReplacing] = useState(false);
  const [replaceError, setReplaceError] = useState('');

  const [deletingMedia, setDeletingMedia] = useState(null);
  const [deleteMediaError, setDeleteMediaError] = useState('');
  const [deletingMediaLoading, setDeletingMediaLoading] = useState(false);

  useEffect(() => {
    setActiveTab(location.pathname === '/admin/media' ? 'media' : 'stimuli');
  }, [location.pathname]);

  useEffect(() => {
    categoryAdminApi
      .listParts()
      .then((res) => setParts(res.items || []))
      .catch(() => setParts([]));
  }, []);

  useEffect(() => {
    const t = setTimeout(() => {
      const trimmed = stimSearchInput.trim();
      if (trimmed !== stimDebouncedSearch) {
        setStimPage(1);
        setStimDebouncedSearch(trimmed);
      }
    }, 300);
    return () => clearTimeout(t);
  }, [stimSearchInput, stimDebouncedSearch]);

  useEffect(() => {
    const t = setTimeout(() => {
      const trimmed = mediaSearchInput.trim();
      if (trimmed !== mediaDebouncedSearch) {
        setMediaPage(1);
        setMediaDebouncedSearch(trimmed);
      }
    }, 300);
    return () => clearTimeout(t);
  }, [mediaSearchInput, mediaDebouncedSearch]);

  const loadStimuli = useCallback(async () => {
    setStimLoading(true);
    setStimError('');
    try {
      const res = await stimulusApi.list({
        page: stimPage,
        size: stimSize,
        search: stimDebouncedSearch,
        skill: stimSkillFilter,
        partId: stimPartFilter,
        stimulusType: stimTypeFilter,
      });
      setStimuli(res.items || []);
      setStimTotal(Number(res.totalItems || 0));
      setStimPages(Math.max(1, Number(res.totalPages || 1)));
    } catch (err) {
      setStimError(err.message || 'Không tải được danh sách Stimulus.');
    } finally {
      setStimLoading(false);
    }
  }, [stimPage, stimSize, stimDebouncedSearch, stimSkillFilter, stimPartFilter, stimTypeFilter]);

  const loadMedia = useCallback(async () => {
    setMediaLoading(true);
    setMediaError('');
    try {
      const res = await mediaAdminApi.list({
        page: mediaPage,
        size: mediaSize,
        search: mediaDebouncedSearch,
        mediaType: mediaTypeFilter,
      });
      setMediaItems(res.items || []);
      setMediaTotal(Number(res.totalItems || 0));
      setMediaPages(Math.max(1, Number(res.totalPages || 1)));
    } catch (err) {
      setMediaError(err.message || 'Không tải được thư viện Media.');
    } finally {
      setMediaLoading(false);
    }
  }, [mediaPage, mediaSize, mediaDebouncedSearch, mediaTypeFilter]);

  useEffect(() => {
    loadStimuli();
  }, [loadStimuli]);

  useEffect(() => {
    loadMedia();
  }, [loadMedia]);

  const openStimDetail = async (item) => {
    setStimDetail({ ...item, linkedQuestions: [] });
    setStimDetailLoading(true);
    try {
      const res = await stimulusApi.getById(item.id);
      if (res?.item) setStimDetail(res.item);
    } catch (err) {
      showToast('Không tải được chi tiết Stimulus', err.message, 'error');
    } finally {
      setStimDetailLoading(false);
    }
  };

  const openCreateStim = () => {
    const defaultPart = parts.find((p) => p.skill === 'READING') || parts[0];
    setEditingStim(null);
    setStimForm({
      stimulusCode: `STIM_${Date.now().toString().slice(-6)}`,
      skill: defaultPart?.skill || 'READING',
      partId: defaultPart?.id ? String(defaultPart.id) : '',
      stimulusType: defaultPart?.skill === 'LISTENING' ? 'AUDIO_GROUP' : 'PASSAGE',
      title: '',
      contentText: '',
      translationVi: '',
      audioUrl: '',
      imageUrl: '',
      transcriptEn: '',
      transcriptVi: '',
      documentsJson: '',
    });
    setStimFormError('');
    setStimFormOpen(true);
  };

  const openEditStim = (s) => {
    setEditingStim(s);
    setStimForm({
      stimulusCode: s.stimulusCode || '',
      skill: s.skill || 'READING',
      partId: s.partId != null ? String(s.partId) : '',
      stimulusType: s.stimulusType || 'PASSAGE',
      title: s.title || '',
      contentText: s.contentText || '',
      translationVi: s.translationVi || '',
      audioUrl: s.audioUrl || '',
      imageUrl: s.imageUrl || '',
      transcriptEn: s.transcriptEn || '',
      transcriptVi: s.transcriptVi || '',
      documentsJson: s.documentsJson || '',
    });
    setStimFormError('');
    setStimFormOpen(true);
  };

  const handleStimSave = async (e) => {
    e.preventDefault();
    setStimFormError('');
    if (!stimForm.stimulusCode.trim()) {
      setStimFormError('Mã Stimulus không được để trống.');
      return;
    }
    if (stimForm.documentsJson.trim()) {
      try {
        const parsed = JSON.parse(stimForm.documentsJson.trim());
        if (!Array.isArray(parsed)) {
          setStimFormError('documentsJson phải là một JSON array hợp lệ.');
          return;
        }
      } catch {
        setStimFormError('documentsJson không đúng định dạng JSON.');
        return;
      }
    }

    const payload = {
      stimulusCode: stimForm.stimulusCode.trim(),
      skill: stimForm.skill,
      partId: stimForm.partId ? Number(stimForm.partId) : null,
      stimulusType: stimForm.stimulusType.trim() || 'PASSAGE',
      title: stimForm.title.trim() || null,
      contentText: stimForm.contentText.trim() || null,
      translationVi: stimForm.translationVi.trim() || null,
      audioUrl: stimForm.audioUrl.trim() || null,
      imageUrl: stimForm.imageUrl.trim() || null,
      transcriptEn: stimForm.transcriptEn.trim() || null,
      transcriptVi: stimForm.transcriptVi.trim() || null,
      documentsJson: stimForm.documentsJson.trim() || null,
    };

    setStimSaving(true);
    try {
      const res = editingStim
        ? await stimulusApi.update(editingStim.id, payload)
        : await stimulusApi.create(payload);
      showToast(res.message || 'Lưu Stimulus thành công', '', 'success');
      setStimFormOpen(false);
      await loadStimuli();
    } catch (err) {
      setStimFormError(err.message || 'Lưu Stimulus thất bại.');
    } finally {
      setStimSaving(false);
    }
  };

  const handleConfirmDeleteStim = async () => {
    if (!deletingStim || deletingStimLoading) return;
    setDeletingStimLoading(true);
    setDeleteStimError('');
    try {
      const res = await stimulusApi.remove(deletingStim.id);
      showToast(res.message || 'Đã xóa Stimulus', '', 'success');
      setDeletingStim(null);
      await loadStimuli();
    } catch (err) {
      setDeleteStimError(err.message || 'Không thể xóa Stimulus.');
    } finally {
      setDeletingStimLoading(false);
    }
  };

  const validateClientUpload = (file, type) => {
    if (!file) return 'Vui lòng chọn tệp từ máy tính.';
    const max = type === 'IMAGE' ? 5 * 1024 * 1024 : 15 * 1024 * 1024;
    if (file.size > max) {
      return type === 'IMAGE' ? 'Ảnh tải lên tối đa 5MB.' : 'Audio tải lên tối đa 15MB.';
    }
    const ext = file.name.split('.').pop()?.toLowerCase() || '';
    const allowed = type === 'IMAGE' ? ['jpg', 'jpeg', 'png', 'webp'] : ['mp3', 'wav', 'ogg', 'm4a', 'webm'];
    if (!allowed.includes(ext)) {
      return `Định dạng .${ext} không được hỗ trợ cho ${type}.`;
    }
    return '';
  };

  const handleUploadSubmit = async (e) => {
    e.preventDefault();
    setUploadError('');
    const errText = validateClientUpload(uploadFile, uploadType);
    if (errText) {
      setUploadError(errText);
      return;
    }

    const fd = new FormData();
    fd.append('file', uploadFile);
    fd.append('mediaType', uploadType);
    if (uploadAltText.trim()) fd.append('altText', uploadAltText.trim());
    if (uploadCode.trim()) fd.append('assetCode', uploadCode.trim());

    setUploading(true);
    try {
      const res = await mediaAdminApi.upload(fd);
      showToast(res.message || 'Upload media thành công', res.asset?.filePath || '', 'success');
      setUploadOpen(false);
      setUploadFile(null);
      setUploadAltText('');
      setUploadCode('');
      await loadMedia();
    } catch (err) {
      setUploadError(err.message || 'Upload media thất bại.');
    } finally {
      setUploading(false);
    }
  };

  const handleReplaceSubmit = async (e) => {
    e.preventDefault();
    if (!replaceTarget || replacing) return;
    setReplaceError('');
    if (!replaceConfirmed) {
      setReplaceError('Vui lòng đánh dấu xác nhận thay thế tệp hiện tại.');
      return;
    }
    const errText = validateClientUpload(replaceFile, replaceTarget.mediaType);
    if (errText) {
      setReplaceError(errText);
      return;
    }

    const fd = new FormData();
    fd.append('file', replaceFile);
    fd.append('confirmReplace', 'true');
    fd.append('altText', replaceAltText.trim());

    setReplacing(true);
    try {
      const res = await mediaAdminApi.replace(replaceTarget.id, fd);
      showToast(res.message || 'Đã thay thế media thành công', '', 'success');
      setReplaceTarget(null);
      setReplaceFile(null);
      setReplaceConfirmed(false);
      await Promise.all([loadMedia(), loadStimuli()]);
    } catch (err) {
      setReplaceError(err.message || 'Thay thế media thất bại.');
    } finally {
      setReplacing(false);
    }
  };

  const handleConfirmDeleteMedia = async () => {
    if (!deletingMedia || deletingMediaLoading) return;
    setDeletingMediaLoading(true);
    setDeleteMediaError('');
    try {
      const res = await mediaAdminApi.remove(deletingMedia.id);
      showToast(res.message || 'Đã xóa media', '', 'success');
      setDeletingMedia(null);
      await loadMedia();
    } catch (err) {
      setDeleteMediaError(err.message || 'Không thể xóa tài nguyên media.');
    } finally {
      setDeletingMediaLoading(false);
    }
  };

  const handleInlineUploadForStim = async (file, mediaType) => {
    const errMsg = validateClientUpload(file, mediaType);
    if (errMsg) {
      showToast('Tệp không hợp lệ', errMsg, 'error');
      return;
    }
    const fd = new FormData();
    fd.append('file', file);
    fd.append('mediaType', mediaType);
    try {
      const res = await mediaAdminApi.upload(fd);
      const url = res.asset?.filePath;
      if (url) {
        setStimForm((prev) => ({
          ...prev,
          ...(mediaType === 'AUDIO' ? { audioUrl: url } : { imageUrl: url }),
        }));
        showToast('Upload thành công', url, 'success');
        loadMedia();
      }
    } catch (err) {
      showToast('Upload thất bại', err.message, 'error');
    }
  };

  const stimPartsFiltered = parts.filter((p) => p.skill === stimForm.skill);

  return (
    <div className="space-y-5">
      {/* Header & Tabs */}
      <div className="rounded-xl border border-slate-200 bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-extrabold text-slate-900">Stimulus &amp; Thư viện Media</h2>
            <p className="mt-1 text-xs text-slate-500 sm:text-sm">
              Quản lý đoạn hội thoại, bài đọc dùng chung và tệp hình ảnh, audio TOEIC.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => (activeTab === 'stimuli' ? loadStimuli() : loadMedia())}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              <RefreshCw className="h-3.5 w-3.5" /> Tải lại
            </button>
            {activeTab === 'stimuli' ? (
              <button
                type="button"
                onClick={openCreateStim}
                className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
              >
                <Plus className="h-4 w-4" /> Tạo Stimulus
              </button>
            ) : (
              <button
                type="button"
                onClick={() => {
                  setUploadError('');
                  setUploadFile(null);
                  setUploadOpen(true);
                }}
                className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
              >
                <Upload className="h-4 w-4" /> Tải lên Media
              </button>
            )}
          </div>
        </div>

        <div className="mt-4 flex flex-wrap gap-2 border-t border-slate-100 pt-4">
          <button
            type="button"
            onClick={() => setActiveTab('stimuli')}
            className={`inline-flex items-center gap-2 rounded-lg px-4 py-2 text-xs font-semibold transition ${
              activeTab === 'stimuli' ? 'bg-[#16204f] text-white' : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
            }`}
          >
            <FileText className="h-4 w-4" />
            Stimuli ({stimTotal})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('media')}
            className={`inline-flex items-center gap-2 rounded-lg px-4 py-2 text-xs font-semibold transition ${
              activeTab === 'media' ? 'bg-[#16204f] text-white' : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
            }`}
          >
            <ImageIcon className="h-4 w-4" />
            Thư viện Media ({mediaTotal})
          </button>
        </div>
      </div>

      {/* TAB 1: STIMULI */}
      {activeTab === 'stimuli' && (
        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex flex-wrap items-center gap-2.5">
            <div className="relative min-w-[220px] flex-1">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <input
                type="search"
                value={stimSearchInput}
                onChange={(e) => setStimSearchInput(e.target.value)}
                placeholder="Tìm theo mã Stimulus, tiêu đề hoặc nội dung..."
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-xs focus:border-blue-600 focus:outline-none sm:text-sm"
              />
            </div>

            <select
              value={stimSkillFilter}
              onChange={(e) => {
                setStimSkillFilter(e.target.value);
                setStimPage(1);
              }}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium"
            >
              <option value="ALL">Tất cả kỹ năng</option>
              <option value="LISTENING">LISTENING</option>
              <option value="READING">READING</option>
              <option value="SPEAKING">SPEAKING</option>
              <option value="WRITING">WRITING</option>
            </select>

            <select
              value={stimPartFilter}
              onChange={(e) => {
                setStimPartFilter(e.target.value);
                setStimPage(1);
              }}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium"
            >
              <option value="">Tất cả Part</option>
              {parts.map((p) => (
                <option key={p.id} value={String(p.id)}>
                  {p.code}
                </option>
              ))}
            </select>

            <select
              value={stimTypeFilter}
              onChange={(e) => {
                setStimTypeFilter(e.target.value);
                setStimPage(1);
              }}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-medium"
            >
              <option value="ALL">Tất cả loại Stimulus</option>
              {STIMULUS_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>

            {(stimSearchInput.trim() || stimSkillFilter !== 'ALL' || stimPartFilter || stimTypeFilter !== 'ALL') && (
              <button
                type="button"
                onClick={() => {
                  setStimSearchInput('');
                  setStimDebouncedSearch('');
                  setStimSkillFilter('ALL');
                  setStimPartFilter('');
                  setStimTypeFilter('ALL');
                  setStimPage(1);
                }}
                className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
              >
                <RotateCcw className="h-3.5 w-3.5" /> Xóa lọc
              </button>
            )}
          </div>

          <div className="mt-4">
            {stimLoading ? (
              <LoadingState label="Đang tải danh sách Stimulus..." />
            ) : stimError ? (
              <ErrorState message={stimError} onRetry={loadStimuli} />
            ) : stimuli.length === 0 ? (
              <EmptyState title="Không có Stimulus phù hợp" description='Thử đổi bộ lọc hoặc bấm "Tạo Stimulus".' />
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[780px] text-left text-sm">
                  <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
                    <tr>
                      <th className="px-4 py-3">Mã Stimulus</th>
                      <th className="px-4 py-3">Skill / Part</th>
                      <th className="px-4 py-3">Loại</th>
                      <th className="px-4 py-3">Tiêu đề / Mô tả</th>
                      <th className="px-4 py-3">Media</th>
                      <th className="px-4 py-3">Câu hỏi</th>
                      <th className="px-4 py-3 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {stimuli.map((s) => (
                      <tr key={s.id} className="hover:bg-slate-50/70">
                        <td className="px-4 py-3 font-mono text-xs font-semibold text-slate-800">
                          #{s.id} · {s.stimulusCode}
                        </td>
                        <td className="px-4 py-3 text-xs">
                          <span className="font-bold text-slate-800">{s.skill}</span>
                          {s.partCode && <span className="ml-1.5 rounded bg-slate-100 px-1.5 py-0.5 text-[11px]">{s.partCode}</span>}
                        </td>
                        <td className="px-4 py-3 text-xs font-mono text-slate-600">{s.stimulusType}</td>
                        <td className="max-w-sm px-4 py-3 text-xs text-slate-800">
                          <div className="font-semibold line-clamp-1">{s.title || '—'}</div>
                          {s.contentText && <div className="text-[11px] text-slate-500 line-clamp-1">{s.contentText}</div>}
                        </td>
                        <td className="px-4 py-3 text-xs">
                          <div className="flex items-center gap-1.5">
                            {s.audioUrl && (
                              <span className="inline-flex items-center gap-1 rounded bg-teal-50 px-2 py-0.5 text-[11px] font-semibold text-teal-700">
                                <Music className="h-3 w-3" /> Audio
                              </span>
                            )}
                            {s.imageUrl && (
                              <span className="inline-flex items-center gap-1 rounded bg-blue-50 px-2 py-0.5 text-[11px] font-semibold text-blue-700">
                                <ImageIcon className="h-3 w-3" /> Ảnh
                              </span>
                            )}
                            {!s.audioUrl && !s.imageUrl && <span className="text-slate-400">—</span>}
                          </div>
                        </td>
                        <td className="px-4 py-3 text-xs font-semibold text-slate-700">{s.questionCount || 0}</td>
                        <td className="px-4 py-3 text-right whitespace-nowrap">
                          <button
                            type="button"
                            onClick={() => openStimDetail(s)}
                            className="mr-1 inline-flex rounded-lg border border-blue-200 p-1.5 text-blue-700 hover:bg-blue-50"
                            title="Xem chi tiết & câu hỏi liên kết"
                          >
                            <Eye className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => openEditStim(s)}
                            className="mr-1 inline-flex rounded-lg border border-slate-300 p-1.5 text-slate-600 hover:bg-slate-100"
                            title="Sửa Stimulus"
                          >
                            <Pencil className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            disabled={Number(s.questionCount || 0) > 0}
                            title={Number(s.questionCount || 0) > 0 ? 'Đang có câu hỏi tham chiếu Stimulus này' : 'Xóa Stimulus'}
                            onClick={() => {
                              setDeletingStim(s);
                              setDeleteStimError('');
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

          <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3 text-xs text-slate-500">
            <div>
              Trang {stimPage} / {stimPages} · {stimTotal} Stimulus
            </div>
            <div className="flex items-center gap-2">
              <select
                value={stimSize}
                onChange={(e) => {
                  setStimSize(Number(e.target.value));
                  setStimPage(1);
                }}
                className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-xs"
              >
                <option value={10}>10 / trang</option>
                <option value={20}>20 / trang</option>
              </select>
              <button
                type="button"
                disabled={stimPage <= 1}
                onClick={() => setStimPage((p) => Math.max(1, p - 1))}
                className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1 font-semibold text-slate-700 disabled:opacity-40"
              >
                <ChevronLeft className="h-3.5 w-3.5" /> Trước
              </button>
              <button
                type="button"
                disabled={stimPage >= stimPages}
                onClick={() => setStimPage((p) => Math.min(stimPages, p + 1))}
                className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1 font-semibold text-slate-700 disabled:opacity-40"
              >
                Sau <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        </div>
      )}

      {/* TAB 2: MEDIA LIBRARY */}
      {activeTab === 'media' && (
        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex flex-wrap items-center gap-2.5">
            <div className="relative min-w-[220px] flex-1">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <input
                type="search"
                value={mediaSearchInput}
                onChange={(e) => setMediaSearchInput(e.target.value)}
                placeholder="Tìm theo mã tệp, URL hoặc mô tả..."
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-xs focus:border-blue-600 focus:outline-none sm:text-sm"
              />
            </div>

            <select
              value={mediaTypeFilter}
              onChange={(e) => {
                setMediaTypeFilter(e.target.value);
                setMediaPage(1);
              }}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium"
            >
              <option value="ALL">Tất cả loại Media</option>
              <option value="IMAGE">Hình ảnh (IMAGE)</option>
              <option value="AUDIO">Âm thanh đề (AUDIO)</option>
              <option value="RECORDING">Ghi âm học viên (RECORDING)</option>
            </select>
          </div>

          <div className="mt-4">
            {mediaLoading ? (
              <LoadingState label="Đang tải thư viện Media..." />
            ) : mediaError ? (
              <ErrorState message={mediaError} onRetry={loadMedia} />
            ) : mediaItems.length === 0 ? (
              <EmptyState title="Chưa có tệp Media nào khớp" description='Bấm "Tải lên Media" để thêm ảnh hoặc audio.' />
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[820px] text-left text-sm">
                  <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
                    <tr>
                      <th className="px-4 py-3">Xem trước</th>
                      <th className="px-4 py-3">Mã / Đường dẫn URL</th>
                      <th className="px-4 py-3">Loại</th>
                      <th className="px-4 py-3">MIME &amp; Dung lượng</th>
                      <th className="px-4 py-3">Tham chiếu</th>
                      <th className="px-4 py-3 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {mediaItems.map((m) => (
                      <tr key={m.id} className="hover:bg-slate-50/70">
                        <td className="px-4 py-3">
                          {m.mediaType === 'IMAGE' ? (
                            <img
                              src={m.filePath}
                              alt={m.altText || m.assetCode}
                              className="h-12 w-16 rounded-lg border border-slate-200 object-cover bg-slate-100"
                            />
                          ) : m.mediaType === 'AUDIO' ? (
                            <audio controls preload="none" src={m.filePath} className="h-8 w-44" />
                          ) : (
                            <span className="rounded bg-slate-100 px-2 py-1 text-[11px] font-medium text-slate-600">
                              Recording
                            </span>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <div className="font-mono text-xs font-bold text-slate-900">{m.assetCode || `#${m.id}`}</div>
                          <div className="mt-0.5 max-w-xs truncate font-mono text-[11px] text-slate-500">{m.filePath}</div>
                          {m.altText && <div className="text-[11px] text-slate-600">{m.altText}</div>}
                        </td>
                        <td className="px-4 py-3 text-xs">
                          <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-bold text-slate-700">
                            {m.mediaType}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-xs text-slate-600">
                          <div>{m.mimeType}</div>
                          <div className="text-[11px] text-slate-400">{formatFileSize(m.fileSize)}</div>
                        </td>
                        <td className="px-4 py-3 text-xs">
                          <span
                            className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                              m.inUse ? 'bg-amber-50 text-amber-800' : 'bg-emerald-50 text-emerald-700'
                            }`}
                          >
                            {m.inUse ? `Đang dùng (${m.referenceCount})` : 'Chưa gắn'}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-right whitespace-nowrap">
                          {m.isManagedUpload && (
                            <button
                              type="button"
                              onClick={() => {
                                setReplaceTarget(m);
                                setReplaceFile(null);
                                setReplaceAltText(m.altText || '');
                                setReplaceConfirmed(false);
                                setReplaceError('');
                              }}
                              className="mr-1.5 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                            >
                              Thay thế
                            </button>
                          )}
                          <button
                            type="button"
                            disabled={!m.isManagedUpload || m.inUse}
                            title={
                              !m.isManagedUpload
                                ? 'Không xóa tệp gốc hệ thống / bản ghi học viên'
                                : m.inUse
                                  ? 'Media đang được sử dụng bởi câu hỏi hoặc Stimulus'
                                  : 'Xóa media'
                            }
                            onClick={() => {
                              setDeletingMedia(m);
                              setDeleteMediaError('');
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

          <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3 text-xs text-slate-500">
            <div>
              Trang {mediaPage} / {mediaPages} · {mediaTotal} Media
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={mediaPage <= 1}
                onClick={() => setMediaPage((p) => Math.max(1, p - 1))}
                className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1 font-semibold text-slate-700 disabled:opacity-40"
              >
                <ChevronLeft className="h-3.5 w-3.5" /> Trước
              </button>
              <button
                type="button"
                disabled={mediaPage >= mediaPages}
                onClick={() => setMediaPage((p) => Math.min(mediaPages, p + 1))}
                className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1 font-semibold text-slate-700 disabled:opacity-40"
              >
                Sau <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Stimulus Detail Modal */}
      {stimDetail && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-[70] flex items-center justify-center bg-slate-900/50 p-4">
          <div className="flex max-h-[90vh] w-full max-w-2xl flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-lg">
            <div className="flex items-center justify-between border-b border-slate-100 px-6 py-4">
              <div>
                <h3 className="text-base font-bold text-slate-900">
                  Stimulus #{stimDetail.id} · {stimDetail.stimulusCode}
                </h3>
                <p className="text-xs text-slate-500">
                  {stimDetail.skill} {stimDetail.partCode ? `· ${stimDetail.partCode}` : ''} · {stimDetail.stimulusType}
                </p>
              </div>
              <button type="button" onClick={() => setStimDetail(null)} className="rounded-lg p-1 text-slate-400 hover:bg-slate-100">
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="flex-1 space-y-4 overflow-y-auto p-6 text-sm">
              {stimDetailLoading ? (
                <LoadingState label="Đang tải chi tiết Stimulus..." />
              ) : (
                <>
                  {stimDetail.title && <div className="font-bold text-slate-900">{stimDetail.title}</div>}
                  {stimDetail.audioUrl && (
                    <div className="rounded-xl border border-slate-200 bg-slate-50 p-3">
                      <div className="mb-1 text-xs font-semibold text-slate-600">Audio đính kèm:</div>
                      <audio controls src={stimDetail.audioUrl} className="w-full" />
                    </div>
                  )}
                  {stimDetail.imageUrl && (
                    <img src={stimDetail.imageUrl} alt={stimDetail.title || stimDetail.stimulusCode} className="max-h-60 rounded-xl border border-slate-200 object-contain" />
                  )}
                  {stimDetail.contentText && (
                    <pre className="whitespace-pre-wrap rounded-xl border border-slate-200 bg-slate-50 p-4 font-sans text-xs leading-relaxed text-slate-800">
                      {stimDetail.contentText}
                    </pre>
                  )}
                  {stimDetail.transcriptEn && (
                    <div className="rounded-xl border border-slate-200 bg-white p-3 text-xs">
                      <div className="font-bold text-slate-700">Transcript (EN):</div>
                      <div className="mt-1 whitespace-pre-wrap text-slate-600">{stimDetail.transcriptEn}</div>
                    </div>
                  )}
                  <div>
                    <h4 className="text-xs font-bold uppercase text-slate-500">
                      Câu hỏi liên kết ({stimDetail.linkedQuestions?.length || 0})
                    </h4>
                    {stimDetail.linkedQuestions?.length ? (
                      <ul className="mt-2 divide-y divide-slate-100 rounded-xl border border-slate-200">
                        {stimDetail.linkedQuestions.map((lq) => (
                          <li key={lq.id} className="flex items-center justify-between gap-3 px-3.5 py-2 text-xs">
                            <div>
                              <span className="font-mono font-bold text-slate-700">#{lq.id}</span>
                              {lq.questionCode && <span className="ml-1.5 text-slate-500">({lq.questionCode})</span>}
                              <span className="ml-2 text-slate-800">{lq.content}</span>
                            </div>
                            <span className="shrink-0 rounded bg-slate-100 px-2 py-0.5 font-mono text-[11px]">
                              Thứ tự: {lq.stimulusOrder ?? '—'}
                            </span>
                          </li>
                        ))}
                      </ul>
                    ) : (
                      <p className="mt-1 text-xs text-slate-400">Chưa có câu hỏi nào gắn vào Stimulus này.</p>
                    )}
                  </div>
                </>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Create / Edit Stimulus Modal */}
      {stimFormOpen && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-[70] flex items-center justify-center bg-slate-900/50 p-4">
          <div className="flex max-h-[92vh] w-full max-w-2xl flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-lg">
            <div className="flex items-center justify-between border-b border-slate-100 px-6 py-4">
              <h3 className="text-base font-bold text-slate-900">
                {editingStim ? `Cập nhật Stimulus #${editingStim.id}` : 'Tạo Stimulus mới'}
              </h3>
              <button type="button" onClick={() => setStimFormOpen(false)} className="rounded-lg p-1 text-slate-400 hover:bg-slate-100">
                <X className="h-5 w-5" />
              </button>
            </div>
            <form onSubmit={handleStimSave} className="flex-1 space-y-3 overflow-y-auto p-6 text-sm">
              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">Mã Stimulus *</label>
                  <input
                    type="text"
                    value={stimForm.stimulusCode}
                    onChange={(e) => setStimForm({ ...stimForm, stimulusCode: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs sm:text-sm"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">Loại Stimulus *</label>
                  <select
                    value={stimForm.stimulusType}
                    onChange={(e) => setStimForm({ ...stimForm, stimulusType: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs sm:text-sm"
                  >
                    {STIMULUS_TYPES.map((t) => (
                      <option key={t} value={t}>
                        {t}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">Kỹ năng *</label>
                  <select
                    value={stimForm.skill}
                    onChange={(e) => {
                      const nextSkill = e.target.value;
                      const firstMatch = parts.find((p) => p.skill === nextSkill);
                      setStimForm({
                        ...stimForm,
                        skill: nextSkill,
                        partId: firstMatch?.id ? String(firstMatch.id) : '',
                        stimulusType: nextSkill === 'LISTENING' ? 'AUDIO_GROUP' : 'PASSAGE',
                      });
                    }}
                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs sm:text-sm"
                  >
                    <option value="LISTENING">LISTENING</option>
                    <option value="READING">READING</option>
                    <option value="SPEAKING">SPEAKING</option>
                    <option value="WRITING">WRITING</option>
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">Part liên quan</label>
                  <select
                    value={stimForm.partId}
                    onChange={(e) => setStimForm({ ...stimForm, partId: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs sm:text-sm"
                  >
                    <option value="">-- Không chọn Part cụ thể --</option>
                    {stimPartsFiltered.map((p) => (
                      <option key={p.id} value={String(p.id)}>
                        {p.code} · {p.name}
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Tiêu đề</label>
                <input
                  type="text"
                  value={stimForm.title}
                  onChange={(e) => setStimForm({ ...stimForm, title: e.target.value })}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Nội dung bài đọc / Kịch bản chung</label>
                <textarea
                  rows={4}
                  value={stimForm.contentText}
                  onChange={(e) => setStimForm({ ...stimForm, contentText: e.target.value })}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs sm:text-sm"
                />
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">Audio URL</label>
                  <div className="flex gap-1.5">
                    <input
                      type="text"
                      value={stimForm.audioUrl}
                      onChange={(e) => setStimForm({ ...stimForm, audioUrl: e.target.value })}
                      placeholder="/api/media/files/..."
                      className="flex-1 rounded-xl border border-slate-300 px-3 py-1.5 text-xs"
                    />
                    <label className="cursor-pointer rounded-xl border border-slate-300 bg-slate-50 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                      Upload
                      <input
                        type="file"
                        accept=".mp3,.wav,.ogg,.m4a,.webm,audio/*"
                        className="hidden"
                        onChange={(e) => e.target.files?.[0] && handleInlineUploadForStim(e.target.files[0], 'AUDIO')}
                      />
                    </label>
                  </div>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">Image URL</label>
                  <div className="flex gap-1.5">
                    <input
                      type="text"
                      value={stimForm.imageUrl}
                      onChange={(e) => setStimForm({ ...stimForm, imageUrl: e.target.value })}
                      placeholder="/api/media/files/..."
                      className="flex-1 rounded-xl border border-slate-300 px-3 py-1.5 text-xs"
                    />
                    <label className="cursor-pointer rounded-xl border border-slate-300 bg-slate-50 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                      Upload
                      <input
                        type="file"
                        accept=".jpg,.jpeg,.png,.webp,image/*"
                        className="hidden"
                        onChange={(e) => e.target.files?.[0] && handleInlineUploadForStim(e.target.files[0], 'IMAGE')}
                      />
                    </label>
                  </div>
                </div>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">Transcript (EN)</label>
                  <textarea
                    rows={2}
                    value={stimForm.transcriptEn}
                    onChange={(e) => setStimForm({ ...stimForm, transcriptEn: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">Bản dịch tiếng Việt</label>
                  <textarea
                    rows={2}
                    value={stimForm.translationVi}
                    onChange={(e) => setStimForm({ ...stimForm, translationVi: e.target.value })}
                    className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
                  />
                </div>
              </div>

              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">
                  Documents JSON (dùng cho đoạn kép/ba Part 7, tùy chọn)
                </label>
                <textarea
                  rows={2}
                  value={stimForm.documentsJson}
                  onChange={(e) => setStimForm({ ...stimForm, documentsJson: e.target.value })}
                  placeholder='[{"docType":"Email","title":"...","body":"..."}]'
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 font-mono text-xs"
                />
              </div>

              {stimFormError && (
                <div className="rounded-xl bg-rose-50 p-3 text-xs font-medium text-rose-700">{stimFormError}</div>
              )}

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setStimFormOpen(false)}
                  className="rounded-xl border border-slate-300 px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={stimSaving}
                  className="rounded-xl bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
                >
                  {stimSaving ? 'Đang lưu...' : 'Lưu Stimulus'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Upload Media Modal */}
      {uploadOpen && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-[70] flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-base font-bold text-slate-900">Tải lên Ảnh / Audio mới</h3>
              <button type="button" onClick={() => setUploadOpen(false)} className="rounded-lg p-1 text-slate-400 hover:bg-slate-100">
                <X className="h-5 w-5" />
              </button>
            </div>
            <form onSubmit={handleUploadSubmit} className="mt-4 space-y-4">
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Loại tệp *</label>
                <select
                  value={uploadType}
                  onChange={(e) => {
                    setUploadType(e.target.value);
                    setUploadFile(null);
                  }}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                >
                  <option value="IMAGE">Hình ảnh (.jpg, .png, .webp · tối đa 5MB)</option>
                  <option value="AUDIO">Audio (.mp3, .wav, .ogg, .m4a, .webm · tối đa 15MB)</option>
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Chọn tệp *</label>
                <input
                  type="file"
                  accept={uploadType === 'IMAGE' ? '.jpg,.jpeg,.png,.webp,image/*' : '.mp3,.wav,.ogg,.m4a,.webm,audio/*'}
                  onChange={(e) => setUploadFile(e.target.files?.[0] || null)}
                  className="w-full rounded-lg border border-slate-300 p-2 text-xs"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Mã định danh (tùy chọn)</label>
                <input
                  type="text"
                  value={uploadCode}
                  onChange={(e) => setUploadCode(e.target.value)}
                  placeholder="Tự sinh nếu để trống"
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs sm:text-sm"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Mô tả ngắn (Alt text)</label>
                <input
                  type="text"
                  value={uploadAltText}
                  onChange={(e) => setUploadAltText(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs sm:text-sm"
                />
              </div>
              {uploadError && (
                <div className="rounded-lg bg-rose-50 p-3 text-xs font-medium text-rose-700">{uploadError}</div>
              )}
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setUploadOpen(false)}
                  className="rounded-lg border border-slate-300 px-4 py-2 text-xs font-semibold text-slate-700"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={uploading}
                  className="rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
                >
                  {uploading ? 'Đang tải lên...' : 'Tải lên'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Explicit Confirmed Replace Modal */}
      {replaceTarget && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-[70] flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="text-base font-bold text-slate-900">Thay thế Media #{replaceTarget.id}</h3>
              <button type="button" onClick={() => setReplaceTarget(null)} className="rounded-lg p-1 text-slate-400 hover:bg-slate-100">
                <X className="h-5 w-5" />
              </button>
            </div>
            <form onSubmit={handleReplaceSubmit} className="mt-4 space-y-4">
              <div className="rounded-xl bg-amber-50 p-3 text-xs text-amber-900">
                Thao tác này sẽ thay tệp mới cho <strong>{replaceTarget.assetCode}</strong> và tự động cập nhật liên kết cho{' '}
                <strong>{replaceTarget.referenceCount || 0}</strong> câu hỏi/Stimulus đang trỏ tới.
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Chọn tệp thay thế *</label>
                <input
                  type="file"
                  accept={
                    replaceTarget.mediaType === 'IMAGE'
                      ? '.jpg,.jpeg,.png,.webp,image/*'
                      : '.mp3,.wav,.ogg,.m4a,.webm,audio/*'
                  }
                  onChange={(e) => setReplaceFile(e.target.files?.[0] || null)}
                  className="w-full rounded-xl border border-slate-300 p-2 text-xs"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-slate-700">Cập nhật mô tả (Alt text)</label>
                <input
                  type="text"
                  value={replaceAltText}
                  onChange={(e) => setReplaceAltText(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
                />
              </div>
              <label className="flex items-start gap-2 text-xs text-slate-700">
                <input
                  type="checkbox"
                  checked={replaceConfirmed}
                  onChange={(e) => setReplaceConfirmed(e.target.checked)}
                  className="mt-0.5 rounded border-slate-300"
                />
                <span>Tôi xác nhận thay thế tệp media này và cập nhật đường dẫn ở các câu hỏi liên quan.</span>
              </label>
              {replaceError && (
                <div className="rounded-xl bg-rose-50 p-3 text-xs font-medium text-rose-700">{replaceError}</div>
              )}
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setReplaceTarget(null)}
                  className="rounded-xl border border-slate-300 px-4 py-2 text-xs font-semibold text-slate-700"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={replacing}
                  className="rounded-xl bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
                >
                  {replacing ? 'Đang thay thế...' : 'Xác nhận thay thế'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      <ConfirmModal
        open={Boolean(deletingStim)}
        title="Xác nhận xóa Stimulus"
        message={deletingStim ? `Xóa Stimulus "${deletingStim.stimulusCode}" (${deletingStim.title || 'Không tiêu đề'})?` : ''}
        confirmLabel="Xóa Stimulus"
        danger
        loading={deletingStimLoading}
        error={deleteStimError}
        onConfirm={handleConfirmDeleteStim}
        onClose={() => !deletingStimLoading && setDeletingStim(null)}
      />

      <ConfirmModal
        open={Boolean(deletingMedia)}
        title="Xác nhận xóa Media"
        message={deletingMedia ? `Xóa vĩnh viễn tệp media "${deletingMedia.assetCode}"?` : ''}
        confirmLabel="Xóa Media"
        danger
        loading={deletingMediaLoading}
        error={deleteMediaError}
        onConfirm={handleConfirmDeleteMedia}
        onClose={() => !deletingMediaLoading && setDeletingMedia(null)}
      />
    </div>
  );
}

import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Plus,
  Search,
  Pencil,
  Trash2,
  Eye,
  RefreshCw,
  CheckCircle2,
  X,
  Upload,
  Volume2,
  Image as ImageIcon,
  Layers,
  FilterX,
  Unlink,
  BookOpen,
  Sparkles,
  FileText,
} from 'lucide-react';
import {
  categoryAdminApi,
  examApi,
  mediaAdminApi,
  questionApi,
  stimulusApi,
} from '../../api';
import { useToast } from '../../contexts/ToastContext';
import { LoadingState, ErrorState, EmptyState } from '../../components/common/StatusStates';
import ConfirmModal from '../../components/common/ConfirmModal';
import { formatDate } from '../../utils/format';

const PAGE_SIZES = [10, 20, 50];

const SKILL_OPTIONS = [
  { value: 'ALL', label: 'Tất cả kỹ năng' },
  { value: 'LISTENING', label: 'Listening (Nghe)' },
  { value: 'READING', label: 'Reading (Đọc)' },
  { value: 'SPEAKING', label: 'Speaking (Nói)' },
  { value: 'WRITING', label: 'Writing (Viết)' },
];

const QUESTION_TYPE_OPTIONS = [
  { value: 'ALL', label: 'Tất cả dạng' },
  { value: 'MCQ', label: 'MCQ (Trắc nghiệm)' },
  { value: 'SPEAKING', label: 'Speaking (Nói)' },
  { value: 'WRITING', label: 'Writing (Viết)' },
];

const INITIAL_FORM = {
  questionCode: '',
  partId: '',
  part: 'Part 5',
  questionType: 'MCQ',
  topicId: '',
  levelId: '',
  stimulusId: '',
  stimulusOrder: '',
  examId: '',
  content: '',
  optionA: '',
  optionB: '',
  optionC: '',
  optionD: '',
  correctAnswer: 'A',
  passageText: '',
  audioUrl: '',
  imageUrl: '',
  transcriptEn: '',
  transcriptVi: '',
  translationVi: '',
  explanation: '',
  explanationDetail: '',
  taskNumber: '',
  prepSeconds: '',
  responseSeconds: '',
  playLimit: '',
  timeNote: '',
  keywords: '',
  sampleAnswer: '',
  rubric: '',
  hideOptionsDuringTest: false,
  hideContentDuringTest: false,
};

function inferSkillFromPartOrType(partObj, partCode, questionType) {
  if (partObj?.skill) return partObj.skill.toUpperCase();
  if (questionType === 'SPEAKING') return 'SPEAKING';
  if (questionType === 'WRITING') return 'WRITING';
  const lower = (partCode || '').toLowerCase();
  if (/part\s*[1-4]\b/.test(lower)) return 'LISTENING';
  if (lower.includes('speaking')) return 'SPEAKING';
  if (lower.includes('writing')) return 'WRITING';
  return 'READING';
}

function inferQuestionTypeFromSkill(skill) {
  if (skill === 'SPEAKING') return 'SPEAKING';
  if (skill === 'WRITING') return 'WRITING';
  return 'MCQ';
}

function isPartNumber(partCode, num) {
  return new RegExp(`^part\\s*${num}\\b`, 'i').test((partCode || '').trim());
}

function SkillBadge({ skill }) {
  const styles = {
    LISTENING: 'bg-teal-50 text-teal-700 border-teal-200',
    READING: 'bg-indigo-50 text-indigo-700 border-indigo-200',
    SPEAKING: 'bg-rose-50 text-rose-700 border-rose-200',
    WRITING: 'bg-amber-50 text-amber-800 border-amber-200',
  };
  return (
    <span
      className={`inline-flex rounded-full border px-2 py-0.5 text-[11px] font-bold ${
        styles[skill] || 'bg-slate-100 text-slate-700 border-slate-200'
      }`}
    >
      {skill || '—'}
    </span>
  );
}

export default function AdminQuestionsPage() {
  const { showToast } = useToast();

  // Reference metadata
  const [parts, setParts] = useState([]);
  const [topics, setTopics] = useState([]);
  const [levels, setLevels] = useState([]);
  const [exams, setExams] = useState([]);
  const [stimuli, setStimuli] = useState([]);

  // Paged question table state
  const [questions, setQuestions] = useState([]);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(10);
  const [totalItems, setTotalItems] = useState(0);
  const [totalPages, setTotalPages] = useState(1);

  // Filters
  const [searchInput, setSearchInput] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [skillFilter, setSkillFilter] = useState('ALL');
  const [partFilter, setPartFilter] = useState('ALL');
  const [topicFilter, setTopicFilter] = useState('');
  const [levelFilter, setLevelFilter] = useState('');
  const [typeFilter, setTypeFilter] = useState('ALL');

  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  // Form modal (Create / Edit)
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [loadingFormDetail, setLoadingFormDetail] = useState(false);
  const [form, setForm] = useState(INITIAL_FORM);
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);
  const [uploadingField, setUploadingField] = useState(''); // 'imageUrl' | 'audioUrl' | ''
  const [showPreview, setShowPreview] = useState(true);

  // Detail modal
  const [detailOpen, setDetailOpen] = useState(false);
  const [detailItem, setDetailItem] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [unlinkingExamId, setUnlinkingExamId] = useState(null);

  // Delete confirm modal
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

  const loadReferenceData = useCallback(async () => {
    try {
      const [partsRes, topicsRes, levelsRes, examsRes, stimRes] = await Promise.all([
        categoryAdminApi.listParts().catch(() => ({ items: [] })),
        categoryAdminApi.listTopics('').catch(() => ({ items: [] })),
        categoryAdminApi.listLevels().catch(() => ({ items: [] })),
        examApi.list().catch(() => ({ items: [] })),
        stimulusApi.list({ page: 1, size: 100 }).catch(() => ({ items: [] })),
      ]);
      setParts(Array.isArray(partsRes?.items) ? partsRes.items : []);
      setTopics(Array.isArray(topicsRes?.items) ? topicsRes.items : []);
      setLevels(Array.isArray(levelsRes?.items) ? levelsRes.items : []);
      setExams(Array.isArray(examsRes?.items) ? examsRes.items : Array.isArray(examsRes) ? examsRes : []);
      setStimuli(Array.isArray(stimRes?.items) ? stimRes.items : []);
    } catch {
      // Non-fatal fallback; specific sections handle empty lists
    }
  }, []);

  const loadQuestions = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const data = await questionApi.listPaged({
        page,
        size,
        search: debouncedSearch,
        skill: skillFilter,
        part: partFilter,
        topicId: topicFilter,
        levelId: levelFilter,
        questionType: typeFilter,
      });
      setQuestions(Array.isArray(data?.items) ? data.items : []);
      setTotalItems(Number(data?.totalItems ?? 0));
      setTotalPages(Math.max(1, Number(data?.totalPages ?? 1)));
    } catch (err) {
      setErrorMsg(err.message || 'Không thể tải danh sách câu hỏi.');
      setQuestions([]);
    } finally {
      setLoading(false);
    }
  }, [page, size, debouncedSearch, skillFilter, partFilter, topicFilter, levelFilter, typeFilter]);

  useEffect(() => {
    loadReferenceData();
  }, [loadReferenceData]);

  useEffect(() => {
    loadQuestions();
  }, [loadQuestions]);

  // Filtered part dropdown in toolbar when skill filter is chosen
  const filterPartsList = useMemo(() => {
    if (skillFilter === 'ALL') return parts;
    return parts.filter((p) => (p.skill || '').toUpperCase() === skillFilter);
  }, [parts, skillFilter]);

  const handleSkillFilterChange = (val) => {
    setSkillFilter(val);
    if (val !== 'ALL' && partFilter !== 'ALL') {
      const matched = parts.find((p) => p.code === partFilter);
      if (matched && (matched.skill || '').toUpperCase() !== val) {
        setPartFilter('ALL');
      }
    }
    setPage(1);
  };

  const hasActiveFilters =
    Boolean(debouncedSearch) ||
    skillFilter !== 'ALL' ||
    partFilter !== 'ALL' ||
    Boolean(topicFilter) ||
    Boolean(levelFilter) ||
    typeFilter !== 'ALL';

  const resetFilters = () => {
    setSearchInput('');
    setDebouncedSearch('');
    setSkillFilter('ALL');
    setPartFilter('ALL');
    setTopicFilter('');
    setLevelFilter('');
    setTypeFilter('ALL');
    setPage(1);
  };

  // Selected Part & Skill context inside Form modal
  const selectedFormPart = useMemo(() => {
    if (!parts.length) return null;
    if (form.partId) {
      const byId = parts.find((p) => String(p.id) === String(form.partId));
      if (byId) return byId;
    }
    return parts.find((p) => p.code === form.part) || null;
  }, [parts, form.partId, form.part]);

  const formSkill = useMemo(
    () => inferSkillFromPartOrType(selectedFormPart, form.part, form.questionType),
    [selectedFormPart, form.part, form.questionType]
  );

  const isPart1 = isPartNumber(form.part, 1);
  const isPart2 = isPartNumber(form.part, 2);
  const isPart3or4 = isPartNumber(form.part, 3) || isPartNumber(form.part, 4);
  const isPart5 = isPartNumber(form.part, 5);
  const isPart6or7 = isPartNumber(form.part, 6) || isPartNumber(form.part, 7);
  const isSpeaking = form.questionType === 'SPEAKING' || formSkill === 'SPEAKING';
  const isWriting = form.questionType === 'WRITING' || formSkill === 'WRITING';
  const isSw = isSpeaking || isWriting;

  // Stimuli filtered to match current form's skill (prevents Stimulus skill mismatch 400 error)
  const matchingStimuli = useMemo(
    () => stimuli.filter((s) => (s.skill || '').toUpperCase() === formSkill),
    [stimuli, formSkill]
  );

  const selectedStimulus = useMemo(
    () => stimuli.find((s) => String(s.id) === String(form.stimulusId)) || null,
    [stimuli, form.stimulusId]
  );

  const openCreateModal = () => {
    setEditingId(null);
    setFormError('');
    const defaultPart = parts.find((p) => p.code === 'Part 5') || parts[0];
    const defaultSkill = defaultPart?.skill || 'READING';
    setForm({
      ...INITIAL_FORM,
      partId: defaultPart ? String(defaultPart.id) : '',
      part: defaultPart ? defaultPart.code : 'Part 5',
      questionType: inferQuestionTypeFromSkill(defaultSkill),
      hideOptionsDuringTest: false,
      hideContentDuringTest: false,
    });
    setFormOpen(true);
  };

  const openEditModal = async (item) => {
    setEditingId(item.id);
    setFormError('');
    setFormOpen(true);
    setLoadingFormDetail(true);
    try {
      const detail = await questionApi.getById(item.id);
      const matchedPart =
        parts.find((p) => String(p.id) === String(detail.partId)) ||
        parts.find((p) => p.code === detail.part);
      const resolvedSkill =
        detail.skill || inferSkillFromPartOrType(matchedPart, detail.part, detail.questionType);
      setForm({
        questionCode: detail.questionCode || '',
        partId: detail.partId ? String(detail.partId) : matchedPart ? String(matchedPart.id) : '',
        part: detail.part || matchedPart?.code || 'Part 5',
        questionType: detail.questionType || inferQuestionTypeFromSkill(resolvedSkill),
        topicId: detail.topicId ? String(detail.topicId) : '',
        levelId: detail.levelId ? String(detail.levelId) : '',
        stimulusId: detail.stimulusId ? String(detail.stimulusId) : '',
        stimulusOrder: detail.stimulusOrder ?? '',
        examId: '', // Never overwrite exam links accidentally on edit
        content: detail.content || '',
        optionA: detail.optionA || '',
        optionB: detail.optionB || '',
        optionC: detail.optionC || '',
        optionD: detail.optionD || '',
        correctAnswer: detail.correctAnswer || 'A',
        // Use own* fields when editing so shared Stimulus assets are not duplicated onto question
        passageText: detail.ownPassageText ?? '',
        audioUrl: detail.ownAudioUrl ?? '',
        imageUrl: detail.ownImageUrl ?? '',
        transcriptEn: detail.ownTranscriptEn ?? '',
        transcriptVi: detail.ownTranscriptVi ?? '',
        translationVi: detail.translationVi || '',
        explanation: detail.explanation || '',
        explanationDetail:
          detail.explanationDetail && typeof detail.explanationDetail === 'object'
            ? JSON.stringify(detail.explanationDetail, null, 2)
            : detail.explanationDetail || '',
        taskNumber: detail.taskNumber ?? '',
        prepSeconds: detail.prepSeconds ?? '',
        responseSeconds: detail.responseSeconds ?? '',
        playLimit: detail.playLimit ?? '',
        timeNote: detail.timeNote || '',
        keywords: detail.keywords || '',
        sampleAnswer: detail.sampleAnswer || '',
        rubric:
          detail.rubric && typeof detail.rubric === 'object'
            ? JSON.stringify(detail.rubric, null, 2)
            : detail.rubric || '',
        hideOptionsDuringTest: Boolean(detail.hideOptionsDuringTest),
        hideContentDuringTest: Boolean(detail.hideContentDuringTest),
      });
    } catch (err) {
      setFormError(err.message || 'Không thể tải đầy đủ dữ liệu câu hỏi.');
    } finally {
      setLoadingFormDetail(false);
    }
  };

  const handleFormPartChange = (newPartId) => {
    const matched = parts.find((p) => String(p.id) === String(newPartId));
    if (!matched) return;
    const nextSkill = (matched.skill || 'READING').toUpperCase();
    const nextType = inferQuestionTypeFromSkill(nextSkill);
    const nextPart2 = isPartNumber(matched.code, 2);
    const nextPart1 = isPartNumber(matched.code, 1);

    setForm((prev) => {
      const currentStim = stimuli.find((s) => String(s.id) === String(prev.stimulusId));
      const keepStim = currentStim && (currentStim.skill || '').toUpperCase() === nextSkill;
      return {
        ...prev,
        partId: String(matched.id),
        part: matched.code,
        questionType: nextType,
        stimulusId: keepStim ? prev.stimulusId : '',
        stimulusOrder: keepStim ? prev.stimulusOrder : '',
        optionD: nextPart2 || nextType !== 'MCQ' ? '' : prev.optionD,
        correctAnswer:
          nextType !== 'MCQ'
            ? ''
            : nextPart2 && prev.correctAnswer === 'D'
            ? 'A'
            : prev.correctAnswer || 'A',
        hideOptionsDuringTest: editingId
          ? prev.hideOptionsDuringTest
          : nextPart1 || nextPart2,
        hideContentDuringTest: editingId ? prev.hideContentDuringTest : nextPart2,
      };
    });
  };

  const handleInlineUpload = async (field, mediaType, file) => {
    if (!file) return;
    setUploadingField(field);
    setFormError('');
    try {
      const fd = new FormData();
      fd.append('file', file);
      fd.append('mediaType', mediaType);
      const res = await mediaAdminApi.upload(fd);
      const path = res?.asset?.filePath || res?.item?.filePath || '';
      if (path) {
        setForm((prev) => ({ ...prev, [field]: path }));
        showToast('Tải media thành công', `Đã gắn ${path} vào câu hỏi.`, 'success');
      }
    } catch (err) {
      setFormError(err.message || 'Upload file thất bại.');
      showToast('Tải media thất bại', err.message || 'Vui lòng kiểm tra định dạng hoặc dung lượng.', 'error');
    } finally {
      setUploadingField('');
    }
  };

  const validateAndBuildPayload = () => {
    if (!form.content.trim()) {
      return { error: 'Vui lòng nhập nội dung câu hỏi / yêu cầu đề bài.' };
    }
    if (!form.part && !form.partId) {
      return { error: 'Vui lòng chọn Part TOEIC.' };
    }

    if (!isSw) {
      if (isPart2) {
        if (!form.optionA.trim() || !form.optionB.trim() || !form.optionC.trim()) {
          return { error: 'Part 2 yêu cầu nhập đủ 3 phương án A, B, C.' };
        }
        if (!['A', 'B', 'C'].includes((form.correctAnswer || '').toUpperCase())) {
          return { error: 'Đáp án đúng Part 2 phải là A, B hoặc C.' };
        }
      } else {
        if (!form.optionA.trim() || !form.optionB.trim() || !form.optionC.trim() || !form.optionD.trim()) {
          return { error: 'Câu hỏi trắc nghiệm cần đủ 4 phương án A, B, C, D.' };
        }
        if (!['A', 'B', 'C', 'D'].includes((form.correctAnswer || '').toUpperCase())) {
          return { error: 'Đáp án đúng phải là A, B, C hoặc D.' };
        }
      }
    }

    const intOrNull = (v) => {
      if (v === '' || v == null) return null;
      const n = Number(v);
      return Number.isFinite(n) ? n : null;
    };

    const payload = {
      questionCode: form.questionCode.trim() || null,
      partId: form.partId ? Number(form.partId) : null,
      part: form.part,
      questionType: form.questionType,
      topicId: form.topicId ? Number(form.topicId) : null,
      levelId: form.levelId ? Number(form.levelId) : null,
      stimulusId: form.stimulusId ? Number(form.stimulusId) : null,
      stimulusOrder: form.stimulusId ? intOrNull(form.stimulusOrder) : null,
      content: form.content.trim(),
      optionA: isSw ? (form.optionA.trim() || null) : form.optionA.trim(),
      optionB: isSw ? (form.optionB.trim() || null) : form.optionB.trim(),
      optionC: isSw ? (form.optionC.trim() || null) : form.optionC.trim(),
      optionD: isSw || isPart2 ? null : form.optionD.trim(),
      correctAnswer: isSw ? null : form.correctAnswer.toUpperCase(),
      passageText: form.passageText.trim() || null,
      audioUrl: form.audioUrl.trim() || null,
      imageUrl: form.imageUrl.trim() || null,
      transcriptEn: form.transcriptEn.trim() || null,
      transcriptVi: form.transcriptVi.trim() || null,
      translationVi: form.translationVi.trim() || null,
      explanation: form.explanation.trim(),
      explanationDetail: form.explanationDetail.trim() || null,
      taskNumber: isSw ? intOrNull(form.taskNumber) : null,
      prepSeconds: isSpeaking ? intOrNull(form.prepSeconds) : null,
      responseSeconds: isSw ? intOrNull(form.responseSeconds) : null,
      playLimit: formSkill === 'LISTENING' ? intOrNull(form.playLimit) : null,
      timeNote: isSw ? (form.timeNote.trim() || null) : null,
      keywords: isSw ? (form.keywords.trim() || null) : null,
      sampleAnswer: isSw ? (form.sampleAnswer.trim() || null) : null,
      rubric: isSw ? (form.rubric.trim() || null) : null,
      hideOptionsDuringTest: Boolean(form.hideOptionsDuringTest),
      hideContentDuringTest: Boolean(form.hideContentDuringTest),
    };

    if (!editingId && form.examId) {
      payload.examId = Number(form.examId);
    }
    return { payload };
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setFormError('');
    const { payload, error } = validateAndBuildPayload();
    if (error) {
      setFormError(error);
      return;
    }

    setSaving(true);
    try {
      if (editingId) {
        await questionApi.update(editingId, payload);
        showToast('Cập nhật thành công', `Đã lưu câu hỏi #${editingId}.`, 'success');
      } else {
        await questionApi.create(payload);
        showToast('Thêm câu hỏi thành công', 'Câu hỏi mới đã được lưu vào ngân hàng.', 'success');
        setPage(1);
      }
      setFormOpen(false);
      await loadQuestions();
    } catch (err) {
      setFormError(err.message || 'Không thể lưu câu hỏi.');
    } finally {
      setSaving(false);
    }
  };

  const openDetailModal = async (id) => {
    setDetailOpen(true);
    setDetailLoading(true);
    setDetailItem(null);
    try {
      const data = await questionApi.getById(id);
      setDetailItem(data);
    } catch (err) {
      showToast('Không thể tải chi tiết', err.message || 'Lỗi tải dữ liệu câu hỏi.', 'error');
      setDetailOpen(false);
    } finally {
      setDetailLoading(false);
    }
  };

  const handleUnlinkExam = async (exam) => {
    if (!detailItem) return;
    setUnlinkingExamId(exam.id);
    try {
      await questionApi.unlinkExam(detailItem.id, exam.id);
      showToast('Đã gỡ liên kết', `Đã gỡ câu hỏi khỏi đề "${exam.title}".`, 'success');
      const updated = await questionApi.getById(detailItem.id);
      setDetailItem(updated);
      await loadQuestions();
    } catch (err) {
      showToast('Không thể gỡ khỏi đề', err.message || 'Đề thi đã có kết quả làm bài.', 'error');
    } finally {
      setUnlinkingExamId(null);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleteLoading(true);
    setDeleteError('');
    try {
      await questionApi.remove(deleteTarget.id);
      showToast('Đã xóa câu hỏi', `Câu hỏi #${deleteTarget.id} đã được xóa khỏi ngân hàng.`, 'success');
      setDeleteTarget(null);
      if (questions.length === 1 && page > 1) {
        setPage((p) => p - 1);
      } else {
        await loadQuestions();
      }
    } catch (err) {
      setDeleteError(err.message || 'Không thể xóa câu hỏi này.');
    } finally {
      setDeleteLoading(false);
    }
  };

  const rangeStart = totalItems === 0 ? 0 : (page - 1) * size + 1;
  const rangeEnd = Math.min(totalItems, page * size);

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-extrabold text-slate-900">Ngân hàng Câu hỏi 4 Kỹ năng</h1>
          <p className="mt-1 text-sm text-slate-500">
            Quản lý câu hỏi Listening, Reading, Speaking, Writing, liên kết Stimulus/Media và bảo vệ dữ liệu đề thi.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Link
            to="/admin/stimuli"
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Layers className="h-3.5 w-3.5 text-teal-600" />
            Stimulus & Media
          </Link>
          <Link
            to="/admin/categories"
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <BookOpen className="h-3.5 w-3.5 text-indigo-600" />
            Danh mục
          </Link>
          <button
            type="button"
            onClick={() => {
              loadReferenceData();
              loadQuestions();
            }}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Làm mới
          </button>
          <button
            type="button"
            onClick={openCreateModal}
            className="inline-flex items-center gap-1.5 rounded-lg bg-teal-600 px-4 py-2 text-xs font-semibold text-white hover:bg-teal-700"
          >
            <Plus className="h-4 w-4" />
            Thêm câu hỏi
          </button>
        </div>
      </div>

      {/* Filters Toolbar */}
      <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-4">
        <div className="grid gap-3 md:grid-cols-12">
          <div className="relative md:col-span-4">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Tìm theo mã câu, nội dung, giải thích, từ khóa..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-xs focus:border-teal-500 focus:outline-none"
            />
          </div>

          <div className="md:col-span-2">
            <select
              aria-label="Lọc theo kỹ năng"
              value={skillFilter}
              onChange={(e) => handleSkillFilterChange(e.target.value)}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700"
            >
              {SKILL_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          <div className="md:col-span-2">
            <select
              aria-label="Lọc theo Part TOEIC"
              value={partFilter}
              onChange={(e) => {
                setPartFilter(e.target.value);
                setPage(1);
              }}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700"
            >
              <option value="ALL">Tất cả Part ({filterPartsList.length})</option>
              {filterPartsList.map((p) => (
                <option key={p.id} value={p.code}>
                  {p.code} — {p.name}
                </option>
              ))}
            </select>
          </div>

          <div className="md:col-span-2">
            <select
              aria-label="Lọc theo Chủ đề"
              value={topicFilter}
              onChange={(e) => {
                setTopicFilter(e.target.value);
                setPage(1);
              }}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700"
            >
              <option value="">Tất cả Chủ đề</option>
              {topics.map((t) => (
                <option key={t.id} value={String(t.id)}>
                  {t.name}
                </option>
              ))}
            </select>
          </div>

          <div className="md:col-span-2">
            <select
              aria-label="Lọc theo Mức độ"
              value={levelFilter}
              onChange={(e) => {
                setLevelFilter(e.target.value);
                setPage(1);
              }}
              className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700"
            >
              <option value="">Tất cả Mức độ</option>
              {levels.map((l) => (
                <option key={l.id} value={String(l.id)}>
                  {l.name}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-2.5 text-xs">
          <div className="flex flex-wrap items-center gap-2">
            <span className="font-semibold text-slate-500">Dạng câu hỏi:</span>
            {QUESTION_TYPE_OPTIONS.map((opt) => (
              <button
                key={opt.value}
                type="button"
                onClick={() => {
                  setTypeFilter(opt.value);
                  setPage(1);
                }}
                className={`rounded-lg px-2.5 py-1 font-semibold transition-colors ${
                  typeFilter === opt.value
                    ? 'bg-slate-900 text-white'
                    : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>

          <div className="flex items-center gap-3">
            {hasActiveFilters && (
              <button
                type="button"
                onClick={resetFilters}
                className="inline-flex items-center gap-1 rounded-lg bg-rose-50 px-2.5 py-1 font-semibold text-rose-700 hover:bg-rose-100"
              >
                <FilterX className="h-3.5 w-3.5" />
                Xóa bộ lọc
              </button>
            )}
            <span className="text-slate-500">
              Tổng: <strong className="text-slate-900">{totalItems}</strong> câu hỏi
            </span>
          </div>
        </div>
      </div>

      {/* Table Section */}
      {loading ? (
        <LoadingState message="Đang tải ngân hàng câu hỏi..." />
      ) : errorMsg ? (
        <ErrorState message={errorMsg} onRetry={loadQuestions} />
      ) : questions.length === 0 ? (
        <EmptyState
          title="Chưa tìm thấy câu hỏi phù hợp"
          description={
            hasActiveFilters
              ? 'Hãy thử điều chỉnh từ khóa hoặc xóa bộ lọc đang áp dụng.'
              : 'Ngân hàng hiện chưa có câu hỏi nào. Hãy bấm Thêm câu hỏi để bắt đầu.'
          }
          action={
            hasActiveFilters ? (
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
                  <th className="px-4 py-3">ID / Mã câu</th>
                  <th className="px-4 py-3">Kỹ năng & Part</th>
                  <th className="px-4 py-3">Nội dung & Media / Stimulus</th>
                  <th className="px-4 py-3">Topic / Level</th>
                  <th className="px-4 py-3 text-center">Đáp án / Timing</th>
                  <th className="px-4 py-3 text-center">Đề thi</th>
                  <th className="px-4 py-3 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {questions.map((q) => {
                  const hasAudio = Boolean(q.audioUrl);
                  const hasImage = Boolean(q.imageUrl);
                  const isMcqRow = q.questionType === 'MCQ';
                  return (
                    <tr key={q.id} className="hover:bg-slate-50/70">
                      <td className="px-4 py-3 align-top whitespace-nowrap">
                        <div className="font-mono font-bold text-slate-900">#{q.id}</div>
                        {q.questionCode && (
                          <div className="mt-0.5 rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-slate-700">
                            {q.questionCode}
                          </div>
                        )}
                      </td>

                      <td className="px-4 py-3 align-top whitespace-nowrap space-y-1">
                        <div>
                          <SkillBadge skill={q.skill} />
                        </div>
                        <div className="font-semibold text-slate-800">{q.part || '—'}</div>
                        <div className="text-[10px] font-semibold text-slate-500">
                          {q.questionType || 'MCQ'}
                          {q.taskNumber ? ` · Task ${q.taskNumber}` : ''}
                        </div>
                      </td>

                      <td className="max-w-md px-4 py-3 align-top">
                        <p className="line-clamp-2 font-medium text-slate-800">{q.content}</p>
                        <div className="mt-1.5 flex flex-wrap items-center gap-1.5">
                          {q.stimulusCode && (
                            <span className="inline-flex items-center gap-1 rounded-md bg-teal-50 px-2 py-0.5 text-[10px] font-semibold text-teal-700">
                              <Layers className="h-3 w-3" />
                              {q.stimulusCode}
                              {q.stimulusOrder ? ` (#${q.stimulusOrder})` : ''}
                            </span>
                          )}
                          {hasAudio && (
                            <span className="inline-flex items-center gap-1 rounded-md bg-sky-50 px-2 py-0.5 text-[10px] font-semibold text-sky-700">
                              <Volume2 className="h-3 w-3" />
                              Audio
                            </span>
                          )}
                          {hasImage && (
                            <span className="inline-flex items-center gap-1 rounded-md bg-purple-50 px-2 py-0.5 text-[10px] font-semibold text-purple-700">
                              <ImageIcon className="h-3 w-3" />
                              Ảnh
                            </span>
                          )}
                        </div>
                      </td>

                      <td className="px-4 py-3 align-top">
                        <div className="space-y-1">
                          <span className="block truncate max-w-[140px] font-medium text-slate-700">
                            {q.topicName || '— Chưa gán Topic'}
                          </span>
                          <span className="inline-block rounded bg-slate-100 px-2 py-0.5 text-[10px] font-semibold text-slate-600">
                            {q.levelName || 'Chưa gán Level'}
                          </span>
                        </div>
                      </td>

                      <td className="px-4 py-3 align-top text-center">
                        {isMcqRow ? (
                          <span className="inline-flex h-7 w-7 items-center justify-center rounded-lg bg-emerald-100 font-extrabold text-emerald-700">
                            {q.correctAnswer || '—'}
                          </span>
                        ) : (
                          <div className="text-[11px] text-slate-600 space-y-0.5">
                            {q.prepSeconds != null && (
                              <div>Chuẩn bị: {q.prepSeconds}s</div>
                            )}
                            {q.responseSeconds != null && (
                              <div className="font-semibold text-slate-800">
                                Trả lời: {q.responseSeconds}s
                              </div>
                            )}
                            {q.prepSeconds == null && q.responseSeconds == null && (
                              <span className="text-slate-400">Rubric / Sample</span>
                            )}
                          </div>
                        )}
                      </td>

                      <td className="px-4 py-3 align-top text-center whitespace-nowrap">
                        {Number(q.linkedExamCount || 0) > 0 ? (
                          <button
                            type="button"
                            onClick={() => openDetailModal(q.id)}
                            title="Bấm để xem hoặc gỡ liên kết đề thi"
                            className="inline-flex items-center gap-1 rounded-full bg-indigo-50 px-2.5 py-1 text-[11px] font-bold text-indigo-700 hover:bg-indigo-100"
                          >
                            <FileText className="h-3 w-3" />
                            {q.linkedExamCount} đề
                          </button>
                        ) : (
                          <span className="inline-block rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-semibold text-slate-500">
                            Độc lập
                          </span>
                        )}
                      </td>

                      <td className="px-4 py-3 align-top text-right whitespace-nowrap">
                        <div className="inline-flex items-center gap-1">
                          <button
                            type="button"
                            onClick={() => openDetailModal(q.id)}
                            title="Xem chi tiết"
                            className="rounded-lg p-1.5 text-slate-600 hover:bg-slate-100"
                          >
                            <Eye className="h-4 w-4" />
                          </button>
                          <button
                            type="button"
                            onClick={() => openEditModal(q)}
                            title="Sửa câu hỏi"
                            className="rounded-lg p-1.5 text-teal-600 hover:bg-teal-50"
                          >
                            <Pencil className="h-4 w-4" />
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setDeleteError('');
                              setDeleteTarget(q);
                            }}
                            title={
                              q.linkedExamCount > 0
                                ? 'Đang gắn trong đề thi (bấm để xem chi tiết bảo vệ)'
                                : 'Xóa câu hỏi'
                            }
                            className={`rounded-lg p-1.5 ${
                              q.linkedExamCount > 0
                                ? 'text-slate-400 hover:bg-amber-50 hover:text-amber-700'
                                : 'text-rose-600 hover:bg-rose-50'
                            }`}
                          >
                            <Trash2 className="h-4 w-4" />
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
                <strong>{totalItems}</strong> câu hỏi
              </span>
              <select
                aria-label="Số câu mỗi trang"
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
                className="rounded-lg border border-slate-300 bg-white px-3 py-1 font-semibold hover:bg-slate-100 disabled:opacity-50"
              >
                Trước
              </button>
              <span className="px-2 font-semibold text-slate-800">
                Trang {page} / {totalPages}
              </span>
              <button
                type="button"
                disabled={page >= totalPages}
                onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                className="rounded-lg border border-slate-300 bg-white px-3 py-1 font-semibold hover:bg-slate-100 disabled:opacity-50"
              >
                Sau
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Detail Modal */}
      {detailOpen && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="max-h-[90vh] w-full max-w-3xl overflow-y-auto rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex items-center justify-between border-b border-slate-200 pb-3">
              <div>
                <h2 className="text-lg font-extrabold text-slate-900">
                  {detailItem ? `Chi tiết Câu hỏi #${detailItem.id}` : 'Đang tải chi tiết...'}
                </h2>
                {detailItem?.questionCode && (
                  <p className="text-xs font-mono text-slate-500">{detailItem.questionCode}</p>
                )}
              </div>
              <button
                type="button"
                onClick={() => setDetailOpen(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            {detailLoading || !detailItem ? (
              <div className="py-10">
                <LoadingState message="Đang tải dữ liệu chi tiết..." />
              </div>
            ) : (
              <div className="mt-4 space-y-4 text-xs">
                {/* Metadata badges */}
                <div className="flex flex-wrap items-center gap-2">
                  <SkillBadge skill={detailItem.skill} />
                  <span className="rounded-lg bg-slate-100 px-2.5 py-1 font-bold text-slate-800">
                    {detailItem.part}
                  </span>
                  <span className="rounded-lg bg-slate-100 px-2.5 py-1 font-semibold text-slate-700">
                    {detailItem.questionType}
                  </span>
                  {detailItem.topicName && (
                    <span className="rounded-lg bg-indigo-50 px-2.5 py-1 font-semibold text-indigo-700">
                      Topic: {detailItem.topicName}
                    </span>
                  )}
                  {detailItem.levelName && (
                    <span className="rounded-lg bg-amber-50 px-2.5 py-1 font-semibold text-amber-800">
                      Level: {detailItem.levelName}
                    </span>
                  )}
                  {detailItem.createdAt && (
                    <span className="ml-auto text-slate-400">
                      Tạo: {formatDate(detailItem.createdAt)}
                    </span>
                  )}
                </div>

                {/* Linked Stimulus */}
                {detailItem.stimulusTitle && (
                  <div className="rounded-xl border border-teal-200 bg-teal-50/50 p-3 space-y-1">
                    <div className="font-bold text-teal-800">
                      Stimulus: {detailItem.stimulusCode} — {detailItem.stimulusTitle}
                      {detailItem.stimulusOrder ? ` (Câu #${detailItem.stimulusOrder})` : ''}
                    </div>
                    {detailItem.passageText && (
                      <p className="whitespace-pre-line text-slate-700 max-h-36 overflow-y-auto">
                        {detailItem.passageText}
                      </p>
                    )}
                  </div>
                )}

                {!detailItem.stimulusTitle && detailItem.passageText && (
                  <div className="rounded-xl border border-slate-200 bg-slate-50 p-3">
                    <div className="mb-1 font-bold text-slate-700">Đoạn văn đính kèm:</div>
                    <p className="whitespace-pre-line text-slate-700">{detailItem.passageText}</p>
                  </div>
                )}

                {/* Media preview */}
                {(detailItem.imageUrl || detailItem.audioUrl) && (
                  <div className="grid gap-3 sm:grid-cols-2">
                    {detailItem.imageUrl && (
                      <div className="rounded-xl border border-slate-200 p-2.5">
                        <div className="mb-1.5 font-semibold text-slate-600">Hình ảnh: {detailItem.imageUrl}</div>
                        <img
                          src={detailItem.imageUrl}
                          alt="Question asset"
                          className="max-h-48 w-full rounded-lg object-contain bg-slate-100"
                        />
                      </div>
                    )}
                    {detailItem.audioUrl && (
                      <div className="rounded-xl border border-slate-200 p-2.5 flex flex-col justify-center">
                        <div className="mb-1.5 font-semibold text-slate-600">Audio: {detailItem.audioUrl}</div>
                        <audio controls src={detailItem.audioUrl} className="w-full" />
                      </div>
                    )}
                  </div>
                )}

                {/* Content */}
                <div className="rounded-xl border border-slate-200 p-3.5">
                  <div className="mb-1 text-[11px] font-bold uppercase text-slate-400">Nội dung câu hỏi</div>
                  <p className="whitespace-pre-line text-sm font-semibold text-slate-900">
                    {detailItem.content}
                  </p>
                </div>

                {/* Answers / Speaking & Writing info */}
                {detailItem.questionType === 'MCQ' ? (
                  <div className="grid gap-2 sm:grid-cols-2">
                    {['A', 'B', 'C', 'D'].map((opt) => {
                      const text = detailItem[`option${opt}`];
                      if (!text && opt === 'D') return null;
                      const isCorrect = detailItem.correctAnswer === opt;
                      return (
                        <div
                          key={opt}
                          className={`flex items-start gap-2 rounded-xl border p-2.5 ${
                            isCorrect
                              ? 'border-emerald-300 bg-emerald-50 text-emerald-900 font-semibold'
                              : 'border-slate-200 bg-white text-slate-700'
                          }`}
                        >
                          <span className="font-extrabold">{opt}.</span>
                          <span className="flex-1">{text || '—'}</span>
                          {isCorrect && <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0" />}
                        </div>
                      );
                    })}
                  </div>
                ) : (
                  <div className="space-y-3 rounded-xl border border-amber-200 bg-amber-50/40 p-3.5">
                    <div className="flex flex-wrap gap-4 font-semibold text-slate-700">
                      {detailItem.taskNumber && <span>Task #{detailItem.taskNumber}</span>}
                      {detailItem.prepSeconds != null && <span>Chuẩn bị: {detailItem.prepSeconds}s</span>}
                      {detailItem.responseSeconds != null && <span>Trả lời: {detailItem.responseSeconds}s</span>}
                      {detailItem.timeNote && <span>Ghi chú: {detailItem.timeNote}</span>}
                    </div>
                    {detailItem.keywords && (
                      <div>
                        <span className="font-bold text-slate-700">Từ khóa gợi ý: </span>
                        <span className="text-slate-600">{detailItem.keywords}</span>
                      </div>
                    )}
                    {detailItem.sampleAnswer && (
                      <div>
                        <div className="font-bold text-slate-700">Bài mẫu tham khảo:</div>
                        <p className="mt-1 whitespace-pre-line rounded-lg bg-white p-2.5 border border-slate-200 text-slate-700">
                          {detailItem.sampleAnswer}
                        </p>
                      </div>
                    )}
                    {detailItem.rubric && (
                      <div>
                        <div className="font-bold text-slate-700">Tiêu chí chấm (Rubric):</div>
                        {(() => {
                          let parsedRubric = detailItem.rubric;
                          if (typeof parsedRubric === 'string' && parsedRubric.trim().startsWith('{')) {
                            try {
                              parsedRubric = JSON.parse(parsedRubric);
                            } catch {
                              // Keep raw string when not JSON
                            }
                          }
                          if (parsedRubric && typeof parsedRubric === 'object') {
                            return (
                              <div className="mt-1 space-y-1 text-slate-600">
                                {parsedRubric.scale && (
                                  <div>
                                    <strong>Thang điểm:</strong> {String(parsedRubric.scale)}
                                  </div>
                                )}
                                {Array.isArray(parsedRubric.criteria) && (
                                  <ul className="list-disc space-y-0.5 pl-4">
                                    {parsedRubric.criteria.map((c, ci) => (
                                      <li key={ci}>
                                        {typeof c === 'string'
                                          ? c
                                          : `${c?.name || ''}${c?.description ? `: ${c.description}` : ''}`}
                                      </li>
                                    ))}
                                  </ul>
                                )}
                              </div>
                            );
                          }
                          return (
                            <p className="mt-1 whitespace-pre-line text-slate-600">
                              {String(parsedRubric)}
                            </p>
                          );
                        })()}
                      </div>
                    )}
                  </div>
                )}

                {/* Transcript / Translation / Explanation */}
                {(detailItem.transcriptEn || detailItem.transcriptVi || detailItem.translationVi || detailItem.explanation || detailItem.explanationDetail) && (
                  <div className="space-y-2 rounded-xl border border-slate-200 bg-slate-50 p-3.5">
                    {detailItem.transcriptEn && (
                      <div>
                        <span className="font-bold text-slate-700">Transcript EN: </span>
                        <p className="whitespace-pre-line text-slate-600">{detailItem.transcriptEn}</p>
                      </div>
                    )}
                    {detailItem.transcriptVi && (
                      <div>
                        <span className="font-bold text-slate-700">Transcript VI: </span>
                        <p className="whitespace-pre-line text-slate-600">{detailItem.transcriptVi}</p>
                      </div>
                    )}
                    {detailItem.translationVi && (
                      <div>
                        <span className="font-bold text-slate-700">Dịch nghĩa: </span>
                        <p className="whitespace-pre-line text-slate-600">{detailItem.translationVi}</p>
                      </div>
                    )}
                    {detailItem.explanation && (
                      <div>
                        <span className="font-bold text-slate-700">Giải thích: </span>
                        <span className="text-slate-700">{detailItem.explanation}</span>
                      </div>
                    )}
                    {detailItem.explanationDetail && (
                      <div>
                        <span className="font-bold text-slate-700">Giải thích chi tiết: </span>
                        {typeof detailItem.explanationDetail === 'object' ? (
                          <div className="mt-1.5 space-y-1.5 rounded-lg border border-slate-200 bg-white p-2.5 text-slate-600">
                            {detailItem.explanationDetail.whyCorrect && (
                              <p className="whitespace-pre-line text-slate-700">
                                {String(detailItem.explanationDetail.whyCorrect)}
                              </p>
                            )}
                            {detailItem.explanationDetail.translationVi && (
                              <p>
                                <strong>Dịch nghĩa:</strong>{' '}
                                {String(detailItem.explanationDetail.translationVi)}
                              </p>
                            )}
                            {detailItem.explanationDetail.transcriptEvidence && (
                              <p>
                                <strong>Dẫn chứng:</strong>{' '}
                                {String(detailItem.explanationDetail.transcriptEvidence)}
                              </p>
                            )}
                            {detailItem.explanationDetail.grammar && (
                              <p>
                                <strong>Ngữ pháp:</strong>{' '}
                                {String(detailItem.explanationDetail.grammar)}
                              </p>
                            )}
                            {detailItem.explanationDetail.trapTip && (
                              <p>
                                <strong>Bẫy thường gặp:</strong>{' '}
                                {String(detailItem.explanationDetail.trapTip)}
                              </p>
                            )}
                            {Array.isArray(detailItem.explanationDetail.vocabulary) &&
                              detailItem.explanationDetail.vocabulary.length > 0 && (
                                <div>
                                  <strong>Từ vựng:</strong>
                                  <ul className="mt-0.5 list-disc space-y-0.5 pl-4">
                                    {detailItem.explanationDetail.vocabulary.map((v, vi) => (
                                      <li key={vi}>
                                        {typeof v === 'string'
                                          ? v
                                          : `${v?.word || ''}${v?.meaning || v?.note ? `: ${v.meaning || v.note}` : ''}`}
                                      </li>
                                    ))}
                                  </ul>
                                </div>
                              )}
                          </div>
                        ) : (
                          <p className="whitespace-pre-line text-slate-600">
                            {String(detailItem.explanationDetail)}
                          </p>
                        )}
                      </div>
                    )}
                  </div>
                )}

                {/* Linked Exams Management */}
                <div className="rounded-xl border border-slate-200 p-3.5">
                  <div className="mb-2 flex items-center justify-between">
                    <span className="font-bold text-slate-800">
                      Đề thi đang gắn câu hỏi ({detailItem.linkedExams?.length || 0})
                    </span>
                    {detailItem.hasExamResults && (
                      <span className="rounded-full bg-rose-50 px-2.5 py-0.5 text-[11px] font-semibold text-rose-700">
                        Đã có lịch sử thi — khóa gỡ liên kết
                      </span>
                    )}
                  </div>
                  {!detailItem.linkedExams?.length ? (
                    <p className="text-slate-500">Câu hỏi hiện chưa thuộc đề thi nào (có thể xóa an toàn).</p>
                  ) : (
                    <div className="space-y-1.5">
                      {detailItem.linkedExams.map((ex) => (
                        <div
                          key={ex.id}
                          className="flex items-center justify-between rounded-lg border border-slate-200 bg-slate-50 px-3 py-2"
                        >
                          <div>
                            <span className="font-semibold text-slate-800">
                              #{ex.id} · {ex.title}
                            </span>
                            {ex.orderIndex != null && (
                              <span className="ml-2 text-slate-500">(Thứ tự #{ex.orderIndex})</span>
                            )}
                          </div>
                          {!detailItem.hasExamResults && (
                            <button
                              type="button"
                              disabled={unlinkingExamId === ex.id}
                              onClick={() => handleUnlinkExam(ex)}
                              className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-white px-2.5 py-1 text-[11px] font-semibold text-rose-600 hover:bg-rose-50 disabled:opacity-50"
                            >
                              <Unlink className="h-3 w-3" />
                              {unlinkingExamId === ex.id ? 'Đang gỡ...' : 'Gỡ khỏi đề'}
                            </button>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                <div className="flex justify-end gap-2 pt-2">
                  <button
                    type="button"
                    onClick={() => setDetailOpen(false)}
                    className="rounded-lg border border-slate-300 px-4 py-2 font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Đóng
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      const target = detailItem;
                      setDetailOpen(false);
                      openEditModal(target);
                    }}
                    className="rounded-lg bg-teal-600 px-4 py-2 font-semibold text-white hover:bg-teal-700"
                  >
                    Chỉnh sửa câu hỏi này
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Adaptive Add / Edit Form Modal */}
      {formOpen && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="max-h-[92vh] w-full max-w-6xl overflow-y-auto rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-3">
              <div>
                <h2 className="text-lg font-extrabold text-slate-900">
                  {editingId ? `Cập nhật Câu hỏi #${editingId}` : 'Thêm Câu hỏi TOEIC Mới'}
                </h2>
                <p className="text-xs text-slate-500">
                  Form tự điều chỉnh theo Part ({form.part}) · Kỹ năng {formSkill} · Dạng {form.questionType}.
                </p>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setShowPreview((v) => !v)}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <Sparkles className="h-3.5 w-3.5 text-teal-600" />
                  {showPreview ? 'Ẩn xem trước' : 'Xem trước'}
                </button>
                <button
                  type="button"
                  onClick={() => setFormOpen(false)}
                  className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
                >
                  <X className="h-5 w-5" />
                </button>
              </div>
            </div>

            {loadingFormDetail ? (
              <div className="py-12">
                <LoadingState message="Đang nạp dữ liệu câu hỏi..." />
              </div>
            ) : (
              <div className={`mt-4 grid gap-6 ${showPreview ? 'lg:grid-cols-12' : ''}`}>
                <form
                  onSubmit={handleSave}
                  className={`space-y-4 text-xs ${showPreview ? 'lg:col-span-8' : ''}`}
                >
                  {/* Row 1: Part, Topic, Level, Code */}
                  <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">Part TOEIC *</label>
                      <select
                        value={form.partId}
                        onChange={(e) => handleFormPartChange(e.target.value)}
                        className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                      >
                        {parts.map((p) => (
                          <option key={p.id} value={String(p.id)}>
                            {p.code} ({p.skill})
                          </option>
                        ))}
                      </select>
                    </div>

                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">Mã câu hỏi</label>
                      <input
                        type="text"
                        value={form.questionCode}
                        onChange={(e) => setForm({ ...form, questionCode: e.target.value })}
                        placeholder="VD: M2-P5-001 (tùy chọn)"
                        className="w-full rounded-xl border border-slate-300 px-3 py-2 font-mono"
                      />
                    </div>

                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">Chủ đề (Topic)</label>
                      <select
                        value={form.topicId}
                        onChange={(e) => setForm({ ...form, topicId: e.target.value })}
                        className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                      >
                        <option value="">-- Không chọn --</option>
                        {topics.map((t) => (
                          <option key={t.id} value={String(t.id)}>
                            {t.name}
                          </option>
                        ))}
                      </select>
                    </div>

                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">Mức độ (Level)</label>
                      <select
                        value={form.levelId}
                        onChange={(e) => setForm({ ...form, levelId: e.target.value })}
                        className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                      >
                        <option value="">-- Không chọn --</option>
                        {levels.map((l) => (
                          <option key={l.id} value={String(l.id)}>
                            {l.name}
                          </option>
                        ))}
                      </select>
                    </div>
                  </div>

                  {/* Stimulus Linking (available especially for Part 3/4/6/7 and optional for S/W) */}
                  {(isPart3or4 || isPart6or7 || isSw) && (
                    <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-3 space-y-2">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="font-bold text-slate-800">
                          Liên kết Học liệu chung / Stimulus ({formSkill})
                        </span>
                        <Link
                          to="/admin/stimuli"
                          target="_blank"
                          className="text-[11px] font-semibold text-teal-600 hover:underline"
                        >
                          Mở trang Stimulus & Media
                        </Link>
                      </div>
                      <div className="grid gap-3 sm:grid-cols-3">
                        <div className="sm:col-span-2">
                          <select
                            value={form.stimulusId}
                            onChange={(e) => setForm({ ...form, stimulusId: e.target.value })}
                            className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                          >
                            <option value="">-- Không gắn Stimulus dùng chung --</option>
                            {matchingStimuli.map((s) => (
                              <option key={s.id} value={String(s.id)}>
                                {s.stimulusCode} — {s.title}
                              </option>
                            ))}
                          </select>
                        </div>
                        <div>
                          <input
                            type="number"
                            min={1}
                            disabled={!form.stimulusId}
                            value={form.stimulusOrder}
                            onChange={(e) => setForm({ ...form, stimulusOrder: e.target.value })}
                            placeholder="Thứ tự trong Stimulus (1, 2, 3)"
                            className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 disabled:bg-slate-100"
                          />
                        </div>
                      </div>
                    </div>
                  )}

                  {/* Optional Quick Exam Link ONLY on Create (prevents overwriting multi-exam links on Edit) */}
                  {!editingId && (
                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">
                        Gắn nhanh vào Đề thi (tùy chọn — giữ trống để lưu vào Ngân hàng độc lập)
                      </label>
                      <select
                        value={form.examId}
                        onChange={(e) => setForm({ ...form, examId: e.target.value })}
                        className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                      >
                        <option value="">-- Chỉ lưu vào Ngân hàng câu hỏi --</option>
                        {exams.map((ex) => (
                          <option key={ex.id} value={String(ex.id)}>
                            ID {ex.id} · {ex.title}
                          </option>
                        ))}
                      </select>
                    </div>
                  )}

                  {/* Question Prompt / Content */}
                  <div>
                    <label className="mb-1 block font-semibold text-slate-700">
                      {isSw
                        ? 'Yêu cầu / Đề bài Speaking hoặc Writing *'
                        : isPart1
                        ? 'Hướng dẫn / Câu hỏi Part 1 *'
                        : isPart2
                        ? 'Câu hỏi / Phát biểu Part 2 *'
                        : 'Nội dung câu hỏi *'}
                    </label>
                    <textarea
                      rows={3}
                      value={form.content}
                      onChange={(e) => setForm({ ...form, content: e.target.value })}
                      placeholder={
                        isPart2
                          ? 'VD: Listen to the question and choose the best response.'
                          : isSw
                          ? 'Nhập đề bài chi tiết cho nhiệm vụ Speaking/Writing...'
                          : 'Nhập nội dung câu hỏi TOEIC...'
                      }
                      className="w-full rounded-xl border border-slate-300 px-3 py-2"
                    />
                  </div>

                  {/* Media Upload / URL Inputs for Listening, Reading or S/W */}
                  {(formSkill === 'LISTENING' || isSw) && (
                    <div className="grid gap-3 sm:grid-cols-2">
                      {(isPart1 || isPart3or4 || isSw) && (
                        <div className="rounded-xl border border-slate-200 p-3 space-y-2">
                          <label className="block font-semibold text-slate-700">
                            Ảnh câu hỏi {isPart1 ? '(Khuyên dùng cho Part 1)' : '(Tùy chọn)'}
                          </label>
                          <div className="flex gap-2">
                            <input
                              type="text"
                              value={form.imageUrl}
                              onChange={(e) => setForm({ ...form, imageUrl: e.target.value })}
                              placeholder="/api/media/files/... hoặc /media/..."
                              className="w-full rounded-xl border border-slate-300 px-2.5 py-1.5"
                            />
                            <label className="inline-flex cursor-pointer items-center gap-1 rounded-xl bg-slate-900 px-3 py-1.5 font-semibold text-white hover:bg-slate-800 shrink-0">
                              <Upload className="h-3.5 w-3.5" />
                              {uploadingField === 'imageUrl' ? '...' : 'Tải ảnh'}
                              <input
                                type="file"
                                accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp"
                                className="hidden"
                                onChange={(e) => handleInlineUpload('imageUrl', 'IMAGE', e.target.files?.[0])}
                              />
                            </label>
                          </div>
                        </div>
                      )}

                      {(formSkill === 'LISTENING' || isSpeaking) && (
                        <div className="rounded-xl border border-slate-200 p-3 space-y-2">
                          <label className="block font-semibold text-slate-700">
                            File Audio riêng {(isPart1 || isPart2) ? '(Part 1/2)' : '(Nếu không dùng Stimulus)'}
                          </label>
                          <div className="flex gap-2">
                            <input
                              type="text"
                              value={form.audioUrl}
                              onChange={(e) => setForm({ ...form, audioUrl: e.target.value })}
                              placeholder="/api/media/files/... hoặc /media/..."
                              className="w-full rounded-xl border border-slate-300 px-2.5 py-1.5"
                            />
                            <label className="inline-flex cursor-pointer items-center gap-1 rounded-xl bg-teal-600 px-3 py-1.5 font-semibold text-white hover:bg-teal-700 shrink-0">
                              <Upload className="h-3.5 w-3.5" />
                              {uploadingField === 'audioUrl' ? '...' : 'Tải Audio'}
                              <input
                                type="file"
                                accept=".mp3,.wav,.ogg,.m4a,.webm,audio/mpeg,audio/wav,audio/ogg,audio/mp4,audio/webm"
                                className="hidden"
                                onChange={(e) => handleInlineUpload('audioUrl', 'AUDIO', e.target.files?.[0])}
                              />
                            </label>
                          </div>
                        </div>
                      )}
                    </div>
                  )}

                  {/* Reading Passage fallback when not using Stimulus */}
                  {isPart6or7 && !form.stimulusId && (
                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">
                        Đoạn văn / Passage riêng (nếu chưa liên kết Stimulus)
                      </label>
                      <textarea
                        rows={4}
                        value={form.passageText}
                        onChange={(e) => setForm({ ...form, passageText: e.target.value })}
                        placeholder="Nhập đoạn văn đọc hiểu Part 6 hoặc Part 7..."
                        className="w-full rounded-xl border border-slate-300 px-3 py-2"
                      />
                    </div>
                  )}

                  {/* Adaptive Answer Section: MCQ vs Speaking / Writing */}
                  {!isSw ? (
                    <div className="rounded-xl border border-slate-200 p-3.5 space-y-3">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="font-bold text-slate-800">
                          Phương án Trắc nghiệm {isPart2 ? '(Part 2 chỉ có A, B, C)' : '(A, B, C, D)'}
                        </span>
                        {formSkill === 'LISTENING' && (
                          <div className="flex flex-wrap items-center gap-3 text-[11px]">
                            <label className="inline-flex items-center gap-1.5 font-medium text-slate-700">
                              <input
                                type="checkbox"
                                checked={form.hideOptionsDuringTest}
                                onChange={(e) =>
                                  setForm({ ...form, hideOptionsDuringTest: e.target.checked })
                                }
                              />
                              Ẩn nội dung A/B/C/D khi đang nghe
                            </label>
                            {isPart2 && (
                              <label className="inline-flex items-center gap-1.5 font-medium text-slate-700">
                                <input
                                  type="checkbox"
                                  checked={form.hideContentDuringTest}
                                  onChange={(e) =>
                                    setForm({ ...form, hideContentDuringTest: e.target.checked })
                                  }
                                />
                                Ẩn câu hỏi khi thi
                              </label>
                            )}
                          </div>
                        )}
                      </div>

                      <div className="grid gap-3 sm:grid-cols-2">
                        <div>
                          <label className="mb-1 block font-semibold text-slate-700">Phương án A *</label>
                          <input
                            type="text"
                            value={form.optionA}
                            onChange={(e) => setForm({ ...form, optionA: e.target.value })}
                            className="w-full rounded-xl border border-slate-300 px-3 py-2"
                          />
                        </div>
                        <div>
                          <label className="mb-1 block font-semibold text-slate-700">Phương án B *</label>
                          <input
                            type="text"
                            value={form.optionB}
                            onChange={(e) => setForm({ ...form, optionB: e.target.value })}
                            className="w-full rounded-xl border border-slate-300 px-3 py-2"
                          />
                        </div>
                        <div>
                          <label className="mb-1 block font-semibold text-slate-700">Phương án C *</label>
                          <input
                            type="text"
                            value={form.optionC}
                            onChange={(e) => setForm({ ...form, optionC: e.target.value })}
                            className="w-full rounded-xl border border-slate-300 px-3 py-2"
                          />
                        </div>
                        {!isPart2 && (
                          <div>
                            <label className="mb-1 block font-semibold text-slate-700">Phương án D *</label>
                            <input
                              type="text"
                              value={form.optionD}
                              onChange={(e) => setForm({ ...form, optionD: e.target.value })}
                              className="w-full rounded-xl border border-slate-300 px-3 py-2"
                            />
                          </div>
                        )}
                      </div>

                      <div className="grid gap-3 sm:grid-cols-3">
                        <div>
                          <label className="mb-1 block font-semibold text-slate-700">Đáp án đúng *</label>
                          <select
                            value={form.correctAnswer}
                            onChange={(e) => setForm({ ...form, correctAnswer: e.target.value })}
                            className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 font-bold text-emerald-700"
                          >
                            <option value="A">A</option>
                            <option value="B">B</option>
                            <option value="C">C</option>
                            {!isPart2 && <option value="D">D</option>}
                          </select>
                        </div>
                        {formSkill === 'LISTENING' && (
                          <div>
                            <label className="mb-1 block font-semibold text-slate-700">
                              Giới hạn lượt nghe
                            </label>
                            <input
                              type="number"
                              min={1}
                              value={form.playLimit}
                              onChange={(e) => setForm({ ...form, playLimit: e.target.value })}
                              placeholder="VD: 1 hoặc để trống"
                              className="w-full rounded-xl border border-slate-300 px-3 py-2"
                            />
                          </div>
                        )}
                        <div className={formSkill === 'LISTENING' ? '' : 'sm:col-span-2'}>
                          <label className="mb-1 block font-semibold text-slate-700">Giải thích ngắn</label>
                          <input
                            type="text"
                            value={form.explanation}
                            onChange={(e) => setForm({ ...form, explanation: e.target.value })}
                            placeholder="Ghi chú ngữ pháp / từ khóa đáp án..."
                            className="w-full rounded-xl border border-slate-300 px-3 py-2"
                          />
                        </div>
                      </div>
                    </div>
                  ) : (
                    /* Speaking / Writing Non-MCQ Section */
                    <div className="rounded-xl border border-amber-200 bg-amber-50/40 p-3.5 space-y-3">
                      <div className="font-bold text-amber-900">
                        Cấu hình Nhiệm vụ {isSpeaking ? 'Speaking' : 'Writing'} (Không dùng MCQ A/B/C/D)
                      </div>
                      <div className="grid gap-3 sm:grid-cols-4">
                        <div>
                          <label className="mb-1 block font-semibold text-slate-700">Task #</label>
                          <input
                            type="number"
                            min={1}
                            value={form.taskNumber}
                            onChange={(e) => setForm({ ...form, taskNumber: e.target.value })}
                            placeholder="1..11"
                            className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                          />
                        </div>
                        {isSpeaking && (
                          <div>
                            <label className="mb-1 block font-semibold text-slate-700">Chuẩn bị (giây)</label>
                            <input
                              type="number"
                              min={0}
                              value={form.prepSeconds}
                              onChange={(e) => setForm({ ...form, prepSeconds: e.target.value })}
                              placeholder="VD: 45"
                              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                            />
                          </div>
                        )}
                        <div>
                          <label className="mb-1 block font-semibold text-slate-700">
                            {isSpeaking ? 'Trả lời (giây)' : 'Thời lượng (giây)'}
                          </label>
                          <input
                            type="number"
                            min={1}
                            value={form.responseSeconds}
                            onChange={(e) => setForm({ ...form, responseSeconds: e.target.value })}
                            placeholder="VD: 60"
                            className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                          />
                        </div>
                        <div className={isSpeaking ? '' : 'sm:col-span-2'}>
                          <label className="mb-1 block font-semibold text-slate-700">Ghi chú thời gian</label>
                          <input
                            type="text"
                            value={form.timeNote}
                            onChange={(e) => setForm({ ...form, timeNote: e.target.value })}
                            placeholder="VD: 45s prep / 60s speak"
                            className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                          />
                        </div>
                      </div>

                      <div>
                        <label className="mb-1 block font-semibold text-slate-700">Từ khóa / Cấu trúc gợi ý</label>
                        <input
                          type="text"
                          value={form.keywords}
                          onChange={(e) => setForm({ ...form, keywords: e.target.value })}
                          placeholder="Ngăn cách bởi dấu phẩy..."
                          className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                        />
                      </div>

                      <div>
                        <label className="mb-1 block font-semibold text-slate-700">Bài mẫu tham khảo (Sample Answer)</label>
                        <textarea
                          rows={3}
                          value={form.sampleAnswer}
                          onChange={(e) => setForm({ ...form, sampleAnswer: e.target.value })}
                          placeholder="Nhập bài trả lời mẫu đạt điểm cao..."
                          className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                        />
                      </div>

                      <div>
                        <label className="mb-1 block font-semibold text-slate-700">Tiêu chí chấm (Rubric)</label>
                        <textarea
                          rows={2}
                          value={form.rubric}
                          onChange={(e) => setForm({ ...form, rubric: e.target.value })}
                          placeholder="Phát âm, ngữ pháp, triển khai ý, tính mạch lạc..."
                          className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                        />
                      </div>
                    </div>
                  )}

                  {/* Transcript / Translation / Detailed Explanation */}
                  <div className="grid gap-3 sm:grid-cols-2">
                    {formSkill === 'LISTENING' && (
                      <>
                        <div>
                          <label className="mb-1 block font-semibold text-slate-700">Transcript (EN)</label>
                          <textarea
                            rows={2}
                            value={form.transcriptEn}
                            onChange={(e) => setForm({ ...form, transcriptEn: e.target.value })}
                            placeholder="Audio script tiếng Anh..."
                            className="w-full rounded-xl border border-slate-300 px-3 py-2"
                          />
                        </div>
                        <div>
                          <label className="mb-1 block font-semibold text-slate-700">Transcript (VI)</label>
                          <textarea
                            rows={2}
                            value={form.transcriptVi}
                            onChange={(e) => setForm({ ...form, transcriptVi: e.target.value })}
                            placeholder="Bản dịch script tiếng Việt..."
                            className="w-full rounded-xl border border-slate-300 px-3 py-2"
                          />
                        </div>
                      </>
                    )}
                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">Dịch nghĩa câu hỏi (VI)</label>
                      <textarea
                        rows={2}
                        value={form.translationVi}
                        onChange={(e) => setForm({ ...form, translationVi: e.target.value })}
                        placeholder="Bản dịch tiếng Việt cho học viên xem sau khi nộp..."
                        className="w-full rounded-xl border border-slate-300 px-3 py-2"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">Giải thích chi tiết</label>
                      <textarea
                        rows={2}
                        value={form.explanationDetail}
                        onChange={(e) => setForm({ ...form, explanationDetail: e.target.value })}
                        placeholder="Phân tích chi tiết tại sao chọn đáp án đúng và loại phương án sai..."
                        className="w-full rounded-xl border border-slate-300 px-3 py-2"
                      />
                    </div>
                  </div>

                  {formError && (
                    <div className="rounded-xl bg-rose-50 p-3 font-medium text-rose-700">{formError}</div>
                  )}

                  <div className="flex justify-end gap-2 border-t border-slate-200 pt-3">
                    <button
                      type="button"
                      onClick={() => setFormOpen(false)}
                      className="rounded-xl border border-slate-300 px-4 py-2 font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      Hủy
                    </button>
                    <button
                      type="submit"
                      disabled={saving}
                      className="rounded-xl bg-teal-600 px-5 py-2 font-semibold text-white hover:bg-teal-700 disabled:opacity-50"
                    >
                      {saving ? 'Đang lưu...' : editingId ? 'Lưu cập nhật' : 'Tạo câu hỏi'}
                    </button>
                  </div>
                </form>

                {/* Live Preview Column */}
                {showPreview && (
                  <div className="lg:col-span-4">
                    <div className="sticky top-0 rounded-xl border border-slate-200 bg-slate-50 p-4 space-y-3 text-xs">
                      <div className="flex items-center justify-between">
                        <span className="font-bold uppercase tracking-wide text-slate-500">
                          Xem trước học viên
                        </span>
                        <SkillBadge skill={formSkill} />
                      </div>
                      <div className="text-[11px] font-semibold text-slate-600">
                        {form.part} · {form.questionType}
                      </div>

                      {selectedStimulus && (
                        <div className="rounded-xl border border-teal-200 bg-white p-2.5 text-[11px]">
                          <div className="font-bold text-teal-700">
                            Stimulus: {selectedStimulus.title}
                          </div>
                          {selectedStimulus.audioUrl && (
                            <audio controls src={selectedStimulus.audioUrl} className="mt-1.5 w-full h-8" />
                          )}
                        </div>
                      )}

                      {form.imageUrl && (
                        <img
                          src={form.imageUrl}
                          alt="Preview"
                          className="max-h-40 w-full rounded-xl border border-slate-200 bg-white object-contain"
                        />
                      )}
                      {form.audioUrl && (
                        <audio controls src={form.audioUrl} className="w-full h-9" />
                      )}

                      <div className="rounded-xl bg-white p-3 border border-slate-200">
                        <p className="whitespace-pre-line font-medium text-slate-800">
                          {form.content || 'Nội dung câu hỏi sẽ hiển thị tại đây...'}
                        </p>
                      </div>

                      {!isSw ? (
                        <div className="space-y-1.5">
                          {(isPart2 ? ['A', 'B', 'C'] : ['A', 'B', 'C', 'D']).map((opt) => (
                            <div
                              key={opt}
                              className="flex items-center justify-between rounded-xl border border-slate-200 bg-white px-3 py-2"
                            >
                              <span>
                                <strong>{opt}.</strong>{' '}
                                {form.hideOptionsDuringTest
                                  ? 'Nghe Audio để chọn phương án'
                                  : form[`option${opt}`] || `Phương án ${opt}`}
                              </span>
                              {form.correctAnswer === opt && (
                                <span className="text-[10px] font-bold text-emerald-600">Đúng</span>
                              )}
                            </div>
                          ))}
                        </div>
                      ) : (
                        <div className="rounded-xl border border-amber-200 bg-white p-3 space-y-1.5">
                          <div className="font-semibold text-slate-700">
                            {isSpeaking
                              ? `Ghi âm trả lời (${form.prepSeconds || 0}s chuẩn bị / ${form.responseSeconds || 0}s nói)`
                              : `Khung nhập bài viết (${form.responseSeconds || 0}s)`}
                          </div>
                          {form.keywords && (
                            <div className="text-slate-500">Gợi ý: {form.keywords}</div>
                          )}
                        </div>
                      )}
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>
      )}

      {/* Delete Protection Modal */}
      <ConfirmModal
        open={Boolean(deleteTarget)}
        title="Xác nhận xóa câu hỏi"
        message={
          deleteTarget
            ? `Bạn có chắc muốn xóa câu hỏi #${deleteTarget.id}${
                deleteTarget.questionCode ? ` (${deleteTarget.questionCode})` : ''
              }?`
            : ''
        }
        detail={
          deleteTarget?.linkedExamCount > 0
            ? `Cảnh báo: Câu hỏi này đang gắn với ${deleteTarget.linkedExamCount} đề thi (exams_questions). Hệ thống sẽ chặn xóa (HTTP 409) để bảo toàn đề thi.`
            : 'Câu hỏi chưa gắn vào đề thi nào và có thể xóa vĩnh viễn.'
        }
        confirmLabel="Xóa câu hỏi"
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

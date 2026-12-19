import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  X,
  Check,
  Plus,
  Trash2,
  ArrowUp,
  ArrowDown,
  Search,
  Layers,
  Eye,
  Lock,
  Sparkles,
  BookOpen,
  Headphones,
  Mic,
  PenTool,
  ChevronLeft,
  ChevronRight,
  AlertTriangle,
} from 'lucide-react';
import { categoryAdminApi, examApi, questionApi } from '../../api';
import { useToast } from '../../contexts/ToastContext';
import { LoadingState, EmptyState } from '../common/StatusStates';

const SKILL_TEMPLATES = [
  {
    skill: 'LISTENING',
    label: 'Listening',
    defaultTitle: 'Listening Comprehension (Part 1–4)',
    defaultDesc: 'Phần nghe hiểu Part 1–4.',
    defaultMinutes: 45,
    icon: Headphones,
    badgeClass: 'bg-teal-50 text-teal-700 border-teal-200',
  },
  {
    skill: 'READING',
    label: 'Reading',
    defaultTitle: 'Reading Comprehension (Part 5–7)',
    defaultDesc: 'Phần đọc hiểu Part 5–7.',
    defaultMinutes: 75,
    icon: BookOpen,
    badgeClass: 'bg-indigo-50 text-indigo-700 border-indigo-200',
  },
  {
    skill: 'SPEAKING',
    label: 'Speaking',
    defaultTitle: 'TOEIC Speaking (Tasks 1–11)',
    defaultDesc: 'Nhiệm vụ nói chuẩn TOEIC Speaking.',
    defaultMinutes: 20,
    icon: Mic,
    badgeClass: 'bg-rose-50 text-rose-700 border-rose-200',
  },
  {
    skill: 'WRITING',
    label: 'Writing',
    defaultTitle: 'TOEIC Writing (Tasks 1–8)',
    defaultDesc: 'Nhiệm vụ viết TOEIC Writing.',
    defaultMinutes: 60,
    icon: PenTool,
    badgeClass: 'bg-amber-50 text-amber-800 border-amber-200',
  },
];

const STEPS = [
  { id: 1, label: '1. Thông tin đề' },
  { id: 2, label: '2. Kỹ năng & Section' },
  { id: 3, label: '3. Chọn câu hỏi' },
  { id: 4, label: '4. Sắp xếp thứ tự' },
  { id: 5, label: '5. Xem trước & Lưu' },
];

function SkillBadge({ skill }) {
  const tpl = SKILL_TEMPLATES.find((s) => s.skill === skill);
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2 py-0.5 text-[11px] font-bold ${
        tpl?.badgeClass || 'bg-slate-100 text-slate-700 border-slate-200'
      }`}
    >
      {skill || '—'}
    </span>
  );
}

export default function ExamComposerModal({ open, editingExamId, onClose, onSaved }) {
  const { showToast } = useToast();

  const [step, setStep] = useState(1);
  const [loadingInit, setLoadingInit] = useState(false);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');

  // Metadata
  const [examCode, setExamCode] = useState('');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [durationMinutes, setDurationMinutes] = useState(120);
  const [isPublic, setIsPublic] = useState(false);
  const [hasLockedSubmissions, setHasLockedSubmissions] = useState(false);
  const [isProtectedMock01, setIsProtectedMock01] = useState(false);

  // Sections (list of { skill, title, description, durationMinutes, sortOrder })
  const [sections, setSections] = useState([]);

  // Selected ordered questions inside this exam
  const [selectedQuestions, setSelectedQuestions] = useState([]);

  // Question Bank Picker state
  const [bankItems, setBankItems] = useState([]);
  const [bankPage, setBankPage] = useState(1);
  const [bankSize] = useState(8);
  const [bankTotal, setBankTotal] = useState(0);
  const [bankTotalPages, setBankTotalPages] = useState(1);
  const [bankLoading, setBankLoading] = useState(false);
  const [bankSearch, setBankSearch] = useState('');
  const [debouncedBankSearch, setDebouncedBankSearch] = useState('');
  const [bankSkill, setBankSkill] = useState('ALL');
  const [bankPart, setBankPart] = useState('ALL');
  const [bankTopicId, setBankTopicId] = useState('');
  const [bankLevelId, setBankLevelId] = useState('');

  const [parts, setParts] = useState([]);
  const [topics, setTopics] = useState([]);
  const [levels, setLevels] = useState([]);

  // Single question quick-preview modal
  const [previewQuestion, setPreviewQuestion] = useState(null);
  const [previewQLoading, setPreviewQLoading] = useState(false);

  useEffect(() => {
    const t = setTimeout(() => {
      setDebouncedBankSearch(bankSearch.trim());
      setBankPage(1);
    }, 280);
    return () => clearTimeout(t);
  }, [bankSearch]);

  // Hydrate categories + exam details on modal open
  useEffect(() => {
    if (!open) return;
    let cancelled = false;
    setStep(1);
    setFormError('');
    setPreviewQuestion(null);

    const bootstrap = async () => {
      setLoadingInit(true);
      try {
        const [pRes, tRes, lRes] = await Promise.all([
          categoryAdminApi.listParts().catch(() => ({ items: [] })),
          categoryAdminApi.listTopics('').catch(() => ({ items: [] })),
          categoryAdminApi.listLevels().catch(() => ({ items: [] })),
        ]);
        if (cancelled) return;
        setParts(Array.isArray(pRes?.items) ? pRes.items : []);
        setTopics(Array.isArray(tRes?.items) ? tRes.items : []);
        setLevels(Array.isArray(lRes?.items) ? lRes.items : []);

        if (editingExamId) {
          const detail = await examApi.getAdminById(editingExamId);
          if (cancelled) return;
          setExamCode(detail.examCode || '');
          setTitle(detail.title || '');
          setDescription(detail.description || '');
          setDurationMinutes(detail.durationMinutes ?? 120);
          setIsPublic(Boolean(detail.isPublic));
          setHasLockedSubmissions(Boolean(detail.hasDependentSubmissions || detail.hasResults));
          setIsProtectedMock01(Boolean(detail.isProtectedMock01));
          setSections(
            Array.isArray(detail.sections)
              ? detail.sections.map((s, i) => ({
                  skill: s.skill,
                  title: s.title || '',
                  description: s.description || '',
                  durationMinutes: s.durationMinutes ?? 45,
                  sortOrder: s.sortOrder ?? i + 1,
                }))
              : []
          );
          setSelectedQuestions(Array.isArray(detail.questions) ? detail.questions : []);
        } else {
          setExamCode(`EXAM_${Date.now().toString().slice(-6)}`);
          setTitle('');
          setDescription('');
          setDurationMinutes(120);
          setIsPublic(false);
          setHasLockedSubmissions(false);
          setIsProtectedMock01(false);
          setSections([]);
          setSelectedQuestions([]);
        }
      } catch (err) {
        if (!cancelled) {
          setFormError(err.message || 'Không tải được dữ liệu đề thi.');
        }
      } finally {
        if (!cancelled) setLoadingInit(false);
      }
    };

    bootstrap();
    return () => {
      cancelled = true;
    };
  }, [open, editingExamId]);

  const loadBankQuestions = useCallback(async () => {
    if (!open) return;
    setBankLoading(true);
    try {
      const data = await questionApi.listPaged({
        page: bankPage,
        size: bankSize,
        search: debouncedBankSearch,
        skill: bankSkill,
        part: bankPart,
        topicId: bankTopicId,
        levelId: bankLevelId,
      });
      setBankItems(Array.isArray(data?.items) ? data.items : []);
      setBankTotal(Number(data?.totalItems ?? 0));
      setBankTotalPages(Math.max(1, Number(data?.totalPages ?? 1)));
    } catch {
      setBankItems([]);
    } finally {
      setBankLoading(false);
    }
  }, [open, bankPage, bankSize, debouncedBankSearch, bankSkill, bankPart, bankTopicId, bankLevelId]);

  useEffect(() => {
    if (open && step === 3) {
      loadBankQuestions();
    }
  }, [open, step, loadBankQuestions]);

  const selectedIdSet = useMemo(() => new Set(selectedQuestions.map((q) => q.id)), [selectedQuestions]);

  const countBySkill = useMemo(() => {
    const counts = { LISTENING: 0, READING: 0, SPEAKING: 0, WRITING: 0 };
    selectedQuestions.forEach((q) => {
      const sk = (q.skill || '').toUpperCase();
      if (counts[sk] !== undefined) counts[sk]++;
    });
    return counts;
  }, [selectedQuestions]);

  const configuredSkillSet = useMemo(() => new Set(sections.map((s) => s.skill)), [sections]);

  const filterPartsList = useMemo(() => {
    if (bankSkill === 'ALL') return parts;
    return parts.filter((p) => (p.skill || '').toUpperCase() === bankSkill);
  }, [parts, bankSkill]);

  const toggleSection = (tpl) => {
    if (hasLockedSubmissions || isProtectedMock01) return;
    const exists = sections.some((s) => s.skill === tpl.skill);
    if (exists) {
      const count = countBySkill[tpl.skill] || 0;
      if (count > 0 && sections.length > 1) {
        setFormError(
          `Đề thi đang chọn ${count} câu thuộc kỹ năng ${tpl.skill}. Vui lòng gỡ câu hỏi này trước khi tắt Section ${tpl.skill}.`
        );
        return;
      }
      setSections((prev) =>
        prev
          .filter((s) => s.skill !== tpl.skill)
          .map((s, idx) => ({ ...s, sortOrder: idx + 1 }))
      );
    } else {
      setSections((prev) => [
        ...prev,
        {
          skill: tpl.skill,
          title: tpl.defaultTitle,
          description: tpl.defaultDesc,
          durationMinutes: tpl.defaultMinutes,
          sortOrder: prev.length + 1,
        },
      ]);
    }
    setFormError('');
  };

  const updateSectionField = (skill, field, value) => {
    setSections((prev) =>
      prev.map((s) => (s.skill === skill ? { ...s, [field]: value } : s))
    );
  };

  const handleAddQuestion = (q) => {
    if (hasLockedSubmissions || isProtectedMock01) return;
    if (selectedIdSet.has(q.id)) {
      showToast('Câu hỏi đã có trong đề', `Câu #${q.id} đã được chọn.`, 'info');
      return;
    }
    const qSkill = (q.skill || '').toUpperCase();
    if (sections.length > 0 && !configuredSkillSet.has(qSkill)) {
      showToast(
        'Chưa bật Section kỹ năng này',
        `Câu #${q.id} thuộc ${qSkill}. Hãy bật Section ${qSkill} ở Bước 2 hoặc bỏ giới hạn Section.`,
        'error'
      );
      return;
    }
    setSelectedQuestions((prev) => [...prev, q]);
  };

  const handleRemoveQuestion = (qId) => {
    if (hasLockedSubmissions || isProtectedMock01) return;
    setSelectedQuestions((prev) => prev.filter((q) => q.id !== qId));
  };

  const moveQuestion = (index, delta) => {
    if (hasLockedSubmissions || isProtectedMock01) return;
    const nextIdx = index + delta;
    if (nextIdx < 0 || nextIdx >= selectedQuestions.length) return;
    setSelectedQuestions((prev) => {
      const copy = [...prev];
      const [item] = copy.splice(index, 1);
      copy.splice(nextIdx, 0, item);
      return copy;
    });
  };

  const groupQuestionsBySectionOrder = () => {
    if (hasLockedSubmissions || isProtectedMock01 || selectedQuestions.length === 0) return;
    const orderMap = {};
    sections.forEach((s) => {
      orderMap[s.skill] = Number(s.sortOrder) || 99;
    });
    const fallbackOrder = { LISTENING: 1, READING: 2, SPEAKING: 3, WRITING: 4 };
    const partRank = (partCode) => {
      const m = String(partCode || '').match(/part\s*(\d+)/i);
      if (m) return Number(m[1]);
      if (/speaking/i.test(partCode || '')) return 8;
      if (/writing/i.test(partCode || '')) return 9;
      return 99;
    };
    setSelectedQuestions((prev) =>
      [...prev].sort((a, b) => {
        const sA = orderMap[(a.skill || '').toUpperCase()] ?? fallbackOrder[(a.skill || '').toUpperCase()] ?? 50;
        const sB = orderMap[(b.skill || '').toUpperCase()] ?? fallbackOrder[(b.skill || '').toUpperCase()] ?? 50;
        if (sA !== sB) return sA - sB;
        const pDiff = partRank(a.part) - partRank(b.part);
        if (pDiff !== 0) return pDiff;
        if (a.stimulusId && b.stimulusId && a.stimulusId === b.stimulusId) {
          return (Number(a.stimulusOrder) || 0) - (Number(b.stimulusOrder) || 0);
        }
        return (a.id || 0) - (b.id || 0);
      })
    );
    showToast('Đã sắp xếp lại thứ tự', 'Các câu hỏi được gom theo thứ tự Section và Part.', 'info');
  };

  const openBankPreview = async (qId) => {
    setPreviewQLoading(true);
    setPreviewQuestion({ id: qId });
    try {
      const detail = await questionApi.getById(qId);
      setPreviewQuestion(detail);
    } catch (err) {
      showToast('Không xem trước được câu hỏi', err.message, 'error');
      setPreviewQuestion(null);
    } finally {
      setPreviewQLoading(false);
    }
  };

  const validateAllBeforeSave = () => {
    if (!examCode.trim()) return 'Mã đề thi (examCode) không được để trống.';
    if (!/^[A-Za-z0-9._-]{2,80}$/.test(examCode.trim())) {
      return 'Mã đề thi chỉ được gồm chữ, số, _, -, . (2–80 ký tự).';
    }
    if (!title.trim()) return 'Tên đề thi không được để trống.';
    const dur = Number(durationMinutes);
    if (!Number.isInteger(dur) || dur < 1 || dur > 300) {
      return 'Thời gian tổng phải từ 1 đến 300 phút.';
    }

    const usedOrders = new Set();
    for (const s of sections) {
      if (!s.title?.trim()) return `Tên Section ${s.skill} không được để trống.`;
      const sd = Number(s.durationMinutes);
      if (!Number.isInteger(sd) || sd < 1 || sd > 300) {
        return `Thời lượng Section ${s.skill} phải từ 1 đến 300 phút.`;
      }
      const so = Number(s.sortOrder);
      if (!Number.isInteger(so) || so < 0 || usedOrders.has(so)) {
        return 'Thứ tự Section phải là số >= 0 và không trùng nhau.';
      }
      usedOrders.add(so);
    }

    if (sections.length > 0) {
      for (const q of selectedQuestions) {
        const sk = (q.skill || '').toUpperCase();
        if (!configuredSkillSet.has(sk)) {
          return `Câu #${q.id} (${sk}) chưa có Section tương ứng. Hãy bật Section ${sk} ở Bước 2.`;
        }
      }
    }
    return '';
  };

  const handleSave = async () => {
    setFormError('');
    if (isProtectedMock01) {
      setFormError('GoToeic – Mock Test 01 được bảo vệ nghiêm ngặt, không thể lưu thay đổi.');
      return;
    }
    const errText = validateAllBeforeSave();
    if (errText) {
      setFormError(errText);
      return;
    }

    const normalizedSections = sections.map((s) => ({
      skill: s.skill,
      title: s.title.trim(),
      description: (s.description || '').trim(),
      durationMinutes: Number(s.durationMinutes),
      sortOrder: Number(s.sortOrder),
    }));
    const orderedIds = selectedQuestions.map((q) => q.id);

    setSaving(true);
    try {
      if (!editingExamId) {
        await examApi.adminCreate({
          examCode: examCode.trim(),
          title: title.trim(),
          description: description.trim(),
          durationMinutes: Number(durationMinutes),
          isPublic: false, // Bản nháp riêng tư mặc định
          sections: normalizedSections,
          questionIds: orderedIds,
        });
        showToast('Đã tạo đề thi nháp', `Đề "${title.trim()}" đã được lưu (trạng thái Bản nháp).`, 'success');
      } else {
        await examApi.adminUpdate(editingExamId, {
          examCode: examCode.trim(),
          title: title.trim(),
          description: description.trim(),
          durationMinutes: Number(durationMinutes),
        });
        if (!hasLockedSubmissions) {
          await examApi.adminUpdateSections(editingExamId, normalizedSections);
          await examApi.adminSaveComposition(editingExamId, orderedIds);
        }
        showToast('Cập nhật đề thi thành công', `Đã lưu thay đổi cho đề #${editingExamId}.`, 'success');
      }
      onSaved?.();
      onClose();
    } catch (err) {
      setFormError(err.message || 'Không thể lưu đề thi.');
    } finally {
      setSaving(false);
    }
  };

  if (!open) return null;

  return (
    <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-3 sm:p-5">
      <div className="flex max-h-[92vh] w-full max-w-6xl flex-col overflow-hidden rounded-xl border border-slate-200 bg-white shadow-lg">
        {/* Top Modal Header */}
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div>
            <h2 className="text-lg font-extrabold text-slate-900">
              {editingExamId ? `Biên soạn & Cập nhật Đề thi #${editingExamId}` : 'Tạo & Biên soạn Đề thi TOEIC mới'}
            </h2>
            <p className="text-xs text-slate-500">
              {isProtectedMock01
                ? 'Đề chuẩn GOTOEIC_MOCK_TEST_01 được bảo vệ — chỉ xem, không thể ghi đè.'
                : hasLockedSubmissions
                ? 'Đề thi đã có lượt làm bài — chỉ sửa tên, mô tả và giữ nguyên cấu trúc câu hỏi.'
                : 'Chọn cấu trúc 4 kỹ năng, thêm câu hỏi từ ngân hàng, sắp xếp thứ tự và lưu bản nháp.'}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Step Navigation Bar */}
        <div className="flex flex-wrap gap-1.5 border-b border-slate-200 bg-slate-50 px-6 py-2.5">
          {STEPS.map((s) => (
            <button
              key={s.id}
              type="button"
              onClick={() => setStep(s.id)}
              className={`rounded-lg px-3 py-1.5 text-xs font-bold transition ${
                step === s.id
                  ? 'bg-slate-900 text-white'
                  : 'border border-slate-200 bg-white text-slate-600 hover:bg-slate-100'
              }`}
            >
              {s.label}
              {s.id === 3 || s.id === 4 ? ` (${selectedQuestions.length})` : ''}
              {s.id === 2 && sections.length > 0 ? ` (${sections.length})` : ''}
            </button>
          ))}
        </div>

        {/* Step Body */}
        <div className="flex-1 overflow-y-auto p-6 text-xs">
          {loadingInit ? (
            <LoadingState message="Đang tải cấu trúc đề thi và danh mục..." />
          ) : (
            <>
              {(isProtectedMock01 || hasLockedSubmissions) && (
                <div className="mb-4 flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50 p-3 text-amber-900">
                  <Lock className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
                  <div>
                    <p className="font-bold">
                      {isProtectedMock01 ? 'Đề thi hệ thống được bảo vệ' : 'Đã có dữ liệu lịch sử thi của học viên'}
                    </p>
                    <p className="mt-0.5 text-[11px]">
                      {isProtectedMock01
                        ? 'Mock Test 01 không được phép chỉnh sửa nội dung, Section, thứ tự câu hỏi hoặc trạng thái công khai.'
                        : 'Để bảo toàn lịch sử thi của học viên, chỉ có thể cập nhật tên, mô tả và thời lượng tổng; danh sách câu hỏi được khóa.'}
                    </p>
                  </div>
                </div>
              )}

              {/* STEP 1: METADATA */}
              {step === 1 && (
                <div className="mx-auto max-w-2xl space-y-4">
                  <div className="grid gap-4 sm:grid-cols-2">
                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">Mã đề thi (examCode) *</label>
                      <input
                        type="text"
                        disabled={isProtectedMock01}
                        value={examCode}
                        onChange={(e) => setExamCode(e.target.value)}
                        placeholder="VD: TOEIC_MOCK_2026_02"
                        className="w-full rounded-xl border border-slate-300 px-3 py-2 font-mono disabled:bg-slate-100"
                      />
                      <p className="mt-1 text-[11px] text-slate-400">Mã duy nhất (chữ, số, `_`, `-`, `.`).</p>
                    </div>

                    <div>
                      <label className="mb-1 block font-semibold text-slate-700">
                        Thời gian tổng hiển thị (phút) *
                      </label>
                      <input
                        type="number"
                        min={1}
                        max={300}
                        disabled={isProtectedMock01}
                        value={durationMinutes}
                        onChange={(e) => setDurationMinutes(e.target.value)}
                        className="w-full rounded-xl border border-slate-300 px-3 py-2 disabled:bg-slate-100"
                      />
                      <p className="mt-1 text-[11px] text-slate-400">
                        Dùng cho đồng hồ mặc định khi thi chế độ đơn (VD: 120p L&amp;R); mỗi Section giữ giờ độc lập.
                      </p>
                    </div>
                  </div>

                  <div>
                    <label className="mb-1 block font-semibold text-slate-700">Tên đề thi *</label>
                    <input
                      type="text"
                      maxLength={255}
                      disabled={isProtectedMock01}
                      value={title}
                      onChange={(e) => setTitle(e.target.value)}
                      placeholder="VD: Đề luyện tập TOEIC Tổng hợp 02"
                      className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
                    />
                  </div>

                  <div>
                    <label className="mb-1 block font-semibold text-slate-700">Mô tả chi tiết</label>
                    <textarea
                      rows={3}
                      disabled={isProtectedMock01}
                      value={description}
                      onChange={(e) => setDescription(e.target.value)}
                      placeholder="Mô tả phạm vi kỹ năng, đối tượng ôn luyện..."
                      className="w-full rounded-xl border border-slate-300 px-3 py-2 disabled:bg-slate-100"
                    />
                  </div>

                  <div className="rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-[11px] text-slate-600">
                    <span className="font-bold text-slate-800">Trạng thái phát hành: </span>
                    {editingExamId ? (
                      isPublic ? (
                        <span className="font-semibold text-emerald-700">Đang Công khai (chuyển trạng thái tại bảng danh sách)</span>
                      ) : (
                        <span className="font-semibold text-slate-700">Bản nháp riêng tư (chỉ Admin xem được)</span>
                      )
                    ) : (
                      <span>Đề mới tạo luôn bắt đầu ở trạng thái <strong>Bản nháp riêng tư</strong> cho đến khi Admin xác nhận Công khai.</span>
                    )}
                  </div>
                </div>
              )}

              {/* STEP 2: SECTIONS */}
              {step === 2 && (
                <div className="space-y-4">
                  <div className="rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-slate-600">
                    <p className="font-bold text-slate-800">Cấu hình Phần thi theo Kỹ năng (exam_sections)</p>
                    <p className="mt-0.5 text-[11px]">
                      Khi bật các Section, màn hình Intro phòng thi sẽ cho học viên thi độc lập từng kỹ năng với thời lượng riêng (không làm thay đổi <code>durationMinutes</code> tổng). Nếu không bật Section nào, đề thi chạy ở chế độ bài thi đơn trực tiếp.
                    </p>
                  </div>

                  <div className="grid gap-3 md:grid-cols-2">
                    {SKILL_TEMPLATES.map((tpl) => {
                      const active = sections.find((s) => s.skill === tpl.skill);
                      const Icon = tpl.icon;
                      const qCount = countBySkill[tpl.skill] || 0;
                      const disabled = hasLockedSubmissions || isProtectedMock01;
                      return (
                        <div
                          key={tpl.skill}
                          className={`rounded-xl border p-4 transition ${
                            active ? 'border-teal-300 bg-teal-50/30' : 'border-slate-200 bg-white'
                          }`}
                        >
                          <div className="flex items-center justify-between">
                            <div className="flex items-center gap-2">
                              <Icon className="h-4 w-4 text-slate-700" />
                              <span className="text-sm font-extrabold text-slate-900">{tpl.label}</span>
                              <span className="rounded-full bg-slate-100 px-2 py-0.5 text-[11px] font-semibold text-slate-600">
                                {qCount} câu đã chọn
                              </span>
                            </div>
                            <button
                              type="button"
                              disabled={disabled}
                              onClick={() => toggleSection(tpl)}
                              className={`rounded-xl px-3 py-1.5 text-xs font-bold ${
                                active
                                  ? 'bg-teal-600 text-white hover:bg-teal-700'
                                  : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                              } disabled:opacity-50`}
                            >
                              {active ? 'Đang bật' : '+ Bật Section'}
                            </button>
                          </div>

                          {active && (
                            <div className="mt-3 space-y-2.5 border-t border-teal-200/70 pt-3">
                              <div>
                                <label className="mb-1 block font-semibold text-slate-700">Tên hiển thị Section *</label>
                                <input
                                  type="text"
                                  disabled={disabled}
                                  value={active.title}
                                  onChange={(e) => updateSectionField(tpl.skill, 'title', e.target.value)}
                                  className="w-full rounded-xl border border-slate-300 bg-white px-3 py-1.5 disabled:bg-slate-100"
                                />
                              </div>
                              <div className="grid grid-cols-2 gap-2.5">
                                <div>
                                  <label className="mb-1 block font-semibold text-slate-700">Thời lượng (phút) *</label>
                                  <input
                                    type="number"
                                    min={1}
                                    max={300}
                                    disabled={disabled}
                                    value={active.durationMinutes}
                                    onChange={(e) => updateSectionField(tpl.skill, 'durationMinutes', e.target.value)}
                                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-1.5 disabled:bg-slate-100"
                                  />
                                </div>
                                <div>
                                  <label className="mb-1 block font-semibold text-slate-700">Thứ tự Section *</label>
                                  <input
                                    type="number"
                                    min={0}
                                    disabled={disabled}
                                    value={active.sortOrder}
                                    onChange={(e) => updateSectionField(tpl.skill, 'sortOrder', e.target.value)}
                                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-1.5 disabled:bg-slate-100"
                                  />
                                </div>
                              </div>
                              <div>
                                <label className="mb-1 block font-semibold text-slate-700">Mô tả ngắn</label>
                                <input
                                  type="text"
                                  disabled={disabled}
                                  value={active.description}
                                  onChange={(e) => updateSectionField(tpl.skill, 'description', e.target.value)}
                                  className="w-full rounded-xl border border-slate-300 bg-white px-3 py-1.5 disabled:bg-slate-100"
                                />
                              </div>
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}

              {/* STEP 3: QUESTION PICKER */}
              {step === 3 && (
                <div className="space-y-4">
                  {/* Filters */}
                  <div className="grid gap-2.5 rounded-xl border border-slate-200 bg-slate-50 p-3 md:grid-cols-12">
                    <div className="relative md:col-span-4">
                      <Search className="pointer-events-none absolute left-3 top-2.5 h-3.5 w-3.5 text-slate-400" />
                      <input
                        type="text"
                        value={bankSearch}
                        onChange={(e) => setBankSearch(e.target.value)}
                        placeholder="Tìm mã câu, nội dung câu hỏi..."
                        className="w-full rounded-xl border border-slate-300 bg-white py-2 pl-8 pr-3 text-xs"
                      />
                    </div>
                    <div className="md:col-span-2">
                      <select
                        value={bankSkill}
                        onChange={(e) => {
                          setBankSkill(e.target.value);
                          setBankPart('ALL');
                          setBankPage(1);
                        }}
                        className="w-full rounded-xl border border-slate-300 bg-white px-2.5 py-2 text-xs"
                      >
                        <option value="ALL">Tất cả kỹ năng</option>
                        {SKILL_TEMPLATES.map((s) => (
                          <option key={s.skill} value={s.skill}>
                            {s.label}
                          </option>
                        ))}
                      </select>
                    </div>
                    <div className="md:col-span-2">
                      <select
                        value={bankPart}
                        onChange={(e) => {
                          setBankPart(e.target.value);
                          setBankPage(1);
                        }}
                        className="w-full rounded-xl border border-slate-300 bg-white px-2.5 py-2 text-xs"
                      >
                        <option value="ALL">Tất cả Part</option>
                        {filterPartsList.map((p) => (
                          <option key={p.id} value={p.code}>
                            {p.code}
                          </option>
                        ))}
                      </select>
                    </div>
                    <div className="md:col-span-2">
                      <select
                        value={bankTopicId}
                        onChange={(e) => {
                          setBankTopicId(e.target.value);
                          setBankPage(1);
                        }}
                        className="w-full rounded-xl border border-slate-300 bg-white px-2.5 py-2 text-xs"
                      >
                        <option value="">Tất cả Topic</option>
                        {topics.map((t) => (
                          <option key={t.id} value={String(t.id)}>
                            {t.name}
                          </option>
                        ))}
                      </select>
                    </div>
                    <div className="md:col-span-2">
                      <select
                        value={bankLevelId}
                        onChange={(e) => {
                          setBankLevelId(e.target.value);
                          setBankPage(1);
                        }}
                        className="w-full rounded-xl border border-slate-300 bg-white px-2.5 py-2 text-xs"
                      >
                        <option value="">Tất cả Level</option>
                        {levels.map((l) => (
                          <option key={l.id} value={String(l.id)}>
                            {l.name}
                          </option>
                        ))}
                      </select>
                    </div>
                  </div>

                  {bankLoading ? (
                    <LoadingState message="Đang tìm kiếm trong ngân hàng câu hỏi..." />
                  ) : bankItems.length === 0 ? (
                    <EmptyState
                      title="Không có câu hỏi khớp bộ lọc"
                      description="Hãy thử đổi từ khóa hoặc Part/Skill."
                    />
                  ) : (
                    <div className="overflow-hidden rounded-xl border border-slate-200">
                      <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
                        <thead className="bg-slate-50 font-bold text-slate-600">
                          <tr>
                            <th className="px-3 py-2.5">Mã câu</th>
                            <th className="px-3 py-2.5">Kỹ năng & Part</th>
                            <th className="px-3 py-2.5">Nội dung & Stimulus</th>
                            <th className="px-3 py-2.5 text-right">Chọn vào đề</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-slate-100">
                          {bankItems.map((q) => {
                            const already = selectedIdSet.has(q.id);
                            const disabled = hasLockedSubmissions || isProtectedMock01;
                            return (
                              <tr key={q.id} className={already ? 'bg-emerald-50/40' : 'hover:bg-slate-50'}>
                                <td className="px-3 py-2.5 align-top whitespace-nowrap">
                                  <div className="font-mono font-bold text-slate-900">#{q.id}</div>
                                  {q.questionCode && (
                                    <div className="text-[10px] font-mono text-slate-500">{q.questionCode}</div>
                                  )}
                                </td>
                                <td className="px-3 py-2.5 align-top whitespace-nowrap space-y-1">
                                  <SkillBadge skill={q.skill} />
                                  <div className="font-semibold text-slate-700">
                                    {q.part} · {q.questionType}
                                  </div>
                                </td>
                                <td className="px-3 py-2.5 align-top">
                                  <p className="line-clamp-2 font-medium text-slate-800">{q.content}</p>
                                  {q.stimulusTitle && (
                                    <span className="mt-1 inline-flex items-center gap-1 rounded bg-teal-50 px-1.5 py-0.5 text-[10px] font-semibold text-teal-700">
                                      <Layers className="h-3 w-3" />
                                      {q.stimulusCode}: {q.stimulusTitle}
                                      {q.stimulusOrder ? ` (#${q.stimulusOrder})` : ''}
                                    </span>
                                  )}
                                </td>
                                <td className="px-3 py-2.5 align-top text-right whitespace-nowrap">
                                  <div className="inline-flex items-center gap-1.5">
                                    <button
                                      type="button"
                                      onClick={() => openBankPreview(q.id)}
                                      className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100"
                                      title="Xem chi tiết câu hỏi"
                                    >
                                      <Eye className="h-3.5 w-3.5" />
                                    </button>
                                    {already ? (
                                      <button
                                        type="button"
                                        disabled={disabled}
                                        onClick={() => handleRemoveQuestion(q.id)}
                                        className="inline-flex items-center gap-1 rounded-lg bg-emerald-100 px-2.5 py-1.5 font-bold text-emerald-800 hover:bg-rose-100 hover:text-rose-700 disabled:opacity-60"
                                      >
                                        <Check className="h-3.5 w-3.5" />
                                        Đã chọn (Bỏ)
                                      </button>
                                    ) : (
                                      <button
                                        type="button"
                                        disabled={disabled}
                                        onClick={() => handleAddQuestion(q)}
                                        className="inline-flex items-center gap-1 rounded-lg bg-blue-600 px-2.5 py-1.5 font-bold text-white hover:bg-blue-700 disabled:opacity-50"
                                      >
                                        <Plus className="h-3.5 w-3.5" />
                                        Thêm vào đề
                                      </button>
                                    )}
                                  </div>
                                </td>
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>

                      <div className="flex items-center justify-between border-t border-slate-200 bg-slate-50 px-4 py-2.5 text-xs text-slate-600">
                        <span>
                          Ngân hàng có <strong>{bankTotal}</strong> câu hỏi khớp lọc · Trang {bankPage}/{bankTotalPages}
                        </span>
                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            disabled={bankPage <= 1}
                            onClick={() => setBankPage((p) => Math.max(1, p - 1))}
                            className="inline-flex items-center rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold disabled:opacity-40"
                          >
                            <ChevronLeft className="h-3.5 w-3.5" />
                            Trước
                          </button>
                          <button
                            type="button"
                            disabled={bankPage >= bankTotalPages}
                            onClick={() => setBankPage((p) => Math.min(bankTotalPages, p + 1))}
                            className="inline-flex items-center rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold disabled:opacity-40"
                          >
                            Sau
                            <ChevronRight className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      </div>
                    </div>
                  )}

                  {/* Quick preview drawer for clicked question */}
                  {previewQuestion && (
                    <div className="rounded-xl border border-indigo-200 bg-indigo-50/40 p-3.5">
                      <div className="flex items-center justify-between">
                        <span className="font-bold text-indigo-900">
                          Xem nhanh Câu #{previewQuestion.id}{' '}
                          {previewQuestion.questionCode ? `(${previewQuestion.questionCode})` : ''}
                        </span>
                        <button
                          type="button"
                          onClick={() => setPreviewQuestion(null)}
                          className="text-slate-400 hover:text-slate-700"
                        >
                          <X className="h-4 w-4" />
                        </button>
                      </div>
                      {previewQLoading ? (
                        <p className="mt-2 text-slate-500">Đang tải chi tiết...</p>
                      ) : (
                        <div className="mt-2 space-y-1.5 text-slate-700">
                          <p className="font-semibold">{previewQuestion.content}</p>
                          {previewQuestion.questionType === 'MCQ' ? (
                            <p className="text-[11px]">
                              A. {previewQuestion.optionA} · B. {previewQuestion.optionB} · C. {previewQuestion.optionC}
                              {previewQuestion.optionD ? ` · D. ${previewQuestion.optionD}` : ''} ·{' '}
                              <strong className="text-emerald-700">Đúng: {previewQuestion.correctAnswer}</strong>
                            </p>
                          ) : (
                            <p className="text-[11px] text-amber-800">
                              Nhiệm vụ {previewQuestion.questionType} · Chuẩn bị {previewQuestion.prepSeconds ?? 0}s / Trả lời{' '}
                              {previewQuestion.responseSeconds ?? 0}s
                            </p>
                          )}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              )}

              {/* STEP 4: REORDER & SECTIONS */}
              {step === 4 && (
                <div className="space-y-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <h3 className="text-sm font-bold text-slate-900">
                        Thứ tự câu hỏi trong đề ({selectedQuestions.length} câu)
                      </h3>
                      <p className="text-[11px] text-slate-500">
                        Sắp xếp vị trí `order_index` thực tế. Khi dùng Stimulus (Part 3/4/6/7), giữ các câu cùng Stimulus liền nhau để giao diện thi gom nhóm tự nhiên.
                      </p>
                    </div>
                    {!hasLockedSubmissions && !isProtectedMock01 && selectedQuestions.length > 1 && (
                      <button
                        type="button"
                        onClick={groupQuestionsBySectionOrder}
                        className="inline-flex items-center gap-1.5 rounded-xl border border-teal-300 bg-teal-50 px-3 py-1.5 font-bold text-teal-800 hover:bg-teal-100"
                      >
                        <Sparkles className="h-3.5 w-3.5" />
                        Gom theo Section &amp; Part
                      </button>
                    )}
                  </div>

                  {selectedQuestions.length === 0 ? (
                    <EmptyState
                      title="Đề thi chưa có câu hỏi nào"
                      description="Hãy chuyển sang Bước 3 để chọn câu hỏi từ ngân hàng câu hỏi."
                    />
                  ) : (
                    <div className="divide-y divide-slate-200 rounded-xl border border-slate-200 bg-white">
                      {selectedQuestions.map((q, idx) => {
                        const disabled = hasLockedSubmissions || isProtectedMock01;
                        return (
                          <div key={q.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-2.5">
                            <div className="flex min-w-0 flex-1 items-start gap-3">
                              <span className="inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-slate-900 font-mono font-bold text-white">
                                {idx + 1}
                              </span>
                              <div className="min-w-0 flex-1">
                                <div className="flex flex-wrap items-center gap-1.5">
                                  <SkillBadge skill={q.skill} />
                                  <span className="font-bold text-slate-700">{q.part}</span>
                                  <span className="font-mono text-[11px] text-slate-500">
                                    #{q.id}
                                    {q.questionCode ? ` · ${q.questionCode}` : ''}
                                  </span>
                                  {q.stimulusCode && (
                                    <span className="rounded bg-teal-50 px-1.5 py-0.5 text-[10px] font-semibold text-teal-700">
                                      Stimulus {q.stimulusCode}
                                      {q.stimulusOrder ? ` #${q.stimulusOrder}` : ''}
                                    </span>
                                  )}
                                </div>
                                <p className="mt-1 truncate font-medium text-slate-800">{q.content}</p>
                              </div>
                            </div>

                            <div className="flex items-center gap-1">
                              <button
                                type="button"
                                disabled={disabled || idx === 0}
                                onClick={() => moveQuestion(idx, -1)}
                                className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100 disabled:opacity-40"
                                title="Đẩy lên"
                              >
                                <ArrowUp className="h-3.5 w-3.5" />
                              </button>
                              <button
                                type="button"
                                disabled={disabled || idx === selectedQuestions.length - 1}
                                onClick={() => moveQuestion(idx, 1)}
                                className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100 disabled:opacity-40"
                                title="Đẩy xuống"
                              >
                                <ArrowDown className="h-3.5 w-3.5" />
                              </button>
                              <button
                                type="button"
                                disabled={disabled}
                                onClick={() => handleRemoveQuestion(q.id)}
                                className="rounded-lg border border-rose-200 p-1.5 text-rose-600 hover:bg-rose-50 disabled:opacity-40"
                                title="Gỡ khỏi đề"
                              >
                                <Trash2 className="h-3.5 w-3.5" />
                              </button>
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              )}

              {/* STEP 5: SAFE PREVIEW & SUMMARY */}
              {step === 5 && (
                <div className="space-y-4">
                  <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <span className="font-mono text-[11px] font-bold text-teal-700">{examCode || '—'}</span>
                        <h3 className="text-base font-extrabold text-slate-900">{title || '(Chưa đặt tên đề)'}</h3>
                        {description && <p className="mt-1 text-slate-600">{description}</p>}
                      </div>
                      <div className="text-right">
                        <div className="font-bold text-slate-800">{selectedQuestions.length} câu hỏi</div>
                        <div className="text-slate-500">Thời gian tổng: {durationMinutes} phút</div>
                      </div>
                    </div>

                    {sections.length > 0 && (
                      <div className="mt-3 grid gap-2 sm:grid-cols-2 lg:grid-cols-4">
                        {sections.map((s) => (
                          <div key={s.skill} className="rounded-xl border border-slate-200 bg-white p-2.5">
                            <SkillBadge skill={s.skill} />
                            <div className="mt-1 font-bold text-slate-800">{s.title}</div>
                            <div className="text-[11px] text-slate-500">
                              {countBySkill[s.skill] || 0} câu · {s.durationMinutes} phút
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>

                  <div>
                    <div className="mb-2 flex items-center justify-between">
                      <span className="font-bold text-slate-800">
                        Xem trước giao diện học viên (Đã ẩn đáp án &amp; giải thích)
                      </span>
                      <span className="text-[11px] text-slate-500">Hiển thị đúng thứ tự làm bài</span>
                    </div>
                    {selectedQuestions.length === 0 ? (
                      <div className="flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-amber-800">
                        <AlertTriangle className="h-4 w-4 shrink-0" />
                        Đề chưa có câu hỏi nào. Bạn vẫn có thể lưu Bản nháp, nhưng chưa thể Công khai cho học viên.
                      </div>
                    ) : (
                      <div className="max-h-64 space-y-2.5 overflow-y-auto pr-1">
                        {selectedQuestions.map((q, idx) => (
                          <div key={q.id} className="rounded-xl border border-slate-200 bg-white p-3">
                            <div className="flex items-center justify-between text-[11px] text-slate-500">
                              <span className="font-bold text-slate-800">
                                Câu {idx + 1} · {q.part}
                              </span>
                              <span>{q.questionType}</span>
                            </div>
                            <p className="mt-1 font-medium text-slate-900">{q.content}</p>
                            {q.questionType === 'MCQ' ? (
                              <div className="mt-2 grid gap-1 text-[11px] text-slate-600 sm:grid-cols-2">
                                <span>A. {q.optionA}</span>
                                <span>B. {q.optionB}</span>
                                <span>C. {q.optionC}</span>
                                {q.optionD && <span>D. {q.optionD}</span>}
                              </div>
                            ) : (
                              <div className="mt-1.5 text-[11px] text-amber-700">
                                Nhiệm vụ tự luận / nói (không hiển thị bài mẫu trước khi nộp)
                              </div>
                            )}
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </div>
              )}
            </>
          )}

          {formError && (
            <div className="mt-4 rounded-xl bg-rose-50 p-3 font-medium text-rose-700">{formError}</div>
          )}
        </div>

        {/* Bottom Wizard Controls */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-6 py-3.5 text-xs">
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={step <= 1}
              onClick={() => setStep((s) => Math.max(1, s - 1))}
              className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 font-semibold text-slate-700 hover:bg-slate-100 disabled:opacity-40"
            >
              Bước trước
            </button>
            <button
              type="button"
              disabled={step >= STEPS.length}
              onClick={() => setStep((s) => Math.min(STEPS.length, s + 1))}
              className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 font-semibold text-slate-700 hover:bg-slate-100 disabled:opacity-40"
            >
              Bước tiếp theo
            </button>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-xl border border-slate-300 bg-white px-4 py-2 font-semibold text-slate-700 hover:bg-slate-100"
            >
              Đóng
            </button>
            {!isProtectedMock01 && (
              <button
                type="button"
                disabled={saving || loadingInit}
                onClick={handleSave}
                className="rounded-xl bg-blue-600 px-5 py-2 font-bold text-white shadow-sm hover:bg-blue-700 disabled:opacity-50"
              >
                {saving
                  ? 'Đang lưu...'
                  : editingExamId
                  ? 'Lưu thay đổi Đề thi'
                  : 'Lưu Bản nháp Đề thi'}
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}

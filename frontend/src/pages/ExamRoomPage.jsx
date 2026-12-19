import { useEffect, useMemo, useRef, useState } from 'react';
import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import {
  ArrowLeft,
  Clock,
  CheckCircle2,
  Flag,
  ChevronLeft,
  ChevronRight,
  Send,
  Headphones,
  BookOpen,
  Mic,
  PenTool,
  SlidersHorizontal,
  Play,
  RotateCcw,
  Sparkles,
  FileCheck2,
} from 'lucide-react';
import { examApi, practiceApi } from '../api';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import { SKILL_SECTIONS_META, ALL_QUESTION_PARTS } from '../utils/constants';
import { countWords, formatTimerClock, normalizeExamQuestion } from '../utils/format';
import { LoadingState, ErrorState, EmptyState } from '../components/common/StatusStates';
import ConfirmModal from '../components/common/ConfirmModal';
import AudioExamPlayer from '../components/exam/AudioExamPlayer';
import StimulusCard from '../components/exam/StimulusCard';
import SpeakingTaskPanel from '../components/exam/SpeakingTaskPanel';
import WritingTaskPanel from '../components/exam/WritingTaskPanel';

function normalizeStimulus(s) {
  return {
    id: Number(s.id),
    stimulusCode: s.stimulusCode || '',
    skill: s.skill || '',
    stimulusType: s.stimulusType || 'PASSAGE',
    title: s.title || '',
    contentText: s.contentText || '',
    documents: Array.isArray(s.documents) ? s.documents : [],
    audioUrl: s.audioUrl || '',
    imageUrl: s.imageUrl || '',
  };
}

function getDraftStorageKey(userId, examId, draftKey) {
  return `gotoeic_draft_u${userId || 'guest'}_e${examId}_${draftKey}`;
}

export default function ExamRoomPage() {
  const { id } = useParams();
  const examId = Number(id);
  const location = useLocation();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const { currentUser } = useAuth();
  const { showToast } = useToast();

  // 'intro' | 'active'
  const [viewMode, setViewMode] = useState('loading');
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  // Exam overview / metadata
  const [examMeta, setExamMeta] = useState(null);
  const [sections, setSections] = useState([]);
  const [partBreakdown, setPartBreakdown] = useState({});
  const [categories, setCategories] = useState({ parts: [], topics: [], levels: [] });

  // Practice Configurator State
  const [practiceParts, setPracticeParts] = useState(['Part 1', 'Part 5']);
  const [practiceTopicId, setPracticeTopicId] = useState('');
  const [practiceLevelId, setPracticeLevelId] = useState('');
  const [practiceLimit, setPracticeLimit] = useState('0');
  const [practiceTimed, setPracticeTimed] = useState(false);
  const [practiceMinutes, setPracticeMinutes] = useState(20);
  const [startingPractice, setStartingPractice] = useState(false);

  // Active Session State
  const [sessionMode, setSessionMode] = useState('FULL_TEST'); // 'FULL_TEST' | 'PRACTICE'
  const [activeSkill, setActiveSkill] = useState('ALL');
  const [selectedParts, setSelectedParts] = useState([]);
  const [practiceScopeMeta, setPracticeScopeMeta] = useState(null);
  const [draftKey, setDraftKey] = useState('FULL_TEST_ALL');
  const [attemptKey, setAttemptKey] = useState('');
  const [examTitle, setExamTitle] = useState(location.state?.examTitle || `Đề thi #${id}`);
  const [timed, setTimed] = useState(true);
  const [durationMinutes, setDurationMinutes] = useState(location.state?.durationMinutes || 120);
  const [questions, setQuestions] = useState([]);
  const [stimuliMap, setStimuliMap] = useState({});

  const [currentIndex, setCurrentIndex] = useState(0);
  const [userAnswers, setUserAnswers] = useState({});
  const [writingResponses, setWritingResponses] = useState({});
  const [speakingRecordings, setSpeakingRecordings] = useState({});
  const [audioPlayCounts, setAudioPlayCounts] = useState({});
  const [flaggedIds, setFlaggedIds] = useState(() => new Set());
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [elapsedSeconds, setElapsedSeconds] = useState(0);

  // Resume Draft Banner & Modals
  const [pendingDraft, setPendingDraft] = useState(null);
  const [submitModalOpen, setSubmitModalOpen] = useState(false);
  const [exitModalOpen, setExitModalOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const totalSecondsRef = useRef(0);
  const autoSubmitTriggered = useRef(false);
  const submittingRef = useRef(false);
  const submissionIdRef = useRef('');

  // Load initial exam metadata & determine whether to show Intro or direct session
  const loadExamOverview = async () => {
    if (!Number.isInteger(examId) || examId < 1) {
      setErrorMsg('Mã đề thi không hợp lệ.');
      setLoading(false);
      return;
    }
    setLoading(true);
    setErrorMsg('');
    try {
      const urlMode = searchParams.get('mode');
      const urlSkill = searchParams.get('skill');
      const urlParts = searchParams.get('parts');

      const [overview, catRes] = await Promise.all([
        examApi.getById(examId, {
          ...(urlSkill ? { skill: urlSkill } : {}),
          ...(urlParts ? { parts: urlParts } : {}),
        }),
        practiceApi.getCategories().catch(() => ({ parts: [], topics: [], levels: [] })),
      ]);

      setExamMeta(overview);
      setExamTitle(overview.title || `Đề thi #${examId}`);
      setSections(Array.isArray(overview.sections) ? overview.sections : []);
      setPartBreakdown(overview.partBreakdown || {});
      setCategories({
        parts: Array.isArray(catRes.parts) ? catRes.parts : [],
        topics: Array.isArray(catRes.topics) ? catRes.topics : [],
        levels: Array.isArray(catRes.levels) ? catRes.levels : [],
      });

      const hasMultiSections = Array.isArray(overview.sections) && overview.sections.length > 0;

      // Auto-launch if URL specifies skill/mode=full OR if legacy single-section exam
      if (urlMode === 'full' && urlSkill) {
        await launchFullSection(overview, urlSkill.toUpperCase());
      } else if (urlMode === 'practice' && urlParts) {
        const partsList = urlParts.split(',').map((s) => s.trim()).filter(Boolean);
        await launchPracticeSession(overview, { parts: partsList, timed: false });
      } else if (!hasMultiSections) {
        await launchLegacyExam(overview);
      } else {
        setViewMode('intro');
      }
    } catch (err) {
      setErrorMsg(err.message || 'Không tải được dữ liệu đề thi.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadExamOverview();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [examId]);

  const hydrateSession = async ({
    payload,
    mode,
    skill,
    parts,
    title,
    isTimed,
    minutes,
    dKey,
    practiceScope = null,
  }) => {
    const normalizedQs = (Array.isArray(payload.questions) ? payload.questions : []).map(normalizeExamQuestion);
    const stimById = {};
    (Array.isArray(payload.stimuli) ? payload.stimuli : []).forEach((s) => {
      const norm = normalizeStimulus(s);
      stimById[norm.id] = norm;
    });

    const totalSec = isTimed ? Math.max(60, (Number(minutes) || 45) * 60) : 0;
    totalSecondsRef.current = totalSec;

    setSessionMode(mode);
    setActiveSkill(skill);
    setSelectedParts(parts);
    setPracticeScopeMeta(practiceScope);
    setExamTitle(title);
    setTimed(isTimed);
    setDurationMinutes(minutes);
    setDraftKey(dKey);
    setAttemptKey(`${dKey}_${Date.now()}`);
    setQuestions(normalizedQs);
    setStimuliMap(stimById);

    setCurrentIndex(0);
    setUserAnswers({});
    setWritingResponses({});
    setSpeakingRecordings({});
    setAudioPlayCounts({});
    setFlaggedIds(new Set());
    setSecondsLeft(totalSec);
    setElapsedSeconds(0);
    setPendingDraft(null);
    autoSubmitTriggered.current = false;
    submittingRef.current = false;
    submissionIdRef.current = `sub_${examId}_${Date.now()}_${Math.random().toString(36).slice(2, 9)}`;

    // Check localStorage or server draft
    let foundDraft = null;
    try {
      const localRaw = localStorage.getItem(getDraftStorageKey(currentUser?.id, examId, dKey));
      if (localRaw) foundDraft = JSON.parse(localRaw);
    } catch {
      // ignore
    }
    if (!foundDraft && currentUser?.id) {
      try {
        const srv = await examApi.getDraft(examId, dKey);
        if (srv?.found) foundDraft = srv;
      } catch {
        // ignore
      }
    }
    if (
      foundDraft &&
      (Object.keys(foundDraft.answers || {}).length > 0 ||
        Object.keys(foundDraft.writingResponses || {}).length > 0 ||
        (foundDraft.flaggedIds || []).length > 0)
    ) {
      setPendingDraft(foundDraft);
    }

    setViewMode('active');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const launchLegacyExam = async (overview) => {
    const dur = Number(overview.durationMinutes) || 120;
    await hydrateSession({
      payload: overview,
      mode: 'FULL_TEST',
      skill: 'ALL',
      parts: [],
      title: overview.title || `Đề thi #${examId}`,
      isTimed: true,
      minutes: dur,
      dKey: 'FULL_TEST_ALL',
    });
  };

  const launchFullSection = async (overviewSource, skillKey) => {
    const base = overviewSource || examMeta;
    const upper = String(skillKey).toUpperCase();
    const matchedSection = (base?.sections || []).find((s) => s.skill === upper);
    const metaFallback = SKILL_SECTIONS_META[upper];
    const dur = matchedSection?.durationMinutes || metaFallback?.durationMinutes || 45;

    setLoading(true);
    try {
      const sectionData = await examApi.getById(examId, { skill: upper });
      const availableParts = (metaFallback?.parts || []).filter(
        (p) => (base?.partBreakdown?.[p] || 0) > 0
      );
      await hydrateSession({
        payload: sectionData,
        mode: 'FULL_TEST',
        skill: upper,
        parts: availableParts.length > 0 ? availableParts : (metaFallback?.parts || []),
        title: `${base?.title || examTitle} · ${metaFallback?.shortLabel || upper}`,
        isTimed: true,
        minutes: dur,
        dKey: `FULL_TEST_${upper}`,
        practiceScope: null,
      });
    } catch (err) {
      showToast('Không thể mở phần thi', err.message || 'Vui lòng thử lại.', 'error');
    } finally {
      setLoading(false);
    }
  };

  const launchPracticeSession = async (overviewSource, overrideConfig) => {
    const base = overviewSource || examMeta;
    const chosenParts = overrideConfig?.parts ?? practiceParts;
    if (!chosenParts || chosenParts.length === 0) {
      showToast('Chưa chọn Part', 'Hãy chọn ít nhất 1 Part TOEIC để bắt đầu luyện tập.', 'error');
      return;
    }
    const isTimed = overrideConfig?.timed ?? practiceTimed;
    const mins = overrideConfig?.durationMinutes ?? practiceMinutes;

    setStartingPractice(true);
    try {
      const practiceData = await practiceApi.start({
        examId,
        parts: chosenParts,
        topicId: practiceTopicId ? Number(practiceTopicId) : null,
        levelId: practiceLevelId ? Number(practiceLevelId) : null,
        limit: Number(practiceLimit) > 0 ? Number(practiceLimit) : null,
        timed: isTimed,
        durationMinutes: isTimed ? Number(mins) || 20 : 0,
      });

      if (!practiceData.questions || practiceData.questions.length === 0) {
        showToast(
          'Không có câu hỏi khớp bộ lọc',
          'Thử bỏ bớt bộ lọc Topic/Level hoặc chọn Part khác.',
          'info'
        );
        return;
      }

      const dKey = `PRACTICE_${chosenParts.join('_').replace(/\s+/g, '')}`;
      await hydrateSession({
        payload: practiceData,
        mode: 'PRACTICE',
        skill: 'MIXED',
        parts: chosenParts,
        title: `Luyện tập: ${chosenParts.join(', ')}`,
        isTimed,
        minutes: isTimed ? Number(mins) || 20 : 0,
        dKey,
        practiceScope: {
          topicId: practiceData.topicId ?? (practiceTopicId ? Number(practiceTopicId) : null),
          levelId: practiceData.levelId ?? (practiceLevelId ? Number(practiceLevelId) : null),
          limit: practiceData.limit ?? (Number(practiceLimit) > 0 ? Number(practiceLimit) : null),
          practiceToken: practiceData.practiceToken || null,
        },
      });
    } catch (err) {
      showToast('Không thể bắt đầu luyện tập', err.message || 'Vui lòng thử lại.', 'error');
    } finally {
      setStartingPractice(false);
    }
  };

  // Timer tick
  useEffect(() => {
    if (viewMode !== 'active' || loading || errorMsg || questions.length === 0) return undefined;
    const timer = setInterval(() => {
      setElapsedSeconds((e) => e + 1);
      if (timed) {
        setSecondsLeft((prev) => {
          if (prev <= 1) {
            clearInterval(timer);
            return 0;
          }
          return prev - 1;
        });
      }
    }, 1000);
    return () => clearInterval(timer);
  }, [viewMode, loading, errorMsg, questions.length, timed]);

  useEffect(() => {
    if (viewMode === 'active' && timed && secondsLeft === 0 && totalSecondsRef.current > 0 && questions.length > 0 && !autoSubmitTriggered.current) {
      autoSubmitTriggered.current = true;
      showToast('Hết giờ làm bài', 'Hệ thống đang tự động nộp bài...', 'info');
      performSubmit({ autoSubmit: true });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [secondsLeft, viewMode, timed]);

  // Persist local draft & debounced server sync
  useEffect(() => {
    if (viewMode !== 'active' || questions.length === 0) return undefined;
    const snapshot = {
      skill: activeSkill,
      sectionMode: sessionMode,
      selectedParts,
      answers: userAnswers,
      writingResponses,
      flaggedIds: Array.from(flaggedIds),
      currentIndex,
      remainingSeconds: secondsLeft,
      audioPlayCounts,
      savedAt: Date.now(),
    };
    try {
      localStorage.setItem(getDraftStorageKey(currentUser?.id, examId, draftKey), JSON.stringify(snapshot));
    } catch {
      // ignore quota error
    }

    if (!currentUser?.id) return undefined;
    const timeout = setTimeout(() => {
      examApi
        .saveDraft(examId, {
          draftKey,
          skill: activeSkill,
          sectionMode: sessionMode,
          selectedParts,
          answers: userAnswers,
          flaggedIds: Array.from(flaggedIds),
          currentIndex,
          remainingSeconds: secondsLeft,
        })
        .catch(() => {});
    }, 2500);
    return () => clearTimeout(timeout);
  }, [viewMode, userAnswers, writingResponses, flaggedIds, currentIndex, audioPlayCounts]);

  const applyPendingDraft = () => {
    if (!pendingDraft) return;
    setUserAnswers(pendingDraft.answers || {});
    setWritingResponses(pendingDraft.writingResponses || {});
    setFlaggedIds(new Set(Array.isArray(pendingDraft.flaggedIds) ? pendingDraft.flaggedIds : []));
    setCurrentIndex(Math.min(questions.length - 1, Number(pendingDraft.currentIndex) || 0));
    if (timed && Number(pendingDraft.remainingSeconds) > 0) {
      setSecondsLeft(Number(pendingDraft.remainingSeconds));
    }
    if (pendingDraft.audioPlayCounts) {
      setAudioPlayCounts(pendingDraft.audioPlayCounts);
    }
    setPendingDraft(null);
    showToast('Đã khôi phục bài làm', 'Tiếp tục từ vị trí bạn đang làm dở.', 'success');
  };

  const discardPendingDraft = () => {
    localStorage.removeItem(getDraftStorageKey(currentUser?.id, examId, draftKey));
    setPendingDraft(null);
  };

  // Current active question + group of sibling stimulus questions
  const activeQuestion = questions[currentIndex] || null;
  const activeStimulus = activeQuestion?.stimulusId ? stimuliMap[activeQuestion.stimulusId] : null;
  const displayGroup = useMemo(() => {
    if (!activeQuestion) return [];
    if (activeQuestion.stimulusId) {
      return questions
        .map((q, idx) => ({ q, idx }))
        .filter((item) => item.q.stimulusId === activeQuestion.stimulusId);
    }
    return [{ q: activeQuestion, idx: currentIndex }];
  }, [activeQuestion, questions, currentIndex]);

  // Compute answered count across MCQ, Writing & Speaking
  const isQuestionAnswered = (q) => {
    if (!q) return false;
    if (q.type === 'speaking') return Boolean(speakingRecordings[q.id]?.audioUrl || speakingRecordings[q.id]?.localUrl);
    if (q.type === 'writing') return countWords(writingResponses[q.id]) > 0;
    return userAnswers[q.id] !== undefined && userAnswers[q.id] !== '-';
  };

  const answeredCount = useMemo(
    () => questions.filter((q) => isQuestionAnswered(q)).length,
    [questions, userAnswers, writingResponses, speakingRecordings]
  );

  // Breakdown summary by Part for ConfirmModal
  const modalBreakdown = useMemo(() => {
    const map = {};
    questions.forEach((q) => {
      const p = q.part || 'Khác';
      if (!map[p]) map[p] = { part: p, done: 0, total: 0 };
      map[p].total += 1;
      if (isQuestionAnswered(q)) map[p].done += 1;
    });
    return Object.values(map);
  }, [questions, userAnswers, writingResponses, speakingRecordings]);

  const handleSelectOption = (qid, letter) => {
    setUserAnswers((prev) => ({ ...prev, [qid]: letter }));
  };

  const handleToggleFlag = (qid) => {
    setFlaggedIds((prev) => {
      const next = new Set(prev);
      if (next.has(qid)) next.delete(qid);
      else next.add(qid);
      return next;
    });
  };

  const incrementAudioPlay = (key) => {
    setAudioPlayCounts((prev) => ({ ...prev, [key]: (prev[key] || 0) + 1 }));
  };

  // Navigate to previous/next distinct block (stimulus or single question)
  const jumpGroup = (dir) => {
    if (displayGroup.length === 0) return;
    if (dir < 0) {
      const firstIdx = displayGroup[0].idx;
      if (firstIdx > 0) setCurrentIndex(firstIdx - 1);
    } else {
      const lastIdx = displayGroup[displayGroup.length - 1].idx;
      if (lastIdx < questions.length - 1) setCurrentIndex(lastIdx + 1);
    }
    window.scrollTo({ top: 80, behavior: 'smooth' });
  };

  const handlePromptSubmit = () => {
    if (!currentUser?.id) {
      showToast('Cần đăng nhập', 'Vui lòng đăng nhập để nộp bài và lưu lịch sử trên máy chủ.', 'error');
      navigate('/login', { state: { from: `${location.pathname}${location.search}` } });
      return;
    }
    setSubmitModalOpen(true);
  };

  const performSubmit = async ({ autoSubmit = false } = {}) => {
    if (submittingRef.current) return;
    if (!currentUser?.id) {
      navigate('/login', { state: { from: `${location.pathname}${location.search}` } });
      return;
    }

    const dsDapAnDaChon = {};
    const writingPayload = {};
    const speakingPayload = {};
    const questionIds = [];

    questions.forEach((q) => {
      questionIds.push(q.id);
      if (q.type === 'writing') {
        writingPayload[q.id] = writingResponses[q.id] || '';
      } else if (q.type === 'speaking') {
        const rec = speakingRecordings[q.id];
        if (rec?.audioUrl) {
          speakingPayload[q.id] = {
            audioUrl: rec.audioUrl,
            durationSeconds: rec.durationSeconds || 0,
          };
        }
      } else {
        const picked = userAnswers[q.id];
        dsDapAnDaChon[q.id] = picked && ['A', 'B', 'C', 'D'].includes(picked) ? picked : '-';
      }
    });

    submittingRef.current = true;
    setSubmitting(true);
    try {
      const result = await examApi.submit({
        examId,
        dsDapAnDaChon,
        autoSubmit,
        submissionId: submissionIdRef.current,
        sectionMode: sessionMode,
        skill: activeSkill,
        selectedParts,
        questionIds,
        durationSeconds: elapsedSeconds,
        flaggedIds: Array.from(flaggedIds),
        writingResponses: writingPayload,
        speakingResponses: speakingPayload,
        attemptKey,
        draftKey,
        ...(sessionMode === 'PRACTICE' && practiceScopeMeta
          ? {
              topicId: practiceScopeMeta.topicId,
              levelId: practiceScopeMeta.levelId,
              limit: practiceScopeMeta.limit,
              practiceToken: practiceScopeMeta.practiceToken,
            }
          : {}),
      });

      localStorage.removeItem(getDraftStorageKey(currentUser?.id, examId, draftKey));
      setSubmitModalOpen(false);

      const payload = {
        examId,
        examTitle,
        durationMinutes,
        timeSpentSeconds: elapsedSeconds,
        result,
      };
      sessionStorage.setItem('gotoeic_last_result', JSON.stringify(payload));
      navigate(`/result?resultId=${result.resultId}`, { state: payload, replace: true });
    } catch (err) {
      setSubmitModalOpen(false);
      showToast('Nộp bài chưa thành công', err.message || 'Kiểm tra lại câu trả lời và thử lại.', 'error');
    } finally {
      submittingRef.current = false;
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="mx-auto max-w-6xl px-4 py-12">
        <LoadingState label="Đang tải cấu trúc đề thi TOEIC..." />
      </div>
    );
  }

  if (errorMsg) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12">
        <ErrorState message={errorMsg} onRetry={loadExamOverview} />
      </div>
    );
  }

  // ==================== EXAM INTRO VIEW (4-SKILL LAUNCHER + PRACTICE) ====================
  if (viewMode === 'intro') {
    const togglePracticePart = (part) => {
      setPracticeParts((prev) =>
        prev.includes(part) ? prev.filter((p) => p !== part) : [...prev, part]
      );
    };

    return (
      <div className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <button
          type="button"
          onClick={() => navigate('/')}
          className="mb-5 inline-flex items-center gap-1.5 rounded-xl border border-[#c5cbe0] bg-white px-3.5 py-1.5 text-xs font-semibold text-[#16204f] hover:border-[#16204f]"
        >
          <ArrowLeft className="h-3.5 w-3.5" /> Quay lại danh sách đề
        </button>

        {/* Hero Summary */}
        <div className="rounded-xl border border-[#16204f] bg-[#16204f] p-6 text-white sm:p-8">
          <div className="flex flex-wrap items-center gap-2 text-xs font-bold uppercase tracking-wider text-[#ffc933]">
            <Sparkles className="h-4 w-4" />{' '}
            {examMeta?.skillGroup === 'lr'
              ? 'Đề thi TOEIC Listening & Reading'
              : examMeta?.skillGroup === 'sw'
                ? 'Đề thi TOEIC Speaking & Writing'
                : 'Đề thi chuẩn TOEIC 4 Kỹ năng'}
          </div>
          <h1 className="mt-2 text-2xl font-extrabold sm:text-3xl">{examMeta?.title}</h1>
          <p className="mt-2 max-w-3xl text-sm text-[#dbe1f5]">
            {examMeta?.description ||
              'Làm bài theo từng phần tách biệt hoặc thi trọn bộ có bấm giờ kèm giải thích, transcript và rubric chi tiết.'}
          </p>

          <div className="mt-5 flex flex-wrap gap-2">
            {Object.entries(partBreakdown).map(([part, cnt]) => (
              <span
                key={part}
                className="rounded-full bg-white/15 px-3 py-1 text-xs font-semibold text-white"
              >
                {part}: {cnt} câu
              </span>
            ))}
          </div>

          <div className="mt-6 flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={() => launchLegacyExam(examMeta)}
              className="inline-flex items-center gap-2 rounded-lg bg-[#ffc933] px-5 py-2.5 text-xs font-bold text-[#16204f] hover:bg-[#ffd24f] sm:text-sm"
            >
              <Play className="h-4 w-4" />
              {examMeta?.skillGroup === 'lr'
                ? `Thi trọn bộ L&R (${examMeta?.durationMinutes || 120} phút)`
                : examMeta?.skillGroup === 'sw'
                  ? `Thi trọn bộ S&W (${examMeta?.durationMinutes || 80} phút)`
                  : `Thi trọn bộ đề (${examMeta?.durationMinutes || 120} phút)`}
            </button>
          </div>
        </div>

        {/* Full Test per Skill (Independent Timers) */}
        <div className="mt-8">
          <div className="mb-4">
            <h2 className="text-xl font-extrabold text-[#111936]">
              1. Thi thử từng kỹ năng
            </h2>
            <p className="text-xs text-[#5c6580] sm:text-sm">
              Đồng hồ đếm ngược độc lập cho từng kỹ năng (Listening phát audio 1 lần; Speaking thu âm qua Microphone).
            </p>
          </div>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {sections.map((sec) => {
              const meta = SKILL_SECTIONS_META[sec.skill] || SKILL_SECTIONS_META.LISTENING;
              const Icon =
                sec.skill === 'LISTENING'
                  ? Headphones
                  : sec.skill === 'SPEAKING'
                    ? Mic
                    : sec.skill === 'WRITING'
                      ? PenTool
                      : BookOpen;
              return (
                <div
                  key={sec.skill}
                  className="flex flex-col justify-between rounded-xl border border-[#e3e6f0] bg-white p-5 transition hover:border-[#16204f]"
                >
                  <div>
                    <div className="flex items-center justify-between gap-2">
                      <span className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-bold ${meta.badgeClass}`}>
                        <Icon className="h-3.5 w-3.5" /> {meta.shortLabel}
                      </span>
                      <span className="text-xs font-bold text-[#5c6580]">
                        {sec.durationMinutes} phút
                      </span>
                    </div>
                    <h3 className="mt-3 text-base font-extrabold text-[#111936]">{sec.title}</h3>
                    <p className="mt-1.5 text-xs leading-relaxed text-[#5c6580]">
                      {sec.description}
                    </p>
                  </div>

                  <div className="mt-5 border-t border-slate-100 pt-3">
                    <div className="mb-3 flex items-center justify-between text-xs font-bold text-[#16204f]">
                      <span>Số lượng câu hỏi</span>
                      <span>{sec.questionCount} câu</span>
                    </div>
                    <button
                      type="button"
                      onClick={() => launchFullSection(examMeta, sec.skill)}
                      className="flex w-full items-center justify-center gap-1.5 rounded-lg bg-[#16204f] py-2.5 text-xs font-bold text-white hover:bg-[#0f1738]"
                    >
                      <Play className="h-3.5 w-3.5" /> Thi phần {meta.shortLabel}
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Practice Mode Configurator */}
        <div className="mt-8 rounded-xl border border-[#e3e6f0] bg-white p-6">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-4">
            <div>
              <h2 className="flex items-center gap-2 text-lg font-extrabold text-[#111936]">
                <SlidersHorizontal className="h-5 w-5 text-[#3e63dd]" />
                2. Luyện tập tùy chọn theo Part
              </h2>
              <p className="mt-0.5 text-xs text-[#5c6580]">
                Chọn Part, chủ đề, trình độ và tùy chỉnh thời gian luyện tập (cho phép nghe lại audio).
              </p>
            </div>
          </div>

          <div className="mt-5">
            <div className="mb-2 text-xs font-bold text-[#111936]">Chọn Part luyện tập:</div>
            <div className="flex flex-wrap gap-2">
              {ALL_QUESTION_PARTS.filter((p) => (partBreakdown[p] || 0) > 0).map((part) => {
                const active = practiceParts.includes(part);
                return (
                  <button
                    key={part}
                    type="button"
                    onClick={() => togglePracticePart(part)}
                    className={`rounded-lg border px-3.5 py-2 text-xs font-bold transition ${
                      active
                        ? 'border-[#16204f] bg-[#16204f] text-white'
                        : 'border-slate-300 bg-white text-[#111936] hover:border-[#16204f]'
                    }`}
                  >
                    {part} ({partBreakdown[part]})
                  </button>
                );
              })}
            </div>
          </div>

          <div className="mt-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <label className="mb-1 block text-xs font-bold text-[#5c6580]">Chủ đề</label>
              <select
                value={practiceTopicId}
                onChange={(e) => setPracticeTopicId(e.target.value)}
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-[#111936]"
              >
                <option value="">Tất cả Chủ đề</option>
                {categories.topics.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-bold text-[#5c6580]">Trình độ</label>
              <select
                value={practiceLevelId}
                onChange={(e) => setPracticeLevelId(e.target.value)}
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-[#111936]"
              >
                <option value="">Tất cả Trình độ</option>
                {categories.levels.map((l) => (
                  <option key={l.id} value={l.id}>
                    {l.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-bold text-[#5c6580]">Giới hạn số câu</label>
              <select
                value={practiceLimit}
                onChange={(e) => setPracticeLimit(e.target.value)}
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-[#111936]"
              >
                <option value="0">Tất cả câu phù hợp</option>
                <option value="10">10 câu</option>
                <option value="20">20 câu</option>
                <option value="30">30 câu</option>
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-bold text-[#5c6580]">Đếm giờ luyện tập</label>
              <div className="flex items-center gap-2">
                <select
                  value={practiceTimed ? String(practiceMinutes) : '0'}
                  onChange={(e) => {
                    const v = Number(e.target.value);
                    setPracticeTimed(v > 0);
                    if (v > 0) setPracticeMinutes(v);
                  }}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-[#111936]"
                >
                  <option value="0">Không giới hạn thời gian</option>
                  <option value="15">15 phút</option>
                  <option value="30">30 phút</option>
                  <option value="45">45 phút</option>
                  <option value="60">60 phút</option>
                </select>
              </div>
            </div>
          </div>

          <div className="mt-5 flex justify-end">
            <button
              type="button"
              disabled={startingPractice || practiceParts.length === 0}
              onClick={() => launchPracticeSession(examMeta)}
              className="inline-flex items-center gap-2 rounded-lg bg-[#ffc933] px-5 py-2.5 text-sm font-bold text-[#16204f] hover:bg-[#ffd24f] disabled:opacity-50"
            >
              <Play className="h-4 w-4" />
              {startingPractice ? 'Đang khởi tạo...' : 'Bắt đầu Luyện tập ngay'}
            </button>
          </div>
        </div>
      </div>
    );
  }

  // ==================== ACTIVE EXAM WORKSPACE ====================
  if (questions.length === 0) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12">
        <EmptyState
          title="Không có câu hỏi nào trong phần đã chọn"
          description="Hãy quay lại chọn Part hoặc chế độ làm bài khác."
        />
        <div className="mt-3 text-center">
          <button
            type="button"
            onClick={() => (sections.length > 0 ? setViewMode('intro') : navigate('/'))}
            className="rounded-xl bg-[#16204f] px-4 py-2 text-sm font-semibold text-white"
          >
            Quay lại
          </button>
        </div>
      </div>
    );
  }

  const isListeningStrict = sessionMode === 'FULL_TEST';
  const groupAudioKey = activeStimulus ? `stim_${activeStimulus.id}` : '';
  const hasSplitStimulus = Boolean(activeStimulus && !activeQuestion?.audioUrl && activeQuestion?.type !== 'speaking');

  return (
    <div className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
      {/* Sticky Topbar */}
      <div className="sticky top-[57px] z-30 mb-5 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#e3e6f0] bg-white px-4 py-3 sm:px-6">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => setExitModalOpen(true)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#c5cbe0] px-3 py-1.5 text-xs font-semibold text-[#16204f] hover:border-[#16204f]"
          >
            <ArrowLeft className="h-3.5 w-3.5" /> Thoát
          </button>
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h1 className="text-sm font-bold text-[#111936] sm:text-base">{examTitle}</h1>
              <span
                className={`rounded-full px-2 py-0.5 text-[10px] font-bold uppercase ${
                  sessionMode === 'PRACTICE'
                    ? 'bg-emerald-50 text-emerald-700'
                    : 'bg-indigo-50 text-[#3e63dd]'
                }`}
              >
                {sessionMode === 'PRACTICE' ? 'Luyện tập (Nghe lại tự do)' : 'Thi thử (Full Test)'}
              </span>
            </div>
            <p className="text-xs text-[#5c6580]">
              Đã làm {answeredCount}/{questions.length} · Đang xem câu {currentIndex + 1}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <div
            className={`inline-flex items-center gap-1.5 rounded-lg px-3.5 py-1.5 text-sm font-bold tabular-nums ${
              timed
                ? secondsLeft < 300
                  ? 'bg-rose-100 text-rose-700'
                  : 'bg-sky-100 text-sky-700'
                : 'bg-slate-100 text-slate-700'
            }`}
          >
            <Clock className="h-4 w-4" />
            <span>{timed ? formatTimerClock(secondsLeft) : formatTimerClock(elapsedSeconds)}</span>
          </div>
          <button
            type="button"
            onClick={handlePromptSubmit}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[#ffc933] px-4 py-2 text-xs font-bold text-[#16204f] hover:bg-[#ffd24f] sm:text-sm"
          >
            <CheckCircle2 className="h-4 w-4" /> Nộp bài
          </button>
        </div>
      </div>

      {/* Draft recovery banner */}
      {pendingDraft && (
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-indigo-200 bg-indigo-50 p-4 text-xs text-indigo-950">
          <div className="flex items-center gap-2 font-semibold">
            <FileCheck2 className="h-4 w-4 text-[#3e63dd]" />
            <span>Tìm thấy tiến độ làm bài đang dở trước đó. Bạn có muốn tiếp tục không?</span>
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={applyPendingDraft}
              className="rounded-xl bg-[#16204f] px-3 py-1.5 font-bold text-white hover:bg-[#0f1738]"
            >
              Khôi phục bài làm
            </button>
            <button
              type="button"
              onClick={discardPendingDraft}
              className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 font-semibold text-slate-700 hover:bg-slate-50"
            >
              <RotateCcw className="mr-1 inline h-3 w-3" /> Bỏ qua
            </button>
          </div>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-12">
        {/* Main Question / Stimulus Workspace */}
        <div className="space-y-4 lg:col-span-8">
          {/* Group Stimulus Card when Part 3, 4, 6, 7 or Speaking Q8-10 */}
          {activeStimulus && (
            <div className={hasSplitStimulus ? 'lg:sticky lg:top-[128px] lg:max-h-[420px] lg:overflow-y-auto rounded-xl' : ''}>
              <StimulusCard
                stimulus={activeStimulus}
                showTranslation={false}
                showTranscript={false}
                lockAudioReplay={isListeningStrict}
                audioPlayCount={audioPlayCounts[groupAudioKey] || 0}
                onAudioEnded={() => incrementAudioPlay(groupAudioKey)}
              />
            </div>
          )}

          {/* Render the single question OR all sibling questions sharing activeStimulus */}
          <div className="space-y-4">
            {displayGroup.map(({ q, idx }) => {
              const isFlagged = flaggedIds.has(q.id);
              const qAudioKey = `q_${q.id}`;
              const part3or4AudioInStimulus = Boolean(activeStimulus?.audioUrl);

              return (
                <div
                  key={q.id}
                  id={`qCard_${q.id}`}
                  onClick={() => setCurrentIndex(idx)}
                  className={`rounded-xl border bg-white p-5 transition ${
                    currentIndex === idx ? 'border-[#16204f] ring-1 ring-[#16204f]/10' : 'border-[#e3e6f0]'
                  }`}
                >
                  <div className="mb-3 flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <span className="rounded-lg bg-indigo-50 px-2.5 py-1 text-xs font-bold text-[#3e63dd]">
                        {q.part}
                      </span>
                      <span className="text-xs font-bold text-[#5c6580]">
                        Câu {idx + 1} / {questions.length}
                      </span>
                      {q.questionCode && (
                        <span className="hidden text-[11px] text-slate-400 sm:inline">{q.questionCode}</span>
                      )}
                    </div>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        handleToggleFlag(q.id);
                      }}
                      className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 text-xs font-semibold transition ${
                        isFlagged
                          ? 'border-amber-400 bg-amber-50 text-amber-800'
                          : 'border-slate-300 bg-white text-slate-600 hover:border-amber-400'
                      }`}
                    >
                      <Flag className="h-3.5 w-3.5" />
                      {isFlagged ? 'Đã đánh dấu' : 'Đánh dấu'}
                    </button>
                  </div>

                  {/* Individual Audio (Part 1, Part 2) — Speaking handles its own audio player */}
                  {q.audioUrl && !part3or4AudioInStimulus && q.type !== 'speaking' && (
                    <div className="mb-3">
                      <AudioExamPlayer
                        src={q.audioUrl}
                        title={`Audio câu ${idx + 1} (${q.part})`}
                        lockReplay={isListeningStrict}
                        allowFreeControls={!isListeningStrict}
                        playLimit={q.playLimit || 1}
                        playCount={audioPlayCounts[qAudioKey] || 0}
                        onPlayCompleted={() => incrementAudioPlay(qAudioKey)}
                      />
                    </div>
                  )}

                  {/* Image */}
                  {q.imageUrl && (
                    <div className="mb-3 overflow-hidden rounded-xl border border-slate-200 bg-slate-50 p-2 text-center">
                      <img
                        src={q.imageUrl}
                        alt={`Hình minh họa câu ${idx + 1}`}
                        className="mx-auto max-h-80 rounded-lg object-contain"
                      />
                    </div>
                  )}

                  {/* Standalone legacy passage if stimulus absent */}
                  {!activeStimulus && q.passageText && (
                    <div className="mb-3 rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-xs leading-relaxed text-slate-700 whitespace-pre-line sm:text-sm">
                      {q.passageText}
                    </div>
                  )}

                  {/* Question Stem */}
                  <p className="mb-4 whitespace-pre-line text-sm font-semibold leading-relaxed text-[#111936] sm:text-base">
                    {idx + 1}. {q.content}
                  </p>

                  {/* Body by Question Type */}
                  {q.type === 'speaking' ? (
                    <SpeakingTaskPanel
                      question={q}
                      examId={examId}
                      attemptKey={attemptKey}
                      savedRecording={speakingRecordings[q.id]}
                      isAuthenticated={Boolean(currentUser?.id)}
                      isTimedFullTest={isListeningStrict}
                      promptPlayCount={audioPlayCounts[qAudioKey] || 0}
                      onPromptPlayCompleted={() => incrementAudioPlay(qAudioKey)}
                      onRecordingSaved={(qid, recInfo) =>
                        setSpeakingRecordings((prev) => ({ ...prev, [qid]: recInfo }))
                      }
                    />
                  ) : q.type === 'writing' ? (
                    <WritingTaskPanel
                      question={q}
                      examId={examId}
                      attemptKey={attemptKey}
                      value={writingResponses[q.id] || ''}
                      isAuthenticated={Boolean(currentUser?.id)}
                      onChangeText={(qid, val) =>
                        setWritingResponses((prev) => ({ ...prev, [qid]: val }))
                      }
                    />
                  ) : (
                    <div className="space-y-2">
                      {q.opts.map((opt, optIdx) => {
                        const letter = ['A', 'B', 'C', 'D'][optIdx];
                        const selected = userAnswers[q.id] === letter;
                        const labelText = q.hideOptionsDuringTest
                          ? `Phương án ${letter} (nghe trong audio)`
                          : opt;

                        return (
                          <button
                            key={letter}
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              handleSelectOption(q.id, letter);
                            }}
                            className={`flex w-full items-center gap-3 rounded-lg border px-3.5 py-2.5 text-left text-sm transition ${
                              selected
                                ? 'border-[#16204f] bg-indigo-50/70 font-semibold text-[#111936]'
                                : 'border-[#e3e6f0] bg-white text-[#111936] hover:border-[#3e63dd]/50 hover:bg-slate-50'
                            }`}
                          >
                            <span
                              className={`grid h-6 w-6 shrink-0 place-items-center rounded-md text-xs font-bold ${
                                selected ? 'bg-[#16204f] text-white' : 'bg-[#f5f6fb] text-[#111936]'
                              }`}
                            >
                              {letter}
                            </span>
                            <span className="flex-1">{labelText}</span>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>
              );
            })}
          </div>

          {/* Prev / Next Group Navigation */}
          <div className="flex items-center justify-between pt-2">
            <button
              type="button"
              disabled={displayGroup.length === 0 || displayGroup[0].idx === 0}
              onClick={() => jumpGroup(-1)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-[#c5cbe0] bg-white px-4 py-2 text-xs font-bold text-[#16204f] hover:border-[#16204f] disabled:opacity-40"
            >
              <ChevronLeft className="h-4 w-4" /> Phần trước
            </button>
            <button
              type="button"
              disabled={displayGroup.length === 0 || displayGroup[displayGroup.length - 1].idx >= questions.length - 1}
              onClick={() => jumpGroup(1)}
              className="inline-flex items-center gap-1.5 rounded-lg bg-[#16204f] px-4 py-2 text-xs font-bold text-white hover:bg-[#0f1738] disabled:opacity-40"
            >
              Câu tiếp theo <ChevronRight className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Sticky Sidebar Navigator Palette */}
        <aside className="lg:col-span-4">
          <div className="sticky top-[130px] rounded-xl border border-[#e3e6f0] bg-white p-5">
            <div className="mb-3 flex items-center justify-between">
              <h2 className="text-sm font-bold text-[#111936]">Bảng câu hỏi</h2>
              <span className="text-xs font-semibold text-[#5c6580]">
                {answeredCount}/{questions.length} · Cờ: {flaggedIds.size}
              </span>
            </div>

            <div className="max-h-[360px] overflow-y-auto pr-1">
              <div className="grid grid-cols-5 gap-2">
                {questions.map((q, idx) => {
                  const isAns = isQuestionAnswered(q);
                  const isFlag = flaggedIds.has(q.id);
                  const isActive = idx === currentIndex;
                  return (
                    <button
                      key={q.id}
                      type="button"
                      onClick={() => {
                        setCurrentIndex(idx);
                        window.scrollTo({ top: 80, behavior: 'smooth' });
                      }}
                      className={`relative aspect-square rounded-lg border text-xs font-bold transition ${
                        isActive
                          ? 'ring-2 ring-[#ffc933] ring-offset-1'
                          : ''
                      } ${
                        isAns
                          ? 'border-[#16204f] bg-[#16204f] text-white'
                          : 'border-[#e3e6f0] bg-white text-[#5c6580] hover:border-[#16204f]'
                      } ${isFlag ? 'border-amber-400 bg-amber-50 text-amber-900' : ''}`}
                    >
                      {idx + 1}
                      {isFlag && (
                        <span className="absolute right-1 top-1 h-1.5 w-1.5 rounded-full bg-amber-500" />
                      )}
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="mt-4 flex flex-wrap gap-3 border-t border-[#e3e6f0] pt-3 text-xs text-[#5c6580]">
              <span className="inline-flex items-center gap-1.5">
                <span className="h-3 w-3 rounded border border-[#e3e6f0] bg-white" /> Chưa làm
              </span>
              <span className="inline-flex items-center gap-1.5">
                <span className="h-3 w-3 rounded bg-[#16204f]" /> Đã làm
              </span>
              <span className="inline-flex items-center gap-1.5">
                <span className="h-3 w-3 rounded border border-amber-400 bg-amber-100" /> Đánh dấu
              </span>
            </div>

            <button
              type="button"
              onClick={handlePromptSubmit}
              className="mt-5 flex w-full items-center justify-center gap-2 rounded-lg bg-[#16204f] py-2.5 text-sm font-semibold text-white hover:bg-[#0f1738]"
            >
              <Send className="h-4 w-4" /> Nộp bài thi ngay
            </button>
          </div>
        </aside>
      </div>

      <ConfirmModal
        open={submitModalOpen}
        title="Xác nhận nộp bài"
        message={`Bạn đã hoàn thành ${answeredCount}/${questions.length} câu (${flaggedIds.size} câu đánh dấu xem lại).`}
        detail={
          <div className="space-y-2 text-xs">
            <div className="font-bold text-[#111936]">Tổng hợp theo Part:</div>
            <div className="grid grid-cols-2 gap-1.5">
              {modalBreakdown.map((b) => (
                <div key={b.part} className="flex justify-between rounded-lg bg-white/80 px-2.5 py-1">
                  <span className="font-semibold">{b.part}</span>
                  <span>
                    {b.done}/{b.total}
                  </span>
                </div>
              ))}
            </div>
            {answeredCount === 0 && (
              <div className="pt-1 font-semibold text-rose-700">
                Bạn chưa trả lời câu nào. Vui lòng hoàn thành ít nhất 1 câu trước khi nộp.
              </div>
            )}
          </div>
        }
        confirmLabel="Nộp bài ngay"
        cancelLabel="Làm tiếp"
        loading={submitting}
        onConfirm={() => performSubmit({ autoSubmit: false })}
        onClose={() => setSubmitModalOpen(false)}
      />

      <ConfirmModal
        open={exitModalOpen}
        title="Thoát khỏi phiên làm bài?"
        message="Tiến độ đã làm được lưu tạm vào bản nháp, tuy nhiên kết quả chỉ được chấm khi bạn bấm Nộp bài."
        confirmLabel={sections.length > 0 ? 'Về màn hình chọn kỹ năng' : 'Về trang chủ'}
        cancelLabel="Tiếp tục làm bài"
        danger
        onConfirm={() => {
          setExitModalOpen(false);
          if (sections.length > 0) setViewMode('intro');
          else navigate('/');
        }}
        onClose={() => setExitModalOpen(false)}
      />
    </div>
  );
}

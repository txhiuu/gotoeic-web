import { useEffect, useMemo, useState } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import {
  Trophy,
  Eye,
  EyeOff,
  RotateCcw,
  Home,
  Check,
  X,
  Flag,
  BookOpen,
  Lightbulb,
  AlertTriangle,
  Volume2,
  Mic,
  PenTool,
  Award,
  Languages,
} from 'lucide-react';
import { historyApi } from '../api';
import { SKILL_SECTIONS_META } from '../utils/constants';
import { formatTimerClock, normalizeExamQuestion } from '../utils/format';
import { EmptyState, ErrorState, LoadingState } from '../components/common/StatusStates';
import StimulusCard from '../components/exam/StimulusCard';

function normalizeReviewStimulus(s) {
  return {
    id: Number(s.id),
    stimulusCode: s.stimulusCode || '',
    skill: s.skill || '',
    stimulusType: s.stimulusType || 'PASSAGE',
    title: s.title || '',
    contentText: s.contentText || '',
    documents: Array.isArray(s.documents) ? s.documents : [],
    translationVi: s.translationVi || '',
    audioUrl: s.audioUrl || '',
    imageUrl: s.imageUrl || '',
    transcriptEn: s.transcriptEn || '',
    transcriptVi: s.transcriptVi || '',
  };
}

export default function ExamResultPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const queryResultId = searchParams.get('resultId');

  const [fetchedPayload, setFetchedPayload] = useState(null);
  const [loadingDetails, setLoadingDetails] = useState(false);
  const [loadError, setLoadError] = useState('');

  const [showReview, setShowReview] = useState(true);
  const [statusFilter, setStatusFilter] = useState('ALL'); // 'ALL' | 'WRONG' | 'BLANK' | 'FLAGGED'
  const [partFilter, setPartFilter] = useState('ALL');

  useEffect(() => {
    // Nếu có ?resultId= và chưa có state truyền thẳng HOẶC id state khác queryResultId -> fetch từ server
    const stateResultId = location.state?.result?.resultId;
    if (queryResultId && String(stateResultId || '') !== String(queryResultId)) {
      let cancelled = false;
      setLoadingDetails(true);
      setLoadError('');
      historyApi
        .getDetails(queryResultId)
        .then((res) => {
          if (cancelled) return;
          setFetchedPayload({
            examId: res.examId || res.result?.examId,
            examTitle: res.examTitle || res.result?.examTitle || `Đề thi #${res.examId || ''}`,
            durationMinutes: res.result?.durationMinutes || 120,
            timeSpentSeconds: res.durationSeconds || res.result?.durationSeconds || 0,
            result: res,
          });
        })
        .catch((err) => {
          if (!cancelled) setLoadError(err?.message || 'Không tải được chi tiết bài làm.');
        })
        .finally(() => {
          if (!cancelled) setLoadingDetails(false);
        });
      return () => {
        cancelled = true;
      };
    }
    return undefined;
  }, [queryResultId, location.state]);

  const payload = useMemo(() => {
    if (fetchedPayload?.result) return fetchedPayload;
    if (location.state?.result) return location.state;
    try {
      const cached = sessionStorage.getItem('gotoeic_last_result');
      return cached ? JSON.parse(cached) : null;
    } catch {
      return null;
    }
  }, [fetchedPayload, location.state]);

  if (loadingDetails) {
    return (
      <div className="mx-auto max-w-5xl px-4 py-12">
        <LoadingState label="Đang tải chi tiết kết quả, đáp án & giải thích..." />
      </div>
    );
  }

  if (loadError) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-12">
        <ErrorState message={loadError} />
        <div className="mt-4 text-center">
          <Link
            to="/history"
            className="rounded-xl bg-[#16204f] px-4 py-2 text-sm font-semibold text-white"
          >
            Quay về Lịch sử làm bài
          </Link>
        </div>
      </div>
    );
  }

  if (!payload?.result) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-12">
        <EmptyState
          title="Không có dữ liệu kết quả bài thi"
          description="Bạn có thể mở lại kết quả chi tiết từ Lịch sử làm bài hoặc bắt đầu một đề thi mới."
        />
        <div className="mt-3 flex justify-center gap-3">
          <Link to="/history" className="rounded-xl bg-[#16204f] px-4 py-2 text-sm font-semibold text-white">
            Xem lịch sử làm bài
          </Link>
          <Link
            to="/"
            className="rounded-xl border border-[#c5cbe0] bg-white px-4 py-2 text-sm font-semibold text-[#16204f]"
          >
            Về trang chủ
          </Link>
        </div>
      </div>
    );
  }

  const { examId, examTitle, durationMinutes, timeSpentSeconds, result } = payload;
  const gradingSummary = result.gradingSummary || {};
  const isSelfEvalOnly = Boolean(gradingSummary.selfEvaluationOnly);
  const totalCorrect = Number(result.totalCorrect) || 0;
  const totalQuestions = Number(result.totalQuestions) || 0;
  const scoreDecimal = Number(result.score || 0).toFixed(1);
  const toeicScore = Number(result.scoreToeic) || 0;
  const skillMeta = SKILL_SECTIONS_META[String(result.skill || '').toUpperCase()];

  const reviewStimuliById = {};
  (Array.isArray(result.reviewStimuli) ? result.reviewStimuli : []).forEach((s) => {
    const norm = normalizeReviewStimulus(s);
    reviewStimuliById[norm.id] = norm;
  });

  const detailsByQid = {};
  (Array.isArray(result.details) ? result.details : []).forEach((d) => {
    detailsByQid[Number(d.questionId)] = d;
  });

  const reviewQuestions = (Array.isArray(result.reviewQuestions) ? result.reviewQuestions : [])
    .map(normalizeExamQuestion);

  const partList = Array.from(new Set(reviewQuestions.map((q) => q.part))).filter(Boolean);
  const partBreakdown = Array.isArray(result.partBreakdown) ? result.partBreakdown : [];

  const filteredQuestions = reviewQuestions.filter((q) => {
    if (partFilter !== 'ALL' && q.part !== partFilter) return false;
    const d = detailsByQid[q.id] || {};
    if (statusFilter === 'FLAGGED') return Boolean(d.isFlagged);
    if (statusFilter === 'WRONG') return !q.isSW && d.isCorrect === false && Boolean(d.selectedOption) && d.selectedOption !== '-';
    if (statusFilter === 'BLANK') return !q.isSW && (!d.selectedOption || d.selectedOption === '-');
    return true;
  });

  const seenStimuli = new Set();

  return (
    <div className="mx-auto max-w-5xl px-4 py-8 sm:px-6">
      {/* Header Summary Card */}
      <div className="rounded-xl border border-[#e3e6f0] bg-white p-6 text-center sm:p-8">
        <div className="flex flex-wrap items-center justify-center gap-2">
          <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-50 px-3 py-1 text-xs font-bold text-emerald-700">
            <Trophy className="h-4 w-4" /> Hoàn thành bài làm
          </span>
          {skillMeta && (
            <span className={`rounded-full border px-3 py-1 text-xs font-bold ${skillMeta.badgeClass}`}>
              {skillMeta.shortLabel}
            </span>
          )}
          {result.sectionMode === 'PRACTICE' && (
            <span className="rounded-full bg-indigo-50 px-3 py-1 text-xs font-bold text-[#3e63dd]">
              Chế độ Luyện tập
            </span>
          )}
        </div>

        <h1 className="mt-3 text-2xl font-extrabold text-[#111936] sm:text-3xl">{examTitle}</h1>

        {isSelfEvalOnly ? (
          <div className="mx-auto my-6 max-w-xl rounded-xl border border-amber-200 bg-amber-50/80 p-5 text-center">
            <div className="inline-flex items-center gap-1.5 text-sm font-extrabold text-amber-900">
              <Award className="h-5 w-5 text-[#d97706]" />
              Đã lưu bài làm Speaking / Writing để tự đánh giá
            </div>
            <p className="mt-1.5 text-xs leading-relaxed text-amber-800">
              Hoàn thành <strong>{gradingSummary.openEndedSubmitted || 0} / {gradingSummary.openEndedTotal || reviewQuestions.length}</strong> nhiệm vụ.
              Nghe lại bản ghi và đối chiếu bài mẫu, rubric bên dưới để tự đánh giá.
            </p>
          </div>
        ) : (
          <>
            <div className="mx-auto my-5 grid h-24 w-24 place-items-center rounded-full bg-[#16204f] text-2xl font-extrabold text-[#ffc933]">
              {scoreDecimal}
            </div>

            <div className="mx-auto grid max-w-3xl grid-cols-2 gap-3 sm:grid-cols-4">
              <div className="rounded-xl bg-[#f5f6fb] p-3.5">
                <div className="text-xs text-[#5c6580]">Thang 10</div>
                <div className="mt-1 text-lg font-extrabold text-[#16204f]">{scoreDecimal} / 10</div>
              </div>
              <div className="rounded-xl bg-[#f5f6fb] p-3.5">
                <div className="text-xs text-[#5c6580]">
                  {result.skill === 'LISTENING'
                    ? 'Listening TOEIC'
                    : result.skill === 'READING'
                      ? 'Reading TOEIC'
                      : 'Quy đổi TOEIC'}
                </div>
                <div className="mt-1 text-lg font-extrabold text-emerald-700">
                  {result.skill === 'LISTENING'
                    ? `${gradingSummary.listeningToeicScore ?? 0} / 495`
                    : result.skill === 'READING'
                      ? `${gradingSummary.readingToeicScore ?? 0} / 495`
                      : `${toeicScore} / 990`}
                </div>
              </div>
              <div className="rounded-xl bg-[#f5f6fb] p-3.5">
                <div className="text-xs text-[#5c6580]">Câu trắc nghiệm đúng</div>
                <div className="mt-1 text-lg font-extrabold text-[#111936]">
                  {totalCorrect} / {gradingSummary.mcqTotal ?? totalQuestions}
                </div>
              </div>
              <div className="rounded-xl bg-[#f5f6fb] p-3.5">
                <div className="text-xs text-[#5c6580]">Thời gian làm</div>
                <div className="mt-1 text-lg font-extrabold text-slate-600">
                  {formatTimerClock(timeSpentSeconds || 0)}
                </div>
              </div>
            </div>
          </>
        )}

        {/* Part Breakdown Summary */}
        {partBreakdown.length > 0 && (
          <div className="mx-auto mt-6 max-w-3xl overflow-hidden rounded-xl border border-slate-200 text-left">
            <div className="bg-slate-50 px-4 py-2.5 text-xs font-bold text-[#111936]">
              Thống kê chi tiết theo từng Part
            </div>
            <div className="divide-y divide-slate-100 bg-white">
              {partBreakdown.map((pb) => (
                <div key={pb.part} className="flex items-center justify-between px-4 py-2.5 text-xs sm:text-sm">
                  <span className="font-bold text-[#111936]">{pb.part}</span>
                  <div className="flex items-center gap-3">
                    {pb.openEndedCount > 0 && pb.openEndedCount === pb.total ? (
                      <span className="rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-bold text-amber-800">
                        {pb.total} nhiệm vụ tự đánh giá
                      </span>
                    ) : (
                      <>
                        <span className="font-semibold text-[#5c6580]">
                          {pb.correct} / {pb.total} câu đúng
                        </span>
                        <span
                          className={`rounded-full px-2.5 py-0.5 text-xs font-bold ${
                            (pb.accuracy || 0) >= 70
                              ? 'bg-emerald-50 text-emerald-700'
                              : (pb.accuracy || 0) >= 40
                                ? 'bg-amber-50 text-amber-700'
                                : 'bg-rose-50 text-rose-700'
                          }`}
                        >
                          {pb.accuracy ?? 0}%
                        </span>
                      </>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        <div className="mt-7 flex flex-wrap justify-center gap-3">
          <button
            type="button"
            onClick={() => setShowReview((v) => !v)}
            className="inline-flex items-center gap-2 rounded-lg bg-[#16204f] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#0f1738]"
          >
            {showReview ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
            {showReview ? 'Ẩn lời giải chi tiết' : 'Xem đáp án, transcript & lời giải'}
          </button>
          {examId && (
            <button
              type="button"
              onClick={() =>
                navigate(`/exams/${examId}`, {
                  state: { examTitle, durationMinutes },
                })
              }
              className="inline-flex items-center gap-1.5 rounded-lg border border-[#c5cbe0] bg-white px-4 py-2.5 text-sm font-semibold text-[#16204f] hover:border-[#16204f]"
            >
              <RotateCcw className="h-4 w-4" /> Làm lại / Chọn phần khác
            </button>
          )}
          <Link
            to="/history"
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#c5cbe0] bg-white px-4 py-2.5 text-sm font-semibold text-[#16204f] hover:border-[#16204f]"
          >
            Lịch sử làm bài
          </Link>
          <Link
            to="/"
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#c5cbe0] bg-white px-4 py-2.5 text-sm font-semibold text-[#16204f] hover:border-[#16204f]"
          >
            <Home className="h-4 w-4" /> Về trang chủ
          </Link>
        </div>
      </div>

      {/* Review List */}
      {showReview && (
        <div className="mt-8 space-y-5">
          {/* Filter Bar */}
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#e3e6f0] bg-white p-4">
            <div className="flex flex-wrap gap-1.5">
              {[
                { key: 'ALL', label: `Tất cả (${reviewQuestions.length})` },
                { key: 'WRONG', label: 'Câu sai' },
                { key: 'BLANK', label: 'Bỏ trống' },
                { key: 'FLAGGED', label: 'Đã đánh dấu' },
              ].map((tab) => (
                <button
                  key={tab.key}
                  type="button"
                  onClick={() => setStatusFilter(tab.key)}
                  className={`rounded-lg px-3 py-1.5 text-xs font-bold transition ${
                    statusFilter === tab.key
                      ? 'bg-[#16204f] text-white'
                      : 'bg-slate-100 text-[#5c6580] hover:bg-slate-200'
                  }`}
                >
                  {tab.label}
                </button>
              ))}
            </div>

            {partList.length > 1 && (
              <select
                value={partFilter}
                onChange={(e) => setPartFilter(e.target.value)}
                className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-[#111936]"
              >
                <option value="ALL">Tất cả Part</option>
                {partList.map((p) => (
                  <option key={p} value={p}>
                    {p}
                  </option>
                ))}
              </select>
            )}
          </div>

          {filteredQuestions.length === 0 ? (
            <EmptyState
              title="Không có câu hỏi nào trong bộ lọc này"
              description="Thử chuyển sang tab Tất cả để xem toàn bộ câu hỏi và lời giải."
            />
          ) : (
            filteredQuestions.map((q, idx) => {
              const d = detailsByQid[q.id] || {};
              const stim = q.stimulusId ? reviewStimuliById[q.stimulusId] : null;
              const showStimulusHeader = stim && !seenStimuli.has(stim.id);
              if (stim) seenStimuli.add(stim.id);

              const correctLetter = String(q.correctAnswer || d.correctAnswer || '').toUpperCase();
              const selectedLetter = String(d.selectedOption || '').toUpperCase();
              const isBlank = !selectedLetter || selectedLetter === '-';
              const isCorrect = !q.isSW && d.isCorrect === true;
              const expDetail = q.explanationDetail;

              return (
                <div key={q.id} className="space-y-3">
                  {showStimulusHeader && (
                    <StimulusCard
                      stimulus={stim}
                      showTranslation
                      showTranscript
                      lockAudioReplay={false}
                    />
                  )}

                  <div className="rounded-xl border border-[#e3e6f0] bg-white p-5">
                    <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-2">
                        {q.isSW ? (
                          <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-1 text-xs font-bold text-amber-800">
                            {q.type === 'speaking' ? <Mic className="h-3.5 w-3.5" /> : <PenTool className="h-3.5 w-3.5" />}
                            {d.gradingStatus === 'PENDING_REVIEW' ? 'Đã nộp · Tự đánh giá' : 'Chưa làm'}
                          </span>
                        ) : (
                          <span
                            className={`inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-xs font-bold ${
                              isCorrect
                                ? 'bg-emerald-50 text-emerald-700'
                                : isBlank
                                  ? 'bg-slate-100 text-slate-600'
                                  : 'bg-rose-50 text-rose-700'
                            }`}
                          >
                            {isCorrect ? <Check className="h-3.5 w-3.5" /> : <X className="h-3.5 w-3.5" />}
                            {isCorrect ? 'Đúng' : isBlank ? 'Bỏ trống' : `Sai (Chọn ${selectedLetter})`}
                          </span>
                        )}

                        {d.isFlagged && (
                          <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-2.5 py-0.5 text-[11px] font-bold text-amber-900">
                            <Flag className="h-3 w-3" /> Đánh dấu xem lại
                          </span>
                        )}
                      </div>

                      <div className="flex items-center gap-2 text-xs font-semibold text-[#5c6580]">
                        <span className="rounded-lg bg-indigo-50 px-2 py-0.5 font-bold text-[#3e63dd]">
                          {q.part}
                        </span>
                        {q.questionCode && <span className="text-[11px] text-slate-400">{q.questionCode}</span>}
                      </div>
                    </div>

                    {q.imageUrl && (
                      <div className="mb-3 overflow-hidden rounded-xl border border-slate-200 bg-slate-50 p-2 text-center">
                        <img
                          src={q.imageUrl}
                          alt={`Ảnh câu ${idx + 1}`}
                          className="mx-auto max-h-64 rounded-lg object-contain"
                        />
                      </div>
                    )}

                    {q.audioUrl && (
                      <div className="mb-3 rounded-xl border border-teal-200 bg-teal-50/70 p-3">
                        <div className="mb-1.5 flex items-center gap-1.5 text-xs font-bold text-[#0e9384]">
                          <Volume2 className="h-4 w-4" /> Nghe lại audio câu hỏi (Tua tự do)
                        </div>
                        <audio controls preload="metadata" src={q.audioUrl} className="w-full" />
                      </div>
                    )}

                    <p className="mb-3 whitespace-pre-line text-sm font-semibold text-[#111936] sm:text-base">
                      {idx + 1}. {q.content}
                    </p>

                    {/* MCQ Options Unmasked */}
                    {!q.isSW && q.opts && (
                      <div className="space-y-2">
                        {q.opts.map((opt, optIdx) => {
                          const letter = ['A', 'B', 'C', 'D'][optIdx];
                          const isRightOpt = letter === correctLetter;
                          const isWrongPick = letter === selectedLetter && !isRightOpt;
                          const wrongReason = expDetail?.wrongOptions?.[letter];

                          return (
                            <div
                              key={letter}
                              className={`rounded-xl border px-3.5 py-2.5 text-sm ${
                                isRightOpt
                                  ? 'border-emerald-500 bg-emerald-50 font-semibold'
                                  : isWrongPick
                                    ? 'border-rose-400 bg-rose-50'
                                    : 'border-[#e3e6f0] bg-white'
                              }`}
                            >
                              <div className="flex items-center gap-3">
                                <span
                                  className={`grid h-7 w-7 shrink-0 place-items-center rounded-full text-xs font-bold ${
                                    isRightOpt
                                      ? 'bg-emerald-600 text-white'
                                      : isWrongPick
                                        ? 'bg-rose-600 text-white'
                                        : 'bg-[#f5f6fb] text-[#111936]'
                                  }`}
                                >
                                  {letter}
                                </span>
                                <span className="flex-1">{opt}</span>
                                {isRightOpt && (
                                  <span className="rounded-lg bg-emerald-600 px-2 py-0.5 text-xs font-bold text-white">
                                    Đáp án đúng
                                  </span>
                                )}
                                {isWrongPick && (
                                  <span className="rounded-lg bg-rose-600 px-2 py-0.5 text-xs font-bold text-white">
                                    Bạn chọn
                                  </span>
                                )}
                              </div>
                              {wrongReason && (
                                <p className="mt-1.5 pl-10 text-xs text-slate-600">
                                  • Lý do loại {letter}: {wrongReason}
                                </p>
                              )}
                            </div>
                          );
                        })}
                      </div>
                    )}

                    {/* Speaking Submission Playback & Rubric */}
                    {q.type === 'speaking' && (
                      <div className="mt-3 space-y-3">
                        <div className="rounded-xl border border-slate-200 bg-slate-50 p-3.5">
                          <div className="mb-1.5 text-xs font-bold text-[#111936]">
                            Bản ghi âm của bạn {d.recordingDurationSeconds ? `(${d.recordingDurationSeconds}s)` : ''}
                          </div>
                          {d.audioResponseUrl ? (
                            <audio controls src={d.audioResponseUrl} className="w-full" />
                          ) : (
                            <p className="text-xs italic text-slate-500">Không có bản ghi âm được nộp.</p>
                          )}
                        </div>
                      </div>
                    )}

                    {/* Writing Submission Text */}
                    {q.type === 'writing' && (
                      <div className="mt-3 rounded-xl border border-slate-200 bg-slate-50 p-3.5">
                        <div className="mb-1 flex items-center justify-between text-xs font-bold text-[#111936]">
                          <span>Bài viết của bạn</span>
                          <span>{d.wordCount ?? 0} từ</span>
                        </div>
                        <p className="whitespace-pre-line text-sm text-slate-800">
                          {d.responseText || <span className="italic text-slate-400">Chưa nhập nội dung bài viết.</span>}
                        </p>
                      </div>
                    )}

                    {/* Transcript / Translation for standalone Listening/Reading Qs */}
                    {(q.transcriptEn || q.transcriptVi || q.translationVi) && (
                      <div className="mt-4 grid gap-3 sm:grid-cols-2">
                        {q.transcriptEn && (
                          <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs leading-relaxed text-slate-700">
                            <div className="mb-1 font-bold text-[#0e9384]">Transcript câu hỏi (EN)</div>
                            <div className="whitespace-pre-line">{q.transcriptEn}</div>
                          </div>
                        )}
                        {(q.transcriptVi || q.translationVi) && (
                          <div className="rounded-xl border border-blue-100 bg-blue-50/70 p-3 text-xs leading-relaxed text-slate-700">
                            <div className="mb-1 flex items-center gap-1 font-bold text-[#1d4ed8]">
                              <Languages className="h-3.5 w-3.5" /> Dịch tiếng Việt
                            </div>
                            <div className="whitespace-pre-line">{q.transcriptVi || q.translationVi}</div>
                          </div>
                        )}
                      </div>
                    )}

                    {/* Rich Vietnamese Explanation / Sample & Rubric */}
                    <div className="mt-4 space-y-2.5 rounded-xl border-l-4 border-[#3e63dd] bg-slate-50 p-4 text-xs text-slate-700 sm:text-sm">
                      <div className="flex items-center gap-1.5 font-bold text-[#3e63dd]">
                        <Lightbulb className="h-4 w-4" /> Giải thích chi tiết
                      </div>
                      <p className="leading-relaxed">
                        {expDetail?.whyCorrect || q.explanation || 'Chưa có lời giải cho câu hỏi này.'}
                      </p>

                      {expDetail?.translationVi && !q.translationVi && (
                        <div className="rounded-lg bg-blue-50/70 p-2.5 text-xs text-slate-700">
                          <strong>Dịch nghĩa:</strong> {expDetail.translationVi}
                        </div>
                      )}

                      {expDetail?.transcriptEvidence && (
                        <div className="rounded-lg bg-teal-50/80 p-2.5 text-xs text-teal-900">
                          <strong>Dẫn chứng từ bài nghe / đoạn văn:</strong> {expDetail.transcriptEvidence}
                        </div>
                      )}

                      <div className="grid gap-2 pt-1 sm:grid-cols-2">
                        {expDetail?.grammar && (
                          <div className="rounded-lg border border-slate-200 bg-white p-2.5 text-xs">
                            <div className="mb-1 flex items-center gap-1 font-bold text-[#111936]">
                              <BookOpen className="h-3.5 w-3.5 text-[#3e63dd]" /> Điểm ngữ pháp
                            </div>
                            <p>{expDetail.grammar}</p>
                          </div>
                        )}
                        {expDetail?.trapTip && (
                          <div className="rounded-lg border border-amber-200 bg-amber-50/70 p-2.5 text-xs">
                            <div className="mb-1 flex items-center gap-1 font-bold text-amber-900">
                              <AlertTriangle className="h-3.5 w-3.5 text-[#d97706]" /> Bẫy thường gặp
                            </div>
                            <p>{expDetail.trapTip}</p>
                          </div>
                        )}
                      </div>

                      {Array.isArray(expDetail?.vocabulary) && expDetail.vocabulary.length > 0 && (
                        <div className="rounded-lg border border-slate-200 bg-white p-2.5 text-xs">
                          <div className="mb-1 font-bold text-[#111936]">Từ vựng cần nhớ:</div>
                          <ul className="list-disc space-y-0.5 pl-4">
                            {expDetail.vocabulary.map((v, vi) => (
                              <li key={vi}>
                                {typeof v === 'string' ? v : `${v.word || ''}: ${v.meaning || v.note || ''}`}
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}

                      {q.swSample && (
                        <div className="rounded-xl border border-emerald-200 bg-emerald-50/70 p-3 text-xs text-emerald-950">
                          <div className="mb-1 font-bold">Bài mẫu tham khảo (Sample Response):</div>
                          <p className="whitespace-pre-line leading-relaxed">{q.swSample}</p>
                        </div>
                      )}

                      {q.rubric && (
                        <div className="rounded-xl border border-amber-200 bg-white p-3 text-xs text-slate-700">
                          <div className="mb-1 font-bold text-[#d97706]">Rubric tự đánh giá chuẩn TOEIC:</div>
                          {typeof q.rubric === 'string' ? (
                            <p className="whitespace-pre-line">{q.rubric}</p>
                          ) : (
                            <div className="space-y-1">
                              {q.rubric.scale && <div><strong>Thang điểm:</strong> {q.rubric.scale}</div>}
                              {Array.isArray(q.rubric.criteria) && (
                                <ul className="list-disc pl-4">
                                  {q.rubric.criteria.map((c, ci) => (
                                    <li key={ci}>{typeof c === 'string' ? c : `${c.name}: ${c.description}`}</li>
                                  ))}
                                </ul>
                              )}
                            </div>
                          )}
                        </div>
                      )}
                    </div>
                  </div>
                </div>
              );
            })
          )}
        </div>
      )}
    </div>
  );
}

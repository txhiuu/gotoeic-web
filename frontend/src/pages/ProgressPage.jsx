import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  TrendingUp,
  Headphones,
  BookOpen,
  Mic,
  PenTool,
  AlertTriangle,
  Award,
  ArrowRight,
  Clock,
  CheckCircle2,
} from 'lucide-react';
import { statsApi } from '../api';
import { useAuth } from '../contexts/AuthContext';
import { formatDateTime } from '../utils/format';
import { EmptyState, ErrorState, LoadingState } from '../components/common/StatusStates';
import { StudentPartAccuracyChart, StudentTrendChart } from '../components/stats/StudentCharts';
import LeaderboardPanel from '../components/stats/LeaderboardPanel';

const PERIOD_OPTIONS = [
  { key: '7d', label: '7 ngày qua' },
  { key: '30d', label: '30 ngày qua' },
  { key: 'all', label: 'Toàn bộ' },
];

export default function ProgressPage() {
  const { currentUser } = useAuth();
  const [period, setPeriod] = useState('all');
  const [trendMetric, setTrendMetric] = useState('accuracy');
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  const loadStats = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const res = await statsApi.getMe({ period });
      setStats(res);
    } catch (err) {
      setErrorMsg(err?.message || 'Không tải được thống kê tiến độ học tập.');
    } finally {
      setLoading(false);
    }
  }, [period]);

  useEffect(() => {
    loadStats();
  }, [loadStats]);

  const overview = stats?.overview;
  const listening = stats?.listening;
  const reading = stats?.reading;
  const sw = stats?.speakingWriting;
  const parts = Array.isArray(stats?.parts) ? stats.parts : [];
  const weakestPart = stats?.weakestPart || null;
  const trends = Array.isArray(stats?.trends) ? stats.trends : [];
  const recentAttempts = Array.isArray(stats?.recentAttempts) ? stats.recentAttempts : [];
  const hasAnyAttempt = Boolean(overview && overview.totalSubmittedAttempts > 0);

  return (
    <div className="mx-auto max-w-6xl space-y-6 px-4 py-8 sm:px-6">
      {/* Header & Period Switcher */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-extrabold text-[#111936]">
            <TrendingUp className="h-6 w-6 text-[#16204f]" /> Tiến độ học tập
          </h1>
          <p className="mt-1 text-sm text-[#5c6580]">
            Tổng hợp dữ liệu đã nộp của{' '}
            <strong className="text-[#111936]">{currentUser?.fullName || 'bạn'}</strong> từ hệ thống.
          </p>
        </div>

        <div className="inline-flex rounded-lg border border-[#e3e6f0] bg-white p-1">
          {PERIOD_OPTIONS.map((opt) => (
            <button
              key={opt.key}
              type="button"
              onClick={() => setPeriod(opt.key)}
              className={`rounded-md px-3 py-1.5 text-xs font-semibold transition-colors ${
                period === opt.key
                  ? 'bg-[#16204f] text-white'
                  : 'text-[#5c6580] hover:bg-slate-50 hover:text-[#111936]'
              }`}
            >
              {opt.label}
            </button>
          ))}
        </div>
      </div>

      {/* Personal Stats Section */}
      {loading && (
        <div className="rounded-xl border border-[#e3e6f0] bg-white p-6">
          <LoadingState label="Đang tải thống kê tiến độ từ máy chủ..." />
        </div>
      )}

      {!loading && errorMsg && (
        <ErrorState message={errorMsg} onRetry={loadStats} />
      )}

      {!loading && !errorMsg && !hasAnyAttempt && (
        <div className="rounded-xl border border-[#e3e6f0] bg-white p-6">
          <EmptyState
            title="Chưa có dữ liệu bài thi đã nộp trong giai đoạn này"
            description={
              period === 'all'
                ? 'Hãy hoàn thành một đề thi thử hoặc bài luyện tập để theo dõi tỷ lệ chính xác và xu hướng điểm của bạn.'
                : 'Không có bài nộp nào trong khoảng thời gian đã chọn. Bạn có thể chuyển sang "Toàn bộ" hoặc làm bài mới.'
            }
          />
          <div className="mt-2 flex flex-wrap justify-center gap-3 pb-4">
            {period !== 'all' && (
              <button
                type="button"
                onClick={() => setPeriod('all')}
                className="rounded-lg border border-[#c5cbe0] px-4 py-2 text-xs font-semibold text-[#16204f] hover:border-[#16204f]"
              >
                Xem toàn bộ lịch sử
              </button>
            )}
            <Link
              to="/"
              className="rounded-lg bg-[#16204f] px-4 py-2 text-xs font-semibold text-white hover:bg-[#0f1738]"
            >
              Làm bài thi ngay
            </Link>
          </div>
        </div>
      )}

      {!loading && !errorMsg && hasAnyAttempt && (
        <>
          {/* KPI Summary Row */}
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5">
              <div className="text-xs font-semibold uppercase tracking-wide text-[#5c6580]">
                Bài đã nộp
              </div>
              <div className="mt-2 text-3xl font-extrabold text-[#16204f] tabular-nums">
                {overview.totalSubmittedAttempts}
              </div>
              <div className="mt-1 text-xs text-[#5c6580] tabular-nums">
                {overview.fullTestAttemptsCount} Mock · {overview.practiceAttemptsCount} Luyện tập
              </div>
            </div>

            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5">
              <div className="text-xs font-semibold uppercase tracking-wide text-[#5c6580]">
                Độ chính xác MCQ
              </div>
              <div className="mt-2 text-3xl font-extrabold text-[#0e9384] tabular-nums">
                {overview.mcqAccuracyPercent != null ? `${overview.mcqAccuracyPercent}%` : '—'}
              </div>
              <div className="mt-1 text-xs text-[#5c6580] tabular-nums">
                {overview.totalMcqQuestions > 0
                  ? `${overview.totalMcqCorrect}/${overview.totalMcqQuestions} câu đúng`
                  : 'Chưa có câu MCQ được chấm'}
              </div>
            </div>

            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5">
              <div className="text-xs font-semibold uppercase tracking-wide text-[#5c6580]">
                TOEIC L&amp;R cao nhất
              </div>
              <div className="mt-2 text-3xl font-extrabold text-[#3e63dd] tabular-nums">
                {overview.bestToeicLrScore != null ? `${overview.bestToeicLrScore}` : '—'}
                {overview.bestToeicLrScore != null && (
                  <span className="ml-1 text-sm font-semibold text-[#5c6580]">/990</span>
                )}
              </div>
              <div className="mt-1 text-xs text-[#5c6580] tabular-nums">
                {overview.latestToeicLrScore != null
                  ? `Gần nhất: ${overview.latestToeicLrScore}/990`
                  : 'Chỉ tính bài MOCK đủ 2 kỹ năng L&R'}
              </div>
            </div>

            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5">
              <div className="text-xs font-semibold uppercase tracking-wide text-[#5c6580]">
                Điểm TB trắc nghiệm
              </div>
              <div className="mt-2 text-3xl font-extrabold text-[#111936] tabular-nums">
                {overview.averageMcqScore10 != null ? `${overview.averageMcqScore10}/10` : '—'}
              </div>
              <div className="mt-1 truncate text-xs text-[#5c6580]">
                Nộp gần nhất: {formatDateTime(overview.lastAttemptAt)}
              </div>
            </div>
          </div>

          {/* Skills Breakdown: Listening & Reading + Speaking/Writing Activity */}
          <div className="grid gap-4 lg:grid-cols-3">
            {[
              {
                title: 'Listening (Nghe)',
                icon: Headphones,
                accent: 'text-[#0e9384]',
                barColor: 'bg-[#0e9384]',
                data: listening,
              },
              {
                title: 'Reading (Đọc)',
                icon: BookOpen,
                accent: 'text-[#3e63dd]',
                barColor: 'bg-[#3e63dd]',
                data: reading,
              },
            ].map((item) => {
              const Icon = item.icon;
              const sk = item.data;
              const pct = sk?.accuracyPercent ?? 0;
              return (
                <div
                  key={item.title}
                  className="rounded-xl border border-[#e3e6f0] bg-white p-5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <Icon className={`h-4 w-4 ${item.accent}`} />
                      <h2 className="text-sm font-bold text-[#111936]">{item.title}</h2>
                    </div>
                    <span className="text-xs font-medium text-[#5c6580] tabular-nums">
                      {sk?.attemptsCount || 0} lượt
                    </span>
                  </div>

                  <div className="mt-4 flex items-baseline justify-between">
                    <div>
                      <div className="text-2xl font-extrabold text-[#111936] tabular-nums">
                        {sk?.accuracyPercent != null ? `${sk.accuracyPercent}%` : '—'}
                      </div>
                      <div className="text-xs text-[#5c6580] tabular-nums">
                        {sk?.answeredQuestions > 0
                          ? `${sk.correctQuestions}/${sk.answeredQuestions} câu MCQ đúng`
                          : 'Chưa có câu MCQ'}
                      </div>
                    </div>
                    <div className="text-right tabular-nums">
                      <div className="text-sm font-bold text-[#16204f]">
                        {sk?.bestToeicScore != null ? `${sk.bestToeicScore}/495` : '—'}
                      </div>
                      <div className="text-[11px] text-[#5c6580]">
                        {sk?.averageToeicScore != null
                          ? `TB: ${sk.averageToeicScore}/495`
                          : 'Điểm TOEIC kỹ năng'}
                      </div>
                    </div>
                  </div>

                  <div className="mt-3 h-2 w-full overflow-hidden rounded-full bg-slate-100">
                    <div
                      className={`h-full rounded-full ${item.barColor}`}
                      style={{ width: `${Math.min(100, Math.max(0, pct))}%` }}
                    />
                  </div>
                </div>
              );
            })}

            {/* Speaking & Writing Separate Activity Panel */}
            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5">
              <div className="flex items-center justify-between gap-2">
                <h2 className="text-sm font-bold text-[#111936]">Speaking &amp; Writing</h2>
                <span className="rounded bg-slate-100 px-2 py-0.5 text-[11px] font-semibold text-[#5c6580]">
                  Tự đánh giá
                </span>
              </div>

              <div className="mt-4 grid grid-cols-2 gap-3">
                <div className="rounded-lg border border-slate-100 bg-slate-50/70 p-3">
                  <div className="flex items-center gap-1.5 text-xs font-semibold text-[#e5484d]">
                    <Mic className="h-3.5 w-3.5" /> Speaking
                  </div>
                  <div className="mt-1.5 text-lg font-extrabold text-[#111936] tabular-nums">
                    {sw?.speakingAttemptsCount || 0} <span className="text-xs font-normal">lượt</span>
                  </div>
                  <div className="text-[11px] text-[#5c6580] tabular-nums">
                    {sw?.speakingTasksCompleted || 0}/{sw?.speakingTasksTotal || 0} bài nói đã ghi âm
                  </div>
                </div>

                <div className="rounded-lg border border-slate-100 bg-slate-50/70 p-3">
                  <div className="flex items-center gap-1.5 text-xs font-semibold text-[#d97706]">
                    <PenTool className="h-3.5 w-3.5" /> Writing
                  </div>
                  <div className="mt-1.5 text-lg font-extrabold text-[#111936] tabular-nums">
                    {sw?.writingAttemptsCount || 0} <span className="text-xs font-normal">lượt</span>
                  </div>
                  <div className="text-[11px] text-[#5c6580] tabular-nums">
                    {sw?.writingTasksCompleted || 0}/{sw?.writingTasksTotal || 0} bài viết đã nộp
                  </div>
                </div>
              </div>

              <p className="mt-3 text-[11px] leading-relaxed text-[#5c6580]">
                {sw?.note ||
                  'Speaking và Writing được lưu để tự đánh giá theo bài mẫu & rubric, không tính vào điểm MCQ.'}
              </p>
            </div>
          </div>

          {/* Charts: Trend & Part Accuracy */}
          <div className="grid gap-4 lg:grid-cols-2">
            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5">
              <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="text-sm font-bold text-[#111936]">Xu hướng theo thời gian</h2>
                  <p className="text-xs text-[#5c6580]">Chỉ hiển thị những ngày có bài thi đã nộp</p>
                </div>
                <div className="inline-flex rounded-md border border-slate-200 p-0.5 text-xs">
                  <button
                    type="button"
                    onClick={() => setTrendMetric('accuracy')}
                    className={`rounded px-2.5 py-1 font-semibold ${
                      trendMetric === 'accuracy'
                        ? 'bg-[#16204f] text-white'
                        : 'text-[#5c6580] hover:text-[#111936]'
                    }`}
                  >
                    Tỷ lệ (%)
                  </button>
                  <button
                    type="button"
                    onClick={() => setTrendMetric('toeic')}
                    className={`rounded px-2.5 py-1 font-semibold ${
                      trendMetric === 'toeic'
                        ? 'bg-[#16204f] text-white'
                        : 'text-[#5c6580] hover:text-[#111936]'
                    }`}
                  >
                    TOEIC L&amp;R
                  </button>
                </div>
              </div>
              <StudentTrendChart trends={trends} metric={trendMetric} />
            </div>

            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5">
              <div className="mb-4 flex flex-wrap items-start justify-between gap-2">
                <div>
                  <h2 className="text-sm font-bold text-[#111936]">Phân tích theo Part TOEIC</h2>
                  <p className="text-xs text-[#5c6580]">
                    Tỷ lệ đúng trắc nghiệm từ Part 1 đến Part 7
                  </p>
                </div>
                {weakestPart ? (
                  <span className="inline-flex items-center gap-1 rounded-md border border-amber-200 bg-amber-50 px-2.5 py-1 text-xs font-semibold text-amber-800">
                    <AlertTriangle className="h-3.5 w-3.5" />
                    Cần cải thiện: {weakestPart.partCode} ({weakestPart.accuracyPercent}%)
                  </span>
                ) : (
                  <span className="inline-flex items-center gap-1 rounded-md bg-slate-100 px-2.5 py-1 text-[11px] font-medium text-[#5c6580]">
                    <CheckCircle2 className="h-3.5 w-3.5 text-[#0e9384]" />
                    Chưa ghi nhận Part yếu
                  </span>
                )}
              </div>
              <StudentPartAccuracyChart
                parts={parts}
                weakestPartCode={weakestPart?.partCode || null}
              />
              {stats?.weakestPartNote && (
                <p className="mt-3 text-xs text-[#5c6580]">{stats.weakestPartNote}</p>
              )}
            </div>
          </div>

          {/* Part Table + Recent Attempts */}
          <div className="grid gap-4 lg:grid-cols-5">
            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5 lg:col-span-3">
              <h2 className="text-sm font-bold text-[#111936]">Chi tiết từng Part</h2>
              {parts.length === 0 ? (
                <p className="mt-3 text-xs text-[#5c6580]">
                  Chưa có câu hỏi trắc nghiệm nào được phân loại theo Part trong giai đoạn này.
                </p>
              ) : (
                <div className="mt-3 overflow-x-auto">
                  <table className="w-full border-collapse text-left text-xs">
                    <thead>
                      <tr className="border-b border-slate-100 text-[#5c6580]">
                        <th className="py-2 pr-3 font-semibold">Part</th>
                        <th className="py-2 pr-3 font-semibold">Kỹ năng</th>
                        <th className="py-2 pr-3 font-semibold">Đúng / Tổng</th>
                        <th className="py-2 font-semibold text-right">Chính xác</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {parts.map((p) => (
                        <tr key={p.partCode}>
                          <td className="py-2.5 pr-3">
                            <span className="font-bold text-[#111936]">{p.partCode}</span>
                            {p.partName && (
                              <span className="ml-1.5 text-[#5c6580]">· {p.partName}</span>
                            )}
                          </td>
                          <td className="py-2.5 pr-3 text-[#5c6580]">{p.skill}</td>
                          <td className="py-2.5 pr-3 tabular-nums text-[#111936]">
                            {p.correctQuestions}/{p.answeredQuestions}
                          </td>
                          <td className="py-2.5 text-right font-bold tabular-nums">
                            <span
                              className={
                                weakestPart && weakestPart.partCode === p.partCode
                                  ? 'text-amber-700'
                                  : 'text-[#16204f]'
                              }
                            >
                              {p.accuracyPercent != null ? `${p.accuracyPercent}%` : '—'}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="rounded-xl border border-[#e3e6f0] bg-white p-5 lg:col-span-2">
              <div className="flex items-center justify-between gap-2">
                <h2 className="flex items-center gap-1.5 text-sm font-bold text-[#111936]">
                  <Clock className="h-4 w-4 text-[#5c6580]" /> Bài nộp gần đây
                </h2>
                <Link
                  to="/history"
                  className="inline-flex items-center gap-1 text-xs font-semibold text-[#16204f] hover:underline"
                >
                  Tất cả <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>
              <div className="mt-3 space-y-2.5">
                {recentAttempts.map((item) => {
                  const hasToeicLr =
                    item.listeningToeicScore != null && item.readingToeicScore != null;
                  return (
                    <Link
                      key={item.id}
                      to={`/result?resultId=${item.id}`}
                      className="flex items-center justify-between gap-3 rounded-lg border border-slate-100 px-3 py-2.5 transition-colors hover:border-[#c5cbe0] hover:bg-slate-50/70"
                    >
                      <div className="min-w-0">
                        <div className="truncate text-xs font-bold text-[#111936]">
                          {item.examTitle}
                        </div>
                        <div className="mt-0.5 text-[11px] text-[#5c6580]">
                          {item.examType === 'PRACTICE' ? 'Luyện tập' : 'Thi thử'} ·{' '}
                          {formatDateTime(item.submittedAt)}
                        </div>
                      </div>
                      <div className="shrink-0 text-right tabular-nums">
                        {item.skill === 'SPEAKING' || item.skill === 'WRITING' ? (
                          <span className="inline-flex items-center gap-1 rounded bg-slate-100 px-2 py-0.5 text-[11px] font-semibold text-[#16204f]">
                            <Award className="h-3 w-3" /> Tự đánh giá
                          </span>
                        ) : hasToeicLr ? (
                          <>
                            <div className="text-sm font-extrabold text-[#16204f]">
                              {item.listeningToeicScore + item.readingToeicScore}/990
                            </div>
                            <div className="text-[11px] text-[#5c6580]">
                              {item.totalCorrect}/{item.totalQuestions} câu
                            </div>
                          </>
                        ) : (
                          <>
                            <div className="text-sm font-extrabold text-[#16204f]">
                              {item.score}/10
                            </div>
                            <div className="text-[11px] text-[#5c6580]">
                              {item.totalCorrect}/{item.totalQuestions} câu
                            </div>
                          </>
                        )}
                      </div>
                    </Link>
                  );
                })}
              </div>
            </div>
          </div>
        </>
      )}

      {/* Leaderboard Section */}
      <LeaderboardPanel limit={10} embedded />
    </div>
  );
}

import { useCallback, useEffect, useState } from 'react';
import { Trophy, Medal, RefreshCw, Info, CheckCircle2 } from 'lucide-react';
import { statsApi } from '../../api';
import { formatDate } from '../../utils/format';
import { EmptyState, ErrorState, LoadingState } from '../common/StatusStates';

const TOP_THREE_ACCENTS = {
  1: {
    card: 'border-amber-300 bg-amber-50/70',
    badge: 'bg-amber-500 text-white',
    label: 'Hạng 1',
  },
  2: {
    card: 'border-slate-300 bg-slate-50/90',
    badge: 'bg-slate-600 text-white',
    label: 'Hạng 2',
  },
  3: {
    card: 'border-orange-300 bg-orange-50/60',
    badge: 'bg-orange-600 text-white',
    label: 'Hạng 3',
  },
};

export default function LeaderboardPanel({ limit = 10, embedded = false }) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  const loadLeaderboard = useCallback(async () => {
    setLoading(true);
    setErrorMsg('');
    try {
      const res = await statsApi.getLeaderboard({ limit });
      setData(res);
    } catch (err) {
      setErrorMsg(err?.message || 'Không tải được bảng xếp hạng học viên.');
    } finally {
      setLoading(false);
    }
  }, [limit]);

  useEffect(() => {
    loadLeaderboard();
  }, [loadLeaderboard]);

  const entries = Array.isArray(data?.entries) ? data.entries : [];
  const topThree = entries.slice(0, 3);

  return (
    <section
      aria-label="Bảng xếp hạng học viên"
      className={embedded ? 'rounded-xl border border-[#e3e6f0] bg-white p-5 sm:p-6' : 'rounded-xl border border-[#e3e6f0] bg-white p-5 sm:p-7'}
    >
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-100 pb-4">
        <div>
          <div className="flex items-center gap-2">
            <Trophy className="h-5 w-5 text-amber-600" />
            <h2 className="text-lg font-extrabold text-[#111936]">
              Bảng xếp hạng TOEIC L&amp;R
            </h2>
          </div>
          <p className="mt-1 text-xs text-[#5c6580]">
            {data?.rankingDescription ||
              'Xếp hạng theo điểm TOEIC Listening & Reading (thang 990) từ các bài thi thử MOCK FULL_TEST đã nộp.'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          {data && (
            <span className="rounded-md bg-slate-100 px-2.5 py-1 text-xs font-semibold text-[#16204f] tabular-nums">
              Top {Math.min(limit, entries.length)} / {data.totalRankedStudents || 0} học viên
            </span>
          )}
          <button
            type="button"
            onClick={loadLeaderboard}
            disabled={loading}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#c5cbe0] bg-white px-2.5 py-1.5 text-xs font-semibold text-[#16204f] hover:border-[#16204f] disabled:opacity-50"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Làm mới
          </button>
        </div>
      </div>

      {loading && <LoadingState label="Đang tải bảng xếp hạng..." />}

      {!loading && errorMsg && (
        <div className="pt-4">
          <ErrorState message={errorMsg} onRetry={loadLeaderboard} />
        </div>
      )}

      {!loading && !errorMsg && entries.length === 0 && (
        <EmptyState
          title="Chưa có dữ liệu xếp hạng"
          description="Chưa có học viên nào hoàn thành bài thi thử TOEIC Listening & Reading (MOCK - FULL_TEST) đủ cả hai kỹ năng để lập bảng xếp hạng."
        />
      )}

      {!loading && !errorMsg && entries.length > 0 && (
        <div className="mt-5 space-y-5">
          {/* Top 3 Podium Summary */}
          <div className="grid gap-3 md:grid-cols-3">
            {topThree.map((entry) => {
              const style = TOP_THREE_ACCENTS[entry.rank] || TOP_THREE_ACCENTS[3];
              return (
                <div
                  key={`${entry.rank}-${entry.displayName}`}
                  className={`rounded-xl border p-4 ${style.card} ${
                    entry.currentUser ? 'ring-2 ring-[#16204f]/30' : ''
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span
                      className={`inline-flex items-center gap-1 rounded-md px-2 py-0.5 text-xs font-bold ${style.badge}`}
                    >
                      <Medal className="h-3.5 w-3.5" /> #{entry.rank}
                    </span>
                    {entry.currentUser && (
                      <span className="inline-flex items-center gap-1 rounded bg-[#16204f] px-2 py-0.5 text-[11px] font-semibold text-white">
                        <CheckCircle2 className="h-3 w-3" /> Bạn
                      </span>
                    )}
                  </div>
                  <div className="mt-3 truncate text-sm font-bold text-[#111936]">
                    {entry.displayName}
                  </div>
                  <div className="mt-1 flex items-baseline gap-1.5">
                    <span className="text-2xl font-extrabold text-[#16204f] tabular-nums">
                      {entry.toeicScore}
                    </span>
                    <span className="text-xs font-semibold text-[#5c6580]">/ 990 TOEIC</span>
                  </div>
                  <div className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-[#5c6580] tabular-nums">
                    <span>L: <strong className="text-[#111936]">{entry.listeningToeicScore}</strong></span>
                    <span>R: <strong className="text-[#111936]">{entry.readingToeicScore}</strong></span>
                    <span>Đúng: <strong className="text-[#111936]">{entry.accuracyPercent}%</strong></span>
                  </div>
                  <div className="mt-1.5 truncate text-[11px] text-[#5c6580]">
                    {entry.examTitle}
                  </div>
                </div>
              );
            })}
          </div>

          {/* Full Ranking List (Desktop Table + Mobile Cards) */}
          <div className="hidden overflow-x-auto rounded-lg border border-slate-200 md:block">
            <table className="w-full border-collapse text-left text-sm">
              <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-[#5c6580]">
                <tr>
                  <th className="px-4 py-2.5">Hạng</th>
                  <th className="px-4 py-2.5">Học viên</th>
                  <th className="px-4 py-2.5">Điểm L&amp;R</th>
                  <th className="px-4 py-2.5">Listening / Reading</th>
                  <th className="px-4 py-2.5">Độ chính xác</th>
                  <th className="px-4 py-2.5">Bài thi &amp; Ngày đạt</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {entries.map((entry) => (
                  <tr
                    key={`row-${entry.rank}-${entry.displayName}`}
                    className={
                      entry.currentUser
                        ? 'bg-[#16204f]/[0.04] font-medium'
                        : 'hover:bg-slate-50/70'
                    }
                  >
                    <td className="px-4 py-3 font-bold text-[#16204f] tabular-nums">
                      <span
                        className={`inline-flex h-6 min-w-[26px] items-center justify-center rounded px-1.5 text-xs ${
                          entry.rank === 1
                            ? 'bg-amber-100 text-amber-800'
                            : entry.rank === 2
                              ? 'bg-slate-200 text-slate-800'
                              : entry.rank === 3
                                ? 'bg-orange-100 text-orange-800'
                                : 'bg-slate-100 text-slate-600'
                        }`}
                      >
                        #{entry.rank}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-[#111936]">
                      <div className="flex items-center gap-2 font-semibold">
                        <span>{entry.displayName}</span>
                        {entry.currentUser && (
                          <span className="rounded bg-[#16204f] px-1.5 py-0.5 text-[10px] font-bold text-white">
                            Bạn
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="px-4 py-3 font-extrabold text-[#16204f] tabular-nums">
                      {entry.toeicScore} <span className="text-xs font-normal text-[#5c6580]">/990</span>
                    </td>
                    <td className="px-4 py-3 text-xs text-[#5c6580] tabular-nums">
                      L {entry.listeningToeicScore} · R {entry.readingToeicScore}
                    </td>
                    <td className="px-4 py-3 text-xs text-[#111936] tabular-nums">
                      <span className="font-semibold">{entry.accuracyPercent}%</span>
                      <span className="ml-1 text-[#5c6580]">
                        ({entry.totalCorrect}/{entry.totalQuestions})
                      </span>
                    </td>
                    <td className="px-4 py-3 text-xs text-[#5c6580]">
                      <div className="max-w-[220px] truncate font-medium text-[#111936]">
                        {entry.examTitle}
                      </div>
                      <div>{formatDate(entry.achievedAt)}</div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="space-y-2 md:hidden">
            {entries.map((entry) => (
              <div
                key={`mobile-${entry.rank}-${entry.displayName}`}
                className={`flex items-center justify-between gap-3 rounded-lg border px-3.5 py-3 ${
                  entry.currentUser ? 'border-[#16204f] bg-[#16204f]/[0.03]' : 'border-slate-200 bg-white'
                }`}
              >
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-extrabold text-[#16204f] tabular-nums">
                      #{entry.rank}
                    </span>
                    <span className="truncate text-sm font-bold text-[#111936]">
                      {entry.displayName}
                    </span>
                    {entry.currentUser && (
                      <span className="rounded bg-[#16204f] px-1.5 py-0.5 text-[10px] font-bold text-white">
                        Bạn
                      </span>
                    )}
                  </div>
                  <div className="mt-0.5 truncate text-xs text-[#5c6580]">
                    L {entry.listeningToeicScore} · R {entry.readingToeicScore} · Đúng {entry.accuracyPercent}% ({entry.totalCorrect}/{entry.totalQuestions})
                  </div>
                  <div className="mt-0.5 truncate text-[11px] text-slate-400">
                    {entry.examTitle} · {formatDate(entry.achievedAt)}
                  </div>
                </div>
                <div className="shrink-0 text-right tabular-nums">
                  <div className="text-lg font-extrabold text-[#16204f]">{entry.toeicScore}</div>
                  <div className="text-[11px] text-[#5c6580]">/990</div>
                </div>
              </div>
            ))}
          </div>

          {/* Transparent Tie-Breaker & Policy Footnote */}
          {Array.isArray(data?.tieBreakerRules) && data.tieBreakerRules.length > 0 && (
            <div className="flex items-start gap-2.5 rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-xs text-[#5c6580]">
              <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#16204f]" />
              <div>
                <span className="font-semibold text-[#111936]">Quy tắc đồng điểm: </span>
                {data.tieBreakerRules.join(' → ')}
              </div>
            </div>
          )}
        </div>
      )}
    </section>
  );
}

import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Clock, RotateCcw, Eye } from 'lucide-react';
import { historyApi, examApi } from '../api';
import { useAuth } from '../contexts/AuthContext';
import { SKILL_SECTIONS_META } from '../utils/constants';
import { computeToeicScoreFromRatio, formatDateTime } from '../utils/format';
import { LoadingState, ErrorState, EmptyState } from '../components/common/StatusStates';

export default function HistoryPage() {
  const { currentUser } = useAuth();
  const navigate = useNavigate();

  const [history, setHistory] = useState([]);
  const [durationMap, setDurationMap] = useState({});
  const [examTypeFilter, setExamTypeFilter] = useState('ALL');
  const [skillFilter, setSkillFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');

  const loadHistory = async () => {
    if (!currentUser?.id) return;
    setLoading(true);
    setErrorMsg('');
    try {
      const [histRes, examsRes] = await Promise.all([
        historyApi.getMine({
          examType: examTypeFilter,
          skill: skillFilter,
        }),
        examApi.list().catch(() => ({ items: [] })),
      ]);
      const dMap = {};
      (examsRes.items || []).forEach((e) => {
        dMap[e.id] = e.durationMinutes || 120;
      });
      setDurationMap(dMap);
      setHistory(Array.isArray(histRes.history) ? histRes.history : []);
    } catch (err) {
      setErrorMsg(err.message || 'Không tải được lịch sử làm bài.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadHistory();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [currentUser?.id, examTypeFilter, skillFilter]);

  return (
    <div className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
      <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-extrabold text-[#111936]">
            <Clock className="h-6 w-6 text-[#16204f]" /> Lịch sử làm bài thi
          </h1>
          <p className="mt-1 text-sm text-[#5c6580]">
            Các lượt nộp bài của {currentUser?.email}. Bấm Xem chi tiết để mở lại đáp án, transcript và giải thích.
          </p>
        </div>
        <Link
          to="/?section=dethi"
          className="rounded-lg border border-[#c5cbe0] bg-white px-4 py-2 text-sm font-semibold text-[#16204f] hover:border-[#16204f]"
        >
          Làm đề mới
        </Link>
      </div>

      {/* Filters */}
      <div className="mb-5 flex flex-wrap items-center gap-3 rounded-xl border border-[#e3e6f0] bg-white p-4">
        <div className="flex items-center gap-2 text-xs">
          <span className="font-bold text-[#5c6580]">Loại bài:</span>
          <select
            value={examTypeFilter}
            onChange={(e) => setExamTypeFilter(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-semibold text-[#111936]"
          >
            <option value="ALL">Tất cả</option>
            <option value="MOCK">Thi thử (Mock Test)</option>
            <option value="PRACTICE">Luyện tập (Practice)</option>
          </select>
        </div>

        <div className="flex items-center gap-2 text-xs">
          <span className="font-bold text-[#5c6580]">Kỹ năng:</span>
          <select
            value={skillFilter}
            onChange={(e) => setSkillFilter(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-semibold text-[#111936]"
          >
            <option value="ALL">Tất cả kỹ năng</option>
            <option value="LISTENING">Listening</option>
            <option value="READING">Reading</option>
            <option value="SPEAKING">Speaking</option>
            <option value="WRITING">Writing</option>
          </select>
        </div>
      </div>

      <div className="overflow-hidden rounded-xl border border-[#e3e6f0] bg-white">
        {loading ? (
          <LoadingState label="Đang tải lịch sử làm bài..." />
        ) : errorMsg ? (
          <div className="p-6">
            <ErrorState message={errorMsg} onRetry={loadHistory} />
          </div>
        ) : history.length === 0 ? (
          <EmptyState
            title="Chưa có lịch sử phù hợp"
            description="Hãy chọn một đề thi thử hoặc luyện tập để lưu kết quả đầu tiên của bạn."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[740px] text-left text-sm">
              <thead className="border-b border-[#e3e6f0] bg-[#fafbfe] text-xs font-semibold text-[#5c6580]">
                <tr>
                  <th className="px-5 py-3.5">Thời gian nộp</th>
                  <th className="px-5 py-3.5">Đề thi &amp; Kỹ năng</th>
                  <th className="px-5 py-3.5">Chế độ</th>
                  <th className="px-5 py-3.5">Kết quả</th>
                  <th className="px-5 py-3.5 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#e3e6f0]">
                {history.map((row) => {
                  const upperSkill = String(row.skill || '').toUpperCase();
                  const skillMeta = SKILL_SECTIONS_META[upperSkill];
                  const isSW = upperSkill === 'SPEAKING' || upperSkill === 'WRITING';
                  const toeic =
                    upperSkill === 'LISTENING' && row.listeningToeicScore != null
                      ? `${row.listeningToeicScore}/495 L`
                      : upperSkill === 'READING' && row.readingToeicScore != null
                        ? `${row.readingToeicScore}/495 R`
                        : `${computeToeicScoreFromRatio(row.totalCorrect, row.totalQuestions)} TOEIC`;
                  const dur = durationMap[row.examId] || 120;

                  return (
                    <tr key={row.id} className="hover:bg-slate-50/70">
                      <td className="px-5 py-3.5 text-xs text-[#5c6580]">
                        {formatDateTime(row.submittedAt)}
                      </td>
                      <td className="px-5 py-3.5">
                        <div className="font-semibold text-[#111936]">{row.examTitle}</div>
                        <div className="mt-1 flex flex-wrap gap-1.5">
                          {skillMeta && (
                            <span className={`rounded-full border px-2 py-0.5 text-[10px] font-bold ${skillMeta.badgeClass}`}>
                              {skillMeta.shortLabel}
                            </span>
                          )}
                          {row.selectedParts && (
                            <span className="rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-medium text-slate-600">
                              {row.selectedParts}
                            </span>
                          )}
                        </div>
                      </td>
                      <td className="px-5 py-3.5 text-xs">
                        <span
                          className={`rounded-lg px-2 py-0.5 font-bold ${
                            row.examType === 'PRACTICE'
                              ? 'bg-emerald-50 text-emerald-700'
                              : 'bg-indigo-50 text-[#3e63dd]'
                          }`}
                        >
                          {row.examType === 'PRACTICE' ? 'Luyện tập' : 'Thi thử'}
                        </span>
                      </td>
                      <td className="px-5 py-3.5">
                        {isSW ? (
                          <span className="rounded-lg bg-amber-50 px-2.5 py-1 text-xs font-bold text-amber-800">
                            {row.totalQuestions} nhiệm vụ · Tự đánh giá
                          </span>
                        ) : (
                          <div className="flex flex-wrap gap-1.5">
                            <span className="rounded-lg bg-indigo-50 px-2 py-0.5 text-xs font-bold text-[#3e63dd]">
                              {row.totalCorrect}/{row.totalQuestions} câu
                            </span>
                            <span className="rounded-lg bg-emerald-50 px-2 py-0.5 text-xs font-bold text-emerald-700">
                              {Number(row.score).toFixed(1)}/10 ({toeic})
                            </span>
                          </div>
                        )}
                      </td>
                      <td className="px-5 py-3.5 text-right whitespace-nowrap">
                        <div className="inline-flex items-center gap-2">
                          <button
                            type="button"
                            onClick={() => navigate(`/result?resultId=${row.id}`)}
                            className="inline-flex items-center gap-1 rounded-lg bg-[#16204f] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#0f1738]"
                          >
                            <Eye className="h-3.5 w-3.5" /> Xem chi tiết
                          </button>
                          <button
                            type="button"
                            onClick={() =>
                              navigate(`/exams/${row.examId}`, {
                                state: { examTitle: row.examTitle, durationMinutes: dur },
                              })
                            }
                            className="inline-flex items-center gap-1 rounded-lg border border-[#c5cbe0] px-3 py-1.5 text-xs font-semibold text-[#16204f] hover:border-[#16204f]"
                          >
                            <RotateCcw className="h-3.5 w-3.5" /> Làm lại
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

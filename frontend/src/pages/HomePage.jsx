import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import {
  Headphones,
  Mic,
  BookOpen,
  PenTool,
  Search,
  ChevronLeft,
  ChevronRight,
  Clock,
  CheckCircle2,
  ArrowRight,
  Play,
} from 'lucide-react';
import { examApi } from '../api';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import {
  HERO_SAMPLE_QUIZ,
  SKILLS_OVERVIEW,
  SKILL_PRACTICE_CATALOG,
} from '../utils/constants';
import { LoadingState, ErrorState, EmptyState } from '../components/common/StatusStates';

const SKILL_ICONS = {
  listening: Headphones,
  speaking: Mic,
  reading: BookOpen,
  writing: PenTool,
};

export default function HomePage() {
  const { isAuthenticated } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  // Hero Quiz Preview State
  const [quizIndex, setQuizIndex] = useState(0);
  const [pickedOpt, setPickedOpt] = useState(null);

  // Practice Tab State
  const [activeSkill, setActiveSkill] = useState('listening');

  // Real Exams State (GET /api/exams)
  const [exams, setExams] = useState([]);
  const [totalExams, setTotalExams] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(5);
  const [searchInput, setSearchInput] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [skillFilter, setSkillFilter] = useState('all');
  const [loadingExams, setLoadingExams] = useState(true);
  const [examError, setExamError] = useState('');

  // Handle navbar scroll/skill query triggers
  useEffect(() => {
    const section = searchParams.get('section');
    const skill = searchParams.get('skill');
    if (skill && SKILL_PRACTICE_CATALOG[skill]) {
      setActiveSkill(skill);
    }
    if (section) {
      setTimeout(() => {
        const el = document.getElementById(section);
        if (el) el.scrollIntoView({ behavior: 'smooth' });
      }, 60);
    }
  }, [searchParams]);

  // Debounce exam search
  useEffect(() => {
    const timer = setTimeout(() => {
      setPage(1);
      setDebouncedSearch(searchInput.trim());
    }, 250);
    return () => clearTimeout(timer);
  }, [searchInput]);

  // Load real exams immediately on mount and whenever filter/page changes
  const fetchExams = async () => {
    setLoadingExams(true);
    setExamError('');
    try {
      const { items, totalCount } = await examApi.list({
        page,
        size: pageSize,
        search: debouncedSearch,
        skill: skillFilter,
      });
      setExams(items);
      setTotalExams(totalCount);
    } catch (err) {
      setExams([]);
      setTotalExams(0);
      setExamError(err.message || 'Không tải được danh sách đề thi từ máy chủ.');
    } finally {
      setLoadingExams(false);
    }
  };

  useEffect(() => {
    fetchExams();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [page, pageSize, debouncedSearch, skillFilter]);

  const currentQuiz = HERO_SAMPLE_QUIZ[quizIndex];
  const quizParts = currentQuiz.q.split('_____');
  const totalPages = Math.max(1, Math.ceil(totalExams / pageSize));
  const startRow = (page - 1) * pageSize;

  const lrMockExam =
    exams.find((e) => e.examCode === 'GOTOEIC_MOCK_TEST_01_LR') ||
    exams.find((e) => e.skillGroup === 'lr') ||
    exams.find((e) => e.examCode === 'GOTOEIC_MOCK_TEST_01') ||
    exams.find((e) => Array.isArray(e.sections) && e.sections.length > 0) ||
    null;

  const swMockExam =
    exams.find((e) => e.examCode === 'GOTOEIC_MOCK_TEST_01_SW') ||
    exams.find((e) => e.skillGroup === 'sw') ||
    exams.find((e) => e.examCode === 'GOTOEIC_MOCK_TEST_01') ||
    null;

  const activePracticeTargetExam =
    activeSkill === 'speaking' || activeSkill === 'writing' ? swMockExam : lrMockExam;

  const handleOpenSkill = (key) => {
    setActiveSkill(key);
    const el = document.getElementById('luyentap');
    if (el) el.scrollIntoView({ behavior: 'smooth' });
  };

  const handleFilterExamsFromPractice = (partLabel) => {
    const partMatch = typeof partLabel === 'string' && partLabel.match(/Part [1-7]/i)?.[0];
    const targetExam =
      activeSkill === 'speaking' || activeSkill === 'writing' ? swMockExam : lrMockExam;
    if (targetExam) {
      if (partMatch) {
        navigate(`/exams/${targetExam.id}?mode=practice&parts=${encodeURIComponent(partMatch)}`);
        return;
      }
      navigate(`/exams/${targetExam.id}`);
      return;
    }
    const catalog = SKILL_PRACTICE_CATALOG[activeSkill];
    setSkillFilter(catalog.filterGroup);
    setPage(1);
    const el = document.getElementById('dethi');
    if (el) el.scrollIntoView({ behavior: 'smooth' });
    showToast('Đã lọc bộ đề phù hợp', `Đang hiển thị đề nhóm ${catalog.label} (${catalog.en}).`, 'info');
  };

  return (
    <div>
      {/* HERO SECTION */}
      <section id="top" className="py-12 sm:py-16">
        <div className="mx-auto grid max-w-7xl items-center gap-10 px-4 sm:px-6 lg:grid-cols-2">
          <div>
            <h1 className="max-w-lg text-3xl font-extrabold leading-tight tracking-tight text-[#111936] sm:text-5xl">
              Ôn luyện TOEIC 4 kỹ năng sát đề thật
            </h1>
            <p className="mt-4 max-w-xl text-base leading-relaxed text-[#5c6580]">
              Luyện từng Part hoặc thi thử trọn bộ Listening &amp; Reading, Speaking &amp; Writing có bấm giờ và đáp án giải thích.
            </p>
            <div className="mt-6 flex flex-wrap gap-3">
              <button
                type="button"
                onClick={() => document.getElementById('dethi')?.scrollIntoView({ behavior: 'smooth' })}
                className="rounded-lg bg-[#16204f] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#0f1738]"
              >
                Làm đề thi thử
              </button>
              <button
                type="button"
                onClick={() => document.getElementById('luyentap')?.scrollIntoView({ behavior: 'smooth' })}
                className="rounded-lg border border-[#c5cbe0] bg-white px-5 py-2.5 text-sm font-semibold text-[#16204f] hover:border-[#16204f]"
              >
                Luyện theo kỹ năng
              </button>
            </div>

            <div className="mt-6 flex flex-wrap gap-2">
              {SKILLS_OVERVIEW.map((s) => {
                const Icon = SKILL_ICONS[s.key];
                return (
                  <button
                    key={s.key}
                    type="button"
                    onClick={() => handleOpenSkill(s.key)}
                    className="inline-flex items-center gap-2 rounded-lg border border-[#e3e6f0] bg-white px-3.5 py-1.5 text-sm font-semibold text-[#111936] transition hover:border-[#16204f]"
                  >
                    <Icon className="h-4 w-4" style={{ color: s.color }} />
                    <span>{s.label}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Interactive Sample Quiz Card */}
          <div className="rounded-xl border border-[#e3e6f0] bg-white p-6">
            <div className="flex items-center justify-between gap-2">
              <span className="inline-flex items-center gap-1.5 rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-[#3e63dd]">
                <BookOpen className="h-3.5 w-3.5" /> Đọc · Part 5 (Làm thử nhanh)
              </span>
              <span className="text-xs font-medium text-[#5c6580]">
                Câu {quizIndex + 1}/{HERO_SAMPLE_QUIZ.length}
              </span>
            </div>

            <p className="my-5 text-base font-semibold leading-relaxed text-[#111936] sm:text-lg">
              {quizParts[0]}
              <span className="mx-1 inline-block min-w-[4.5rem] border-b-2 border-[#16204f] text-center text-[#16204f]">
                {pickedOpt !== null ? currentQuiz.opts[currentQuiz.ans] : '\u00A0'}
              </span>
              {quizParts[1] || ''}
            </p>

            <div className="grid gap-2.5">
              {currentQuiz.opts.map((opt, idx) => {
                const isCorrect = pickedOpt !== null && idx === currentQuiz.ans;
                const isWrong = pickedOpt === idx && idx !== currentQuiz.ans;
                return (
                  <button
                    key={opt}
                    type="button"
                    disabled={pickedOpt !== null}
                    onClick={() => setPickedOpt(idx)}
                    className={`flex w-full items-center gap-3 rounded-lg border px-3.5 py-2.5 text-left text-sm font-medium transition ${
                      isCorrect
                        ? 'border-teal-600 bg-teal-50'
                        : isWrong
                          ? 'border-rose-500 bg-rose-50'
                          : 'border-[#e3e6f0] bg-white hover:border-[#16204f]'
                    }`}
                  >
                    <span
                      className={`grid h-6 w-6 shrink-0 place-items-center rounded-md text-xs font-bold ${
                        isCorrect
                          ? 'bg-teal-600 text-white'
                          : isWrong
                            ? 'bg-rose-500 text-white'
                            : 'bg-[#f5f6fb] text-[#111936]'
                      }`}
                    >
                      {'ABCD'[idx]}
                    </span>
                    <span>{opt}</span>
                  </button>
                );
              })}
            </div>

            <div className="mt-4 min-h-[2.75rem] text-sm text-[#5c6580]">
              {pickedOpt === null ? (
                <span>Chọn một đáp án để xem giải thích ngữ pháp.</span>
              ) : (
                <p>
                  <strong className="text-[#111936]">
                    {pickedOpt === currentQuiz.ans
                      ? 'Chính xác! '
                      : `Chưa đúng, đáp án là ${'ABCD'[currentQuiz.ans]}. `}
                  </strong>
                  {currentQuiz.why}
                </p>
              )}
            </div>

            <div className="mt-3 flex justify-end">
              <button
                type="button"
                onClick={() => {
                  setQuizIndex((prev) => (prev + 1) % HERO_SAMPLE_QUIZ.length);
                  setPickedOpt(null);
                }}
                className="rounded-lg bg-[#16204f] px-4 py-2 text-xs font-semibold text-white hover:bg-[#0f1738]"
              >
                Câu tiếp theo
              </button>
            </div>
          </div>
        </div>
      </section>

      {/* FORMAT SUMMARY STRIP */}
      <section className="border-y border-[#e3e6f0] bg-white py-5">
        <div className="mx-auto grid max-w-7xl gap-4 px-4 sm:grid-cols-2 sm:divide-x sm:divide-[#e3e6f0] sm:px-6">
          <div className="flex items-center justify-between gap-4 sm:pr-4">
            <div>
              <div className="text-sm font-bold text-[#111936]">TOEIC Listening &amp; Reading</div>
              <p className="mt-0.5 text-xs text-[#5c6580]">Part 1–4 Nghe hiểu (45p) · Part 5–7 Đọc hiểu (75p)</p>
            </div>
            <span className="shrink-0 text-xs font-bold text-[#3e63dd]">200 câu · 120 phút</span>
          </div>
          <div className="flex items-center justify-between gap-4 sm:pl-6">
            <div>
              <div className="text-sm font-bold text-[#111936]">TOEIC Speaking &amp; Writing</div>
              <p className="mt-0.5 text-xs text-[#5c6580]">Thu âm Speaking 1–11 (20p) · Bài viết Writing 1–8 (60p)</p>
            </div>
            <span className="shrink-0 text-xs font-bold text-[#d97706]">19 nhiệm vụ · 80 phút</span>
          </div>
        </div>
      </section>

      {/* PRACTICE BY SKILL */}
      <section id="luyentap" className="scroll-mt-20 py-12">
        <div className="mx-auto max-w-7xl px-4 sm:px-6">
          <h2 className="text-2xl font-extrabold tracking-tight text-[#111936] sm:text-3xl">
            Luyện tập theo kỹ năng &amp; Chủ đề
          </h2>
          <p className="mt-1.5 text-sm text-[#5c6580] sm:text-base">
            Chọn kỹ năng ở bên trái để luyện tập từng Part hoặc mở đề thi thử hoàn chỉnh.
          </p>

          <div className="mt-5 overflow-hidden rounded-xl border border-[#e3e6f0] bg-white lg:grid lg:grid-cols-12">
            <div className="border-b border-[#e3e6f0] bg-[#fafbfe] p-3 lg:col-span-3 lg:border-b-0 lg:border-r">
              <div className="grid grid-cols-2 gap-1.5 sm:grid-cols-4 lg:grid-cols-1">
                {Object.entries(SKILL_PRACTICE_CATALOG).map(([key, item]) => {
                  const Icon = SKILL_ICONS[key];
                  const active = key === activeSkill;
                  return (
                    <button
                      key={key}
                      type="button"
                      onClick={() => setActiveSkill(key)}
                      className={`flex items-center gap-2.5 rounded-lg border-l-4 px-3.5 py-2.5 text-left text-sm font-semibold transition ${
                        active
                          ? 'bg-white text-[#111936] ring-1 ring-[#e3e6f0]'
                          : 'border-transparent text-[#5c6580] hover:bg-white hover:text-[#111936]'
                      }`}
                      style={active ? { borderLeftColor: item.color } : undefined}
                    >
                      <Icon className="h-4 w-4 shrink-0" style={{ color: item.color }} />
                      <span>
                        {item.label} <span className="font-normal opacity-75">({item.en})</span>
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="p-6 lg:col-span-9">
              {(() => {
                const current = SKILL_PRACTICE_CATALOG[activeSkill];
                return (
                  <>
                    <div className="border-b border-[#e3e6f0] pb-4">
                      <h3 className="text-lg font-bold text-[#111936]">
                        {current.label} ({current.en})
                      </h3>
                      <p className="mt-1 text-sm text-[#5c6580]">{current.intro}</p>
                    </div>
                    <div className="divide-y divide-[#e3e6f0]">
                      {current.items.map((part) => (
                        <div key={part.name} className="flex flex-wrap items-center justify-between gap-3 py-3.5">
                          <div className="min-w-0 flex-1">
                            <div className="text-sm font-bold text-[#111936]">{part.name}</div>
                            <div className="text-xs text-[#5c6580]">{part.desc}</div>
                          </div>
                          <span className="text-xs font-bold" style={{ color: current.color }}>
                            {part.count}
                          </span>
                          <button
                            type="button"
                            onClick={() => handleFilterExamsFromPractice(part.name)}
                            className="rounded-lg border border-[#c5cbe0] px-3.5 py-1.5 text-xs font-semibold text-[#16204f] hover:border-[#16204f] hover:bg-slate-50"
                          >
                            {activePracticeTargetExam ? 'Luyện ngay' : 'Xem đề phù hợp'}
                          </button>
                        </div>
                      ))}
                    </div>
                  </>
                );
              })()}
            </div>
          </div>
        </div>
      </section>

      {/* REAL EXAM LIST (GET /api/exams) */}
      <section id="dethi" className="scroll-mt-20 py-12">
        <div className="mx-auto max-w-7xl px-4 sm:px-6">
          <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-end">
            <div>
              <h2 className="text-2xl font-extrabold tracking-tight text-[#111936] sm:text-3xl">
                Đề thi thử chuẩn TOEIC
              </h2>
              <p className="mt-1 text-sm text-[#5c6580] sm:text-base">
                Bộ đề Listening &amp; Reading và Speaking &amp; Writing có bấm giờ và chấm điểm chi tiết.
              </p>
            </div>

            <div className="grid gap-2.5 sm:grid-cols-12 lg:w-[520px]">
              <div className="relative sm:col-span-7">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <input
                  type="search"
                  value={searchInput}
                  onChange={(e) => setSearchInput(e.target.value)}
                  placeholder="Tìm kiếm tên đề, mô tả..."
                  className="w-full rounded-lg border border-[#d3d8e8] bg-white py-2 pl-9 pr-3 text-sm focus:border-[#16204f] focus:outline-none"
                />
              </div>
              <div className="sm:col-span-5">
                <select
                  value={skillFilter}
                  onChange={(e) => {
                    setSkillFilter(e.target.value);
                    setPage(1);
                  }}
                  className="w-full rounded-lg border border-[#d3d8e8] bg-white px-3 py-2 text-sm focus:border-[#16204f] focus:outline-none"
                  aria-label="Lọc đề theo kỹ năng"
                >
                  <option value="all">Tất cả kỹ năng</option>
                  <option value="lr">Nghe &amp; Đọc (L&amp;R)</option>
                  <option value="sw">Nói &amp; Viết (S&amp;W)</option>
                </select>
              </div>
            </div>
          </div>

          <div className="mt-5 overflow-hidden rounded-xl border border-[#e3e6f0] bg-white">
            {loadingExams ? (
              <LoadingState label="Đang tải danh sách đề thi..." />
            ) : examError ? (
              <div className="p-6">
                <ErrorState message={examError} onRetry={fetchExams} />
              </div>
            ) : exams.length === 0 ? (
              <EmptyState
                title="Không tìm thấy đề thi phù hợp"
                description="Thử thay đổi từ khóa tìm kiếm hoặc bộ lọc kỹ năng."
              />
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[640px] text-left text-sm">
                  <thead className="border-b border-[#e3e6f0] bg-[#fafbfe] text-xs font-semibold text-[#5c6580]">
                    <tr>
                      <th className="px-5 py-3.5">Tên đề thi</th>
                      <th className="px-5 py-3.5">Mô tả</th>
                      <th className="px-5 py-3.5">Thời lượng</th>
                      <th className="px-5 py-3.5">Số câu</th>
                      <th className="px-5 py-3.5 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#e3e6f0]">
                    {exams.map((exam) => (
                      <tr key={exam.id} className="hover:bg-slate-50/70">
                        <td className="px-5 py-4">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-bold text-[#111936]">{exam.title}</span>
                            {Array.isArray(exam.sections) && exam.sections.length > 0 && (
                              <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 text-[10px] font-bold text-[#3e63dd]">
                                {exam.skillGroup === 'lr'
                                  ? 'Listening & Reading'
                                  : exam.skillGroup === 'sw'
                                    ? 'Speaking & Writing'
                                    : '4 kỹ năng'}
                              </span>
                            )}
                          </div>
                          <div className="text-xs text-[#5c6580]">Mã đề #{exam.id}</div>
                        </td>
                        <td className="max-w-sm px-5 py-4 text-xs text-[#5c6580]">
                          {exam.description || 'Đề thi TOEIC'}
                        </td>
                        <td className="px-5 py-4 whitespace-nowrap font-medium">
                          <span className="inline-flex items-center gap-1 rounded-lg bg-slate-100 px-2.5 py-1 text-xs">
                            <Clock className="h-3.5 w-3.5 text-slate-500" />
                            {exam.durationMinutes || 120} phút
                          </span>
                        </td>
                        <td className="px-5 py-4 whitespace-nowrap font-semibold text-[#16204f]">
                          {exam.questionCount ?? 0} câu
                        </td>
                        <td className="px-5 py-4 text-right whitespace-nowrap">
                          <button
                            type="button"
                            onClick={() =>
                              navigate(`/exams/${exam.id}`, {
                                state: {
                                  examTitle: exam.title,
                                  durationMinutes: exam.durationMinutes || 120,
                                },
                              })
                            }
                            className="inline-flex items-center gap-1.5 rounded-lg bg-[#16204f] px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-[#0f1738]"
                          >
                            <Play className="h-3.5 w-3.5" />
                            {Array.isArray(exam.sections) && exam.sections.length > 0 ? 'Chọn phần / Thi' : 'Bắt đầu'}
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[#e3e6f0] px-5 py-3.5 text-xs text-[#5c6580]">
              <div>
                {totalExams > 0
                  ? `Hiển thị ${startRow + 1}–${Math.min(startRow + exams.length, totalExams)} / ${totalExams} đề`
                  : '0 đề thi'}
              </div>
              <div className="flex items-center gap-2">
                <label htmlFor="homeExamPageSize">Mỗi trang</label>
                <select
                  id="homeExamPageSize"
                  value={pageSize}
                  onChange={(e) => {
                    setPageSize(Number(e.target.value));
                    setPage(1);
                  }}
                  className="rounded-lg border border-[#d3d8e8] bg-white px-2 py-1 text-xs font-medium text-[#111936]"
                >
                  <option value={5}>5</option>
                  <option value={10}>10</option>
                  <option value={20}>20</option>
                </select>
                <button
                  type="button"
                  disabled={page <= 1}
                  onClick={() => setPage((p) => Math.max(1, p - 1))}
                  className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
                >
                  <ChevronLeft className="h-3.5 w-3.5" /> Trước
                </button>
                <button
                  type="button"
                  disabled={page >= totalPages}
                  onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                  className="inline-flex items-center rounded-lg border border-slate-300 px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40"
                >
                  Sau <ChevronRight className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* GUIDE 3 STEPS */}
      <section id="huongdan" className="scroll-mt-20 py-12">
        <div className="mx-auto max-w-7xl px-4 sm:px-6">
          <h2 className="text-2xl font-extrabold tracking-tight text-[#111936] sm:text-3xl">
            Bắt đầu trong 3 bước
          </h2>
          <div className="mt-6 grid gap-6 md:grid-cols-3">
            {[
              {
                step: '1',
                title: 'Tạo tài khoản',
                desc: 'Đăng ký bằng email để lưu kết quả làm bài và xem lại tiến độ cá nhân.',
              },
              {
                step: '2',
                title: 'Chọn kỹ năng & đề thi',
                desc: 'Lọc theo L&R hoặc S&W, xem cấu trúc Part và vào phòng thi bấm giờ.',
              },
              {
                step: '3',
                title: 'Nộp bài & xem giải thích',
                desc: 'Nhận điểm quy đổi theo thang TOEIC kèm đáp án, transcript và rubric.',
              },
            ].map((item) => (
              <div key={item.step} className="flex items-start gap-3.5 rounded-xl border border-[#e3e6f0] bg-white p-5">
                <span className="grid h-9 w-9 shrink-0 place-items-center rounded-lg bg-[#16204f] text-sm font-extrabold text-[#ffc933]">
                  {item.step}
                </span>
                <div>
                  <h3 className="text-sm font-bold text-[#111936]">{item.title}</h3>
                  <p className="mt-1 text-xs leading-relaxed text-[#5c6580]">{item.desc}</p>
                </div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* CTA */}
      <section className="pb-14 pt-2">
        <div className="mx-auto max-w-7xl px-4 sm:px-6">
          <div className="flex flex-col justify-between gap-5 rounded-xl bg-[#16204f] p-7 text-white md:flex-row md:items-center sm:p-10">
            <div>
              <h2 className="text-2xl font-extrabold tracking-tight">
                {isAuthenticated ? 'Sẵn sàng chinh phục bài thi tiếp theo?' : 'Theo dõi kết quả ôn luyện TOEIC'}
              </h2>
              <p className="mt-1.5 text-sm text-[#c4cbea]">
                {isAuthenticated
                  ? 'Xem lại lịch sử các lần làm bài hoặc chọn một đề thi thử mới ngay hôm nay.'
                  : 'Đăng ký miễn phí để lưu kết quả làm bài và xem lại lời giải của bạn.'}
              </p>
            </div>
            {isAuthenticated ? (
              <Link
                to="/history"
                className="inline-flex shrink-0 items-center justify-center gap-2 rounded-lg bg-[#ffc933] px-5 py-2.5 text-sm font-bold text-[#16204f] hover:bg-[#ffd24f]"
              >
                <CheckCircle2 className="h-4 w-4" /> Xem lịch sử làm bài
              </Link>
            ) : (
              <Link
                to="/register"
                className="inline-flex shrink-0 items-center justify-center gap-2 rounded-lg bg-[#ffc933] px-5 py-2.5 text-sm font-bold text-[#16204f] hover:bg-[#ffd24f]"
              >
                Tạo tài khoản <ArrowRight className="h-4 w-4" />
              </Link>
            )}
          </div>
        </div>
      </section>
    </div>
  );
}

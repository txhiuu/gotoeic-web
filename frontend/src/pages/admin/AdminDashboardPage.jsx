import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  RefreshCw,
  Users,
  Database,
  FileText,
  ShieldCheck,
  ArrowRight,
  HelpCircle,
  ClipboardList,
  Mic,
  FolderTree,
  FileSpreadsheet,
  Layers,
  CheckCircle2,
  BarChart3,
  Download,
} from 'lucide-react';
import { analyticsApi, importExportApi, statsApi } from '../../api';
import { useAuth } from '../../contexts/AuthContext';
import { useToast } from '../../contexts/ToastContext';
import { LoadingState, ErrorState, EmptyState } from '../../components/common/StatusStates';
import {
  CompletionTrendChart,
  QuestionPartBarChart,
  QuestionSkillDoughnut,
  ScoreDistributionBarChart,
} from '../../components/admin/AnalyticsCharts';

const ADMIN_SHORTCUTS = [
  {
    to: '/admin/questions',
    title: 'Ngân hàng câu hỏi',
    description: 'Xem đáp án đúng, lọc theo Part TOEIC và cập nhật câu hỏi.',
    status: 'Sẵn sàng',
    ready: true,
    icon: HelpCircle,
  },
  {
    to: '/admin/exams',
    title: 'Quản lý Đề thi',
    description: 'Biên soạn đề mới, cấu hình Section, chọn câu hỏi và quản lý trạng thái công khai.',
    status: 'Sẵn sàng',
    ready: true,
    icon: ClipboardList,
  },
  {
    to: '/admin/speaking-writing',
    title: 'Speaking & Writing',
    description: 'Tra cứu đề bài tham khảo, từ khóa gợi ý và bài mẫu S&W.',
    status: 'Sẵn sàng',
    ready: true,
    icon: Mic,
  },
  {
    to: '/admin/users',
    title: 'Quản lý Người dùng',
    description: 'Tìm kiếm, lọc vai trò/trạng thái và khóa hoặc mở khóa tài khoản.',
    status: 'Sẵn sàng',
    ready: true,
    icon: Users,
  },
  {
    to: '/admin/categories',
    title: 'Danh mục Part / Topic / Level',
    description: 'Quản lý danh mục chuẩn hóa cho ngân hàng đề 4 kỹ năng.',
    status: 'Sẵn sàng',
    ready: true,
    icon: FolderTree,
  },
  {
    to: '/admin/stimuli',
    title: 'Stimulus & Media',
    description: 'Quản lý học liệu dùng chung và thư viện hình ảnh, audio TOEIC.',
    status: 'Sẵn sàng',
    ready: true,
    icon: Database,
  },
  {
    to: '/admin/import-export',
    title: 'Import / Export Excel',
    description: 'Tải template, kiểm tra xem trước, nhập câu hỏi .xlsx và xuất báo cáo Excel/CSV.',
    status: 'Sẵn sàng',
    ready: true,
    icon: FileSpreadsheet,
  },
];

const DATE_PRESETS = [
  { value: '7D', label: '7 ngày gần nhất' },
  { value: '30D', label: '30 ngày gần nhất' },
  { value: '90D', label: '90 ngày gần nhất' },
  { value: 'YEAR', label: 'Năm nay' },
  { value: 'ALL', label: 'Toàn thời gian' },
  { value: 'CUSTOM', label: 'Tùy chọn ngày' },
];

function AdminWelcomeBanner() {
  const { currentUser } = useAuth();
  const displayName = currentUser?.fullName || 'Quản trị viên';

  return (
    <section className="rounded-xl border border-[#16204f] bg-[#16204f] p-5 text-white sm:p-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <div className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-[11px] font-semibold uppercase tracking-wide text-amber-200">
            <ShieldCheck className="h-3.5 w-3.5" />
            Phiên quản trị • {currentUser?.role || 'ADMIN'}
          </div>
          <h2 className="mt-2.5 text-xl font-extrabold tracking-tight sm:text-2xl">
            Xin chào, {displayName}
          </h2>
          <p className="mt-1 max-w-2xl text-xs leading-relaxed text-slate-200 sm:text-sm">
            Phân tích dữ liệu thực tế từ PostgreSQL về tài khoản, ngân hàng câu hỏi 4 kỹ năng, hoạt động thi thử và phổ điểm.
          </p>
        </div>

        {currentUser?.email && (
          <div className="rounded-xl border border-white/15 bg-white/10 px-3.5 py-2 text-xs text-slate-100">
            <div className="text-[11px] text-slate-300">Tài khoản đang đăng nhập</div>
            <div className="mt-0.5 font-semibold text-white">{currentUser.email}</div>
          </div>
        )}
      </div>
    </section>
  );
}

function AdminQuickShortcuts() {
  return (
    <section className="rounded-xl border border-slate-200 bg-white p-5">
      <div>
        <h3 className="text-base font-bold text-slate-900">Lối tắt chức năng quản trị</h3>
        <p className="text-xs text-slate-500">Điều hướng nhanh tới toàn bộ các phân hệ quản trị GoToeic.</p>
      </div>

      <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {ADMIN_SHORTCUTS.map((item) => {
          const Icon = item.icon;
          return (
            <Link
              key={item.to}
              to={item.to}
              className="group flex flex-col justify-between rounded-xl border border-slate-200 bg-slate-50/50 p-4 transition hover:border-[#16204f]/40 hover:bg-white"
            >
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="grid h-9 w-9 place-items-center rounded-xl bg-[#16204f]/10 text-[#16204f]">
                    <Icon className="h-4 w-4" />
                  </span>
                  <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-[11px] font-bold text-emerald-700">
                    {item.status}
                  </span>
                </div>
                <h4 className="mt-3 text-sm font-bold text-slate-900 group-hover:text-[#16204f]">{item.title}</h4>
                <p className="mt-1 text-xs leading-relaxed text-slate-500">{item.description}</p>
              </div>
              <div className="mt-3 inline-flex items-center gap-1 text-xs font-semibold text-[#16204f]">
                Mở phân hệ <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
              </div>
            </Link>
          );
        })}
      </div>
    </section>
  );
}

export default function AdminDashboardPage() {
  const { showToast } = useToast();

  const [preset, setPreset] = useState('ALL');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [skill, setSkill] = useState('ALL');

  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState('');
  const [exportingFormat, setExportingFormat] = useState('');

  const [legacyStats, setLegacyStats] = useState(null);
  const [analytics, setAnalytics] = useState(null);
  const [updatedAt, setUpdatedAt] = useState('');

  const loadAnalytics = useCallback(async () => {
    if (preset === 'CUSTOM' && (!startDate || !endDate)) {
      return;
    }
    setLoading(true);
    setErrorMsg('');
    try {
      const [statsRes, analyticsRes] = await Promise.all([
        statsApi.getAdminStatistics(),
        analyticsApi.getSummary({
          preset,
          startDate: preset === 'CUSTOM' ? startDate : '',
          endDate: preset === 'CUSTOM' ? endDate : '',
          skill,
        }),
      ]);
      setLegacyStats(statsRes);
      setAnalytics(analyticsRes);
      setUpdatedAt(new Date().toLocaleTimeString('vi-VN'));
    } catch (err) {
      setErrorMsg(err.message || 'Không tải được số liệu phân tích.');
    } finally {
      setLoading(false);
    }
  }, [preset, startDate, endDate, skill]);

  useEffect(() => {
    loadAnalytics();
  }, [loadAnalytics]);

  const handleExportAnalytics = async (format) => {
    if (preset === 'CUSTOM' && (!startDate || !endDate)) {
      showToast('Thiếu khoảng ngày', 'Vui lòng chọn cả ngày bắt đầu và ngày kết thúc.', 'error');
      return;
    }
    setExportingFormat(format);
    try {
      const filename = await importExportApi.exportAnalytics({
        format,
        preset,
        startDate: preset === 'CUSTOM' ? startDate : '',
        endDate: preset === 'CUSTOM' ? endDate : '',
        skill,
      });
      showToast('Xuất báo cáo thành công', `Đã tải xuống tệp ${filename}.`, 'success');
    } catch (err) {
      showToast('Xuất báo cáo thất bại', err.message || 'Không thể tải báo cáo.', 'error');
    } finally {
      setExportingFormat('');
    }
  };

  const summary = analytics?.summary || {};
  const qStats = analytics?.questions || {};
  const exStats = analytics?.exams || {};
  const perfStats = analytics?.performance || {};
  const mcqPerf = perfStats?.mcqScoreStats || {};
  const listenPerf = perfStats?.listeningScaledStats || {};
  const readPerf = perfStats?.readingScaledStats || {};
  const swPerf = perfStats?.speakingWritingStats || {};

  return (
    <div className="space-y-6">
      <AdminWelcomeBanner />

      {/* Filter & Export Controls Bar */}
      <section className="rounded-xl border border-slate-200 bg-white p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span className="font-bold text-slate-700">Bộ lọc phân tích:</span>
            <select
              aria-label="Khoảng thời gian thống kê"
              value={preset}
              onChange={(e) => setPreset(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 font-medium text-slate-700"
            >
              {DATE_PRESETS.map((p) => (
                <option key={p.value} value={p.value}>
                  {p.label}
                </option>
              ))}
            </select>

            {preset === 'CUSTOM' && (
              <>
                <input
                  type="date"
                  aria-label="Từ ngày"
                  value={startDate}
                  onChange={(e) => setStartDate(e.target.value)}
                  className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs"
                />
                <span className="text-slate-400">đến</span>
                <input
                  type="date"
                  aria-label="Đến ngày"
                  value={endDate}
                  onChange={(e) => setEndDate(e.target.value)}
                  className="rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs"
                />
              </>
            )}

            <select
              aria-label="Lọc kỹ năng bài thi"
              value={skill}
              onChange={(e) => setSkill(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 font-medium text-slate-700"
            >
              <option value="ALL">Tất cả kỹ năng</option>
              <option value="LISTENING">Listening</option>
              <option value="READING">Reading</option>
              <option value="SPEAKING">Speaking</option>
              <option value="WRITING">Writing</option>
            </select>

            {updatedAt && <span className="ml-1 text-slate-400">Cập nhật lúc {updatedAt}</span>}
          </div>

          <div className="flex flex-wrap items-center gap-2 text-xs">
            <button
              type="button"
              onClick={loadAnalytics}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 font-semibold text-slate-700 hover:bg-slate-50"
            >
              <RefreshCw className="h-3.5 w-3.5" /> Làm mới
            </button>
            <button
              type="button"
              disabled={Boolean(exportingFormat)}
              onClick={() => handleExportAnalytics('xlsx')}
              className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3 py-2 font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              <Download className="h-3.5 w-3.5" />
              {exportingFormat === 'xlsx' ? 'Đang xuất...' : 'Xuất Excel'}
            </button>
            <button
              type="button"
              disabled={Boolean(exportingFormat)}
              onClick={() => handleExportAnalytics('csv')}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
            >
              <Download className="h-3.5 w-3.5" />
              {exportingFormat === 'csv' ? 'Đang xuất...' : 'Xuất CSV'}
            </button>
          </div>
        </div>
      </section>

      {loading ? (
        <LoadingState label="Đang tổng hợp số liệu phân tích từ PostgreSQL..." />
      ) : errorMsg ? (
        <ErrorState message={errorMsg} onRetry={loadAnalytics} />
      ) : (
        <>
          {/* Summary KPI Grid */}
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            <div className="rounded-xl border border-slate-200 bg-white p-4">
              <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
                <span>Tài khoản</span>
                <Users className="h-4 w-4 text-blue-600" />
              </div>
              <div className="mt-2 text-2xl font-extrabold text-blue-600">
                {summary.totalUsers ?? legacyStats?.totalUsers ?? 0}
              </div>
              <div className="mt-1 text-[11px] text-slate-500">
                {summary.activeUsers ?? 0} hoạt động · {summary.inactiveUsers ?? 0} đã khóa
              </div>
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-4">
              <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
                <span>Đề thi</span>
                <FileText className="h-4 w-4 text-slate-700" />
              </div>
              <div className="mt-2 text-2xl font-extrabold text-slate-900">
                {summary.totalExams ?? legacyStats?.totalExams ?? 0}
              </div>
              <div className="mt-1 text-[11px] text-slate-500">
                {summary.publicExams ?? 0} công khai · {summary.draftExams ?? 0} bản nháp
              </div>
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-4">
              <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
                <span>Ngân hàng câu hỏi</span>
                <Database className="h-4 w-4 text-emerald-600" />
              </div>
              <div className="mt-2 text-2xl font-extrabold text-emerald-600">
                {summary.totalQuestions ?? legacyStats?.totalQuestions ?? 0}
              </div>
              <div className="mt-1 text-[11px] text-slate-500">
                {qStats.withExplanation ?? 0} câu có lời giải
              </div>
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-4">
              <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
                <span>Lượt nộp bài (lọc)</span>
                <CheckCircle2 className="h-4 w-4 text-teal-600" />
              </div>
              <div className="mt-2 text-2xl font-extrabold text-teal-600">
                {exStats.completedAttempts ?? summary.completedAttempts ?? 0}
              </div>
              <div className="mt-1 text-[11px] text-slate-500">
                {exStats.mcqCompletedAttempts ?? 0} trắc nghiệm · {(exStats.speakingAttempts ?? 0) + (exStats.writingAttempts ?? 0)} S&amp;W
              </div>
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-4">
              <div className="flex items-center justify-between text-xs font-semibold text-slate-500">
                <span>Stimuli &amp; Media</span>
                <Layers className="h-4 w-4 text-indigo-600" />
              </div>
              <div className="mt-2 text-2xl font-extrabold text-indigo-600">
                {summary.totalStimuli ?? 0} / {summary.totalMediaAssets ?? 0}
              </div>
              <div className="mt-1 text-[11px] text-slate-500">Stimuli / Tệp media gốc &amp; tải lên</div>
            </div>
          </div>

          {/* Row 2: Question Distribution Charts */}
          <div className="grid gap-6 lg:grid-cols-12">
            <div className="rounded-xl border border-slate-200 bg-white p-5 lg:col-span-5">
              <h2 className="text-sm font-bold text-slate-900">Phân bố Câu hỏi theo 4 Kỹ năng</h2>
              <p className="mt-0.5 text-xs text-slate-500">Tổng hợp SQL từ {qStats.totalQuestions ?? 0} câu hỏi</p>
              <div className="mt-4">
                <QuestionSkillDoughnut bySkill={qStats.bySkill || []} />
              </div>
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-5 lg:col-span-7">
              <h2 className="text-sm font-bold text-slate-900">Phân bố Câu hỏi theo Part TOEIC</h2>
              <p className="mt-0.5 text-xs text-slate-500">Số lượng câu hỏi theo từng Part TOEIC</p>
              <div className="mt-4">
                <QuestionPartBarChart byPart={qStats.byPart || []} />
              </div>
            </div>
          </div>

          {/* Row 3: Completion Trends & MCQ Score Distribution */}
          <div className="grid gap-6 lg:grid-cols-12">
            <div className="rounded-xl border border-slate-200 bg-white p-5 lg:col-span-7">
              <h2 className="text-sm font-bold text-slate-900">Xu hướng Lượt hoàn thành bài thi theo Ngày</h2>
              <p className="mt-0.5 text-xs text-slate-500">
                Múi giờ {analytics?.filters?.timezone || 'Asia/Ho_Chi_Minh'} · Tổng {exStats.completedAttempts ?? 0} lượt hoàn thành
              </p>
              <div className="mt-4">
                <CompletionTrendChart trends={exStats.completionTrends || []} />
              </div>
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-5 lg:col-span-5">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h2 className="text-sm font-bold text-slate-900">Phổ điểm Trắc nghiệm (Thang 0 – 10)</h2>
                  <p className="mt-0.5 text-[11px] text-slate-500">{mcqPerf.scaleNote}</p>
                </div>
                <span className="shrink-0 rounded-lg bg-indigo-50 px-2.5 py-1 text-xs font-bold text-indigo-700">
                  TB: {mcqPerf.avgScore != null ? `${mcqPerf.avgScore}/10` : 'Chưa có'}
                </span>
              </div>
              <div className="mt-2 flex gap-4 text-[11px] text-slate-600">
                <span>Mẫu: <strong>{mcqPerf.sampleSize ?? 0}</strong></span>
                <span>Thấp nhất: <strong>{mcqPerf.minScore != null ? mcqPerf.minScore : '—'}</strong></span>
                <span>Cao nhất: <strong>{mcqPerf.maxScore != null ? mcqPerf.maxScore : '—'}</strong></span>
              </div>
              <div className="mt-3">
                <ScoreDistributionBarChart
                  distribution={mcqPerf.distribution || []}
                  sampleSize={mcqPerf.sampleSize || 0}
                  barColor="#4f46e5"
                  unitLabel="lượt MCQ"
                />
              </div>
            </div>
          </div>

          {/* Row 4: Separate Listening / Reading Scaled Scores & Speaking/Writing Activity */}
          <div className="grid gap-6 lg:grid-cols-3">
            <div className="rounded-xl border border-slate-200 bg-white p-5">
              <div className="flex items-center justify-between">
                <h3 className="text-sm font-bold text-slate-900">Listening Quy đổi (5–495)</h3>
                <BarChart3 className="h-4 w-4 text-teal-600" />
              </div>
              <p className="mt-0.5 text-[11px] text-slate-500">{listenPerf.scaleNote}</p>
              <div className="mt-2 text-xs text-slate-700">
                Mẫu: <strong>{listenPerf.sampleSize ?? 0}</strong> · Trung bình:{' '}
                <strong>{listenPerf.avgScore != null ? listenPerf.avgScore : 'Chưa có dữ liệu'}</strong>
              </div>
              <div className="mt-3">
                <ScoreDistributionBarChart
                  distribution={listenPerf.distribution || []}
                  sampleSize={listenPerf.sampleSize || 0}
                  barColor="#0d9488"
                  unitLabel="lượt L"
                />
              </div>
            </div>

            <div className="rounded-xl border border-slate-200 bg-white p-5">
              <div className="flex items-center justify-between">
                <h3 className="text-sm font-bold text-slate-900">Reading Quy đổi (5–495)</h3>
                <BarChart3 className="h-4 w-4 text-blue-600" />
              </div>
              <p className="mt-0.5 text-[11px] text-slate-500">{readPerf.scaleNote}</p>
              <div className="mt-2 text-xs text-slate-700">
                Mẫu: <strong>{readPerf.sampleSize ?? 0}</strong> · Trung bình:{' '}
                <strong>{readPerf.avgScore != null ? readPerf.avgScore : 'Chưa có dữ liệu'}</strong>
              </div>
              <div className="mt-3">
                <ScoreDistributionBarChart
                  distribution={readPerf.distribution || []}
                  sampleSize={readPerf.sampleSize || 0}
                  barColor="#2563eb"
                  unitLabel="lượt R"
                />
              </div>
            </div>

            <div className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5">
              <div>
                <h3 className="text-sm font-bold text-slate-900">Hoạt động Speaking &amp; Writing</h3>
                <p className="mt-0.5 text-[11px] text-slate-500">{swPerf.note}</p>
                <dl className="mt-4 space-y-2.5 text-xs">
                  <div className="flex justify-between rounded-xl bg-rose-50/70 px-3 py-2">
                    <dt className="font-semibold text-rose-900">Lượt nộp bài Speaking</dt>
                    <dd className="font-extrabold text-rose-700">{swPerf.speakingAttempts ?? 0}</dd>
                  </div>
                  <div className="flex justify-between rounded-xl bg-rose-50/40 px-3 py-2">
                    <dt className="font-semibold text-slate-700">Bản ghi âm (speaking_submissions)</dt>
                    <dd className="font-bold text-slate-900">{swPerf.speakingRecordings ?? 0}</dd>
                  </div>
                  <div className="flex justify-between rounded-xl bg-amber-50/70 px-3 py-2">
                    <dt className="font-semibold text-amber-900">Lượt nộp bài Writing</dt>
                    <dd className="font-extrabold text-amber-700">{swPerf.writingAttempts ?? 0}</dd>
                  </div>
                  <div className="flex justify-between rounded-xl bg-amber-50/40 px-3 py-2">
                    <dt className="font-semibold text-slate-700">Bài viết đã nộp (writing_submissions)</dt>
                    <dd className="font-bold text-slate-900">{swPerf.writingSubmitted ?? 0}</dd>
                  </div>
                  <div className="flex justify-between rounded-xl bg-slate-100 px-3 py-2">
                    <dt className="font-semibold text-slate-700">Câu tự luận/nói chờ đánh giá</dt>
                    <dd className="font-extrabold text-slate-900">{swPerf.pendingReviewCount ?? 0}</dd>
                  </div>
                </dl>
              </div>
            </div>
          </div>

          {/* Row 5: Exam Activity Table & Topic/Level Breakdown */}
          <div className="grid gap-6 lg:grid-cols-12">
            <div className="rounded-xl border border-slate-200 bg-white p-5 lg:col-span-7">
              <h2 className="text-sm font-bold text-slate-900">Hoạt động theo Đề thi</h2>
              <p className="mt-0.5 text-xs text-slate-500">Số lượt làm bài và điểm MCQ trung bình trên từng đề</p>
              <div className="mt-4">
                {(exStats.byExam || []).length === 0 ? (
                  <EmptyState
                    title="Chưa có lượt nộp bài trong khoảng lọc"
                    description="Khi học viên nộp bài thi, dữ liệu hoạt động từng đề sẽ xuất hiện tại đây."
                  />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
                      <thead className="bg-slate-50 font-bold text-slate-600">
                        <tr>
                          <th className="px-3 py-2">Đề thi</th>
                          <th className="px-3 py-2 text-center">Tổng lượt</th>
                          <th className="px-3 py-2 text-center">Hoàn thành</th>
                          <th className="px-3 py-2 text-right">Điểm MCQ TB (0–10)</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {exStats.byExam.map((row) => (
                          <tr key={row.examId}>
                            <td className="px-3 py-2.5">
                              <div className="font-semibold text-slate-900">{row.title}</div>
                              <div className="font-mono text-[10px] text-slate-400">
                                {row.examCode || `ID ${row.examId}`}
                              </div>
                            </td>
                            <td className="px-3 py-2.5 text-center font-semibold">{row.totalAttempts}</td>
                            <td className="px-3 py-2.5 text-center font-bold text-teal-700">{row.completedAttempts}</td>
                            <td className="px-3 py-2.5 text-right font-bold text-indigo-700">
                              {row.avgMcqScore != null ? `${row.avgMcqScore}` : 'Chưa có mẫu MCQ'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>

            <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 lg:col-span-5">
              <div>
                <h2 className="text-sm font-bold text-slate-900">Câu hỏi theo Chủ đề (Topic)</h2>
                <div className="mt-2.5 space-y-1.5 text-xs">
                  {(qStats.byTopic || []).map((t) => (
                    <div key={t.label} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-1.5">
                      <span className="truncate font-medium text-slate-700">{t.label}</span>
                      <span className="font-bold text-slate-900">{t.count} câu</span>
                    </div>
                  ))}
                </div>
              </div>
              <div className="border-t border-slate-100 pt-3">
                <h2 className="text-sm font-bold text-slate-900">Câu hỏi theo Mức độ (Level)</h2>
                <div className="mt-2.5 space-y-1.5 text-xs">
                  {(qStats.byLevel || []).map((l) => (
                    <div key={l.label} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-1.5">
                      <span className="truncate font-medium text-slate-700">{l.label}</span>
                      <span className="font-bold text-slate-900">{l.count} câu</span>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>
        </>
      )}

      <AdminQuickShortcuts />
    </div>
  );
}
